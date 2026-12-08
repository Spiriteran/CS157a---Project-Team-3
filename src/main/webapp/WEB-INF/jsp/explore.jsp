<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Served by its page servlet at /explore.html. Page script: js/pages/explore.js. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Explore Spaces | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
    <link rel="stylesheet" href="css/vendor/leaflet.css">
    <script src="js/auth.js"></script>
</head>
<body>

<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page">
    <div class="page-head">
        <h1>Explore spaces</h1>
        <p>Search by space name, city, type and open times, open a space for details, and see how each one can be used.</p>
    </div>

    <div class="guest-banner">
        <span>&#128065;</span>
        <span><strong>Guest view</strong> &middot; FR-01 (search &amp; filter), FR-02 (space details), FR-05 (access modes) and FR-06 (map), live from the database. No account required.</span>
    </div>

    <div class="split">
        <!-- Left: filters + results -->
        <div>
            <section class="card card-pad" style="margin-bottom:1.5rem;">
                <h2 style="font-size:1.1rem;margin-bottom:1rem;">Search by Space <span class="badge slate">FR-01</span></h2>
                <form id="space-search" class="controls" onsubmit="event.preventDefault(); runSearch();">
                    <div class="field">
                        <label for="q">Space name contains</label>
                        <input type="search" id="q" placeholder="e.g. court" data-testid="search-q">
                    </div>
                    <div class="field">
                        <label for="city">City</label>
                        <select id="city" data-testid="search-city"><option value="">Any city</option><c:forEach var="n" items="${cities}"><option value="<c:out value='${n}'/>"><c:out value="${n}"/></option></c:forEach></select>
                    </div>
                    <div class="field">
                        <label for="type">Space type</label>
                        <select id="type" data-testid="search-type"><option value="">Any type</option><c:forEach var="t" items="${types}"><option value="<c:out value='${t}'/>"><c:out value="${t}"/></option></c:forEach></select>
                    </div>
                    <div class="field">
                        <label for="date">Open on date</label>
                        <input type="date" id="date" data-testid="search-date">
                    </div>
                    <label style="display:flex;gap:.4rem;align-items:center;font-size:.86rem;">
                        <input type="checkbox" id="available" data-testid="search-available"> Has open, reservable slots
                    </label>
                    <div class="field"><label for="access">Access fee</label>
                        <select id="access" data-testid="search-access"><option value="">Any</option><option value="free">Free access</option><option value="paid">Paid access</option></select></div>
                    <div class="field"><label for="booking">Reservation</label>
                        <select id="booking" data-testid="search-booking"><option value="">Any</option><option value="none">Walk-in only</option><option value="free">Free to reserve</option><option value="paid">Paid reservation</option></select></div>
                    <button class="btn btn-primary" type="submit" data-testid="search-submit">Search</button>
                </form>
                <div id="search-result" style="margin-top:1rem;" data-testid="search-results"></div>
            </section>

            <section class="card card-pad">
                <h2 style="font-size:1.1rem;margin-bottom:1rem;">All active spaces &amp; access modes <span class="badge slate">FR-5</span></h2>
                <div id="spaces-result"></div>
            </section>

            <section class="card card-pad" style="margin-top:1.5rem;">
                <h2 style="font-size:1.1rem;margin-bottom:.45rem;">Community discussions</h2>
                <p class="card-copy">Read what people are saying about public events and shared spaces.</p>
                <a class="btn btn-ghost btn-block" href="discussions.html">View all discussions</a>
            </section>
        </div>

        <!-- Right: city and facility map -->
        <div>
            <div class="card map-card">
                <div class="map-toolbar">
                    <div>
                        <div class="map-title-row">
                            <strong>Recreational spaces map <span class="badge slate">FR-06</span></strong>
                        </div>
                        <p id="map-status" class="map-caption" data-testid="map-status">Loading all mapped spaces...</p>
                    </div>
                    <div class="field" style="margin:0;">
                        <label for="map-city" class="sr-only">Map city</label>
                        <select id="map-city" data-testid="map-city" aria-label="Choose map city"></select>
                    </div>
                    <button class="btn btn-ghost" type="button" onclick="resetMapView()">Reset view</button>
                </div>
                <div class="map-legend" data-testid="map-legend">
                    <span><i class="legend-pin legend-count">3</i> Facility &middot; number of spaces there</span>
                    <span><i class="legend-click">&#8599;</i> Click a marker for its spaces, open booking times and public events</span>
                </div>
                <div id="city-map" aria-label="Map showing the selected city and its recreational facilities"></div>
                <!-- Space directory below the map: contributed by Rishil Patel (c1f4a17). -->
                <div class="map-summary" aria-live="polite">
                    <div class="map-summary-heading">
                        <div>
                            <span class="eyebrow">SPACE DIRECTORY</span>
                            <h2 id="map-space-count" data-testid="map-space-count">All spaces</h2>
                        </div>
                    </div>
                    <div id="map-space-directory" class="map-space-directory" data-testid="map-directory">
                        <p class="result-meta">Loading spaces...</p>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>

<!-- Space detail modal (FR-2) -->
<div class="modal-backdrop" id="modal" onclick="if(event.target===this) closeModal()">
    <div class="modal">
        <div class="modal-head">
            <h2 id="modal-title">Space details</h2>
            <button class="modal-close" onclick="closeModal()" aria-label="Close">&times;</button>
        </div>
        <div class="modal-body" id="modal-body"></div>
    </div>
</div>

<footer class="site-footer">
    <div class="inner">
        <p>Guest functional requirements, live against <code>city_recreation</code>.</p>
        <p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p>
    </div>
</footer>

<script src="js/vendor/leaflet.js"></script>
<script src="js/fr-api.js"></script>
<script src="js/pages/explore.js"></script>
</body>
</html>
