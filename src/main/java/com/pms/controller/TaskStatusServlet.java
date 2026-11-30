package com.pms.controller;

import com.pms.dao.TaskDAO;
import com.pms.model.Task;
import com.pms.model.User;
import com.pms.util.TaskAccess;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Set;

/** Small, authorized status-only update used by the board and task details. */
@WebServlet("/tasks/status")
public class TaskStatusServlet extends BaseServlet {
    private final TaskDAO tasks = new TaskDAO();
    private static final Set<String> STATUSES = Set.of("PENDING", "IN_PROGRESS", "COMPLETED");

    @Override protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!validateCsrf(req)) { denyCsrf(resp); return; }
        User user = getLoggedInUser(req);
        if (user == null) { resp.sendError(401, "Please sign in again."); return; }
        int id;
        try {
            id = Integer.parseInt(req.getParameter("taskId"));
            if (id < 1) throw new NumberFormatException();
        } catch (NumberFormatException exception) {
            resp.sendError(400, "A valid task is required."); return;
        }
        Task task = tasks.getTaskById(id);
        if (task == null) { resp.sendError(404, "Task not found."); return; }
        if (!TaskAccess.canAccess(user, task)) { resp.sendError(403, "You cannot update this task."); return; }
        String status = req.getParameter("status");
        if (status == null || !STATUSES.contains(status)) {
            resp.sendError(400, "Choose Pending, In progress or Completed."); return;
        }
        if (!tasks.updateStatus(id, status, user)) {
            resp.sendError(409, "The task changed or is no longer assigned to you. Refresh and try again."); return;
        }
        req.getSession().setAttribute("flashMessage", "Task #" + id + " status updated.");
        String target = "DETAIL".equals(req.getParameter("returnTo")) ? "/tasks/view?id=" + id : "/kanban";
        resp.sendRedirect(req.getContextPath() + target);
    }
}
