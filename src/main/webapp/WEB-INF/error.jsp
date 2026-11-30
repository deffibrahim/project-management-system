<%@ page contentType="text/html;charset=UTF-8" isErrorPage="true" %>
<%
    Object errorCode = request.getAttribute("jakarta.servlet.error.status_code");
    int code = errorCode instanceof Integer ? (Integer) errorCode : 500;
    String heading, message;
    switch (code) {
        case 400: heading = "Let's check that request"; message = "Some details are missing or invalid. Open your task list and try again."; break;
        case 403: heading = "This page needs different access"; message = "Your account cannot open or change this item. Open your assigned tasks or ask your project manager for help."; break;
        case 404: heading = "We couldn't find that item"; message = "It may have been removed, or the link may be out of date. You can continue from your task list."; break;
        case 409: heading = "This item has changed"; message = "Refresh your task list to see the latest details before trying again."; break;
        case 503: heading = "Your workspace is temporarily unavailable"; message = "We couldn't complete the database operation. Please try again shortly."; break;
        default: heading = "We couldn't complete that request"; message = "Please try again. If the problem continues, ask your administrator for help.";
    }
%>
<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title><%=code%> · Project Management</title><link rel="stylesheet" href="${pageContext.request.contextPath}/css/dashboard.css"><link rel="stylesheet" href="${pageContext.request.contextPath}/css/workspace.css"></head>
<body class="error-page"><main class="error-panel"><a class="error-brand" href="${pageContext.request.contextPath}/tasks">Project Management</a><p class="pulse-eyebrow">REQUEST <%=code%></p><h1><%=heading%></h1><p><%=message%></p><% if (request.getAttribute("errorReference") != null) { %><p class="error-reference">Reference: <%=com.pms.util.HtmlUtil.escape(String.valueOf(request.getAttribute("errorReference")))%></p><% } %><div class="pulse-actions"><a class="btn btn-primary" href="${pageContext.request.contextPath}/tasks">Open task list</a><a class="btn btn-secondary" href="${pageContext.request.contextPath}/index.html">Sign in</a></div></main><script src="${pageContext.request.contextPath}/js/theme-toggle.js" defer></script></body></html>
