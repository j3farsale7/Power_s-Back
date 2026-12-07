# To do later

## Rate-limit the outage upload endpoint

`POST /v1/outages` (in `server/src/index.js`) accepts uploads from anyone, with no limit on how often. Every record is validated, but someone could still send a lot of fake outage records and skew the city stats from `/v1/stats`.

Fix: add a free Cloudflare rate-limiting rule for the Worker's domain.

1. Cloudflare dashboard → your domain → Security → WAF → Rate limiting rules → Create rule.
2. Match: URI Path equals `/v1/outages` and Request Method equals `POST`.
3. Count by IP address. For example, 10 requests per 1 minute (the app sends a batch of up to 100 records at a time, so real users stay far below this).
4. Action: Block for a short time (e.g. 10 seconds or 1 minute).

The app already handles this: a blocked upload counts as a failure, so the records stay queued on the phone and are retried later.
