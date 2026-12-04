<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- Server-rendered events page (EventPageServlet). No scriptlets; all text through c:out. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Public Events | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
    <script src="js/auth.js"></script>
</head>
<body>

<c:set var="active" value="events" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page">
    <div class="page-head">
        <h1>Public events</h1>
        <p>Community events happening at city recreational spaces. Sign in to RSVP and join discussions (FR-9, FR-10).</p>
    </div>

    <div class="guest-banner">
        <span>&#127881;</span>
        <span><strong>Events &amp; Community Forum</strong> &middot; FR-4 (public events), FR-9 (RSVP attendance), and FR-10 (comments).</span>
    </div>

    <section id="invites" data-testid="invites">
        <c:if test="${not empty invites}">
            <h2>Private events you are invited to</h2>
            <div style="display:flex;flex-direction:column;gap:1.2rem;margin-bottom:1.5rem;">
                <c:forEach var="e" items="${invites}">
                    <c:set var="e" value="${e}" scope="request"/>
                    <jsp:include page="/WEB-INF/jspf/event-card.jsp"/>
                </c:forEach>
            </div>
        </c:if>
    </section>

    <section id="events">
        <c:choose>
            <c:when test="${not empty error}">
                <div class="card card-pad"><p class="err-state"><c:out value="${error}"/></p></div>
            </c:when>
            <c:otherwise>
                <p class="result-meta"><c:out value="${fn:length(events)}"/> public event(s)</p>
                <c:choose>
                    <c:when test="${empty events}">
                        <p class="empty-state">No public events right now.</p>
                    </c:when>
                    <c:otherwise>
                        <div style="display:flex;flex-direction:column;gap:1.2rem;">
                            <c:forEach var="e" items="${events}">
                                <c:set var="e" value="${e}" scope="request"/>
                                <jsp:include page="/WEB-INF/jspf/event-card.jsp"/>
                            </c:forEach>
                        </div>
                    </c:otherwise>
                </c:choose>
            </c:otherwise>
        </c:choose>
    </section>
</main>

<footer class="site-footer">
    <div class="inner">
        <p>Guest and General User functional requirements, live against <code>city_recreation</code>.</p>
        <p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p>
    </div>
</footer>

<script>
    // FR-27: images go to the JSON image servlet (multipart); the page then reloads its server-rendered cards.
    async function uploadImage(form) {
        const btn = form.querySelector('button'); btn.disabled = true;
        try {
            const res = await fetch(form.getAttribute('action'), { method: 'POST', body: new FormData(form) });
            const data = await res.json().catch(() => ({}));
            if (!res.ok) { alert(data.error || 'The image could not be uploaded.'); return false; }
            location.reload();
        } catch (e) { alert('The image could not be uploaded.'); }
        finally { btn.disabled = false; }
        return false;
    }
    async function removeImage(id) {
        if (!confirm('Remove this image?')) return;
        const res = await fetch('api/images/' + id, { method: 'DELETE' });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) { alert(data.error || 'The image could not be removed.'); return; }
        location.reload();
    }
    // Map pins link here as events#event-card-ID: bring that event into view and highlight it.
    (function () {
        var target = window.location.hash && document.querySelector(window.location.hash);
        if (target) {
            target.scrollIntoView({ block: 'center' });
            target.classList.add('focused-event');
        }
    })();
</script>
</body>
</html>
