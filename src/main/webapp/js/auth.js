/**
 * auth.js — client-side authentication, simulated verification/2FA helpers,
 * and header session state injection.
 */

const Auth = {
    _currentUser: null,

    async getMe() {
        if (this._currentUser) return this._currentUser;
        try {
            const res = await fetch('api/auth/me');
            const data = await res.json();
            if (data && data.authenticated && data.user) {
                this._currentUser = data.user;
                return this._currentUser;
            }
        } catch (e) {
            console.warn('Auth check failed:', e);
        }
        this._currentUser = null;
        return null;
    },

    async login(email, password) {
        const res = await fetch('api/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email, password })
        });
        const data = await res.json();
        if (data.success && data.user) {
            this._currentUser = data.user;
        }
        return data;
    },

    async register(email, password, confirmPassword, phone, role) {
        const res = await fetch('api/auth/register', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email, password, confirmPassword, phone, role })
        });
        return await res.json();
    },

    async verifyEmail(email, code) {
        const res = await fetch('api/auth/verify-email', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email, code })
        });
        return await res.json();
    },

    async resendEmailCode(email) {
        const res = await fetch('api/auth/resend-email-code', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email })
        });
        return await res.json();
    },

    async verify2fa(code) {
        const res = await fetch('api/auth/verify-2fa', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ code })
        });
        const data = await res.json();
        if (data.success && data.user) {
            this._currentUser = data.user;
        }
        return data;
    },

    async logout() {
        try {
            await fetch('api/auth/logout', { method: 'POST' });
        } finally {
            this._currentUser = null;
            window.location.href = 'index.html';
        }
    },

    async updateHeader() {
        if (document.querySelector('.site-header[data-server]')) return;   // rendered by the JSP header
        const user = await this.getMe();
        const authHost = document.querySelector('.nav-auth');
        const navLinks = document.querySelector('.nav-links');

        if (navLinks && !navLinks.querySelector('a[href="discussions.html"], a[href="discussions"]')) {
            const discLink = document.createElement('a');
            discLink.href = 'discussions.html';
            discLink.textContent = 'Discussions';
            if (window.location.pathname.endsWith('discussions.html')) {
                discLink.classList.add('active');
            }
            navLinks.appendChild(discLink);
        }

        if (user) {
            if (navLinks && !document.getElementById('nav-favorites-link')
                    && !navLinks.querySelector('a[href="favorites.html"]')) {
                const favLink = document.createElement('a');
                favLink.id = 'nav-favorites-link';
                favLink.href = 'favorites.html';
                favLink.textContent = 'Favorites';
                if (window.location.pathname.endsWith('favorites.html')) {
                    favLink.classList.add('active');
                }
                navLinks.appendChild(favLink);
            }

            if (navLinks) {
                const extra = [];
                if (user.roleName === 'RESERVATION_USER' || user.roleName === 'ADMIN') {
                    extra.push(['reservations.html', 'Reservations'], ['my-events.html', 'My events']);
                }
                if (user.roleName === 'ADMIN') extra.push(['admin.html', 'Admin']);
                extra.forEach(([href, label]) => {
                    if (navLinks.querySelector('a[href="' + href + '"]')) return;
                    const link = document.createElement('a');
                    link.href = href;
                    link.textContent = label;
                    link.dataset.testid = 'nav-' + href.replace('.html', '');
                    if (window.location.pathname.endsWith(href)) link.classList.add('active');
                    navLinks.appendChild(link);
                });
            }

            if (authHost) {
                const roleLabel = (user.roleName === 'GENERAL_USER') ? 'General'
                        : (user.roleName === 'RESERVATION_USER') ? 'Reservation'
                        : 'Admin';
                authHost.innerHTML = `
                    <div class="user-chip">
                        <span class="user-chip-name">&#128100; ${this.esc(user.email)}</span>
                        <span class="badge slate" data-testid="nav-role">${this.esc(roleLabel)}</span>
                    </div>
                    <a class="btn btn-ghost" href="profile.html">Profile</a>
                    <button class="btn btn-ghost" data-testid="nav-signout" onclick="Auth.logout()">Sign out</button>
                `;
            }
        } else {
            if (authHost) {
                authHost.innerHTML = `
                    <a class="btn btn-ghost" href="login.html">Sign in</a>
                    <a class="btn btn-primary" href="register.html">Create account</a>
                `;
            }
        }
    },

    /** Returns value only if it points inside this app; otherwise the fallback page. */
    safeNext(value, fallback) {
        if (!value) return fallback;
        try {
            const appRoot = new URL('.', window.location.href);
            const target = new URL(value, appRoot);
            if (target.origin === appRoot.origin && target.pathname.startsWith(appRoot.pathname)) {
                return target.href;
            }
        } catch (e) {
            console.warn('Ignoring invalid redirect target:', e);
        }
        return fallback;
    },

    esc(s) {
        if (s === null || s === undefined) return '';
        return String(s)
            .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    }
};

window.addEventListener('DOMContentLoaded', () => {
    Auth.updateHeader();
});
