<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Served by its page servlet at /login.html. Page script: js/pages/login.js. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Sign in | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
    <script src="js/auth.js"></script>
</head>
<body>

<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page" style="max-width:480px;">
    <div class="page-head" style="text-align:center;">
        <h1>Sign in</h1>
        <p>Welcome back to the Navigator.</p>
    </div>

    <section class="card card-pad">
        <div id="status-box" data-testid="login-status-box" style="display:none;margin-bottom:1rem;padding:.65rem .85rem;border-radius:var(--radius);font-size:.86rem;"></div>

        <!-- Step 1: Credentials -->
        <form id="login-form">
            <div class="field">
                <label for="email">Email address</label>
                <input type="email" id="email" data-testid="login-email" placeholder="you@example.com" required autocomplete="email">
            </div>
            <div class="field">
                <label for="password">Password</label>
                <input type="password" id="password" data-testid="login-password" placeholder="Your password" required autocomplete="current-password">
            </div>
            <button type="submit" id="submit-btn" data-testid="login-submit-btn" class="btn btn-primary btn-block">Sign in</button>
        </form>

        <!-- Step 2a: Demo Email Verification (if user.email_verified == FALSE) -->
        <form id="verify-email-form" style="display:none;margin-top:1rem;padding-top:1rem;border-top:1px solid var(--line);">
            <div style="background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;padding:.75rem;border-radius:var(--radius);font-size:.86rem;margin-bottom:.9rem;">
                <strong>Simulated Email Inbox</strong><br>
                <span id="demo-email-banner"></span>
            </div>
            <div class="field">
                <label for="email-code">Email verification code</label>
                <input type="text" id="email-code" data-testid="login-email-code" maxlength="6" placeholder="4-digit code" required>
            </div>
            <div style="display:flex;gap:.5rem;">
                <button type="submit" id="verify-email-btn" data-testid="login-verify-email-btn" class="btn btn-primary" style="flex:1;">Verify Email &amp; Continue</button>
                <button type="button" id="resend-email-btn" class="btn btn-ghost">Resend</button>
            </div>
        </form>

        <!-- Step 2b: Demo 2FA Verification (if user.twofa_enabled == TRUE) -->
        <form id="verify-2fa-form" style="display:none;margin-top:1rem;padding-top:1rem;border-top:1px solid var(--line);">
            <div style="background:#ecfdf5;border:1px solid #a7f3d0;color:#065f46;padding:.75rem;border-radius:var(--radius);font-size:.86rem;margin-bottom:.9rem;">
                <strong>Simulated Phone 2FA</strong><br>
                <span id="demo-2fa-banner" data-testid="login-demo-2fa-banner"></span>
            </div>
            <div class="field">
                <label for="twofa-code">2FA verification code</label>
                <input type="text" id="twofa-code" data-testid="login-twofa-code" maxlength="6" placeholder="4-digit code" required>
            </div>
            <button type="submit" id="verify-2fa-btn" data-testid="login-verify-2fa-btn" class="btn btn-primary btn-block">Verify 2FA &amp; Sign in</button>
        </form>

        <div style="margin-top:1.2rem;padding-top:1rem;border-top:1px solid var(--line);font-size:.82rem;color:var(--text-muted);">
            <div style="font-weight:600;margin-bottom:.35rem;color:var(--text);">Quick Demo Logins (from <code>schema.sql</code> seed data):</div>
            <div style="display:flex;gap:.45rem;flex-wrap:wrap;margin-top:.4rem;">
                <button type="button" class="btn btn-ghost" style="padding:.25rem .5rem;font-size:.78rem;" onclick="fillLogin('user5@example.com', 'hashedpwd6')">user5 (General)</button>
                <button type="button" class="btn btn-ghost" style="padding:.25rem .5rem;font-size:.78rem;" onclick="fillLogin('user3@example.com', 'hashedpwd3')">user3 (Reservation)</button>
                <button type="button" class="btn btn-ghost" style="padding:.25rem .5rem;font-size:.78rem;" onclick="fillLogin('user2@example.com', 'hashedpwd2')">user2 (Reservation + 2FA)</button>
                <button type="button" class="btn btn-ghost" style="padding:.25rem .5rem;font-size:.78rem;" onclick="fillLogin('user4@example.com', 'hashedpwd5')">user4 (Unverified)</button>
                <button type="button" class="btn btn-ghost" style="padding:.25rem .5rem;font-size:.78rem;" onclick="fillLogin('admin1@example.com', 'hashedpwd4')">admin1 (Admin + 2FA)</button>
            </div>
        </div>

        <p style="margin-top:1.2rem;font-size:.88rem;text-align:center;">
            Don't have an account? <a href="register.html">Create one</a>
        </p>
    </section>
</main>

<footer class="site-footer">
    <div class="inner">
        <p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p>
    </div>
</footer>

<script src="js/pages/login.js"></script>

</body>
</html>
