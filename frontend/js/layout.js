// Shared page layout: header with navigation and footer.
// Each page includes <header id="site-header"></header> and <footer id="site-footer"></footer>.
(function () {
  const links = [
    { href: "/", label: "Home" },
    { href: "/pages/crafts.html", label: "Crafts" },
    { href: "/pages/map.html", label: "Map" },
  ];

  const current = window.location.pathname === "/index.html" ? "/" : window.location.pathname;

  const nav = links
    .map((link) => {
      const active = link.href === current ? ' aria-current="page"' : "";
      return `<li><a href="${link.href}"${active}>${link.label}</a></li>`;
    })
    .join("");

  document.getElementById("site-header").innerHTML = `
    <nav class="container">
      <ul><li><a href="/" class="brand">Indigenous Crafts</a></li></ul>
      <ul>${nav}<li id="auth-links"></li></ul>
    </nav>`;

  document.getElementById("site-footer").innerHTML = `
    <div class="container"><small>Indigenous Crafts Platform · SWE 573</small></div>`;

  // The JWT is in an HttpOnly cookie, so JavaScript cannot read it.
  // To know who is logged in, we ask the backend: /api/auth/me returns the user or 401.
  // Other pages can reuse the result: `const user = await window.currentUser;` (null = guest).
  window.currentUser = fetch(window.APP_CONFIG.API_BASE_URL + "/auth/me", {
    headers: { Accept: "application/json" },
  })
    .then((res) => (res.ok ? res.json() : null))
    .catch(() => null);

  const authLinks = document.getElementById("auth-links");

  window.currentUser.then((user) => {
    if (user) {
      const initials = user.username.slice(0, 2).toUpperCase();
      authLinks.innerHTML = `
        ${user.role === "ADMIN" ? '<a href="/pages/admin.html" class="nav-admin">Admin</a>' : ""}
        <a href="/pages/add-craft.html" role="button" class="nav-add">+ Add a craft</a>
        <a class="bell" href="/pages/notifications.html" title="Notifications" aria-label="Notifications">
          <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.8"
               stroke-linecap="round" stroke-linejoin="round"><path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10.3 21a1.94 1.94 0 0 0 3.4 0"/></svg>
          <span class="bell-count" id="bell-count" hidden></span>
        </a>
        <a class="avatar" id="nav-avatar" href="/pages/profile.html" title="Your profile">${avatarHtml(user.avatarUrl, initials)}</a>
        <button type="button" class="link-btn" id="logout-btn">Log out</button>`;
      showUnreadCount();
      document.getElementById("logout-btn").addEventListener("click", async () => {
        await fetch(window.APP_CONFIG.API_BASE_URL + "/auth/logout", { method: "POST" });
        // The comparison list belongs to this session: the next person (or the next login) starts empty.
        try { localStorage.removeItem("compare"); } catch { /* private mode */ }
        window.location.href = "/";
      });
    } else {
      authLinks.innerHTML = `
        <a href="/pages/login.html">Log in</a>
        <a href="/pages/register.html">Register</a>`;
    }
  });

  // V12: the number of unread notifications on the bell. Asked once per page load (no polling:
  // admin decisions are rare, and a request every few seconds would load the small server for nothing).
  // window.refreshBell() lets the notifications page clear the number after marking all as read.
  async function showUnreadCount() {
    const badge = document.getElementById("bell-count");
    if (!badge) return;
    try {
      const res = await fetch(window.APP_CONFIG.API_BASE_URL + "/me/notifications/unread-count", {
        headers: { Accept: "application/json" },
      });
      const count = res.ok ? (await res.json()).count : 0;
      badge.textContent = count > 9 ? "9+" : String(count);
      badge.hidden = count === 0;
      badge.closest(".bell").setAttribute("aria-label", count ? `Notifications, ${count} unread` : "Notifications");
    } catch {
      badge.hidden = true;
    }
  }
  window.refreshBell = showUnreadCount;

  // #63: the profile photo in the header, or the initials. The URL is made by the server
  // (/api/users/<name>/avatar?v=…); escaped anyway, as everything that goes into innerHTML.
  function avatarHtml(url, initials) {
    // escapeHtml does not escape quotes, so they are replaced too: the URL sits inside src="…".
    return url ? `<img src="${escapeHtml(url).replace(/"/g, "&quot;")}" alt="">` : escapeHtml(initials);
  }
  // The profile page calls this after a new photo, so the header changes without a reload.
  window.refreshAvatar = (url) => {
    const link = document.getElementById("nav-avatar");
    window.currentUser.then((user) => {
      if (link && user) link.innerHTML = avatarHtml(url, user.username.slice(0, 2).toUpperCase());
    });
  };

  // Usernames come from users, so never insert them into HTML without escaping (XSS).
  function escapeHtml(text) {
    const div = document.createElement("div");
    div.textContent = text;
    return div.innerHTML;
  }
})();