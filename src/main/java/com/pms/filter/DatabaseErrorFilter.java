package com.pms.filter;

import com.pms.dao.DataAccessException;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.sql.SQLException;
import java.util.UUID;
import java.util.logging.Logger;

/** Registered first in web.xml so failures from every application filter are handled. */
public class DatabaseErrorFilter implements Filter {
    private static final Logger LOG = Logger.getLogger(DatabaseErrorFilter.class.getName());

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        try {
            chain.doFilter(request, response);
        } catch (DataAccessException ex) {
            unavailable((HttpServletRequest) request, (HttpServletResponse) response, ex);
        } catch (ServletException ex) {
            Throwable cause = ex.getRootCause();
            while (cause != null && !(cause instanceof DataAccessException) && cause.getCause() != cause) {
                cause = cause.getCause();
            }
            if (cause instanceof DataAccessException) {
                unavailable((HttpServletRequest) request, (HttpServletResponse) response, (DataAccessException) cause);
            } else {
                throw ex;
            }
        }
    }

    private void unavailable(HttpServletRequest request, HttpServletResponse response, DataAccessException ex) throws IOException {
        String reference = UUID.randomUUID().toString();
        SQLException cause = (SQLException) ex.getCause();
        // SQL exception messages can contain credentials, SQL text or submitted data.
        LOG.severe("Database failure reference=" + reference + " sqlState="
                + cause.getSQLState() + " vendorCode=" + cause.getErrorCode()
                + " operation=" + ex.getStackTrace()[0] + " causes=" + causeTypes(cause));
        if (response.isCommitted()) {
            throw ex;
        }
        response.resetBuffer();
        response.setHeader("Cache-Control", "no-store");
        request.setAttribute("errorReference", reference);
        response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "The database operation could not be completed. Reference: " + reference);
    }

    private String causeTypes(Throwable cause) {
        StringBuilder types = new StringBuilder();
        for (int i = 0; cause != null && i < 10; i++, cause = cause.getCause()) {
            if (i > 0) types.append(" -> ");
            types.append(cause.getClass().getSimpleName());
        }
        return types.toString();
    }
}
