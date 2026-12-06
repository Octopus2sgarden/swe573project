// Helpers shared by the home, list and detail pages (#37).
window.crafts = {
  // Report reasons (#48, V15): the same list for crafts, users and comments (Seda, 5 Dec 2026).
  // The values match Report.Reason in the backend.
  reportReasons: [
    { value: "INACCURATE", label: "Wrong or misleading information" },
    { value: "CULTURAL", label: "Culturally disrespectful or sacred knowledge" },
    { value: "INAPPROPRIATE", label: "Offensive or inappropriate" },
    { value: "COPYRIGHT", label: "Copied text or photos without permission" },
    { value: "SPAM", label: "Spam or advertising" },
    { value: "OTHER", label: "Other" },
  ],

  // "WIDTH" -> "Width"
  dimensionName(type) {
    return type.charAt(0) + type.slice(1).toLowerCase();
  },

  // 35, 50, "CM" -> "35–50 cm";  35, null, "CM" -> "35 cm"
  dimensionValue(d, craft) {
    const unit = d.type === "WEIGHT" ? craft.weightUnit : craft.lengthUnit;
    const value = d.valueTo != null ? `${d.valueFrom}–${d.valueTo}` : `${d.valueFrom}`;
    return unit ? `${value} ${unit.toLowerCase()}` : value;
  },

  // A term with its local name: "Paper marbling (Ebru)"; no repeat when both are the same.
  termLabel(term) {
    return term.localName && term.localName !== term.label
      ? `${term.label} (${term.localName})`
      : term.label;
  },

  regionRole(role) {
    return { ORIGIN: "origin", PRACTICED: "practiced", SPREAD: "spread to" }[role] || "";
  },

  // The term API returns trees; selects need a flat list with the path ("Ceramics › Çini").
  flattenTerms(nodes, parents = []) {
    return nodes.flatMap((n) => {
      const path = [...parents, n.label];
      return [{ id: n.id, label: n.label, localName: n.localName, colorHex: n.colorHex, path: path.join(" › ") },
              ...this.flattenTerms(n.children || [], path)];
    });
  },

  date(iso) {
    return iso ? new Date(iso).toLocaleDateString("en-GB", { day: "numeric", month: "long", year: "numeric" }) : "";
  },

  // n items in random order (Fisher–Yates shuffle on a copy): every order is equally likely.
  pickRandom(items, n) {
    const a = [...items];
    for (let i = a.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [a[i], a[j]] = [a[j], a[i]];
    }
    return a.slice(0, n);
  },

  // Video link -> player address for YouTube and Vimeo (#56); null for any other site (shown as a link).
  // youtube-nocookie.com is YouTube's privacy mode: no tracking cookies until the visitor presses play.
  videoEmbed(url) {
    let u;
    try { u = new URL(url); } catch { return null; }
    const host = u.hostname.replace(/^www\.|^m\./, "");
    let id = null;
    if (host === "youtu.be") id = u.pathname.slice(1);
    else if (host === "youtube.com" || host === "youtube-nocookie.com") {
      id = u.searchParams.get("v") || (u.pathname.match(/^\/(?:embed|shorts|live)\/([^/]+)/) || [])[1];
    }
    if (id && /^[\w-]{6,20}$/.test(id)) return `https://www.youtube-nocookie.com/embed/${id}`;
    const vimeo = host === "vimeo.com" && u.pathname.match(/^\/(\d+)/);
    if (vimeo) return `https://player.vimeo.com/video/${vimeo[1]}`;
    return null;
  },

  // ---- comparison (#62) ----
  // The chosen crafts are kept in the browser (localStorage), so the list survives moving
  // between pages. It is only a convenience: the compare page itself works from its URL.
  compare: {
    MAX: 3,
    get() {
      try { return JSON.parse(localStorage.getItem("compare") || "[]"); } catch { return []; }
    },
    save(list) {
      try { localStorage.setItem("compare", JSON.stringify(list)); } catch { /* private mode: ignore */ }
      window.crafts.renderCompareBar();
      window.dispatchEvent(new Event("compare-changed"));   // pages update their "+ Compare" buttons
    },
    has(id) { return this.get().some((c) => c.id === id); },
    // Returns false when the list is full.
    toggle(craft) {
      const list = this.get();
      if (this.has(craft.id)) { this.save(list.filter((c) => c.id !== craft.id)); return true; }
      if (list.length >= this.MAX) return false;
      this.save([...list, { id: craft.id, name: craft.name }]);
      return true;
    },
    clear() { this.save([]); },
  },

  // A small bar at the bottom of the page: "Compare (2): Ebru, Hatip ebrusu  [Compare] [Clear]".
  renderCompareBar() {
    let bar = document.getElementById("compare-bar");
    const list = this.compare.get();
    if (!list.length) { if (bar) bar.remove(); return; }
    if (!bar) {
      bar = document.createElement("div");
      bar.id = "compare-bar";
      bar.setAttribute("role", "region");
      bar.setAttribute("aria-label", "Crafts to compare");
      document.body.appendChild(bar);
    }
    const esc = (t) => { const d = document.createElement("div"); d.textContent = t; return d.innerHTML; };
    const ids = list.map((c) => c.id).join(",");
    bar.innerHTML = `<span><strong>Compare (${list.length}/${this.compare.MAX}):</strong> ${list.map((c) => esc(c.name)).join(", ")}</span>
      ${list.length > 1 ? `<a href="/pages/compare.html?ids=${ids}" role="button">Compare</a>`
                        : "<small>Add one more craft to compare.</small>"}
      <button type="button" class="link-btn" id="compare-clear">Clear</button>`;
    document.getElementById("compare-clear").onclick = () => this.compare.clear();
  },
};
