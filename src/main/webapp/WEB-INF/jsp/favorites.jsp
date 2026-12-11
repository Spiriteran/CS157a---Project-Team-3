<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- Server-rendered favorites (FavoritesPageServlet, FR-13). No scriptlets; all text through c:out. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Saved Favorites | City Recreational Spaces Navigator</title>
    <link rel="stylesheet" href="css/app.css">
</head>
<body>

<%@ include file="/WEB-INF/jspf/header.jspf" %>

<main class="page">
    <div class="page-head">
        <h1>Your Favorite Spaces</h1>
        <p>Quick access to your bookmarked courts, fields, and recreational areas (FR-13).</p>
    </div>

    <div id="favs-container">
        <c:choose>
            <c:when test="${not empty error}">
                <div class="card card-pad"><p class="err-state"><c:out value="${error}"/></p></div>
            </c:when>
            <c:when test="${empty favorites}">
                <div class="card card-pad" style="text-align:center;padding:2.5rem 1rem;">
                    <span style="font-size:2.2rem;display:block;margin-bottom:.5rem;">&#11088;</span>
                    <h3 style="margin-bottom:.4rem;">No favorite spaces saved yet</h3>
                    <p style="color:var(--text-muted);margin-bottom:1.2rem;">
                        Browse courts, fields, and parks in the catalog and click the favorite button to save them here.
                    </p>
                    <a class="btn btn-primary" href="explore.html">Explore Spaces</a>
                </div>
            </c:when>
            <c:otherwise>
                <p class="result-meta"><c:out value="${fn:length(favorites)}"/> saved space(s)</p>
                <div class="card-grid">
                    <c:forEach var="f" items="${favorites}">
                        <div class="card space-card" id="fav-card-${f.space_id}" data-testid="fav-card">
                            <div style="display:flex;justify-content:space-between;align-items:flex-start;margin-bottom:.3rem;">
                                <span class="badge ${f.pay_to_play ? 'amber' : (f.reservable ? 'slate' : 'green')}"><c:out value="${f.category}"/></span>
                                <form method="post" action="favorites.html">
                                    <input type="hidden" name="csrfToken" value="${csrfToken}">
                                    <input type="hidden" name="action" value="remove">
                                    <input type="hidden" name="space_id" value="${f.space_id}">
                                    <button type="submit" class="fav-btn is-fav" data-testid="fav-remove-${f.space_id}"
                                            title="Remove from favorites">&#10084; Saved</button>
                                </form>
                            </div>
                            <h3><c:out value="${f.space_name}"/></h3>
                            <div class="space-meta"><c:out value="${f.space_type}"/> &middot; <c:out value="${f.facility_name}"/> &middot; <c:out value="${f.city_name}"/></div>
                            <c:if test="${not empty f.description}"><p class="card-copy"><c:out value="${f.description}"/></p></c:if>
                            <div class="space-meta" data-testid="fav-open-${f.space_id}">${f.is_available ? 'Open times available' : 'No open booking times'}</div>
                            <div class="space-foot" style="margin-top:1rem;">
                                <span class="price"><c:out value="${f.access_label}"/></span>
                                <a class="btn btn-ghost" href="availability.html?space_id=${f.space_id}">Availability</a>
                            </div>
                        </div>
                    </c:forEach>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</main>

<footer class="site-footer">
    <div class="inner">
        <p style="color:var(--text-faint);">&copy; 2026 City Recreational Spaces Navigator &middot; Team 3, CS157A</p>
    </div>
</footer>
</body>
</html>
