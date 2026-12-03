<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- Admin: cities, facilities and spaces (FR-28) on team-supplied SQL N-07a..d, N-08a/b, N-09.
     Plain form POSTs with the CSRF token; AdminLocationsServlet redirects back here (PRG). --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <base href="${pageContext.request.contextPath}/">
    <title>Locations | Admin</title>
    <link rel="stylesheet" href="css/app.css">
    <script src="js/auth.js"></script>
</head>
<body>
<c:set var="active" value="admin" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<main class="page">
    <div class="page-head">
        <h1>Locations</h1>
        <p>Cities, facilities and spaces, including inactive ones. Inactive spaces and facilities cannot be booked.
           <a href="admin.html">Back to the admin console</a> &middot; <a href="admin/log">System log</a></p>
    </div>
    <c:if test="${not empty error}"><div class="card card-pad"><p class="err-state"><c:out value="${error}"/></p></div></c:if>

    <section class="card card-pad" style="margin-bottom:1rem;" data-testid="admin-cities">
        <h2>Cities</h2>
        <form class="controls" method="post" action="admin/locations">
            <input type="hidden" name="csrfToken" value="${csrfToken}">
            <input type="hidden" name="action" value="city-create">
            <input name="name" placeholder="city name" required maxlength="100" data-testid="city-new-name">
            <input name="state" placeholder="state (CA)" required maxlength="2" size="4" data-testid="city-new-state">
            <button class="btn btn-primary" data-testid="city-create">Add city</button>
        </form>
        <div class="table-scroll"><table class="data-table">
            <thead><tr><th>ID</th><th>Name and state</th><th>Status</th><th></th></tr></thead>
            <tbody>
            <c:forEach var="ct" items="${cities}">
                <tr data-testid="city-row-${ct.city_id}">
                    <td><c:out value="${ct.city_id}"/></td>
                    <td>
                        <form class="controls" method="post" action="admin/locations" style="margin:0">
                            <input type="hidden" name="csrfToken" value="${csrfToken}">
                            <input type="hidden" name="action" value="city-update">
                            <input type="hidden" name="city_id" value="${ct.city_id}">
                            <input name="name" value="${fn:escapeXml(ct.name)}" required maxlength="100" data-testid="city-name-${ct.city_id}">
                            <input name="state" value="${fn:escapeXml(ct.state)}" required maxlength="2" size="4" data-testid="city-state-${ct.city_id}">
                            <button class="btn" data-testid="city-save-${ct.city_id}">Save</button>
                        </form>
                    </td>
                    <td data-testid="city-status-${ct.city_id}">${ct.is_active ? 'Active' : 'Inactive'}</td>
                    <td>
                        <form method="post" action="admin/locations" style="margin:0">
                            <input type="hidden" name="csrfToken" value="${csrfToken}">
                            <input type="hidden" name="action" value="city-active">
                            <input type="hidden" name="city_id" value="${ct.city_id}">
                            <input type="hidden" name="active" value="${not ct.is_active}">
                            <button class="btn" data-testid="city-toggle-${ct.city_id}">${ct.is_active ? 'Deactivate' : 'Reactivate'}</button>
                        </form>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table></div>
    </section>

    <section class="card card-pad" style="margin-bottom:1rem;" data-testid="admin-facilities">
        <h2>Facilities</h2>
        <form class="controls" method="post" action="admin/locations" data-testid="facility-edit-form">
            <input type="hidden" name="csrfToken" value="${csrfToken}">
            <input type="hidden" name="action" value="facility-update">
            <select name="facility_id" required data-testid="facility-edit-id">
                <c:forEach var="f" items="${facilities}"><option value="${f.facility_id}"><c:out value="${f.facility_id}"/> &middot; <c:out value="${f.facility_name}"/></option></c:forEach>
            </select>
            <select name="city_id" required data-testid="facility-edit-city">
                <c:forEach var="ct" items="${cities}"><option value="${ct.city_id}"><c:out value="${ct.name}"/>, <c:out value="${ct.state}"/></option></c:forEach>
            </select>
            <input name="name" placeholder="facility name" required maxlength="150" data-testid="facility-edit-name">
            <input name="address" placeholder="address" maxlength="255" data-testid="facility-edit-address">
            <input name="latitude" placeholder="latitude" required inputmode="decimal" data-testid="facility-edit-lat">
            <input name="longitude" placeholder="longitude" required inputmode="decimal" data-testid="facility-edit-lng">
            <button class="btn btn-primary" data-testid="facility-save">Save facility</button>
        </form>
        <p class="result-meta">Saving replaces the facility's city, name, address and coordinates with the values entered.</p>
        <div class="table-scroll"><table class="data-table">
            <thead><tr><th>ID</th><th>Facility</th><th>City</th><th>Address</th><th>Status</th><th></th></tr></thead>
            <tbody>
            <c:forEach var="f" items="${facilities}">
                <c:set var="on" value="${f.is_active == 'true' || f.is_active == '1'}"/>
                <tr data-testid="facility-row-${f.facility_id}">
                    <td><c:out value="${f.facility_id}"/></td><td><c:out value="${f.facility_name}"/></td>
                    <td><c:out value="${f.city_name}"/></td><td><c:out value="${f.address}"/></td>
                    <td data-testid="facility-status-${f.facility_id}">${on ? 'Active' : 'Inactive'}</td>
                    <td><form method="post" action="admin/locations" style="margin:0">
                        <input type="hidden" name="csrfToken" value="${csrfToken}">
                        <input type="hidden" name="action" value="facility-active">
                        <input type="hidden" name="facility_id" value="${f.facility_id}">
                        <input type="hidden" name="active" value="${not on}">
                        <button class="btn" data-testid="facility-toggle-${f.facility_id}">${on ? 'Deactivate' : 'Reactivate'}</button>
                    </form></td>
                </tr>
            </c:forEach>
            </tbody>
        </table></div>
    </section>

    <section class="card card-pad" data-testid="admin-spaces">
        <h2>Spaces</h2>
        <div class="table-scroll"><table class="data-table">
            <thead><tr><th>ID</th><th>Space</th><th>Facility</th><th>Type</th><th>Access</th><th>Status</th><th></th></tr></thead>
            <tbody>
            <c:forEach var="s" items="${spaces}">
                <c:set var="on" value="${s.is_active == 'true' || s.is_active == '1'}"/>
                <tr data-testid="space-row-${s.space_id}">
                    <td><c:out value="${s.space_id}"/></td><td><c:out value="${s.space_name}"/></td>
                    <td><c:out value="${s.facility_name}"/></td><td><c:out value="${s.space_type}"/></td>
                    <td><c:out value="${s.access_mode}"/></td>
                    <td data-testid="space-status-${s.space_id}">${on ? 'Active' : 'Inactive'}</td>
                    <td><form method="post" action="admin/locations" style="margin:0">
                        <input type="hidden" name="csrfToken" value="${csrfToken}">
                        <input type="hidden" name="action" value="space-active">
                        <input type="hidden" name="space_id" value="${s.space_id}">
                        <input type="hidden" name="active" value="${not on}">
                        <button class="btn" data-testid="space-toggle-${s.space_id}">${on ? 'Deactivate' : 'Reactivate'}</button>
                    </form></td>
                </tr>
            </c:forEach>
            </tbody>
        </table></div>
    </section>
</main>
</body>
</html>
