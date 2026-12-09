package com.cozu.servlet;

import java.io.IOException;
import java.sql.SQLException;

import com.cozu.UserDAO;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/auth-status")
public class AuthStatusServlet extends HttpServlet {
    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        var session = request.getSession(false);
        Object account = session == null ? null : session.getAttribute("user");
        boolean authenticated = account instanceof String;
        boolean administrator = false;
        boolean mustChangePassword = false;
        if (authenticated) {
            try {
                administrator = userDAO.isAdministrator((String) account);
                mustChangePassword = userDAO.mustChangePassword((String) account);
                session.setAttribute("role", administrator ? "admin" : "user");
                session.setAttribute("mustChangePassword", mustChangePassword);
            } catch (SQLException e) {
                getServletContext().log("Could not refresh account permissions.", e);
            }
        }
        response.setContentType("text/plain; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write(!authenticated ? "anonymous"
                : mustChangePassword ? "password-change-required"
                : administrator ? "administrator" : "authenticated");
    }
}
