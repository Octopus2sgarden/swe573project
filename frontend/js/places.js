// Shared helpers for places on the map (#39): the map page, the craft page and the form.
// Maps use Leaflet (loaded from a CDN) with OpenStreetMap tiles; both are free and need no API key.
window.places = {
  // Role of a place for a craft (craft_location.role) -> text for people.
  roles: {
    PRACTICED: "where it is practiced",
    SEEN: "where it can be seen",
    BOUGHT: "where it can be bought",
    LEARNED: "where it can be learned",
    EXHIBITED: "where it is exhibited",
  },
  // Short labels for filters and select boxes.
  roleShort: { PRACTICED: "Practiced", SEEN: "Seen", BOUGHT: "Bought", LEARNED: "Learned", EXHIBITED: "Exhibited" },

  // A Leaflet map with OpenStreetMap tiles. OSM's rules ask for the attribution line.
  createMap(element, options = {}) {
    const map = L.map(element, { scrollWheelZoom: false, ...options }).setView([39, 35], 4);
    L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
    }).addTo(map);
    // Bug fix: a map created while its box is hidden or still changing size (e.g. the form is
    // "Loading…") measures 0 px and loads only a few tiles; the rest stays as grey squares.
    // A ResizeObserver tells Leaflet to measure again whenever the box changes size.
    if (window.ResizeObserver) {
      new ResizeObserver(() => map.invalidateSize()).observe(map.getContainer());
    }
    return map;
  },

  // Show all markers; one marker -> zoom in a bit, none -> stay on the default view.
  fit(map, latLngs) {
    if (latLngs.length === 1) map.setView(latLngs[0], 10);
    else if (latLngs.length > 1) map.fitBounds(latLngs, { padding: [30, 30], maxZoom: 12 });
  },

  // Address search with OpenStreetMap's Nominatim. Its usage policy allows light use:
  // at most one request per second and no search-as-you-type, so we search only on Enter.
  async search(text) {
    const url = "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=5&q="
      + encodeURIComponent(text);
    const res = await fetch(url, { headers: { Accept: "application/json" } });
    if (!res.ok) throw new Error("search failed");
    const items = await res.json();
    return items.map((it) => ({
      name: it.name || it.display_name.split(",")[0],
      label: it.display_name,
      country: (it.address && it.address.country) || null,
      region: (it.address && (it.address.province || it.address.state || it.address.city)) || null,
      latitude: Number(it.lat),
      longitude: Number(it.lon),
    }));
  },

  // Text from users goes into popups as HTML, so it must be escaped (XSS).
  escape(text) {
    const div = document.createElement("div");
    div.textContent = text == null ? "" : String(text);
    return div.innerHTML;
  },
};
