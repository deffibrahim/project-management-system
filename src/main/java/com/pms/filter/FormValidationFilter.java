package com.pms.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Map;

/** Re-renders validated forms with their input after a servlet rejects a submission. */
public class FormValidationFilter implements Filter {
    private static final Map<String, String> FORMS = Map.of(
            "/projects/create", "/projects/create", "/projects/update", "/projects/edit",
            "/tasks/create", "/tasks/create", "/tasks/update", "/tasks/edit",
            "/users/create", "/users/create", "/users/update", "/users/edit");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        String path = req.getRequestURI().substring(req.getContextPath().length());
        String form = FORMS.get(path);
        if (!"POST".equals(req.getMethod()) || form == null) {
            chain.doFilter(request, response);
            return;
        }
        ValidationResponse validation = new ValidationResponse(resp);
        chain.doFilter(request, validation);
        if (validation.message != null && !resp.isCommitted()) {
            req.setAttribute("formError", validation.message);
            resp.resetBuffer();
            resp.setStatus(validation.status);
            HttpServletRequest retry = new HttpServletRequestWrapper(req) {
                @Override public String getMethod() { return "GET"; }
                @Override public String getParameter(String name) {
                    if ("id".equals(name) && super.getParameter(name) == null) {
                        String idName = path.startsWith("/tasks/") ? "taskId"
                                : path.startsWith("/projects/") ? "projectId" : "userId";
                        return super.getParameter(idName);
                    }
                    return super.getParameter(name);
                }
            };
            req.getRequestDispatcher(form).forward(retry, resp);
        }
    }

    private static class ValidationResponse extends HttpServletResponseWrapper {
        private String message;
        private int status;
        ValidationResponse(HttpServletResponse response) { super(response); }
        @Override public void sendError(int status, String message) throws IOException {
            if (status == SC_BAD_REQUEST || status == SC_CONFLICT) {
                this.status = status;
                this.message = message == null ? "Please check the form and try again." : message;
            } else {
                super.sendError(status, message);
            }
        }
        @Override public void sendError(int status) throws IOException { sendError(status, null); }
    }
}
