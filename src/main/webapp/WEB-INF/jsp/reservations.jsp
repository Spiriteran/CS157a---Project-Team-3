<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- Server-rendered reservations (ReservationsPageServlet, FR-20..FR-25). No scriptlets; all text through c:out.
     The only script is the browser's confirm() before a cancellation (FR25-b). --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Reservations | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
</head>
<body>

<c:set var="active" value="reservations" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page">
    <div class="page-head"><h1>My reservations</h1><p>Hold an available slot, confirm it, or manage one of your existing reservations.</p></div>

    <c:if test="${not empty error}"><div class="card card-pad"><p class="err-state"><c:out value="${error}"/></p></div></c:if>

    <section class="card card-pad" style="margin-bottom:1.5rem;">
        <h2>Make a reservation</h2>
        <p class="form-note">A slot is temporarily locked for five minutes while you confirm it.</p>
        <form method="get" action="reservations.html" class="controls">
            <div class="field"><label for="space">Space</label>
                <select id="space" name="space_id" data-testid="booking-space">
                    <c:if test="${empty spaces}"><option value="">No reservable spaces</option></c:if>
                    <c:forEach var="sp" items="${spaces}">
                        <option value="${sp.space_id}"<c:if test="${sp.space_id == spaceId}"> selected</c:if>><c:out value="${sp.space_name}"/> &middot; <c:out value="${sp.facility_name}"/></option>
                    </c:forEach>
                </select></div>
            <button class="btn btn-primary" data-testid="booking-show-slots">Show available slots</button>
        </form>
        <c:if test="${needsSetup}">
            <p id="booking-msg" class="err-state" role="alert" data-testid="booking-msg">Your account is not ready to reserve.
                <a href="availability.html?setup=1&amp;space_id=${spaceId}">Finish reservation setup</a></p>
        </c:if>

        <c:if test="${not empty heldLock}">
            <div id="held" class="card card-pad" data-testid="held-panel" style="margin-top:1rem;">
                <strong>Slot held for five minutes.</strong>
                <c:if test="${not empty heldSlot}"><div class="meta"><c:out value="${heldSlot.from}"/> until <c:out value="${heldSlot.to}"/></div></c:if>
                <c:forEach var="sp" items="${spaces}"><c:if test="${sp.space_id == spaceId}">
                    <p class="form-note" data-testid="held-fee"><c:out value="${sp.access_label}"/>. Nothing is charged here.
                        <c:if test="${sp.reservation_fee != '0.00'}">A reservation fee needs <a href="profile.html" target="_blank" rel="noopener">billing details in your profile</a> before you confirm.</c:if></p>
                </c:if></c:forEach>
                <form method="post" action="reservations.html" style="margin-top:.6rem;">
                    <input type="hidden" name="csrfToken" value="${csrfToken}">
                    <input type="hidden" name="action" value="confirm">
                    <input type="hidden" name="lockId" value="${heldLock}">
                    <input type="hidden" name="spaceId" value="${spaceId}">
                    <button class="btn btn-primary" data-testid="confirm-hold">Confirm reservation</button>
                </form>
                <p class="form-note">If you do not confirm, the hold expires on its own.</p>
            </div>
        </c:if>

        <div id="slots" style="margin-top:1rem;">
            <c:choose>
                <c:when test="${not canBook}"><p class="form-note" data-testid="upgrade-note">Reserving needs a reservation account. <a href="profile.html#upgrade">Upgrade in your profile</a>.</p></c:when>
                <c:when test="${empty spaceId}"><p class="empty-state">No reservable spaces.</p></c:when>
                <c:when test="${empty slots}"><p class="empty-state">No upcoming slots are available for this space.</p></c:when>
                <c:otherwise>
                    <c:forEach var="s" items="${slots}">
                        <div class="slot-row"><span class="slot-time"><c:out value="${s.from}"/><small>until <c:out value="${s.to}"/> &middot; ${s.reservation_fee == '0.00' ? 'free reservation' : 'paid reservation'}</small></span>
                            <form method="post" action="reservations.html">
                                <input type="hidden" name="csrfToken" value="${csrfToken}">
                                <input type="hidden" name="action" value="lock">
                                <input type="hidden" name="slotId" value="${s.slot_id}">
                                <input type="hidden" name="spaceId" value="${spaceId}">
                                <button class="btn btn-primary" data-testid="hold-${s.slot_id}">Hold slot</button>
                            </form></div>
                    </c:forEach>
                </c:otherwise>
            </c:choose>
        </div>
    </section>

    <section class="card card-pad">
        <h2>Reservation history</h2>
        <div id="my-reservations" data-testid="my-reservations">
            <c:if test="${empty reservations}"><p class="empty-state">You do not have any reservations yet.</p></c:if>
            <c:forEach var="r" items="${reservations}">
                <div class="reservation-row" id="res-${r.reservation_id}" data-testid="reservation-row" data-reservation-id="${r.reservation_id}">
                    <div><strong><c:out value="${r.facility_name}"/> &middot; <c:out value="${r.space_name}"/></strong>
                        <div class="meta"><c:out value="${r.from}"/> &ndash; <c:out value="${r.to}"/> &middot;
                            <span data-testid="reservation-status"><c:out value="${r.status}"/></span></div></div>
                    <c:if test="${r.status == 'CONFIRMED'}">
                        <div class="reservation-actions">
                            <c:if test="${r.upcoming}">
                                <a class="btn btn-ghost" data-testid="edit-${r.reservation_id}" href="reservations.html?edit=${r.reservation_id}#res-${r.reservation_id}">Edit</a>
                            </c:if>
                            <form method="post" action="reservations.html"
                                  onsubmit="return confirm('Cancel this reservation? Any event you created for it, with its RSVPs and discussion, will be deleted and the time slot will be released.');">
                                <input type="hidden" name="csrfToken" value="${csrfToken}">
                                <input type="hidden" name="action" value="cancel">
                                <input type="hidden" name="reservationId" value="${r.reservation_id}">
                                <button class="btn btn-ghost" data-testid="cancel-${r.reservation_id}">Cancel</button>
                            </form>
                        </div>
                        <c:if test="${r.editing}">
                            <div class="reservation-edit" id="edit-panel-${r.reservation_id}">
                                <form method="get" action="reservations.html" class="controls">
                                    <input type="hidden" name="edit" value="${r.reservation_id}">
                                    <select name="edit_space" data-testid="edit-space-${r.reservation_id}" aria-label="Space">
                                        <c:forEach var="sp" items="${spaces}">
                                            <option value="${sp.space_id}"<c:if test="${sp.space_id == r.edit_space}"> selected</c:if>><c:out value="${sp.space_name}"/> &middot; <c:out value="${sp.facility_name}"/></option>
                                        </c:forEach>
                                    </select>
                                    <input type="date" name="edit_date" value="${r.edit_date}" data-testid="edit-date-${r.reservation_id}" aria-label="Date">
                                    <button class="btn btn-ghost" data-testid="edit-show-${r.reservation_id}">Show open times</button>
                                </form>
                                <form method="post" action="reservations.html" class="controls">
                                    <input type="hidden" name="csrfToken" value="${csrfToken}">
                                    <input type="hidden" name="action" value="update">
                                    <input type="hidden" name="reservationId" value="${r.reservation_id}">
                                    <input type="hidden" name="spaceId" value="${r.edit_space}">
                                    <select name="slotId" data-testid="edit-slot-${r.reservation_id}" aria-label="New time">
                                        <c:if test="${empty r.edit_slots}"><option value="">No open times</option></c:if>
                                        <c:forEach var="s" items="${r.edit_slots}">
                                            <option value="${s.slot_id}"><c:out value="${s.from}"/> &ndash; <c:out value="${s.to}"/></option>
                                        </c:forEach>
                                    </select>
                                    <button class="btn btn-primary" data-testid="edit-save-${r.reservation_id}">Move reservation</button>
                                </form>
                            </div>
                        </c:if>
                    </c:if>
                </div>
            </c:forEach>
        </div>
    </section>
</main>

<footer class="site-footer"><div class="inner"><p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p></div></footer>
</body>
</html>
