/**
 * PowersBack server: a Cloudflare Worker.
 *
 *   GET  /config.json   Remote config for the app (stored in Workers KV, editable in the dashboard)
 *   POST /v1/outages    Anonymous outage records from the app (stored in D1)
 *   GET  /v1/stats      Public totals per city, e.g. /v1/stats?days=30
 *   GET  anything else  The showcase website. It lives in the repo's docs/ folder, is published
 *                       by GitHub Pages, and this Worker passes it through (see servePage).
 *                       So the website is edited on GitHub, and the app's paths above stay here.
 *
 * Important: the app deletes a batch from its queue only when it gets a 2xx answer.
 * So bad records are skipped one by one and we still answer 200. Otherwise one broken
 * record would block the phone's queue forever. Only real server errors return 5xx,
 * so the phone keeps the records and retries later.
 */

// Same codes as City.kt in the app. "unknown" means "prefer not to say".
const CITIES = new Set([
  "damascus", "rif_dimashq", "aleppo", "homs", "hama", "latakia", "tartus", "idlib",
  "daraa", "suwayda", "quneitra", "deir_ez_zor", "raqqa", "hasakah", "qamishli",
]);

const MAX_BODY_BYTES = 64 * 1024;
const MAX_RECORDS = 100;                       // the app sends batches of up to 100
const MAX_DURATION_SEC = 14 * 24 * 3600;       // ignore "outages" longer than two weeks
const EARLIEST_MS = Date.parse("2025-01-01T00:00:00Z");
const ONE_DAY_MS = 24 * 3600 * 1000;
const ISO_RE = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z$/;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const { pathname } = url;
    try {
      if (pathname === "/config.json" && request.method === "GET") return await getConfig(env, url);
      if (pathname === "/v1/outages" && request.method === "POST") return await postOutages(request, env);
      if (pathname === "/v1/stats" && request.method === "GET") return await getStats(env, url);
      if (pathname === "/health") return text("PowersBack server is running.\n");
      // The API paths never fall through to the website.
      if (pathname === "/config.json" || pathname.startsWith("/v1/")) return text("Not found\n", 404);
      if (request.method === "GET" || request.method === "HEAD") return await servePage(request, env, url);
      return text("Method not allowed\n", 405);
    } catch (err) {
      console.error("Unhandled error:", err);
      return text("Server error\n", 500);
    }
  },
};

/* ---------- GET /config.json ---------- */

async function getConfig(env, url) {
  const stored = await env.CONFIG.get("config.json");
  if (stored) {
    try {
      JSON.parse(stored); // only serve it if it is valid JSON
      return new Response(stored, { headers: jsonHeaders("no-store") });
    } catch {
      console.error("config.json in KV is not valid JSON, serving the default");
    }
  }
  // Fallback if nothing is stored yet (or it is broken).
  return json(
    {
      log_endpoint: `https://${url.host}/v1/outages`,
      features: { switch_on_jokes: false },
    },
    200,
    "no-store",
  );
}

/* ---------- POST /v1/outages ---------- */

async function postOutages(request, env) {
  const declared = Number(request.headers.get("content-length") || 0);
  if (declared > MAX_BODY_BYTES) return json({ error: "body too large" }, 413);

  const raw = await request.text();
  if (raw.length > MAX_BODY_BYTES) return json({ error: "body too large" }, 413);

  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return json({ error: "invalid JSON" }, 400);
  }
  const records = body && Array.isArray(body.records) ? body.records : null;
  if (!records) return json({ error: "expected { records: [...] }" }, 400);
  if (records.length > MAX_RECORDS) return json({ error: "too many records" }, 413);

  const now = Date.now();
  const valid = [];
  for (const r of records) {
    const clean = validateRecord(r, now);
    if (clean) valid.push(clean);
  }

  let stored = 0;
  if (valid.length > 0) {
    // INSERT OR IGNORE + the UNIQUE constraint drops exact duplicates,
    // e.g. when the phone resends a batch because our answer got lost.
    const stmt = env.DB.prepare(
      "INSERT OR IGNORE INTO outages (start_utc, duration_sec, city) VALUES (?1, ?2, ?3)",
    );
    const results = await env.DB.batch(valid.map((v) => stmt.bind(v.start, v.duration, v.city)));
    stored = results.reduce((n, res) => n + (res.meta?.changes || 0), 0);
  }

  return json({ received: records.length, accepted: valid.length, stored });
}

/** Returns a cleaned record, or null if it should be skipped. */
function validateRecord(r, now) {
  if (!r || typeof r !== "object") return null;

  const start = r.start;
  if (typeof start !== "string" || !ISO_RE.test(start)) return null;
  const startMs = Date.parse(start);
  if (Number.isNaN(startMs) || startMs < EARLIEST_MS || startMs > now + ONE_DAY_MS) return null;

  const duration = r.duration_sec;
  if (!Number.isInteger(duration) || duration < 0 || duration > MAX_DURATION_SEC) return null;
  if (startMs + duration * 1000 > now + ONE_DAY_MS) return null; // can't end in the future

  let city = r.city;
  if (city === null || city === undefined) city = "unknown";
  else if (typeof city !== "string" || !CITIES.has(city)) return null;

  return { start, duration, city };
}

/* ---------- GET /v1/stats ---------- */

async function getStats(env, url) {
  let days = parseInt(url.searchParams.get("days") || "30", 10);
  if (!Number.isFinite(days)) days = 30;
  days = Math.min(Math.max(days, 1), 365);

  const since = new Date(Date.now() - days * ONE_DAY_MS).toISOString().slice(0, 19) + "Z";
  const { results } = await env.DB.prepare(
    `SELECT city,
            COUNT(*)                  AS outages,
            SUM(duration_sec)         AS total_sec,
            CAST(AVG(duration_sec) AS INTEGER) AS avg_sec
       FROM outages
      WHERE start_utc >= ?1
      GROUP BY city
      ORDER BY outages DESC`,
  )
    .bind(since)
    .all();

  return json({ days, since, cities: results }, 200, "public, max-age=300");
}

/* ---------- the showcase website (GitHub Pages) ---------- */

// Where GitHub Pages publishes docs/. Can be overridden with PAGES_ORIGIN in wrangler.toml.
const DEFAULT_PAGES_ORIGIN = "https://j3farsale7.github.io/Power_s-Back";

async function servePage(request, env, url) {
  const origin = (env.PAGES_ORIGIN || DEFAULT_PAGES_ORIGIN).replace(/\/+$/, "");
  const upstream = new URL(origin + url.pathname + url.search);

  let res;
  try {
    res = await fetch(upstream.toString(), {
      method: request.method,
      headers: { "accept": request.headers.get("accept") || "*/*" },
      redirect: "manual",
      cf: { cacheEverything: true, cacheTtl: 300 },
    });
  } catch (err) {
    console.error("GitHub Pages fetch failed:", err);
    return text("PowersBack server is running. The website is unavailable right now.\n", 502);
  }

  // GitHub may redirect, e.g. "/images" -> "/images/", or to the account's custom domain.
  // Follow it on the server side, so visitors stay on this domain.
  if (res.status >= 300 && res.status < 400 && res.headers.get("location")) {
    const target = new URL(res.headers.get("location"), upstream);
    const targetBase = new URL(origin + "/");
    if (target.pathname.startsWith(targetBase.pathname) && target.host === targetBase.host) {
      // Redirect inside the site: tell the browser the matching path on our own domain.
      const local = "/" + target.pathname.slice(targetBase.pathname.length) + target.search;
      return new Response(null, { status: res.status, headers: { location: local } });
    }
    // Redirect to another host (for example a custom domain on the GitHub account): fetch it for the visitor.
    res = await fetch(target.toString(), {
      method: request.method,
      headers: { "accept": request.headers.get("accept") || "*/*" },
      cf: { cacheEverything: true, cacheTtl: 300 },
    });
  }

  const headers = new Headers(res.headers);
  for (const h of ["set-cookie", "x-github-request-id", "x-fastly-request-id", "x-served-by",
                   "x-cache", "x-cache-hits", "x-timer", "via", "access-control-allow-origin"]) {
    headers.delete(h);
  }
  return new Response(res.body, { status: res.status, headers });
}

/* ---------- helpers ---------- */

function jsonHeaders(cache) {
  return { "content-type": "application/json; charset=utf-8", "cache-control": cache };
}

function json(data, status = 200, cache = "no-store") {
  return new Response(JSON.stringify(data), { status, headers: jsonHeaders(cache) });
}

function text(body, status = 200) {
  return new Response(body, { status, headers: { "content-type": "text/plain; charset=utf-8" } });
}
