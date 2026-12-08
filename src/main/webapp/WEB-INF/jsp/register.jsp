<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Served by its page servlet at /register.html. Page script: js/pages/register.js. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Create account | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
    <script src="js/auth.js"></script>
</head>
<body>

<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page" style="max-width:520px;">
    <div class="page-head" style="text-align:center;">
        <h1>Create your account</h1>
        <p>Join to favorite spaces, join events, and participate in discussions.</p>
    </div>

    <section class="card card-pad">
        <div id="status-box" data-testid="reg-status-box" style="display:none;margin-bottom:1rem;padding:.65rem .85rem;border-radius:var(--radius);font-size:.86rem;"></div>

        <form id="reg-form">
            <div class="field">
                <label for="email">Email address</label>
                <input type="email" id="email" data-testid="reg-email" placeholder="you@example.com" required autocomplete="email">
            </div>
            <div class="field">
                <label for="password">Password (at least 8 characters)</label>
                <input type="password" id="password" data-testid="reg-password" placeholder="Choose a password" minlength="8" required autocomplete="new-password">
            </div>
            <div class="field">
                <label for="confirm">Confirm password</label>
                <input type="password" id="confirm" data-testid="reg-confirm" placeholder="Re-enter your password" minlength="8" required autocomplete="new-password">
            </div>
            <div class="field">
                <label for="phone">U.S. phone number (optional; needed later to become a reservation user)</label>
                <input type="tel" id="phone" placeholder="408-555-0123" autocomplete="tel" data-testid="reg-phone">
            </div>
            <p style="font-size:.84rem;color:var(--text-muted);margin:.2rem 0 .8rem;">
                Every account starts as a <strong>general user</strong>: browse, favorite spaces, join events and comment.
            </p>
            <label style="display:flex;gap:.5rem;align-items:flex-start;font-size:.86rem;margin-bottom:1rem;">
                <input type="checkbox" id="want-reservation" data-testid="reg-want-reservation">
                <span>I also want to reserve spaces. After you sign in, you will confirm your phone with a 2FA code to become a reservation user.</span>
            </label>
            <button type="submit" id="submit-btn" data-testid="reg-submit-btn" class="btn btn-primary btn-block">Create account</button>
        </form>

        <!-- Step 2: Simulated Email Verification -->
        <form id="verify-email-form" style="display:none;">
            <div style="background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;padding:.85rem;border-radius:var(--radius);font-size:.88rem;margin-bottom:1rem;">
                <strong>Simulated Email Inbox</strong><br>
                <span id="demo-email-banner"></span>
            </div>
            <div class="field">
                <label for="email-code">Enter 4-digit verification code</label>
                <input type="text" id="email-code" data-testid="reg-email-code" maxlength="6" placeholder="4-digit code" required>
            </div>
            <div style="display:flex;gap:.5rem;">
                <button type="submit" id="verify-btn" data-testid="reg-verify-btn" class="btn btn-primary" style="flex:1;">Verify Email</button>
                <button type="button" id="resend-btn" class="btn btn-ghost">Resend Code</button>
            </div>
        </form>

        <div id="verified-done" style="display:none;text-align:center;padding:.8rem 0;">
            <p style="margin-bottom:1rem;color:var(--text-muted);">Your account is verified and ready to sign in.</p>
            <a id="goto-login-btn" data-testid="reg-goto-login-btn" class="btn btn-primary btn-block" href="login.html">Continue to Sign in</a>
        </div>

        <p style="margin-top:1.2rem;font-size:.88rem;text-align:center;">
            Already have an account? <a href="login.html">Sign in</a>
        </p>
    </section>
</main>

<footer class="site-footer">
    <div class="inner">
        <p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p>
    </div>
</footer>

<script src="js/pages/register.js"></script>

</body>
</html>
