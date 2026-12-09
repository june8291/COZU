package com.cozu.servlet;

import java.io.IOException;
import java.sql.SQLException;

import com.cozu.UserDAO;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebFilter(urlPatterns = {"/administrator.html"})
public class AdministratorPageFilter implements Filter {
    private final UserDAO userDAO = new UserDAO();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        var session = httpRequest.getSession(false);
        Object user = session == null ? null : session.getAttribute("user");
        if (user instanceof String account && !account.isBlank()) {
            try {
                if (userDAO.isAdministrator(account)) {
                    session.setAttribute("role", "admin");
                    chain.doFilter(request, response);
                    return;
                }
                session.setAttribute("role", "user");
            } catch (SQLException e) {
                httpRequest.getServletContext().log("Could not verify administrator access.", e);
                httpResponse.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        "Administrator permissions could not be checked.");
                return;
            }
        }
        if (session == null || user == null) {
            httpResponse.sendRedirect("login.html");
        } else {
            httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
    }
}
