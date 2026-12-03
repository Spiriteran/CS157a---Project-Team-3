<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- Admin: system log viewer (FR-32) on team-supplied SQL N-11. Read only. --%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <base href="${pageContext.request.contextPath}/">
    <title>System log | Admin</title>
    <link rel="stylesheet" href="css/app.css">
    <script src="js/auth.js"></script>
</head>
<body>
<c:set var="active" value="admin" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<main class="page">
    <div class="page-head">
        <h1>System log</h1>
        <p>Newest first. <a href="admin.html">Admin console</a> &middot; <a href="admin/locations">Locations</a></p>
    </div>
    <section class="card card-pad" style="margin-bottom:1rem;">
        <form class="controls" method="get" action="admin/log" data-testid="log-filter">
            <input name="prefix" value="${fn:escapeXml(prefix)}" placeholder="action starts with (e.g. CREATE_)" data-testid="log-prefix">
            <input name="user_id" value="${filterUser}" placeholder="user id" inputmode="numeric" size="8" data-testid="log-user">
            <input name="limit" value="${limit}" type="number" min="1" max="500" data-testid="log-limit">
            <button class="btn btn-primary" data-testid="log-apply">Filter</button>
            <a class="btn" href="admin/log">Clear</a>
        </form>
    </section>
    <c:if test="${not empty error}"><div class="card card-pad"><p class="err-state"><c:out value="${error}"/></p></div></c:if>
    <section class="card card-pad">
        <p class="result-meta" data-testid="log-count"><c:out value="${entries.size()}"/> entries</p>
        <div class="table-scroll"><table class="data-table" data-testid="log-table">
            <thead><tr><th>#</th><th>When</th><th>User</th><th>Action</th></tr></thead>
            <tbody>
            <c:forEach var="e" items="${entries}">
                <tr data-testid="log-row">
                    <td><c:out value="${e.log_id}"/></td><td><c:out value="${e.logged_at}"/></td>
                    <td><c:out value="${e.user_email}"/><c:if test="${not empty e.user_id}"> (<c:out value="${e.user_id}"/>)</c:if></td>
                    <td data-testid="log-action"><c:out value="${e.action}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table></div>
    </section>
</main>
</body>
</html>
