package com.cozu.servlet;

import java.io.IOException;
import java.sql.SQLException;

import com.cozu.UserDAO;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebFilter(urlPatterns = "/*")
public class PasswordChangeFilter implements Filter {
    private final UserDAO userDAO = new UserDAO();

    @Override
    public void doFilter(jakarta.servlet.ServletRequest request, jakarta.servlet.ServletResponse response,
                         FilterChain chain) throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        var session = httpRequest.getSession(false);
        Object user = session == null ? null : session.getAttribute("user");
        if (!(user instanceof String email)) {
            chain.doFilter(request, response);
            return;
        }

        String path = httpRequest.getRequestURI().substring(httpRequest.getContextPath().length());
        if (isAllowedWhileChangingPassword(path)) {
            chain.doFilter(request, response);
            return;
        }
        try {
            boolean required = userDAO.mustChangePassword(email);
            session.setAttribute("mustChangePassword", required);
            if (!required) {
                chain.doFilter(request, response);
            } else if ("GET".equalsIgnoreCase(httpRequest.getMethod())
                    || "HEAD".equalsIgnoreCase(httpRequest.getMethod())) {
                httpResponse.sendRedirect("change-password");
            } else {
                httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN,
                        "Change your temporary password before continuing.");
            }
        } catch (SQLException e) {
            httpRequest.getServletContext().log("Could not check forced password change.", e);
            httpResponse.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }

    private boolean isAllowedWhileChangingPassword(String path) {
        return path.equals("/change-password") || path.equals("/logout") || path.equals("/auth-status")
                || path.startsWith("/css/") || path.startsWith("/js/")
                || path.startsWith("/images/") || path.equals("/favicon.ico");
    }
}
