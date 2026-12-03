<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- Server-rendered discussions board (DiscussionPageServlet). No scriptlets; all text through c:out. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Discussions | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
    <script src="js/auth.js"></script>
</head>
<body>

<c:set var="active" value="discussions" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page">

    <div class="page-head">
        <h1>Community discussions</h1>
        <p>Browse conversations connected to public events (live from <code>city_recreation</code>).</p>
    </div>

    <div class="guest-banner">
        <span>&#128172;</span>
        <span><strong>Public discussions</strong> &middot; Anyone can read; sign in to post or delete your own comments (FR-10).</span>
    </div>

    <section id="discussion-list" aria-live="polite">
        <c:choose>
            <c:when test="${not empty error}">
                <div class="card card-pad"><p class="err-state"><c:out value="${error}"/></p></div>
            </c:when>
            <c:when test="${empty discussions}">
                <div class="card card-pad"><p class="empty-state">No public discussions yet.</p></div>
            </c:when>
            <c:otherwise>
                <p class="result-meta"><c:out value="${fn:length(discussions)}"/> public discussion(s)</p>
                <div style="display:flex;flex-direction:column;gap:1.1rem;">
                    <c:forEach var="d" items="${discussions}">
                        <article class="card card-pad" data-testid="discussion" data-event-id="${fn:escapeXml(d.event_id)}">
                            <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:.75rem;flex-wrap:wrap;">
                                <div>
                                    <h2 style="font-size:1.18rem;margin-bottom:.25rem;"><c:out value="${d.title}"/></h2>
                                    <p style="color:var(--text-muted);font-size:.92rem;margin-bottom:.35rem;"><c:out value="${d.description}"/></p>
                                    <div style="font-size:.82rem;color:var(--text-faint);">
                                        <c:out value="${d.facility_name}"/> &middot; <c:out value="${d.space_name}"/> &middot; <c:out value="${d.when}"/>
                                    </div>
                                </div>
                                <span class="badge green"><c:out value="${fn:length(d.comments)}"/> comment(s)</span>
                            </div>

                            <details class="discussion-section">
                                <summary class="discussion-toggle">&#128172; View discussion</summary>
                                <div class="comments-container">
                                    <c:choose>
                                        <c:when test="${empty d.comments}">
                                            <p style="font-size:.85rem;color:var(--text-muted);margin:0 0 .5rem 0;">No comments yet. Start the discussion!</p>
                                        </c:when>
                                        <c:otherwise>
                                            <c:forEach var="cm" items="${d.comments}">
                                                <div class="comment-card">
                                                    <div class="comment-meta">
                                                        <span class="comment-author"><c:out value="${cm.author}"/></span>
                                                        <span><c:out value="${cm.when}"/></span>
                                                    </div>
                                                    <div><c:out value="${cm.body}"/></div>
                                                </div>
                                            </c:forEach>
                                        </c:otherwise>
                                    </c:choose>
                                    <div style="font-size:.82rem;color:var(--text-muted);margin-top:.5rem;">
                                        <c:choose>
                                            <c:when test="${empty viewer}">
                                                <a href="login.html?next=discussions">Sign in</a> to post a comment.
                                            </c:when>
                                            <c:otherwise>
                                                <a href="events?open=${fn:escapeXml(d.event_id)}#event-card-${fn:escapeXml(d.event_id)}">Post or delete your comments on the Events page</a>.
                                            </c:otherwise>
                                        </c:choose>
                                    </div>
                                </div>
                            </details>
                        </article>
                    </c:forEach>
                </div>
            </c:otherwise>
        </c:choose>
    </section>

</main>

<footer class="site-footer">
    <div class="inner">
        <p>Public event discussions &middot; <a href="events">Go to Events &amp; RSVPs</a></p>
        <p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p>
    </div>
</footer>

</body>
</html>
