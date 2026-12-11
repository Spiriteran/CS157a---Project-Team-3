<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Served by its page servlet at /admin.html. Page script: js/pages/admin.js. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Admin | City Recreational Spaces Navigator</title><link rel="stylesheet" href="css/app.css">
</head>
<body>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<main class="page">
<c:choose>
<c:when test="${allowed}">
    <div class="page-head"><h1>Administration</h1><p>Manage facilities, spaces, availability, reservations, events, and comments. <a href="admin/locations" data-testid="link-admin-locations">Cities, facilities &amp; spaces</a> &middot; <a href="admin/log" data-testid="link-admin-log">System log</a></p></div>
    <section class="card card-pad" style="margin-bottom:1rem;"><h2>Create facility</h2><form class="controls" onsubmit="createFacility(event)"><input name="city_id" placeholder="city id" required inputmode="numeric" data-testid="fac-city"><input name="name" placeholder="facility name" required data-testid="fac-name"><input name="address" placeholder="address" data-testid="fac-address"><input name="latitude" placeholder="latitude (e.g. 37.3382)" data-testid="fac-lat"><input name="longitude" placeholder="longitude (e.g. -121.8863)" data-testid="fac-lng"><button class="btn btn-primary" data-testid="fac-create">Create facility</button></form><h2 style="margin-top:1rem">Create space</h2><form class="controls" onsubmit="createSpace(event)"><input name="facilityId" placeholder="facility id" required data-testid="space-facility"><input name="name" placeholder="space name" required data-testid="space-name"><input name="spaceType" placeholder="space type" required data-testid="space-type"><label>Access fee <input name="accessFee" type="number" min="0" step="0.01" value="0" data-testid="space-access-fee"></label><label><input type="checkbox" name="reservable" value="true" data-testid="space-reservable"> Reservable</label><label>Reservation fee <input name="reservationFee" type="number" min="0" step="0.01" value="0" data-testid="space-reservation-fee"></label><input name="description" placeholder="description" maxlength="500" data-testid="space-description"><button class="btn btn-primary" data-testid="space-create">Create space</button></form>
        <h2 style="margin-top:1rem">Add time slot</h2><form class="controls" onsubmit="createSlot(event)"><input name="space_id" placeholder="space id" required inputmode="numeric" data-testid="slot-space"><input name="start_time" type="datetime-local" required data-testid="slot-start"><input name="end_time" type="datetime-local" required data-testid="slot-end"><select name="status" data-testid="slot-status"><option>AVAILABLE</option><option>OPEN_PLAY</option><option>CLOSED</option></select><button class="btn btn-primary" data-testid="slot-create">Add slot</button></form></section>
    <section class="card card-pad" style="margin-bottom:1rem;"><h2>Users and roles</h2><div id="users" data-testid="admin-users"><p class="result-meta">Loading…</p></div></section>
    <section id="admin" class="card card-pad" data-testid="admin-console"><p class="result-meta">Loading…</p></section>
</c:when>
<c:otherwise>
    <div class="page-head"><h1>Administration</h1></div>
    <section class="card card-pad" data-testid="admin-console"><div data-testid="admin-users"><p class="err-state">Administrator access is required.</p></div></section>
</c:otherwise>
</c:choose>
</main>
<footer class="site-footer"><div class="inner"><p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator · Team 3, CS157A</p></div></footer>
<script src="js/fr-api.js"></script><script src="js/auth.js"></script><c:if test="${allowed}"><script src="js/pages/admin.js"></script></c:if></body></html>
