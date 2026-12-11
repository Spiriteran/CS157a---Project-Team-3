<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Server-rendered profile (ProfilePageServlet; FR-10, FR-11, FR-12, FR-19). No scriptlets; all text through c:out. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>User Profile &amp; Preferences | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
    <style>
        .note { padding:.6rem .8rem; margin-bottom:1rem; border-radius:var(--radius); font-size:.86rem; }
        .note.ok { background:#ecfdf5; color:#065f46; border:1px solid #a7f3d0; }
        .note.bad { background:#fef2f2; color:#b91c1c; border:1px solid #fecaca; }
    </style>
</head>
<body>

<c:set var="active" value="profile" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<c:set var="p" value="${profile}"/>
<main class="page" style="max-width:720px;">
    <div class="page-head">
        <h1>User Profile &amp; Preferences</h1>
        <p>Manage your account settings, navigation defaults, and notification preferences (FR-12).</p>
    </div>

<c:choose>
<c:when test="${empty viewer}">
    <div id="unauth-view" class="card card-pad" style="text-align:center;">
        <p style="font-size:1.05rem;margin-bottom:1rem;">You must be signed in to view and manage your profile.</p>
        <a class="btn btn-primary" href="login.html?next=profile.html">Sign in</a>
        <a class="btn btn-ghost" href="register.html" style="margin-left:.5rem;">Create account</a>
    </div>
</c:when>
<c:when test="${not empty error}">
    <div class="card card-pad"><p class="err-state"><c:out value="${error}"/></p></div>
</c:when>
<c:otherwise>
    <div id="auth-view" style="display:flex;flex-direction:column;gap:1.5rem;">

        <section class="card card-pad">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:1rem;">
                <h2 style="font-size:1.2rem;">Account Overview</h2>
                <span id="role-badge" class="badge green" data-testid="profile-role"><c:out value="${viewer.roleName}"/></span>
            </div>
            <div class="detail-row"><span class="k">Email Address</span><span id="u-email" class="v"><c:out value="${viewer.email}"/></span></div>
            <div class="detail-row"><span class="k">Phone Number (2FA)</span>
                <span id="u-phone" class="v" data-testid="profile-phone"><c:out value="${empty viewer.phoneNum ? 'Not provided' : viewer.phoneNum}"/></span></div>
            <div class="detail-row" style="flex-wrap:wrap;gap:.5rem;">
                <span class="k">Change phone number</span>
                <form id="phone-start-form" method="post" action="profile.html" class="controls" style="margin:0" data-testid="phone-start-form">
                    <input type="hidden" name="csrfToken" value="${csrfToken}">
                    <input type="hidden" name="action" value="phone-start">
                    <input type="tel" id="phone-new" name="phone" data-testid="phone-new" placeholder="new number, e.g. 408-555-0199" required>
                    <button class="btn" data-testid="phone-send-code">Send code</button>
                </form>
                <c:if test="${not empty phoneCode}">
                    <form id="phone-verify-form" method="post" action="profile.html" class="controls" style="margin:0;display:flex">
                        <input type="hidden" name="csrfToken" value="${csrfToken}">
                        <input type="hidden" name="action" value="phone-verify">
                        <span id="phone-demo-code" class="result-meta" data-testid="phone-demo-code">Demo code: <c:out value="${phoneCode}"/></span>
                        <input id="phone-code" name="code" data-testid="phone-code" placeholder="code" required autocomplete="one-time-code">
                        <button class="btn btn-primary" data-testid="phone-verify">Verify and save</button>
                    </form>
                </c:if>
                <span id="phone-msg" class="result-meta" data-testid="phone-msg" role="status"><c:if test="${noteSection == 'phone'}"><c:out value="${noteText}"/></c:if></span>
            </div>
            <div class="detail-row"><span class="k">Email Verification</span>
                <span id="u-verified" class="v"><c:choose><c:when test="${viewer.emailVerified}"><span class="badge green">Verified</span></c:when><c:otherwise><span class="badge slate">Pending</span></c:otherwise></c:choose></span></div>
            <div class="detail-row"><span class="k">Two-Factor Authentication (2FA)</span>
                <span id="u-2fa" data-testid="u-2fa" class="v"><c:choose><c:when test="${viewer.twofaEnabled}"><span class="badge green">Enabled</span></c:when><c:otherwise><span class="badge slate">Disabled</span></c:otherwise></c:choose></span></div>
        </section>

        <section class="card card-pad" id="upgrade">
            <h2 style="font-size:1.2rem;margin-bottom:.5rem;">Reservations</h2>
            <c:if test="${noteSection == 'upgrade'}">
                <div id="upgrade-msg" data-testid="upgrade-msg" class="note ${noteOk ? 'ok' : 'bad'}" role="status"><c:out value="${noteText}"/></div>
            </c:if>
            <c:choose>
                <c:when test="${viewer.roleName == 'GENERAL_USER'}">
                    <div id="upgrade-general">
                        <p style="font-size:.88rem;color:var(--text-muted);">You have a general account. To reserve spaces, confirm your
                            U.S. phone number with a simulated 2FA code. Two-factor sign-in will then be required each time you sign in.</p>
                        <form id="upgrade-start-form" method="post" action="profile.html" class="controls">
                            <input type="hidden" name="csrfToken" value="${csrfToken}">
                            <input type="hidden" name="action" value="upgrade-start">
                            <div class="field"><label for="upgrade-phone">Phone on file</label>
                                <input type="tel" id="upgrade-phone" name="phone" data-testid="upgrade-phone" placeholder="408-555-0123" required value="<c:out value='${viewer.phoneNum}'/>"></div>
                            <button type="submit" class="btn btn-primary" data-testid="upgrade-start">Become a reservation user</button>
                        </form>
                        <c:if test="${not empty upgradeCode}">
                            <form id="upgrade-verify-form" method="post" action="profile.html" class="controls" style="display:flex;margin-top:.8rem;">
                                <input type="hidden" name="csrfToken" value="${csrfToken}">
                                <input type="hidden" name="action" value="upgrade-verify">
                                <div style="background:#eff6ff;border:1px solid #bfdbfe;color:#1e40af;padding:.6rem;border-radius:var(--radius);font-size:.86rem;width:100%;">
                                    <strong>Simulated SMS</strong> &middot; <span id="upgrade-demo-code" data-testid="upgrade-demo-code">Demo 2FA code: <c:out value="${upgradeCode}"/></span></div>
                                <div class="field"><label for="upgrade-code">2FA code</label>
                                    <input type="text" id="upgrade-code" name="code" data-testid="upgrade-code" maxlength="6" required></div>
                                <button type="submit" class="btn btn-primary" data-testid="upgrade-verify">Verify and upgrade</button>
                            </form>
                        </c:if>
                    </div>
                </c:when>
                <c:otherwise>
                    <div id="upgrade-done">
                        <p style="font-size:.88rem;">Two-factor sign-in is on. A billing address and payment placeholder are needed only to reserve spaces that charge a reservation fee.</p>
                    </div>
                    <form id="billing-form" method="post" action="profile.html" style="margin-top:1rem;">
                        <input type="hidden" name="csrfToken" value="${csrfToken}">
                        <input type="hidden" name="action" value="billing">
                        <h3 style="font-size:1rem;margin-bottom:.5rem;">Billing and payment placeholder</h3>
                        <p style="font-size:.82rem;color:var(--text-muted);">No real payment is taken. Enter a card brand and last four digits only, such as VISA-4242.</p>
                        <div class="field"><label for="billing-address">Billing address</label>
                            <input type="text" id="billing-address" name="billing_address" data-testid="billing-address" maxlength="255" required value="<c:out value='${p.billing_address}'/>"></div>
                        <div class="field"><label for="payment-stub">Payment placeholder</label>
                            <input type="text" id="payment-stub" name="payment_method_stub" data-testid="payment-stub" placeholder="VISA-4242" required value="<c:out value='${p.payment_method_stub}'/>"></div>
                        <button type="submit" class="btn btn-primary" data-testid="billing-save">Save billing</button>
                        <span id="billing-state" data-testid="billing-state" style="margin-left:.6rem;font-size:.84rem;"><c:out value="${readyToBook ? 'Ready for paid reservations.' : 'Free reservations work now. Add both for paid reservations.'}"/></span>
                    </form>
                </c:otherwise>
            </c:choose>
        </section>

        <section class="card card-pad">
            <h2 style="font-size:1.2rem;margin-bottom:.5rem;">Navigator Preferences</h2>
            <p style="font-size:.88rem;color:var(--text-muted);margin-bottom:1.2rem;">
                Customize how the interactive map, default sports filters, and schedules appear for your account.
            </p>
            <c:if test="${noteSection == 'pref'}">
                <div id="pref-msg" data-testid="pref-msg" class="note ${noteOk ? 'ok' : 'bad'}" role="status"><c:out value="${noteText}"/></div>
            </c:if>
            <form id="pref-form" method="post" action="profile.html">
                <input type="hidden" name="csrfToken" value="${csrfToken}">
                <input type="hidden" name="action" value="preferences">
                <div class="field"><label for="pref-city">Default City</label>
                    <select id="pref-city" name="default_city_id" data-testid="pref-city">
                        <c:forTokens var="opt" delims="|" items="1:San Jose, CA|2:Santa Clara, CA|3:Sunnyvale, CA|4:Mountain View, CA|5:Palo Alto, CA|6:Cupertino, CA|7:Milpitas, CA|8:Fremont, CA|9:Los Gatos, CA|10:Campbell, CA">
                            <c:set var="cid" value="${opt.substring(0, opt.indexOf(':'))}"/>
                            <option value="${cid}"<c:if test="${cid == p.default_city_id}"> selected</c:if>><c:out value="${opt.substring(opt.indexOf(':') + 1)}"/></option>
                        </c:forTokens>
                    </select></div>
                <div class="field"><label for="pref-sport">Preferred Sport</label>
                    <select id="pref-sport" name="default_sport" data-testid="pref-sport">
                        <c:forTokens var="opt" delims="|" items="Soccer:Soccer|Basketball:Basketball|Tennis:Tennis|Pickleball:Pickleball|Baseball:Baseball|Volleyball:Volleyball|Swimming:Swimming|Badminton:Badminton|Track:Track & Field|General:General / All">
                            <c:set var="v" value="${opt.substring(0, opt.indexOf(':'))}"/>
                            <option value="${v}"<c:if test="${v == p.default_sport}"> selected</c:if>><c:out value="${opt.substring(opt.indexOf(':') + 1)}"/></option>
                        </c:forTokens>
                    </select></div>
                <div class="field"><label for="pref-radius">Map Search Radius (miles, 1 to 50)</label>
                    <input type="range" id="pref-radius" name="map_radius" data-testid="pref-radius" min="1" max="50" step="1" value="${empty p.map_radius ? 10 : p.map_radius}" style="width:100%;"
                           oninput="document.getElementById('radius-val').textContent = this.value + ' mi'">
                    <span id="radius-val" style="font-weight:600;"><c:out value="${empty p.map_radius ? 10 : p.map_radius}"/> mi</span></div>
                <div class="field"><label for="pref-notify">Notification Preference</label>
                    <select id="pref-notify" name="notify_pref" data-testid="pref-notify">
                        <option value="EMAIL"<c:if test="${p.notify_pref == 'EMAIL'}"> selected</c:if>>Email notifications</option>
                        <option value="SMS"<c:if test="${p.notify_pref == 'SMS'}"> selected</c:if>>SMS text alerts</option>
                        <option value="NONE"<c:if test="${p.notify_pref == 'NONE'}"> selected</c:if>>None</option>
                    </select></div>
                <div class="field"><label for="pref-calendar">Calendar Schedule View</label>
                    <select id="pref-calendar" name="calendar_view" data-testid="pref-calendar">
                        <option value="MONTH"<c:if test="${p.calendar_view == 'MONTH'}"> selected</c:if>>Month view</option>
                        <option value="WEEK"<c:if test="${p.calendar_view == 'WEEK'}"> selected</c:if>>Week view</option>
                        <option value="DAY"<c:if test="${p.calendar_view == 'DAY'}"> selected</c:if>>Day view</option>
                    </select></div>
                <button type="submit" id="save-btn" data-testid="save-btn" class="btn btn-primary btn-block" style="margin-top:1rem;">Save Preferences</button>
            </form>
        </section>
    </div>
</c:otherwise>
</c:choose>
</main>

<footer class="site-footer"><div class="inner"><p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p></div></footer>
</body>
</html>
