// Helpers shared by the home, list and detail pages (#37).
window.crafts = {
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
};
