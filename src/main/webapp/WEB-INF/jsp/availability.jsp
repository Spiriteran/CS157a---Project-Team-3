<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Served by its page servlet at /availability.html. Page script: js/pages/availability.js. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Availability | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
    <script src="js/auth.js"></script>
</head>
<body>

<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page">
    <div class="page-head">
        <h1>Space availability</h1>
        <p>Pick a space to see its time slots. A slot shows <strong>Occupied</strong> when a confirmed reservation exists.</p>
    </div>

    <div class="guest-banner">
        <span>&#128197;</span>
        <span><strong>Guest view</strong> &middot; FR-3 (availability by time slot), live from the database. No account required.</span>
    </div>

    <section class="card card-pad" style="margin-bottom:1.5rem;">
        <div class="controls">
            <div class="field">
                <label for="space">Space</label>
                <select id="space"><c:forEach var="sp" items="${spaces}"><option value="<c:out value='${sp.space_id}'/>" data-reservable="${sp.reservable}" data-fee="<c:out value='${sp.reservation_fee}'/>" data-label="<c:out value='${sp.access_label}'/>"<c:if test="${sp.space_id == selectedSpace}"> selected</c:if>>#<c:out value="${sp.space_id}"/> — <c:out value="${sp.space_name}"/> (<c:out value="${sp.facility_name}"/>)</option></c:forEach></select>
            </div>
            <button class="btn btn-primary" onclick="loadAvailability()">Check availability</button>
        </div>
    </section>

    <!-- Shown when POST /api/reservations returns 403: the account is not yet eligible to reserve. -->
    <section id="eligibility" class="card card-pad" style="margin-bottom:1.5rem;display:none;">
        <h2 style="font-size:1.1rem;margin-bottom:.35rem;">Finish reservation setup</h2>
        <p style="color:var(--text-muted);font-size:.9rem;margin-bottom:1rem;">
            Reserving requires a verified Reservation account with two-factor sign-in. Reservations with a fee also need a billing address and a payment method. Nothing is charged.
        </p>
        <div class="controls">
            <div id="elig-pay" class="controls">
            <div class="field">
                <label for="elig-billing">Billing address</label>
                <input id="elig-billing" data-testid="elig-billing" type="text" placeholder="123 Main St, San Jose, CA">
            </div>
            <div class="field">
                <label for="elig-payment">Payment method (test stub)</label>
                <input id="elig-payment" data-testid="elig-payment" type="text" placeholder="e.g. VISA-4242">
            </div>
            <button class="btn btn-primary" type="button" data-testid="elig-save" onclick="saveEligibility()">Save &amp; reserve</button>
            </div>
            <p class="form-note">Two-factor sign-in is turned on when you verify your phone in <a href="profile.html#upgrade">your profile</a>.</p>
        </div>
        <p id="elig-msg" class="err-state" style="display:none;margin-top:.8rem;"></p>
    </section>

    <section id="schedule"></section>
</main>

<footer class="site-footer">
    <div class="inner">
        <p>Guest functional requirements, live against <code>city_recreation</code>.</p>
        <p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p>
    </div>
</footer>

<script src="js/fr-api.js"></script>
<script src="js/pages/availability.js"></script>
</body>
</html>
