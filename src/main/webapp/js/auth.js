/* Login, registration, fake email verification, and fake 2FA. */
(function () {
    const login = document.getElementById('login-form');
    const register = document.getElementById('register-form');
    const emailVerify = document.getElementById('email-verification-form');
    const twoFactor = document.getElementById('two-factor-form');
    const message = document.getElementById('msg');
    const setMessage = (text, ok) => { if (!message) return; message.className = 'form-message ' + (ok ? 'success' : 'error'); message.textContent = text; };
    const post = async values => {
        const response = await fetch('api/auth', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            credentials: 'same-origin',
            body: JSON.stringify(values)
        });
        const body = await response.text();
        let data;
        try {
            data = body ? JSON.parse(body) : {};
        } catch (e) {
            return { error: 'Account service returned a non-JSON response (status ' + response.status + ').' };
        }
        if (!response.ok && !data.error && !data.message) {
            data.error = 'Account service returned status ' + response.status + '.';
        }
        return data;
    };
    const setBusy = (form, busy) => { const button = form && form.querySelector('button[type="submit"]'); if (button) button.disabled = busy; };

    if (login) login.addEventListener('submit', async event => {
        event.preventDefault(); setBusy(login, true); setMessage('Checking your account…', false);
        try {
            const data = await post({ ...Object.fromEntries(new FormData(login).entries()), action: 'login' });
            if (data.requires2fa) {
                document.getElementById('two-factor-form').hidden = false;
                document.getElementById('two-factor-code').textContent = data.code;
                login.hidden = true; setMessage(data.message + ' Use the displayed demo code.', true);
            } else if (data.ok) {
                const next = new URLSearchParams(window.location.search).get('next') || 'home.html';
                window.location.href = next;
            } else setMessage(data.message || data.error, false);
        } catch (e) { setMessage('Could not reach the account service.', false); }
        finally { setBusy(login, false); }
    });

    if (twoFactor) twoFactor.addEventListener('submit', async event => {
        event.preventDefault(); setBusy(twoFactor, true);
        try { const data = await post({ action: 'verify_2fa', code: document.getElementById('two-factor-input').value }); if (data.ok) { const next = new URLSearchParams(window.location.search).get('next') || 'home.html'; window.location.href = next; } else setMessage(data.message || data.error, false); }
        catch (e) { setMessage('Could not verify the 2FA code.', false); } finally { setBusy(twoFactor, false); }
    });

    if (register) register.addEventListener('submit', async event => {
        event.preventDefault(); setBusy(register, true); setMessage('Creating your account…', false);
        try {
            const data = await post({ ...Object.fromEntries(new FormData(register).entries()), action: 'register' });
            if (data.requiresEmailVerification) {
                register.hidden = true; emailVerify.hidden = false;
                document.getElementById('verification-email').value = data.email;
                document.getElementById('verification-code').textContent = data.code;
                setMessage(data.message + ' Use the displayed demo code.', true);
            } else setMessage(data.message || data.error, false);
        } catch (e) { setMessage('Could not reach the account service.', false); }
        finally { setBusy(register, false); }
    });

    if (emailVerify) emailVerify.addEventListener('submit', async event => {
        event.preventDefault(); setBusy(emailVerify, true);
        try { const data = await post({ action: 'verify_email', email: document.getElementById('verification-email').value, code: document.getElementById('verification-input').value }); if (data.ok) { setMessage(data.message, true); setTimeout(() => window.location.href = 'login.html', 700); } else setMessage(data.message || data.error, false); }
        catch (e) { setMessage('Could not verify the email code.', false); } finally { setBusy(emailVerify, false); }
    });
}());
