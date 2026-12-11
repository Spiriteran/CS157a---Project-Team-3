    let registeredEmail = '';
    let wantsUpgrade = false;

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

    document.getElementById('reg-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const btn = document.getElementById('submit-btn');
        document.getElementById('status-box').style.display = 'none';

        const email = document.getElementById('email').value.trim();
        const pass = document.getElementById('password').value;
        const confirm = document.getElementById('confirm').value;
        const phone = document.getElementById('phone').value.trim();
        const role = document.getElementById('want-reservation').checked ? 'RESERVATION_USER' : 'GENERAL_USER';

        if (pass.length < 8) {
            showStatus('Password must be at least 8 characters.', true);
            return;
        }
        if (pass !== confirm) {
            showStatus('Passwords do not match.', true);
            return;
        }

        btn.disabled = true;
        btn.textContent = 'Creating account...';

        try {
            const res = await Auth.register(email, pass, confirm, phone, role);
            if (res.success && res.requiresEmailVerification) {
                registeredEmail = res.email || email;
                wantsUpgrade = !!res.offerReservationUpgrade;
                showStatus(res.message, false);
                document.getElementById('reg-form').style.display = 'none';
                document.getElementById('demo-email-banner').innerHTML =
                    'Verification email for <strong>' + Auth.esc(registeredEmail) +
                    '</strong><br>Demo verification code: <code>' + Auth.esc(res.code) + '</code>';
                document.getElementById('email-code').value = res.code || '';
                document.getElementById('verify-email-form').style.display = 'block';
            } else if (res.success) {
                window.location.href = 'login.html';
            } else {
                showStatus(res.error || 'Registration failed.', true);
                btn.disabled = false;
                btn.textContent = 'Create account';
            }
        } catch (err) {
            showStatus('Server connection error.', true);
            btn.disabled = false;
            btn.textContent = 'Create account';
        }
    });

    document.getElementById('verify-email-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const btn = document.getElementById('verify-btn');
        const code = document.getElementById('email-code').value.trim();
        btn.disabled = true;
        try {
            const res = await Auth.verifyEmail(registeredEmail, code);
            if (res.success) {
                showStatus(res.message, false);
                document.getElementById('verify-email-form').style.display = 'none';
                document.getElementById('goto-login-btn').href =
                    'login.html?verified=1&email=' + encodeURIComponent(registeredEmail)
                    + (wantsUpgrade ? '&next=' + encodeURIComponent('profile.html#upgrade') : '');
                if (wantsUpgrade) {
                    document.getElementById('goto-login-btn').textContent = 'Sign in to set up reservations';
                }
                document.getElementById('verified-done').style.display = 'block';
            } else {
                showStatus(res.error || 'Invalid verification code.', true);
            }
        } catch (err) {
            showStatus('Server connection error.', true);
        } finally {
            btn.disabled = false;
        }
    });

    document.getElementById('resend-btn').addEventListener('click', async () => {
        if (!registeredEmail) return;
        try {
            const res = await Auth.resendEmailCode(registeredEmail);
            if (res.success) {
                document.getElementById('demo-email-banner').innerHTML =
                    'New verification email for <strong>' + Auth.esc(registeredEmail) +
                    '</strong><br>Demo verification code: <code>' + Auth.esc(res.code) + '</code>';
                document.getElementById('email-code').value = res.code || '';
                showStatus(res.message, false);
            } else {
                showStatus(res.error || 'Could not resend code.', true);
            }
        } catch (err) {
            showStatus('Server connection error.', true);
        }
    });
