<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.*,com.pms.model.*,com.pms.util.HtmlUtil,com.pms.util.TaskUi" %>
<%
    Project project = (Project) request.getAttribute("project");
    if (project == null) { response.sendRedirect(request.getContextPath() + "/projects"); return; }
    User currentUser = (User) session.getAttribute("user");
    User manager = (User) request.getAttribute("projectManager");
    List<Task> projectTasks = (List<Task>) request.getAttribute("tasks");
    Map<Integer,String> projectAssignees = (Map<Integer,String>) request.getAttribute("projectAssignees");
    WorkspaceSummary projectSummary = (WorkspaceSummary) request.getAttribute("projectSummary");
    boolean canManage = Boolean.TRUE.equals(request.getAttribute("canManageProject"));
    String ctx = request.getContextPath();
    String activeFeature = "projects";
%>
<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title><%=HtmlUtil.escape(project.getTitle())%> · Project overview</title>
<link rel="stylesheet" href="<%=ctx%>/css/dashboard.css"><link rel="stylesheet" href="<%=ctx%>/css/ui-polish.css"><link rel="stylesheet" href="<%=ctx%>/css/workspace.css"></head>
<body><div class="app-layout"><%@ include file="feature-sidebar.jspf" %>
<main class="main-content"><header class="topbar"><div class="topbar-left"><button type="button" class="sidebar-toggle" id="sidebarToggle" aria-label="Toggle navigation" aria-expanded="false">&#9776;</button><div><h1>Project overview</h1><p>Plan, progress and the work ahead</p></div></div><button type="button" class="theme-toggle" id="themeToggle" aria-label="Switch theme">&#9790;</button></header>
<div class="page-content"><%@ include file="ui-feedback.jspf" %>
<nav class="breadcrumbs" aria-label="Breadcrumb"><a href="<%=ctx%>/projects">Projects</a><span aria-hidden="true">/</span><span><%=HtmlUtil.escape(project.getTitle())%></span></nav>
<section class="project-overview-hero"><div><p class="pulse-eyebrow">PROJECT #<%=project.getProjectId()%> / <%=HtmlUtil.escape(project.getStatus())%></p><h2><%=HtmlUtil.escape(project.getTitle())%></h2><p class="project-overview-description"><%=HtmlUtil.escape(project.getDescription() == null || project.getDescription().isBlank() ? "Add a description to give your team some context." : project.getDescription())%></p>
<div class="project-facts"><div><span>Project manager</span><strong><%=HtmlUtil.escape(manager == null ? "Not assigned" : manager.getName())%></strong></div><div><span>Start date</span><strong><%=project.getStartDate() == null ? "Not set" : project.getStartDate()%></strong></div><div><span>Target date</span><strong><%=project.getEndDate() == null ? "Not set" : project.getEndDate()%></strong></div></div>
<% if (canManage) { %><div class="pulse-actions"><a class="btn btn-primary" href="<%=ctx%>/tasks/create?projectId=<%=project.getProjectId()%>">+ Add task</a><a class="btn btn-secondary" href="<%=ctx%>/projects/edit?id=<%=project.getProjectId()%>">Edit project</a></div><% } %></div>
<div class="pulse-completion"><div class="completion-ring" style="--completion:<%=projectSummary.getCompletionPercent()%>%" role="img" aria-label="<%=projectSummary.getCompleted()%> of <%=projectSummary.getTotal()%> visible tasks completed"><div><strong><%=projectSummary.getCompletionPercent()%><span>%</span></strong><small>complete</small></div></div><p><strong><%=projectSummary.getCompleted()%> of <%=projectSummary.getTotal()%></strong> visible tasks completed</p></div></section>
<% if (!canManage) { %><p class="scope-note">Project information is shared with your team. The progress and tasks below include only work assigned to you.</p><% } %>
<section class="project-stat-row" aria-label="Project task summary"><div><strong><%=projectSummary.getTotal()%></strong><span>Visible tasks</span></div><div><strong><%=projectSummary.getInProgress()%></strong><span>In progress</span></div><div><strong><%=projectSummary.getOverdue()%></strong><span>Overdue</span></div><div><strong><%=projectSummary.getDueSoon()%></strong><span>Due within 3 days</span></div></section>
<section class="project-task-section"><div class="section-heading"><h2>Project tasks</h2><a href="<%=ctx%>/tasks?project=<%=project.getProjectId()%>">Filter and sort tasks &#8599;</a></div>
<% if (projectTasks.isEmpty()) { %><div class="feature-empty"><strong><%=canManage ? "A fresh start for this project" : "No tasks assigned to you here yet"%></strong><p><%=canManage ? "Create the first task to turn your plan into action." : "Your assigned tasks will appear here when your manager adds them."%></p><% if (canManage) { %><a class="feature-button" href="<%=ctx%>/tasks/create?projectId=<%=project.getProjectId()%>">+ Create first task</a><% } %></div>
<% } else { %><div class="project-task-list"><% for (Task task : projectTasks) { %><article class="project-task-row"><div><a class="project-task-title" href="<%=ctx%>/tasks/view?id=<%=task.getTaskId()%>"><%=HtmlUtil.escape(task.getTitle())%></a><p>#<%=task.getTaskId()%> · <%=HtmlUtil.escape(projectAssignees.getOrDefault(task.getAssigneeId(), "Unassigned"))%> · Due <%=task.getDueDate() == null ? "not set" : task.getDueDate()%></p></div><div class="project-task-badges"><span class="badge"><%=HtmlUtil.escape(task.getStatus().replace('_',' '))%></span><%=TaskUi.priorityBadge(task)%><%=TaskUi.overdueBadge(task)%></div><a class="project-task-open" href="<%=ctx%>/tasks/view?id=<%=task.getTaskId()%>" aria-label="Open task <%=task.getTaskId()%>">&#8599;</a></article><% } %></div><% } %>
</section></div></main></div><script src="<%=ctx%>/js/feature-shell.js" defer></script><script src="<%=ctx%>/js/theme-toggle.js" defer></script><script src="<%=ctx%>/js/workspace.js" defer></script></body></html>
