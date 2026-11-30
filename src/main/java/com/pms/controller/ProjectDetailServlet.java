package com.pms.controller;

import com.pms.dao.*;
import com.pms.model.*;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;

@WebServlet("/projects/view")
public class ProjectDetailServlet extends BaseServlet {
    @Override protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = getLoggedInUser(req);
        if (user == null) { resp.sendRedirect(req.getContextPath() + "/index.html"); return; }
        int id;
        try { id = Integer.parseInt(req.getParameter("id")); if (id <= 0) throw new NumberFormatException(); }
        catch (NumberFormatException exception) { resp.sendError(400, "A valid project is required."); return; }
        Project project = new ProjectDAO().getProjectById(id);
        if (project == null) { resp.sendError(404, "Project not found."); return; }
        boolean member = "TEAM_MEMBER".equals(user.getRole());
        boolean manage = "ADMIN".equals(user.getRole())
                || ("PROJECT_MANAGER".equals(user.getRole()) && project.getManagerId() == user.getUserId());
        if (!member && !manage) { resp.sendError(403); return; }
        List<Task> tasks = new TaskDAO().getTasksByProjectId(id);
        if (member) tasks.removeIf(task -> task.getAssigneeId() != user.getUserId());
        Map<Integer, String> assignees = new HashMap<>();
        UserDAO users = new UserDAO();
        for (Task task : tasks) {
            if (task.getAssigneeId() > 0 && !assignees.containsKey(task.getAssigneeId())) {
                User assignee = users.getUserById(task.getAssigneeId());
                assignees.put(task.getAssigneeId(), assignee == null ? "Unassigned" : assignee.getName());
            }
        }
        req.setAttribute("project", project);
        req.setAttribute("projectManager", project.getManagerId() > 0 ? users.getUserById(project.getManagerId()) : null);
        req.setAttribute("tasks", tasks);
        req.setAttribute("projectAssignees", assignees);
        req.setAttribute("projectSummary", new WorkspaceSummary(tasks));
        req.setAttribute("canManageProject", manage);
        req.getRequestDispatcher("/dashboard/project-detail.jsp").forward(req, resp);
    }
}
