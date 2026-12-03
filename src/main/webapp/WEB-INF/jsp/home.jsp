<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Signed-in home page (HomePageServlet). No scriptlets; all text through c:out. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Home | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
    <script src="js/auth.js"></script>
</head>
<body>

<c:set var="active" value="home" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page">

    <div class="page-head">
        <h1 id="welcome">Welcome <c:out value="${username}"/></h1>
        <p>Here are public events suggested from your preferred area.</p>
    </div>

    <section class="card card-pad">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:.75rem;margin-bottom:1rem;">
            <div>
                <h2 style="font-size:1.2rem;">Suggested events</h2>
                <p id="area-label" class="result-meta" style="margin:0;">Suggested near <c:out value="${city}"/></p>
            </div>
            <div style="display:flex;gap:.5rem;">
                <a class="btn btn-ghost" href="profile.html">Change city preference</a>
                <a class="btn btn-primary" href="events">View all events</a>
            </div>
        </div>

        <div id="suggestions" aria-live="polite">
            <c:choose>
                <c:when test="${not empty error}">
                    <p class="err-state"><c:out value="${error}"/></p>
                </c:when>
                <c:when test="${empty suggestions}">
                    <p class="empty-state">No public events are available in your preferred city yet.</p>
                </c:when>
                <c:otherwise>
                    <div class="card-grid">
                        <c:forEach var="ev" items="${suggestions}">
                            <article class="tile" data-testid="home-suggestion" data-event-id="${ev.event_id}">
                                <span class="badge green">Public event</span>
                                <h3><c:out value="${ev.title}"/></h3>
                                <div class="meta"><c:out value="${ev.facility_name}"/> &middot; <c:out value="${ev.city_name}"/></div>
                                <div class="meta"><c:out value="${ev.from}"/> &ndash; <c:out value="${ev.to}"/></div>
                                <p style="margin:.5rem 0;font-size:.88rem;color:var(--text-muted);"><c:out value="${empty ev.description ? 'No description provided.' : ev.description}"/></p>
                                <a href="discussions" style="font-size:.84rem;">View discussion &rarr;</a>
                            </article>
                        </c:forEach>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </section>
</main>

<footer class="site-footer">
    <div class="inner">
        <p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p>
    </div>
</footer>

</body>
</html>
