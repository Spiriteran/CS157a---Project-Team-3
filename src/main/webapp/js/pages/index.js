    let homePendingEmail = '';
    let homePendingPassword = '';

    function fillHome(email, pass) {
        document.getElementById('home-email').value = email;
        document.getElementById('home-pass').value = pass;
        document.getElementById('home-2fa-form').style.display = 'none';
        document.getElementById('home-email-verify-form').style.display = 'none';
        document.getElementById('home-login-err').style.display = 'none';
    }

    // The server renders the signed-in or signed-out card, so a successful sign-in reloads the page.
    function syncHomeState() { window.location.reload(); }

    async function doHomeLogin(email, password) {
        const err = document.getElementById('home-login-err');
        const btn = document.getElementById('home-login-btn');
        err.style.display = 'none';
        btn.disabled = true;

        try {
            const res = await Auth.login(email, password);
            if (res.requiresEmailVerification) {
                homePendingEmail = res.email || email;
                homePendingPassword = password;
                err.textContent = res.error || 'Verify your email before signing in.';
                err.style.display = 'block';
                document.getElementById('home-email-banner').innerHTML =
                    'Simulated email for <strong>' + Auth.esc(homePendingEmail) +
                    '</strong> &mdash; Code: <code>' + Auth.esc(res.code) + '</code>';
                document.getElementById('home-email-code').value = res.code || '';
                document.getElementById('home-email-verify-form').style.display = 'block';
                document.getElementById('home-2fa-form').style.display = 'none';
            } else if (res.requires2fa) {
                document.getElementById('home-2fa-banner').innerHTML =
                    'Simulated SMS 2FA code: <code>' + Auth.esc(res.code) + '</code>';
                document.getElementById('home-2fa-code').value = res.code || '';
                document.getElementById('home-2fa-form').style.display = 'block';
                document.getElementById('home-email-verify-form').style.display = 'none';
            } else if (res.success) {
                syncHomeState();
            } else {
                err.textContent = res.error || 'Login failed';
                err.style.display = 'block';
            }
        } catch (e) {
            err.textContent = 'Server error';
            err.style.display = 'block';
        } finally {
            btn.disabled = false;
        }
    }

    document.getElementById('home-login-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const email = document.getElementById('home-email').value.trim();
        const password = document.getElementById('home-pass').value;
        await doHomeLogin(email, password);
    });

    document.getElementById('home-2fa-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const err = document.getElementById('home-login-err');
        const code = document.getElementById('home-2fa-code').value.trim();
        err.style.display = 'none';
        try {
            const res = await Auth.verify2fa(code);
            if (res.success) {
                document.getElementById('home-2fa-form').style.display = 'none';
                syncHomeState();
            } else {
                err.textContent = res.error || 'Invalid 2FA code';
                err.style.display = 'block';
            }
        } catch (ex) {
            err.textContent = 'Server error';
            err.style.display = 'block';
        }
    });

    document.getElementById('home-email-verify-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const err = document.getElementById('home-login-err');
        const code = document.getElementById('home-email-code').value.trim();
        err.style.display = 'none';
        try {
            const res = await Auth.verifyEmail(homePendingEmail, code);
            if (res.success) {
                document.getElementById('home-email-verify-form').style.display = 'none';
                await doHomeLogin(homePendingEmail, homePendingPassword);
            } else {
                err.textContent = res.error || 'Invalid verification code';
                err.style.display = 'block';
            }
        } catch (ex) {
            err.textContent = 'Server error';
            err.style.display = 'block';
        }
    });
