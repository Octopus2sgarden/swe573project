// Small helper for calling the backend REST API.
window.api = {
  async get(path) {
    const response = await fetch(window.APP_CONFIG.API_BASE_URL + path, {
      headers: { Accept: "application/json" },
    });
    const body = await response.json().catch(() => null);
    return { ok: response.ok, status: response.status, body };
  },
    async post(path, data) {
    const response = await fetch(window.APP_CONFIG.API_BASE_URL + path, {
      method: "POST",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
      },
      body: JSON.stringify(data),
    });
    const body = await response.json().catch(() => null);
    return { ok: response.ok, status: response.status, body };
  },

  // Edit a craft (#34): PUT sends the whole object, like post.
  async put(path, data) {
    const response = await fetch(window.APP_CONFIG.API_BASE_URL + path, {
      method: "PUT",
      headers: { Accept: "application/json", "Content-Type": "application/json" },
      body: JSON.stringify(data),
    });
    const body = await response.json().catch(() => null);   // 204 has no body -> null
    return { ok: response.ok, status: response.status, body };
  },

  // Remove a craft or a photo (#34). Called del because delete is a JavaScript keyword (easy to misread).
  async del(path) {
    const response = await fetch(window.APP_CONFIG.API_BASE_URL + path, {
      method: "DELETE",
      headers: { Accept: "application/json" },
    });
    const body = await response.json().catch(() => null);
    return { ok: response.ok, status: response.status, body };
  },

  // multipart/form-data (photos). No Content-Type header: the browser adds it with the boundary.
  async upload(path, formData) {
    const response = await fetch(window.APP_CONFIG.API_BASE_URL + path, {
      method: "POST",
      headers: { Accept: "application/json" },
      body: formData,
    });
    const body = await response.json().catch(() => null);
    return { ok: response.ok, status: response.status, body };
  },
};
