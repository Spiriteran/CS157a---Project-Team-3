<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Server-rendered My Events (MyEventsPageServlet, FR-26). No scriptlets; all text through c:out. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>My Events | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
</head>
<body>

<c:set var="active" value="my-events" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page">
    <div class="page-head">
        <h1>My events</h1>
        <p>Create one public or private event for each confirmed reservation. Invite people to private events by their registered email.</p>
    </div>
    <section id="event-list" class="card card-pad" data-testid="event-list">
        <c:choose>
            <c:when test="${not empty error}"><p class="err-state"><c:out value="${error}"/></p></c:when>
            <c:when test="${empty rows}"><p class="empty-state">Create a reservation before creating an event.</p></c:when>
            <c:otherwise>
                <c:forEach var="x" items="${rows}">
                    <c:choose>
                        <c:when test="${not empty x.event_id}">
                            <div class="reservation-row" id="my-event-${x.event_id}" data-testid="my-event" data-event-id="${x.event_id}" style="flex-wrap:wrap;">
                                <div><strong><c:out value="${x.title}"/></strong>
                                    <span class="badge slate" data-testid="my-event-visibility"><c:out value="${x.visibility}"/></span>
                                    <div class="meta"><c:out value="${x.facility_name}"/> &middot; <c:out value="${x.from}"/></div></div>
                                <div class="reservation-actions">
                                    <a class="btn btn-ghost" href="events.html#event-card-${x.event_id}">Open</a>
                                </div>
                                <details style="flex-basis:100%;margin-top:.6rem;">
                                    <summary class="btn btn-ghost" data-testid="event-edit-${x.event_id}">Edit</summary>
                                    <form method="post" action="my-events.html" class="controls" data-testid="event-edit-form-${x.event_id}">
                                        <input type="hidden" name="csrfToken" value="${csrfToken}">
                                        <input type="hidden" name="action" value="update">
                                        <input type="hidden" name="eventId" value="${x.event_id}">
                                        <div class="field"><label for="edit-title-${x.event_id}">Title</label>
                                            <input id="edit-title-${x.event_id}" name="title" required value="<c:out value='${x.title}'/>" data-testid="edit-title-${x.event_id}"></div>
                                        <div class="field"><label for="edit-desc-${x.event_id}">Description</label>
                                            <input id="edit-desc-${x.event_id}" name="description" value="<c:out value='${x.description}'/>" data-testid="edit-description-${x.event_id}"></div>
                                        <div class="field"><label for="edit-vis-${x.event_id}">Visibility</label>
                                            <select id="edit-vis-${x.event_id}" name="visibility" data-testid="edit-visibility-${x.event_id}">
                                                <option<c:if test="${x.visibility == 'PUBLIC'}"> selected</c:if>>PUBLIC</option>
                                                <option<c:if test="${x.visibility == 'PRIVATE'}"> selected</c:if>>PRIVATE</option>
                                            </select></div>
                                        <button class="btn btn-primary" data-testid="edit-save-${x.event_id}">Save</button>
                                    </form>
                                </details>
                                <div style="flex-basis:100%;margin-top:.6rem;">
                                    <form method="post" action="my-events.html" class="invite-form controls" data-event-id="${x.event_id}">
                                        <input type="hidden" name="csrfToken" value="${csrfToken}">
                                        <input type="hidden" name="action" value="invite">
                                        <input type="hidden" name="event_id" value="${x.event_id}">
                                        <div class="field"><label for="invite-${x.event_id}">Invite by email</label>
                                            <input id="invite-${x.event_id}" name="email" type="email" placeholder="friend@example.com" required data-testid="invite-email-${x.event_id}"></div>
                                        <button class="btn btn-primary" data-testid="invite-send-${x.event_id}">Send invite</button>
                                    </form>
                                    <div id="participants-${x.event_id}" data-testid="participants-${x.event_id}">
                                        <c:choose>
                                            <c:when test="${empty x.guests}"><p class="empty-state">No guests yet.</p></c:when>
                                            <c:otherwise>
                                                <ul class="meta" style="margin:0;padding-left:1.1rem;">
                                                    <c:forEach var="g" items="${x.guests}">
                                                        <li data-testid="participant"><c:out value="${empty g.user_email ? g.display_name : g.user_email}"/> &mdash;
                                                            <span data-testid="participant-status"><c:out value="${g.status}"/></span></li>
                                                    </c:forEach>
                                                </ul>
                                            </c:otherwise>
                                        </c:choose>
                                    </div>
                                </div>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="event-create" data-testid="event-create">
                                <strong><c:out value="${x.facility_name}"/> &middot; <c:out value="${x.space_name}"/></strong>
                                <div class="meta"><c:out value="${x.from}"/> &ndash; <c:out value="${x.to}"/></div>
                                <form method="post" action="my-events.html" class="event-form" data-reservation-id="${x.reservation_id}">
                                    <input type="hidden" name="csrfToken" value="${csrfToken}">
                                    <input type="hidden" name="action" value="create">
                                    <input type="hidden" name="reservationId" value="${x.reservation_id}">
                                    <input name="title" placeholder="Event title" required data-testid="event-title">
                                    <input name="description" placeholder="Description" data-testid="event-description">
                                    <select name="visibility" data-testid="event-visibility"><option>PUBLIC</option><option>PRIVATE</option></select>
                                    <button class="btn btn-primary" data-testid="event-create-btn">Create event</button>
                                </form>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </c:forEach>
            </c:otherwise>
        </c:choose>
    </section>
</main>

<footer class="site-footer">
    <div class="inner"><p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p></div>
</footer>
</body>
</html>
