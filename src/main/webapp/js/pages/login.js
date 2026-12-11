    let pendingEmail = '';
    let pendingPassword = '';

    function showStatus(msg, isError) {
        const box = document.getElementById('status-box');
        box.textContent = msg;
        box.style.display = 'block';
        if (isError) {
            box.style.background = '#fee2e2';
            box.style.border = '1px solid #f87171';
            box.style.color = '#b91c1c';
        } else {
            box.style.background = '#ecfdf5';
            box.style.border = '1px solid #a7f3d0';
            box.style.color = '#065f46';
        }
    }

    function hideStatus() {
        document.getElementById('status-box').style.display = 'none';
    }

    function fillLogin(email, pass) {
        document.getElementById('email').value = email;
        document.getElementById('password').value = pass;
        document.getElementById('verify-email-form').style.display = 'none';
        document.getElementById('verify-2fa-form').style.display = 'none';
        hideStatus();
    }

    function redirectAfterLogin() {
        const next = new URLSearchParams(window.location.search).get('next');
        window.location.href = Auth.safeNext(next, 'explore.html');
    }

    async function submitCredentials(email, password) {
        const btn = document.getElementById('submit-btn');
        btn.disabled = true;
        btn.textContent = 'Signing in...';
        hideStatus();

        try {
            const res = await Auth.login(email, password);
            if (res.requiresEmailVerification) {
                pendingEmail = res.email || email;
                pendingPassword = password;
                showStatus(res.error || 'Verify your email before signing in.', true);
                document.getElementById('demo-email-banner').innerHTML =
                    'Verification email for <strong>' + Auth.esc(pendingEmail) +
                    '</strong> &mdash; Demo code: <code>' + Auth.esc(res.code) + '</code>';
                document.getElementById('email-code').value = res.code || '';
                document.getElementById('verify-email-form').style.display = 'block';
                document.getElementById('verify-2fa-form').style.display = 'none';
                return;
            }
            if (res.requires2fa) {
                showStatus(res.message || '2FA code required.', false);
                document.getElementById('demo-2fa-banner').innerHTML =
                    'Demo 2FA SMS code: <code>' + Auth.esc(res.code) + '</code>';
                document.getElementById('twofa-code').value = res.code || '';
                document.getElementById('verify-2fa-form').style.display = 'block';
                document.getElementById('verify-email-form').style.display = 'none';
                return;
            }
            if (res.success) {
                redirectAfterLogin();
            } else {
                showStatus(res.error || 'Failed to sign in.', true);
            }
        } catch (err) {
            showStatus('Server connection error.', true);
        } finally {
            btn.disabled = false;
            btn.textContent = 'Sign in';
        }
    }

    document.getElementById('login-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const email = document.getElementById('email').value.trim();
        const password = document.getElementById('password').value;
        await submitCredentials(email, password);
    });

    document.getElementById('verify-email-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const btn = document.getElementById('verify-email-btn');
        const code = document.getElementById('email-code').value.trim();
        btn.disabled = true;
        try {
            const res = await Auth.verifyEmail(pendingEmail, code);
            if (res.success) {
                document.getElementById('verify-email-form').style.display = 'none';
                await submitCredentials(pendingEmail, pendingPassword);
            } else {
                showStatus(res.error || 'Invalid verification code.', true);
            }
        } catch (err) {
            showStatus('Server connection error.', true);
        } finally {
            btn.disabled = false;
        }
    });

    document.getElementById('resend-email-btn').addEventListener('click', async () => {
        if (!pendingEmail) return;
        try {
            const res = await Auth.resendEmailCode(pendingEmail);
            if (res.success) {
                document.getElementById('demo-email-banner').innerHTML =
                    'New verification email for <strong>' + Auth.esc(pendingEmail) +
                    '</strong> &mdash; Demo code: <code>' + Auth.esc(res.code) + '</code>';
                document.getElementById('email-code').value = res.code || '';
                showStatus(res.message, false);
            } else {
                showStatus(res.error || 'Could not resend code.', true);
            }
        } catch (err) {
            showStatus('Server connection error.', true);
        }
    });

    document.getElementById('verify-2fa-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const btn = document.getElementById('verify-2fa-btn');
        const code = document.getElementById('twofa-code').value.trim();
        btn.disabled = true;
        try {
            const res = await Auth.verify2fa(code);
            if (res.success) {
                redirectAfterLogin();
            } else {
                showStatus(res.error || 'Invalid 2FA code.', true);
            }
        } catch (err) {
            showStatus('Server connection error.', true);
        } finally {
            btn.disabled = false;
        }
    });

    window.addEventListener('DOMContentLoaded', () => {
        const params = new URLSearchParams(window.location.search);
        if (params.get('email')) {
            document.getElementById('email').value = params.get('email');
        }
        if (params.get('verified') === '1') {
            showStatus('Email verified! You can sign in now.', false);
        }
    });
