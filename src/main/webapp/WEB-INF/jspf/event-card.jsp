<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- One event card (included by events.jsp with request attribute "e"). Same markup and test ids as the
     old events.html cards; RSVP and comments are plain form POSTs to /events with the CSRF token. --%>
<c:set var="eid" value="${e.event_id}"/>
<article class="card event-card" id="event-card-${eid}" data-testid="event-card" data-event-id="${eid}">
    <div class="event-when">
        <span class="mon"><c:out value="${e.mon}"/></span>
        <span class="day"><c:out value="${e.day}"/></span>
    </div>
    <div class="event-body">
        <h3><c:out value="${e.title}"/>
            <c:if test="${e.visibility == 'PRIVATE'}"><span class="badge slate" data-testid="private-badge">Private</span></c:if>
        </h3>
        <p><c:out value="${e.description}"/></p>
        <c:if test="${not empty e.facility_name}">
            <div class="where">
                <c:out value="${e.facility_name}"/> &middot; <c:out value="${e.space_name}"/>
                &middot; <c:out value="${e.from}"/> &ndash; <c:out value="${e.to}"/>
            </div>
        </c:if>

        <%-- FR-9: RSVP attendance bar --%>
        <div class="rsvp-bar" id="rsvp-bar-${eid}">
            <div class="rsvp-stats" id="rsvp-stats-${eid}"><c:out value="${e.going}"/> going &middot; <c:out value="${e.maybe}"/> maybe</div>
            <div class="rsvp-actions" id="rsvp-actions-${eid}">
                <c:choose>
                    <c:when test="${empty viewer}">
                        <span style="font-size:.8rem;color:var(--text-faint);"><a href="login.html?next=events">Sign in</a> to RSVP</span>
                    </c:when>
                    <c:otherwise>
                        <c:set var="cur" value="${e.my_status}"/>
                        <form method="post" action="events" style="display:contents;">
                            <input type="hidden" name="csrfToken" value="${csrfToken}">
                            <input type="hidden" name="action" value="rsvp">
                            <input type="hidden" name="event_id" value="${eid}">
                            <button class="rsvp-btn ${cur == 'GOING' ? 'active-going' : ''}" name="status" value="GOING" data-testid="rsvp-going-${eid}">Going</button>
                            <button class="rsvp-btn ${cur == 'MAYBE' ? 'active-maybe' : ''}" name="status" value="MAYBE" data-testid="rsvp-maybe-${eid}">Maybe</button>
                            <button class="rsvp-btn ${cur == 'DECLINED' ? 'active-maybe' : ''}" name="status" value="DECLINED" data-testid="rsvp-declined-${eid}">Not going</button>
                            <c:if test="${not empty cur}">
                                <button class="rsvp-btn" name="status" value="NONE" data-testid="rsvp-leave-${eid}" style="color:var(--text-faint);">Leave</button>
                            </c:if>
                        </form>
                        <span class="meta" data-testid="rsvp-mine-${eid}"><c:if test="${not empty cur}">You: <c:out value="${cur}"/></c:if></span>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>

        <%-- FR-10: Discussion & Comments --%>
        <details class="discussion-section"<c:if test="${openEvent == eid}"> open</c:if>>
            <summary class="discussion-toggle" data-testid="comments-toggle-${eid}">
                <span>&#128172;</span> <span id="comments-toggle-label-${eid}">Discussion (<c:out value="${fn:length(e.comments)}"/>)</span>
            </summary>
            <div id="comments-drawer-${eid}" class="comments-container">
                <div id="comments-list-${eid}">
                    <c:choose>
                        <c:when test="${empty e.comments}">
                            <p style="font-size:.85rem;color:var(--text-muted);margin:0 0 .5rem 0;">No comments yet. Start the discussion!</p>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="cm" items="${e.comments}">
                                <div class="comment-card" id="comment-${cm.comment_id}" data-testid="comment">
                                    <div class="comment-meta">
                                        <span class="comment-author"><c:out value="${cm.author}"/></span>
                                        <span>
                                            <c:out value="${cm.when}"/>
                                            <c:if test="${cm.mine}">
                                                &middot;
                                                <form method="post" action="events" style="display:inline;" onsubmit="return confirm('Delete this comment?');">
                                                    <input type="hidden" name="csrfToken" value="${csrfToken}">
                                                    <input type="hidden" name="action" value="delete-comment">
                                                    <input type="hidden" name="event_id" value="${eid}">
                                                    <input type="hidden" name="comment_id" value="${cm.comment_id}">
                                                    <button class="comment-delete-btn" data-testid="comment-delete-${cm.comment_id}">Delete</button>
                                                </form>
                                            </c:if>
                                        </span>
                                    </div>
                                    <div><c:out value="${cm.body}"/></div>
                                </div>
                            </c:forEach>
                        </c:otherwise>
                    </c:choose>
                </div>
                <div id="comment-form-host-${eid}">
                    <c:choose>
                        <c:when test="${empty viewer}">
                            <div style="font-size:.82rem;color:var(--text-muted);margin-top:.5rem;">
                                <a href="login.html?next=events">Sign in</a> to post a comment in this thread.
                            </div>
                        </c:when>
                        <c:otherwise>
                            <form class="comment-form" method="post" action="events">
                                <input type="hidden" name="csrfToken" value="${csrfToken}">
                                <input type="hidden" name="action" value="comment">
                                <input type="hidden" name="event_id" value="${eid}">
                                <input type="text" name="body" id="comment-input-${eid}" data-testid="comment-input-${eid}" placeholder="Add a comment to this event..." required autocomplete="off" maxlength="2000">
                                <button type="submit" class="btn btn-primary" data-testid="comment-post-${eid}" style="padding:.45rem .8rem;font-size:.84rem;">Post</button>
                            </form>
                        </c:otherwise>
                    </c:choose>
                </div>
            </div>
        </details>
    </div>
</article>
