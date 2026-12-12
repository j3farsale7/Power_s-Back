/*
 * Power's Back! showcase page.
 * Reads page-settings.json and lang/<en|ar>.json and fills the page.
 * You normally don't need to edit this file. See README.md.
 */
(function () {
  "use strict";

  var LANGS = ["en", "ar"];
  var RTL = { ar: true };
  var settings = {};
  var dict = {};
  var lang = "en";
  var shotList = [];
  var shotIndex = 0;

  var ICONS = {
    bolt: '<path d="M13 2 4 14h7l-1 8 9-12h-7z" fill="currentColor"/>',
    shield: '<path d="M12 3 5 6v6c0 4.5 3 7.8 7 9 4-1.2 7-4.5 7-9V6z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/><path d="m9 12 2 2 4-4" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
    bell: '<path d="M6 16V11a6 6 0 1 1 12 0v5l2 2H4z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/><path d="M10 21h4" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    voice: '<rect x="9" y="3" width="6" height="11" rx="3" fill="none" stroke="currentColor" stroke-width="2"/><path d="M5 11a7 7 0 0 0 14 0M12 18v3" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    wifi: '<path d="M2 9a15 15 0 0 1 20 0M5 12.5a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><circle cx="12" cy="19.5" r="1.5" fill="currentColor"/>',
    log: '<circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2"/><path d="M12 7v5l3 2" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
    cycle: '<path d="M7 7a7 7 0 0 1 11 2M17 17A7 7 0 0 1 6 15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M18 4v5h-5M6 20v-5h5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
    tile: '<rect x="3" y="3" width="7" height="7" rx="2" fill="currentColor"/><rect x="14" y="3" width="7" height="7" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><rect x="3" y="14" width="7" height="7" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><rect x="14" y="14" width="7" height="7" rx="2" fill="none" stroke="currentColor" stroke-width="2"/>',
    globe: '<circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2"/><path d="M3 12h18M12 3c2.5 2.7 3.5 5.7 3.5 9S14.5 18.3 12 21c-2.5-2.7-3.5-5.7-3.5-9S9.5 5.7 12 3z" fill="none" stroke="currentColor" stroke-width="2"/>'
  };

  /* ---------- helpers ---------- */

  function $(sel, root) { return (root || document).querySelector(sel); }
  function $$(sel, root) { return Array.prototype.slice.call((root || document).querySelectorAll(sel)); }

  function getJSON(path) {
    return fetch(path, { cache: "no-cache" }).then(function (r) {
      if (!r.ok) throw new Error(path + " → HTTP " + r.status);
      return r.json();
    });
  }

  // t("hero.title") → dict.hero.title
  function t(key) {
    var v = key.split(".").reduce(function (o, k) { return o && o[k]; }, dict);
    return v === undefined ? "" : v;
  }

  function el(tag, cls, text) {
    var e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text !== undefined) e.textContent = text;
    return e;
  }

  function svg(name) {
    return '<svg viewBox="0 0 24 24" aria-hidden="true">' + (ICONS[name] || ICONS.bolt) + "</svg>";
  }

  function toast(msg) {
    var box = $("#toast");
    box.textContent = msg;
    box.classList.add("show");
    clearTimeout(toast.timer);
    toast.timer = setTimeout(function () { box.classList.remove("show"); }, 2600);
  }

  // Accepts a YouTube link (watch?v=, youtu.be/, shorts/, embed/) or a bare video id.
  function youtubeId(value) {
    if (!value) return "";
    value = String(value).trim();
    if (/^[\w-]{11}$/.test(value)) return value;
    var m = value.match(/(?:v=|youtu\.be\/|shorts\/|embed\/|live\/)([\w-]{11})/);
    return m ? m[1] : "";
  }

  /* ---------- language ---------- */

  function pickLanguage() {
    var fromUrl = new URLSearchParams(location.search).get("lang");
    if (LANGS.indexOf(fromUrl) >= 0) return fromUrl;
    try {
      var saved = localStorage.getItem("pb-lang");
      if (LANGS.indexOf(saved) >= 0) return saved;
    } catch (e) { /* private mode */ }
    var def = settings.default_language;
    if (LANGS.indexOf(def) >= 0) return def;
    var browser = (navigator.language || "en").slice(0, 2).toLowerCase();
    return LANGS.indexOf(browser) >= 0 ? browser : "en";
  }

  function setLanguage(next) {
    return getJSON("lang/" + next + ".json").then(function (d) {
      dict = d;
      lang = next;
      try { localStorage.setItem("pb-lang", next); } catch (e) { /* ignore */ }
      render();
    });
  }

  /* ---------- rendering ---------- */

  function render() {
    var root = document.documentElement;
    root.lang = lang;
    root.dir = RTL[lang] ? "rtl" : "ltr";
    document.title = t("meta.title");
    var desc = $('meta[name="description"]');
    if (desc) desc.setAttribute("content", t("meta.description"));

    $$("[data-i18n]").forEach(function (node) { node.textContent = t(node.getAttribute("data-i18n")); });

    $$("[data-i18n-paragraphs]").forEach(function (node) {
      node.innerHTML = "";
      [].concat(t(node.getAttribute("data-i18n-paragraphs"))).forEach(function (p) { node.appendChild(el("p", "", p)); });
    });

    renderButtons();
    renderSteps();
    renderFeatures();
    renderShots();
    renderVideos();
    renderHero();
  }

  function renderButtons() {
    var dl = settings.download || {};
    $$("[data-apk-link]").forEach(function (a) {
      a.href = dl.apk_url || "#";
      a.setAttribute("download", "");
      a.setAttribute("rel", "noopener");
    });
    $$("[data-version]").forEach(function (s) { s.textContent = dl.version || ""; });

    var playUrl = (settings.google_play && settings.google_play.url || "").trim();
    $$("[data-play-link]").forEach(function (a) {
      a.classList.toggle("inactive", !playUrl);
      if (playUrl) {
        a.href = playUrl;
        a.target = "_blank";
        a.rel = "noopener";
      } else {
        a.href = "#";
        a.removeAttribute("target");
      }
    });
    $$("[data-play-sub]").forEach(function (s) { s.textContent = t(playUrl ? "hero.play_sub_active" : "hero.play_sub_inactive"); });

    var links = settings.links || {};
    $$("[data-link]").forEach(function (a) {
      var url = links[a.getAttribute("data-link")];
      a.hidden = !url;
      if (url) { a.href = url; a.target = "_blank"; a.rel = "noopener"; }
    });
  }

  function renderHero() {
    var hero = settings.hero || {};
    var off = $("[data-hero-off]"), on = $("[data-hero-on]");
    if (hero.image_off) off.src = hero.image_off;
    if (hero.image_on) on.src = hero.image_on;
  }

  function renderSteps() {
    var list = $("[data-steps]");
    list.innerHTML = "";
    [].concat(t("how.steps") || []).forEach(function (s) {
      var li = el("li");
      li.appendChild(el("h3", "", s.title));
      li.appendChild(el("p", "", s.text));
      list.appendChild(li);
    });
  }

  function renderFeatures() {
    var box = $("[data-features]");
    box.innerHTML = "";
    [].concat(t("features.items") || []).forEach(function (f) {
      var card = el("article", "feature");
      var lamp = el("div", "lamp");
      lamp.innerHTML = svg(f.icon);
      card.appendChild(lamp);
      card.appendChild(el("h3", "", f.title));
      card.appendChild(el("p", "", f.text));
      box.appendChild(card);
    });
  }

  function renderShots() {
    var box = $("[data-shots]");
    box.innerHTML = "";
    shotList = (settings.screenshots || []).map(function (s) {
      var file = (lang === "en" && s.file_en) ? s.file_en : s.file;
      return { file: file, caption: t("screenshots.captions." + s.caption) || "" };
    }).filter(function (s) { return s.file; });

    $("#screenshots").hidden = shotList.length === 0;
    shotList.forEach(function (s, i) {
      var b = el("button", "shot");
      b.type = "button";
      var phone = el("div", "phone");
      var img = el("img");
      img.src = s.file;
      img.alt = s.caption;
      img.loading = "lazy";
      img.width = 720; img.height = 1490;
      phone.appendChild(img);
      b.appendChild(phone);
      b.appendChild(el("span", "cap", s.caption));
      b.addEventListener("click", function () { openLightbox(i); });
      box.appendChild(b);
    });
  }

  function renderVideos() {
    var cfg = settings.videos || {};
    var section = $("#videos");
    var show = !!cfg.show;
    section.hidden = !show;
    $$('[data-section-link="videos"]').forEach(function (a) { a.hidden = !show; });
    if (!show) return;

    var box = $("[data-videos]");
    box.innerHTML = "";
    (cfg.items || []).forEach(function (v) {
      var id = youtubeId(v.youtube);
      var title = v["title_" + lang] || v.title_en || "";
      var fig = el("figure", "video");
      var frame = el("div", "video-frame");

      if (!id) {
        frame.appendChild(el("div", "video-soon", t("videos.coming_soon")));
      } else {
        // Light "click to play" thumbnail: the YouTube player loads only when needed, so the page stays fast.
        var thumb = el("img");
        // Shorts have a tall thumbnail (oardefault). If YouTube has none, fall back to the normal one.
        thumb.src = "https://i.ytimg.com/vi/" + id + "/oardefault.jpg";
        // When a tall thumbnail doesn't exist, YouTube sends a small gray placeholder (120 px wide)
        // instead of an error, so check the size too and switch to the normal thumbnail.
        var useNormalThumb = function () {
          thumb.onerror = thumb.onload = null;
          thumb.src = "https://i.ytimg.com/vi/" + id + "/hqdefault.jpg";
        };
        thumb.onerror = useNormalThumb;
        thumb.onload = function () { if (thumb.naturalWidth <= 120) useNormalThumb(); };
        thumb.alt = "";
        thumb.loading = "lazy";
        var btn = el("button", "video-play");
        btn.type = "button";
        btn.setAttribute("aria-label", t("videos.play") + (title ? ": " + title : ""));
        btn.addEventListener("click", function () {
          var iframe = el("iframe");
          iframe.src = "https://www.youtube-nocookie.com/embed/" + id + "?autoplay=1&rel=0&hl=" + lang;
          iframe.title = title;
          iframe.allow = "accelerometer; autoplay; encrypted-media; gyroscope; picture-in-picture; fullscreen";
          iframe.allowFullscreen = true;
          frame.innerHTML = "";
          frame.appendChild(iframe);
        });
        frame.appendChild(thumb);
        frame.appendChild(btn);
      }
      fig.appendChild(frame);
      if (title) fig.appendChild(el("figcaption", "", title));
      box.appendChild(fig);
    });
  }

  /* ---------- lightbox ---------- */

  function openLightbox(i) {
    shotIndex = i;
    var lb = $("#lightbox");
    showShot();
    lb.hidden = false;
    $(".lb-close", lb).setAttribute("aria-label", t("lightbox.close"));
    $(".lb-prev", lb).setAttribute("aria-label", t("lightbox.prev"));
    $(".lb-next", lb).setAttribute("aria-label", t("lightbox.next"));
    $(".lb-close", lb).focus();
  }

  function showShot() {
    var s = shotList[shotIndex];
    var lb = $("#lightbox");
    $("img", lb).src = s.file;
    $("img", lb).alt = s.caption;
    $("figcaption", lb).textContent = s.caption;
  }

  function step(delta) {
    shotIndex = (shotIndex + delta + shotList.length) % shotList.length;
    showShot();
  }

  function closeLightbox() { $("#lightbox").hidden = true; }

  /* ---------- wiring ---------- */

  function wire() {
    $("#lang-toggle").addEventListener("click", function () {
      setLanguage(lang === "ar" ? "en" : "ar");
    });

    document.addEventListener("click", function (e) {
      var play = e.target.closest("[data-play-link].inactive");
      if (play) { e.preventDefault(); toast(t("hero.coming_soon")); }
    });

    var rocker = $("#rocker");
    var visual = $(".hero-visual");
    rocker.addEventListener("click", function () {
      var on = visual.classList.toggle("lit");
      rocker.setAttribute("aria-pressed", on ? "true" : "false");
    });
    // Turn the lights on by itself after a moment, like the power coming back.
    setTimeout(function () {
      if (!rocker.dataset.touched) { visual.classList.add("lit"); rocker.setAttribute("aria-pressed", "true"); }
    }, 1600);
    rocker.addEventListener("pointerdown", function () { rocker.dataset.touched = "1"; });

    var lb = $("#lightbox");
    lb.addEventListener("click", function (e) {
      var action = e.target.getAttribute("data-lb");
      if (action === "close" || e.target === lb) closeLightbox();
      // In Arabic the arrows are mirrored, so "next" moves the other way visually but still means "next".
      if (action === "prev") step(-1);
      if (action === "next") step(1);
    });
    document.addEventListener("keydown", function (e) {
      if (lb.hidden) return;
      var rtl = document.documentElement.dir === "rtl";
      if (e.key === "Escape") closeLightbox();
      if (e.key === "ArrowRight") step(rtl ? -1 : 1);
      if (e.key === "ArrowLeft") step(rtl ? 1 : -1);
    });
  }

  /* ---------- start ---------- */

  getJSON("page-settings.json")
    .catch(function (err) { console.error("page-settings.json could not be read:", err); return {}; })
    .then(function (s) {
      settings = s;
      wire();
      return setLanguage(pickLanguage()).catch(function (err) {
        console.error(err);
        return setLanguage("en");
      });
    })
    .then(function () { document.body.classList.remove("loading"); })
    .catch(function (err) {
      console.error(err);
      document.body.classList.remove("loading");
    });
})();
