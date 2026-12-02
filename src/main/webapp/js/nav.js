/* Shared navigation for public and signed-in pages. */
(function () {
    const header = document.querySelector('.site-header');
    if (!header) return;

    const inner = header.querySelector('.inner');
    const linksHost = header.querySelector('.nav-links');
    if (!inner || !linksHost) return;

    let authHost = header.querySelector('.nav-auth');
    if (!authHost) {
        authHost = document.createElement('div');
        authHost.className = 'nav-auth';
        inner.appendChild(authHost);
    }

    header.querySelectorAll('a.btn[href="index.html"]').forEach(button => button.remove());

    const currentPage = window.location.pathname.split('/').pop() || 'index.html';
    const publicLinks = [
        ['Explore', 'explore.html'],
        ['Events', 'events.html'],
        ['Discussions', 'discussions.html']
    ];
    const signedInLinks = [
        ['Home', 'home.html'],
        ['Explore', 'explore.html'],
        ['Events', 'events.html'],
        ['Discussions', 'discussions.html'],
        ['Favorites', 'favorites.html'],
        ['Reservations', 'reservations.html'],
        ['Profile', 'profile.html'],
        ['My events', 'my-events.html']
    ];

    function renderLinks(items) {
        linksHost.innerHTML = items.map(([label, href]) =>
            '<a href="' + href + '"' +
            (href === currentPage ? ' class="active"' : '') + '>' +
            label + '</a>'
        ).join('');
    }

    function renderPublic() {
        renderLinks(publicLinks);
        authHost.innerHTML =
            '<a class="btn btn-ghost" href="login.html">Sign in</a>' +
            '<a class="btn btn-primary" href="register.html">Create account</a>';
    }

    function renderSignedIn(username, role) {
        const links = signedInLinks.slice();
        if (role === 'ADMIN') links.push(['Admin', 'admin.html']);
        renderLinks(links);

        authHost.innerHTML =
            '<div class="user-menu">' +
                '<button class="user-menu-toggle" type="button"' +
                        ' aria-expanded="false" aria-haspopup="true">' +
                    'Hello, ' + escapeHtml(username) + ' <span aria-hidden="true">▾</span>' +
                '</button>' +
                '<div class="user-menu-panel" hidden>' +
                    '<a href="profile.html">Profile</a>' +
                    '<a href="favorites.html">Favorites</a>' +
                    '<a href="reservations.html">Reservations</a>' +
                    '<button class="sign-out" type="button">Sign out</button>' +
                '</div>' +
            '</div>';

        const toggle = authHost.querySelector('.user-menu-toggle');
        const panel = authHost.querySelector('.user-menu-panel');
        toggle.addEventListener('click', event => {
            event.stopPropagation();
            const open = toggle.getAttribute('aria-expanded') === 'true';
            toggle.setAttribute('aria-expanded', String(!open));
            panel.hidden = open;
        });
        authHost.querySelector('.sign-out').addEventListener('click', signOut);
        document.addEventListener('click', event => {
            if (!authHost.contains(event.target)) {
                toggle.setAttribute('aria-expanded', 'false');
                panel.hidden = true;
            }
        });
        document.addEventListener('keydown', event => {
            if (event.key === 'Escape') {
                toggle.setAttribute('aria-expanded', 'false');
                panel.hidden = true;
            }
        });
    }

    async function signOut() {
        try {
            await fetch('api/auth', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                credentials: 'same-origin',
                body: JSON.stringify({ action: 'logout' })
            });
        } finally {
            window.location.href = 'index.html';
        }
    }

    function escapeHtml(value) {
        return String(value || '')
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    renderPublic();
    fetch('api/auth', { credentials: 'same-origin', cache: 'no-store' })
        .then(response => response.ok ? response.json() : { authenticated: false })
        .then(data => {
            if (data.authenticated) renderSignedIn(data.username, data.role);
        })
        .catch(() => renderPublic());
}());
