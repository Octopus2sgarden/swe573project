// Add-a-craft form (#36, #58). Layout: docs/mockups/add-craft.png.
// Sends POST /api/crafts; vocabulary terms come from the term API (#55).
// Edit mode (#34): add-craft.html?id=7 loads craft 7 into the same form and sends PUT /api/crafts/7.

// The term API returns trees; pickers need a flat list with the path ("Ceramics › Çini").
function flattenTerms(nodes, parents = []) {
  return nodes.flatMap((n) => {
    const path = [...parents, n.label];
    const item = { id: n.id, label: n.label, localName: n.localName, altLabels: n.altLabels || [],
                   colorHex: n.colorHex, path: path.join(" › ") };
    return [item, ...flattenTerms(n.children || [], path)];
  });
}

// Lowercase without accents, so "cini" finds "Çini" and "istanbul" finds "İstanbul".
function norm(text) {
  return (text || "").toLocaleLowerCase("tr").normalize("NFD").replace(/\p{M}/gu, "").replace(/ı/g, "i");
}

// Size fields of one part (V10). Same types as the craft; the craft's units are used.
const PART_DIMS = [
  { type: "WIDTH", label: "Width" }, { type: "HEIGHT", label: "Height" }, { type: "DEPTH", label: "Depth" },
  { type: "DIAMETER", label: "Diameter" }, { type: "WEIGHT", label: "Weight" },
];

// An empty part card. mq / mopen = the material search box of this card.
function newPart() {
  return { name: "", note: "", materials: [], colors: [], mq: "", mopen: false,
           dims: Object.fromEntries(PART_DIMS.map((d) => [d.type, { from: "", to: "" }])) };
}

function craftForm() {
  const chipVocabs = [
    { key: "materialIds",  vocab: "MATERIAL",  title: "Materials",  hint: "What is it made of? e.g. gum tragacanth, ox gall" },
    { key: "techniqueIds", vocab: "TECHNIQUE", title: "Techniques", hint: "How is it made? e.g. sprinkling colors, combing" },
    { key: "toolIds",      vocab: "TOOL",      title: "Tools",      hint: "With what? e.g. marbling trough, horsehair brush" },
  ];
  const regionVocab = { key: "regions", vocab: "REGION", role: true };
  const searchKeys = [...chipVocabs.map((v) => v.key), "regions"];
  // Leaflet objects stay outside Alpine's data: Alpine wraps data in proxies, which confuse Leaflet.
  let formMap, placesLayer, draftMarker;

  return {
    state: "loading",     // loading | guest | ready | missing | forbidden
    editId: new URLSearchParams(window.location.search).get("id"),   // null = new craft
    sections: [
      { id: "basics", title: "Basics" },
      { id: "classification", title: "Classification" },
      { id: "origin", title: "Origin & history" },
      { id: "production", title: "Production" },
      { id: "photos", title: "Photos & places" },
      { id: "sources", title: "Sources" },
    ],
    activeSection: "basics",

    chipVocabs,
    regionVocab,
    partDims: PART_DIMS,
    opts: { CATEGORY: [], MATERIAL: [], TECHNIQUE: [], TOOL: [], COLOR: [], REGION: [], PERIOD: [] },
    categoryTree: [],
    path: [],                // open nodes in the category browser, one per column
    browserOpen: true,

    sel: { categoryIds: [], materialIds: [], techniqueIds: [], toolIds: [], colorIds: [], regions: [] },
    q: Object.fromEntries(searchKeys.map((k) => [k, { text: "", open: false, error: "" }])),

    allCrafts: [], parent: null, parentQuery: "", parentOpen: false,
    periodId: "",
    altInput: "", tagInput: "",

    f: {
      name: "", localName: "", altNames: [], description: "", culturalRelevance: "",
      history: "", heritageRecognition: "",
      steps: [""], transmission: "", dyeMaking: "", distinctiveFeatures: "",
      shape: "", lengthUnit: "CM", weightUnit: "G", sizeNote: "",
      dimensions: [
        { type: "WIDTH", label: "Width" },
        { type: "HEIGHT", label: "Height / length" },
        { type: "DEPTH", label: "Depth" },
        { type: "DIAMETER", label: "Diameter", note: "(round pieces)" },
        { type: "WEIGHT", label: "Weight", note: "(in g)" },
      ].map((d) => ({ ...d, from: "", to: "" })),
      tags: [],
      videos: [],          // video links (#56): { url, title }
      locations: [],       // places on the map (#39): { locationId?, name, country, region, latitude, longitude, role, note }
      parts: [],           // parts of the craft (V10), see newPart()
      story: { title: "", body: "" },   // the creator's story (V11)
    },
    story: { id: null, title: "", body: "" },   // the saved story in edit mode, to see what changed
    knownPlaces: [],       // places already on the map, so two crafts at one museum share it
    placeQuery: "", placeResults: [], placeSearching: false, placeError: "",
    draft: null,           // the place being added: set by a search result or a click on the map
    photos: [],            // new: { file, url (preview), caption, credit }; saved: { id, url, caption, credit, saved: true }
    removedPhotoIds: [],   // saved photos the user removed; deleted on save
    photoError: "",
    progress: "",
    fieldErrors: {},
    error: "",
    saving: false,

    async init() {
      const user = await window.currentUser;
      if (!user) { this.state = "guest"; return; }

      const endpoints = { CATEGORY: "/categories", MATERIAL: "/materials", TECHNIQUE: "/techniques",
                          TOOL: "/tools", COLOR: "/colors", REGION: "/regions", PERIOD: "/periods" };
      await Promise.all(Object.entries(endpoints).map(async ([vocab, url]) => {
        const r = await api.get(url);
        if (!r.ok) return;
        this.opts[vocab] = flattenTerms(r.body);
        if (vocab === "CATEGORY") this.categoryTree = r.body;
      }));
      // For "Kind of": the existing crafts (enough for now; a search endpoint comes with #43).
      const r = await api.get("/crafts?size=50");
      // A craft cannot be a kind of itself (the backend also rejects longer loops).
      this.allCrafts = r.ok ? r.body.items.filter((c) => String(c.id) !== String(this.editId)) : [];

      if (this.editId) await this.loadCraft(user);
      // Show the form only now: in edit mode it would flash empty before the craft is filled in.
      if (this.state === "loading") this.state = "ready";
      // The map needs a visible box to measure, so it is created after the form is shown.
      if (this.state === "ready") this.$nextTick(() => this.initMap());
      const m = await api.get("/crafts/map");
      if (m.ok) {
        const seen = new Map();
        for (const x of m.body) {
          seen.set(x.locationId, { locationId: x.locationId, name: x.locationName, country: x.country,
                                   region: null, latitude: x.latitude, longitude: x.longitude });
        }
        this.knownPlaces = [...seen.values()];
      }

      // Highlight the section in the left list while scrolling.
      window.addEventListener("scroll", () => {
        const visible = this.sections.filter((s) => {
          const el = document.getElementById(s.id);
          return el && el.getBoundingClientRect().top < 160;
        });
        if (visible.length) this.activeSection = visible[visible.length - 1].id;
      }, { passive: true });
    },

    err(field) { return this.fieldErrors[field]; },

    // ---- edit mode (#34): fill the form with the saved craft ----
    async loadCraft(user) {
      const r = await api.get(`/crafts/${encodeURIComponent(this.editId)}`);
      if (!r.ok) { this.state = "missing"; return; }
      const c = r.body;
      if (c.authorId !== user.id) { this.state = "forbidden"; return; }
      document.title = `Edit ${c.name} · Indigenous Crafts Platform`;

      const text = (x) => x || "";
      Object.assign(this.f, {
        name: c.name, localName: text(c.localName), altNames: [...c.altNames], description: c.description,
        culturalRelevance: text(c.culturalRelevance), history: text(c.history),
        heritageRecognition: text(c.heritageRecognition), transmission: text(c.transmission),
        dyeMaking: text(c.dyeMaking), distinctiveFeatures: text(c.distinctiveFeatures),
        steps: c.steps.length ? [...c.steps] : [""],
        shape: text(c.shape), lengthUnit: c.lengthUnit || "CM", weightUnit: c.weightUnit || "G",
        sizeNote: text(c.sizeNote), tags: [...c.tags],
      });
      for (const d of c.dimensions) {
        const row = this.f.dimensions.find((x) => x.type === d.type);
        if (row) { row.from = String(d.valueFrom); row.to = d.valueTo === null ? "" : String(d.valueTo); }
      }

      // The detail gives { id, label, … }; the pickers need the same objects as in opts (with path).
      const asOption = (vocab, t) => ({ ...(this.opts[vocab].find((o) => o.id === t.id)
                                           || { id: t.id, label: t.label, localName: t.localName,
                                                altLabels: [], colorHex: t.colorHex, path: t.label }) });
      this.sel.categoryIds = c.categories.map((t) => asOption("CATEGORY", t));
      this.sel.materialIds = c.materials.map((t) => asOption("MATERIAL", t));
      this.sel.techniqueIds = c.techniques.map((t) => asOption("TECHNIQUE", t));
      this.sel.toolIds = c.tools.map((t) => asOption("TOOL", t));
      this.sel.colorIds = c.colors.map((t) => asOption("COLOR", t));
      this.sel.regions = c.regions.map((t) => ({ ...asOption("REGION", t), role: t.role || "ORIGIN" }));
      this.periodId = c.periods.length ? c.periods[0].id : "";
      this.parent = c.parent;   // { id, name } or null
      this.browserOpen = false; // the category is already chosen

      this.f.videos = c.videos.map((v) => ({ url: v.url, title: v.title || "" }));
      this.f.locations = c.locations.map((p) => ({ locationId: p.id, name: p.name, country: p.country,
        region: p.region, latitude: p.latitude, longitude: p.longitude, role: p.role, note: p.note || "" }));

      // Parts: the detail gives term objects; the pickers need the ones from opts (with path).
      this.f.parts = c.parts.map((p) => {
        const part = { ...newPart(), name: p.name, note: text(p.note),
                       materials: p.materials.map((t) => asOption("MATERIAL", t)),
                       colors: p.colors.map((t) => asOption("COLOR", t)) };
        for (const d of p.dimensions) {
          part.dims[d.type] = { from: String(d.valueFrom), to: d.valueTo === null ? "" : String(d.valueTo) };
        }
        return part;
      });

      // The creator's story (V11): the first story written by the craft's creator, if any.
      const st = await api.get(`/crafts/${encodeURIComponent(this.editId)}/stories`);
      const mine = st.ok ? st.body.find((x) => x.byCreator && x.authorId === user.id) : null;
      if (mine) {
        this.story = { id: mine.id, title: mine.title || "", body: mine.body };
        this.f.story = { title: mine.title || "", body: mine.body };
      }

      this.photos = c.images.map((img) => ({ id: img.id, url: img.url, caption: text(img.caption),
                                             credit: text(img.credit), saved: true }));
    },

    // ---- category browser ----
    columns() {
      const cols = [this.categoryTree];
      this.path.forEach((n) => cols.push(n.children || []));
      return cols.slice(0, 3);
    },
    openCategory(n, level) {
      this.path = [...this.path.slice(0, level), n];
    },
    // Top level (Ceramics, Textiles, ...) is too broad for a craft: it only opens.
    // Deeper terms are chosen with a click, and open too if they have types below them.
    clickCategory(n, level) {
      if (level > 0) this.toggle("categoryIds", this.opts.CATEGORY.find((o) => o.id === n.id) || n);
      if (n.children && n.children.length) this.openCategory(n, level);
    },
    isCategory(id) { return this.isPicked("categoryIds", id); },
    categoryText() {
      const chosen = this.sel.categoryIds;
      return chosen.length ? chosen.map((c) => c.path).join(", ") : "Choose a category below";
    },

    // ---- generic term selection ----
    isPicked(key, id) { return this.sel[key].some((t) => t.id === id); },
    toggle(key, term) {
      if (this.isPicked(key, term.id)) this.sel[key] = this.sel[key].filter((t) => t.id !== term.id);
      else this.sel[key].push({ ...term });
      if (key === "categoryIds") delete this.fieldErrors.categoryIds;
    },
    unpick(key, term) { this.sel[key] = this.sel[key].filter((t) => t.id !== term.id); },
    colorText() {
      const c = this.sel.colorIds;
      return c.length ? `${c.length} selected: ${c.map((x) => x.label).join(", ")}` : "Click the colors you see in the craft.";
    },

    // ---- search pickers (materials, techniques, tools, regions) ----
    matches(v) {
      const s = this.q[v.key];
      const text = norm(s.text.trim());
      return this.opts[v.vocab]
        .filter((o) => !this.isPicked(v.key, o.id))
        .filter((o) => !text || norm(o.path).includes(text) || norm(o.localName).includes(text)
                       || o.altLabels.some((a) => norm(a).includes(text)))
        .slice(0, 30);
    },
    pick(v, o) {
      this.sel[v.key].push({ ...o, role: v.role ? "ORIGIN" : null });
      Object.assign(this.q[v.key], { text: "", open: false, error: "" });
    },
    // Offer "add new term" only when no term has exactly this name.
    canAdd(v) {
      const text = norm(this.q[v.key].text.trim());
      return text.length >= 2 && !this.opts[v.vocab].some((o) => norm(o.label) === text || norm(o.localName) === text);
    },
    enter(v) {
      const first = this.matches(v)[0];
      if (first && this.q[v.key].text.trim()) this.pick(v, first);
      else if (this.canAdd(v)) this.addTerm(v);
    },
    async addTerm(v) {
      const s = this.q[v.key];
      const r = await api.post("/terms", { vocabulary: v.vocab, label: s.text.trim() });
      if (r.status === 201) {
        const term = { id: r.body.id, label: r.body.label, localName: r.body.localName,
                       altLabels: [], colorHex: r.body.colorHex, path: r.body.label };
        this.opts[v.vocab].push(term);
        this.pick(v, term);
      } else if (r.status === 409) {
        // It exists already (maybe written differently): use the existing term.
        const existing = this.opts[v.vocab].find((o) => o.id === r.body.existingId);
        if (existing) this.pick(v, existing);
        else s.error = "This term already exists. Reload the page to see it.";
      } else if (r.status === 401) {
        window.location.href = "/pages/login.html";
      } else {
        s.error = (r.body && r.body.detail) || "The term could not be added.";
      }
    },

    // ---- parts (V10): "+ Add part" adds an empty card ----
    addPart() {
      if (this.f.parts.length >= 20) return;   // the backend allows at most 20
      this.f.parts.push(newPart());
      // Put the cursor in the new card's name field.
      this.$nextTick(() => {
        const inputs = document.querySelectorAll(".part-name");
        if (inputs.length) inputs[inputs.length - 1].focus();
      });
    },
    removePart(i) { this.f.parts.splice(i, 1); },
    // Materials not yet on this part that match what was typed (same matching as the craft's pickers).
    partMaterials(p) {
      const text = norm(p.mq.trim());
      return this.opts.MATERIAL
        .filter((o) => !p.materials.some((m) => m.id === o.id))
        .filter((o) => !text || norm(o.path).includes(text) || norm(o.localName).includes(text)
                       || o.altLabels.some((a) => norm(a).includes(text)))
        .slice(0, 20);
    },
    pickPartMaterial(p, o) {
      p.materials.push({ ...o });
      p.mq = "";
      p.mopen = false;
    },
    partMaterialEnter(p) {
      const first = this.partMaterials(p)[0];
      if (first && p.mq.trim()) this.pickPartMaterial(p, first);
    },
    togglePartColor(p, c) {
      if (p.colors.some((x) => x.id === c.id)) p.colors = p.colors.filter((x) => x.id !== c.id);
      else p.colors.push({ ...c });
    },
    partHasColor(p, id) { return p.colors.some((x) => x.id === id); },

    // ---- "Kind of" (parent craft) ----
    parentMatches() {
      const text = norm(this.parentQuery.trim());
      return this.allCrafts.filter((c) => !text || norm(c.name).includes(text) || norm(c.localName).includes(text)).slice(0, 10);
    },

    // ---- free-text chips ----
    addAltName() {
      const name = this.altInput.trim();
      if (name && !this.f.altNames.includes(name)) this.f.altNames.push(name);
      this.altInput = "";
    },
    addTag() {
      const tag = this.tagInput.trim().replace(/^#/, "").toLocaleLowerCase("tr");
      if (tag && !this.f.tags.includes(tag) && this.f.tags.length < 10) this.f.tags.push(tag);
      this.tagInput = "";
    },

    // ---- places on the map (#39) ----
    initMap() {
      formMap = places.createMap("form-map");
      placesLayer = L.layerGroup().addTo(formMap);
      // A click on the map drops a pin for a new place; the user then gives it a name.
      formMap.on("click", (e) => this.setDraft({ name: "", country: null, region: null,
                                                  latitude: e.latlng.lat, longitude: e.latlng.lng }));
      this.drawPlaces(true);
    },
    drawPlaces(fit) {
      if (!formMap) return;
      placesLayer.clearLayers();
      for (const p of this.f.locations) {
        L.marker([p.latitude, p.longitude], { title: p.name }).addTo(placesLayer);
      }
      if (fit) places.fit(formMap, this.f.locations.map((p) => [p.latitude, p.longitude]));
    },
    async searchPlaces() {
      const text = this.placeQuery.trim();
      this.placeError = "";
      if (text.length < 2) return;
      // Places already on the site come first: reusing them puts crafts on the same pin.
      const known = this.knownPlaces.filter((p) => norm(p.name).includes(norm(text))).slice(0, 3);
      this.placeSearching = true;
      try {
        this.placeResults = [...known, ...await places.search(text)];
        if (!this.placeResults.length) this.placeError = "No place found. You can also click on the map.";
      } catch {
        this.placeResults = known;
        this.placeError = "The address search is not available right now. Click on the map instead.";
      }
      this.placeSearching = false;
    },
    choosePlace(r) {
      this.placeResults = [];
      this.placeQuery = "";
      this.setDraft(r);
    },
    setDraft(p) {
      this.placeError = "";
      this.draft = { locationId: p.locationId || null, name: p.name || "", country: p.country || null,
                     region: p.region || null, latitude: p.latitude, longitude: p.longitude,
                     role: "PRACTICED", note: "" };
      if (draftMarker) draftMarker.remove();
      draftMarker = L.circleMarker([p.latitude, p.longitude], { radius: 9, color: "#b3261e" }).addTo(formMap);
      formMap.setView([p.latitude, p.longitude], Math.max(formMap.getZoom(), 11));
    },
    addPlace() {
      const d = this.draft;
      if (!d.name.trim()) { this.placeError = "Give the place a name, e.g. Istanbul workshop."; return; }
      if (this.f.locations.length >= 20) { this.placeError = "A craft can have at most 20 places."; return; }
      const same = this.f.locations.some((p) => p.role === d.role && (d.locationId ? p.locationId === d.locationId
        : p.latitude === d.latitude && p.longitude === d.longitude));
      if (!same) this.f.locations.push({ ...d, name: d.name.trim() });
      this.draft = null;
      this.placeError = "";
      if (draftMarker) { draftMarker.remove(); draftMarker = null; }
      this.drawPlaces(false);
    },
    removePlace(i) {
      this.f.locations.splice(i, 1);
      this.drawPlaces(false);
    },

    // ---- photos (#35) ----
    addPhotos(event) {
      this.photoError = "";
      for (const file of event.target.files) {
        // The same checks as the backend, so the user hears about a bad file right away.
        if (!["image/jpeg", "image/png", "image/webp"].includes(file.type)) {
          this.photoError = `${file.name}: only JPG, PNG and WebP photos are allowed.`;
        } else if (file.size > 5 * 1024 * 1024) {
          this.photoError = `${file.name} is larger than 5 MB.`;
        } else if (this.photos.length < 20) {
          this.photos.push({ file, url: URL.createObjectURL(file), caption: "", credit: "" });
        }
      }
      event.target.value = "";   // so the same file can be chosen again
    },
    removePhoto(i) {
      const ph = this.photos[i];
      // A saved photo is deleted on the server only when the user saves the form (they can still cancel).
      if (ph.saved) this.removedPhotoIds.push(ph.id);
      else URL.revokeObjectURL(ph.url);
      this.photos.splice(i, 1);
    },

    // Photos are sent one by one after the craft exists, because they need its id.
    // In edit mode, removed photos are deleted first, then only the new ones are uploaded.
    async uploadPhotos(craftId) {
      const failed = [];
      for (const id of this.removedPhotoIds) {
        const r = await api.del(`/images/${id}`);
        if (!r.ok && r.status !== 404) failed.push(`removing a photo: ${(r.body && r.body.detail) || "failed"}`);
      }
      const added = this.photos.filter((ph) => !ph.saved);
      for (let i = 0; i < added.length; i++) {
        this.progress = `Uploading photo ${i + 1} of ${added.length}…`;
        const form = new FormData();
        form.append("file", added[i].file);
        if (added[i].caption.trim()) form.append("caption", added[i].caption.trim());
        if (added[i].credit.trim()) form.append("credit", added[i].credit.trim());
        const r = await api.upload(`/crafts/${craftId}/images`, form);
        if (!r.ok) failed.push(`${added[i].file.name}: ${(r.body && r.body.detail) || "upload failed"}`);
      }
      this.progress = "";
      return failed;
    },
    // ---- the creator's story (V11): sent after the craft is saved, because it needs the craft id ----
    // New text -> POST; changed -> PUT; emptied -> DELETE; unchanged -> nothing.
    async saveStory(craftId) {
      const title = this.f.story.title.trim();
      const body = this.f.story.body.trim();
      const old = this.story;
      let r = null;
      if (!old.id && body) r = await api.post(`/crafts/${craftId}/stories`, { title, body });
      else if (old.id && !body) r = await api.del(`/stories/${old.id}`);
      else if (old.id && (title !== old.title || body !== old.body)) r = await api.put(`/stories/${old.id}`, { title, body });
      return !r || r.ok ? [] : [`your story: ${(r.body && r.body.detail) || "could not be saved"}`];
    },

    photosChanged() { return this.removedPhotoIds.length > 0 || this.photos.some((ph) => !ph.saved); },

    // ---- completeness and required fields ----
    missing() {
      const m = [];
      if (!this.f.name.trim()) m.push("name");
      if (!this.f.description.trim()) m.push("description");
      if (!this.sel.categoryIds.length) m.push("category");
      return m;
    },
    requiredText() {
      const m = this.missing();
      return m.length ? `Still required: ${m.join(", ")}.` : "Required fields complete: name, description, category.";
    },
    completeness() {
      const filled = [
        this.f.name.trim(), this.f.description.trim(), this.sel.categoryIds.length, this.f.culturalRelevance.trim(),
        this.sel.materialIds.length, this.sel.techniqueIds.length, this.sel.regions.length, this.periodId,
        this.f.history.trim(), this.f.steps.some((s) => s.trim()), this.f.dimensions.some((d) => d.from !== ""),
        this.f.distinctiveFeatures.trim(), this.f.tags.length, this.f.transmission.trim(), this.photos.length,
        this.f.locations.length, this.f.parts.length,
      ];
      return Math.round((filled.filter(Boolean).length / filled.length) * 100);
    },

    // ---- submit ----
    payload() {
      const orNull = (x) => (x && String(x).trim() ? String(x).trim() : null);
      const ids = (key) => this.sel[key].map((t) => t.id);
      const flat = this.f.shape === "FLAT";
      const dimensions = this.f.dimensions
        .filter((d) => d.from !== "" && d.from !== null && !(flat && d.type === "DEPTH"))
        .map((d) => ({ type: d.type, valueFrom: Number(d.from),
                       valueTo: d.to === "" || d.to === null ? null : Number(d.to) }));
      // Parts: empty cards (no name) are left out; empty size fields too.
      const parts = this.f.parts.filter((p) => p.name.trim()).map((p) => ({
        name: p.name.trim(),
        note: orNull(p.note),
        dimensions: PART_DIMS
          .filter((d) => p.dims[d.type].from !== "" && p.dims[d.type].from !== null && !(flat && d.type === "DEPTH"))
          .map((d) => ({ type: d.type, valueFrom: Number(p.dims[d.type].from),
                         valueTo: p.dims[d.type].to === "" || p.dims[d.type].to === null ? null : Number(p.dims[d.type].to) })),
        materialIds: p.materials.map((t) => t.id),
        colorIds: p.colors.map((t) => t.id),
      }));
      // Parts share the craft's units, so their sizes count too.
      const allDims = [...dimensions, ...parts.flatMap((p) => p.dimensions)];
      const hasLength = allDims.some((d) => d.type !== "WEIGHT");
      const hasWeight = allDims.some((d) => d.type === "WEIGHT");
      return {
        name: this.f.name.trim(),
        localName: orNull(this.f.localName),
        altNames: this.f.altNames,
        description: this.f.description.trim(),
        culturalRelevance: orNull(this.f.culturalRelevance),
        history: orNull(this.f.history),
        heritageRecognition: orNull(this.f.heritageRecognition),
        distinctiveFeatures: orNull(this.f.distinctiveFeatures),
        transmission: orNull(this.f.transmission),
        dyeMaking: orNull(this.f.dyeMaking),
        parentCraftId: this.parent ? this.parent.id : null,
        shape: orNull(this.f.shape),
        // Units only when there are numbers to go with them.
        lengthUnit: hasLength ? this.f.lengthUnit : null,
        weightUnit: hasWeight ? this.f.weightUnit : null,
        sizeNote: orNull(this.f.sizeNote),
        dimensions,
        steps: this.f.steps.map((s) => s.trim()).filter(Boolean),
        categoryIds: ids("categoryIds"),
        materialIds: ids("materialIds"),
        techniqueIds: ids("techniqueIds"),
        toolIds: ids("toolIds"),
        colorIds: ids("colorIds"),
        periodIds: this.periodId ? [Number(this.periodId)] : [],
        regions: this.sel.regions.map((t) => ({ termId: t.id, role: t.role })),
        tags: this.f.tags,
        // Empty rows are left out; the backend checks that each link starts with http(s)://.
        videos: this.f.videos.filter((v) => v.url.trim())
          .map((v) => ({ url: v.url.trim(), title: orNull(v.title) })),
        locations: this.f.locations.map((p) => ({
          locationId: p.locationId || null, name: p.name, country: p.country || null, region: p.region || null,
          latitude: p.latitude, longitude: p.longitude, role: p.role, note: orNull(p.note) })),
        parts,
      };
    },

    async submit() {
      this.error = "";
      this.fieldErrors = {};
      const m = this.missing();
      if (m.length) {
        if (m.includes("name")) this.fieldErrors.name = "Enter the craft's name.";
        if (m.includes("description")) this.fieldErrors.description = "Write a short description.";
        if (m.includes("category")) this.fieldErrors.categoryIds = "Choose at least one category.";
        this.scrollToError();
        return;
      }

      this.saving = true;
      const r = this.editId
        ? await api.put(`/crafts/${encodeURIComponent(this.editId)}`, this.payload())
        : await api.post("/crafts", this.payload());
      this.saving = false;

      if (r.status === 201 || r.status === 204) {
        const id = this.editId || r.body.id;
        this.saving = true;
        let failed = [];
        try {
          failed = await this.saveStory(id);
          if (this.photosChanged()) failed.push(...await this.uploadPhotos(id));
        } catch (e) {
          failed.push(e.message);
        }
        this.saving = false;
        if (failed.length) {
          // The craft is saved; say what did not make it instead of silently dropping it.
          this.error = "The craft was saved, but not everything could be updated: " + failed.join("; ");
          this.progress = "";
          setTimeout(() => { window.location.href = "/pages/craft.html?id=" + id; }, 6000);
          return;
        }
        window.location.href = "/pages/craft.html?id=" + id;
      } else if (r.status === 401) {
        window.location.href = "/pages/login.html";
      } else if (r.status === 403 || r.status === 404) {
        this.error = (r.body && r.body.detail) || "This craft cannot be edited.";
      } else if (r.status === 400 && r.body) {
        // Two shapes: annotation errors { errors: { field: msg } } or a rule error { field, detail }.
        if (r.body.errors) {
          for (const [field, msg] of Object.entries(r.body.errors)) {
            this.fieldErrors[field.split(/[.[]/)[0]] = msg;   // "dimensions[0].valueFrom" -> "dimensions"
          }
        } else if (r.body.field) {
          this.fieldErrors[r.body.field] = r.body.detail;
        }
        this.error = "Some fields need a fix.";
        this.scrollToError();
      } else {
        this.error = "The craft could not be saved. Try again in a moment.";
      }
    },

    scrollToError() {
      this.$nextTick(() => {
        const el = document.querySelector("[aria-invalid='true']");
        if (el) { el.scrollIntoView({ block: "center" }); el.focus(); }
      });
    },
  };
}
