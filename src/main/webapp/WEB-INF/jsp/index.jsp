<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Served by its page servlet at /index.html. Page script: js/pages/index.js. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>City Recreational Spaces Navigator</title>
    <meta name="description" content="Find and reserve city recreational spaces. Browse public events and the community forum.">
    <link rel="stylesheet" href="css/app.css">
    <script src="js/auth.js"></script>
</head>
<body>

<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page">

    <section class="hero">
        <h1>Welcome to the Navigator</h1>
        <p>Discover local recreational spaces, join community events, and take part in
           public discussions. Sign in to favorite spaces, or explore as a guest.</p>
    </section>

    <div class="split">

        <!-- Member Account Panel -->
        <section class="card card-pad" id="home-auth-card">
            <c:choose><c:when test="${empty viewer}"><div id="home-signed-out">
                <h2 style="font-size:1.25rem;margin-bottom:.5rem;">Member sign in</h2>
                <p style="font-size:.85rem;color:var(--text-muted);margin-bottom:1rem;">
                    Sign in to manage your favorites, RSVP to events, and set your preferences.
                </p>

                <div id="home-login-err" style="display:none;padding:.5rem .7rem;margin-bottom:.8rem;background:#fee2e2;border:1px solid #fca5a5;border-radius:var(--radius);font-size:.82rem;color:#b91c1c;"></div>

                <form id="home-login-form">
                    <div class="field">
                        <label for="home-email">Email address</label>
                        <input type="email" id="home-email" placeholder="you@example.com" required autocomplete="email">
                    </div>
                    <div class="field">
                        <label for="home-pass">Password</label>
                        <input type="password" id="home-pass" placeholder="Your password" required autocomplete="current-password">
                    </div>
                    <button type="submit" id="home-login-btn" class="btn btn-primary btn-block">Sign in</button>
                </form>

                <form id="home-2fa-form" style="display:none;margin-top:.9rem;padding-top:.9rem;border-top:1px solid var(--line);">
                    <div id="home-2fa-banner" style="background:#ecfdf5;border:1px solid #a7f3d0;color:#065f46;padding:.6rem;border-radius:var(--radius);font-size:.82rem;margin-bottom:.75rem;"></div>
                    <div class="field">
                        <label for="home-2fa-code">2FA code</label>
                        <input type="text" id="home-2fa-code" maxlength="6" placeholder="4-digit code" required>
                    </div>
                    <button type="submit" id="home-2fa-btn" class="btn btn-primary btn-block">Verify 2FA &amp; Sign in</button>
                </form>

                <form id="home-email-verify-form" style="display:none;margin-top:.9rem;padding-top:.9rem;border-top:1px solid var(--line);">
                    <div id="home-email-banner" style="background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;padding:.6rem;border-radius:var(--radius);font-size:.82rem;margin-bottom:.75rem;"></div>
                    <div class="field">
                        <label for="home-email-code">Email verification code</label>
                        <input type="text" id="home-email-code" maxlength="6" placeholder="4-digit code" required>
                    </div>
                    <button type="submit" id="home-email-verify-btn" class="btn btn-primary btn-block">Verify Email &amp; Sign in</button>
                </form>

                <div style="margin-top:.8rem;font-size:.8rem;color:var(--text-muted);text-align:center;">
                    Demo:
                    <a href="javascript:void(0)" onclick="fillHome('user5@example.com', 'hashedpwd6')">user5 (General)</a> &middot;
                    <a href="javascript:void(0)" onclick="fillHome('user2@example.com', 'hashedpwd2')">user2 (Reservation + 2FA)</a>
                </div>
                <p style="margin-top:1rem;font-size:.88rem;text-align:center;">
                    New here? <a href="register.html">Create an account</a>
                </p>
            </div>

            </c:when><c:otherwise><div id="home-signed-in" data-testid="home-signed-in">
                <h2 style="font-size:1.25rem;margin-bottom:.5rem;">Welcome back!</h2>
                <p style="font-size:.88rem;color:var(--text-muted);margin-bottom:1rem;" id="home-user-intro">Signed in as <c:out value="${viewer.email}"/> (<c:out value="${viewer.roleName}"/>).</p>
                <div style="display:flex;flex-direction:column;gap:.6rem;">
                    <a class="btn btn-primary btn-block" href="favorites.html">View Saved Favorites</a>
                    <a class="btn btn-ghost btn-block" href="profile.html">Manage Preferences &amp; Profile</a>
                    <a class="btn btn-ghost btn-block" href="events.html">Browse &amp; RSVP to Events</a>
                </div>
            </div>
            </c:otherwise></c:choose>
        </section>

        <!-- Community forum preview -->
        <section class="card card-pad">
            <div style="display:flex;justify-content:space-between;align-items:baseline;margin-bottom:1rem;">
                <h2 style="font-size:1.25rem;">Community discussions</h2>
                <span class="badge green">live</span>
            </div>

            <article class="thread">
                <h3>Adult 5v5 Pickup Soccer</h3>
                <p>Bring light and dark jerseys for scrimmage. Hydration station by the bleachers.</p>
                <div class="byline">Central Park &middot; Discussion active</div>
            </article>

            <article class="thread">
                <h3>Saturday Youth Basketball Clinic</h3>
                <p>Open clinic for ages 8-14. Central Park Gym. RSVP to save a spot.</p>
                <div class="byline">Central Park Gym &middot; 4 going</div>
            </article>

            <article class="thread">
                <h3>Open Tennis Round Robin</h3>
                <p>Casual doubles round robin on Rivermark courts 1 and 2.</p>
                <div class="byline">Rivermark Park &middot; Discussion active</div>
            </article>

            <div style="display:flex;gap:.5rem;margin-top:1rem;">
                <a class="btn btn-ghost" style="flex:1;text-align:center;" href="discussions.html">All discussions</a>
                <a class="btn btn-ghost" style="flex:1;text-align:center;" href="events.html">Events &amp; RSVPs &rarr;</a>
            </div>
        </section>

    </div>
</main>

<footer class="site-footer">
    <div class="inner">
        <p><strong>Implemented functional requirements:</strong></p>
        <p>Guest view &rarr; <a href="explore.html">Explore</a> &nbsp;|&nbsp;
           <a href="availability.html">Availability</a> &nbsp;|&nbsp;
           <a href="events.html">Events</a> &nbsp;|&nbsp;
           <a href="discussions.html">Discussions</a></p>
        <p>General User tier &rarr; <a href="profile.html">Profile &amp; Preferences (FR-7)</a> &nbsp;|&nbsp;
           <a href="favorites.html">Favorites (FR-8)</a> &nbsp;|&nbsp;
           <a href="events.html">RSVP &amp; Comments (FR-9, FR-10)</a></p>
        <p style="color:var(--text-faint);margin-top:.5rem;">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p>
    </div>
</footer>

<script src="js/pages/index.js"></script>

</body>
</html>
