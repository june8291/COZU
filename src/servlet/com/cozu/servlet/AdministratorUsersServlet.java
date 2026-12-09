package com.cozu.servlet;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

import com.cozu.UserDAO;
import com.cozu.UserDAO.ManagedUser;
import com.cozu.SmtpMailer;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/administrator-users")
public class AdministratorUsersServlet extends HttpServlet {
    private static final String CSRF_KEY = "administratorUsersCsrfToken";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final UserDAO userDAO = new UserDAO();
    private final SmtpMailer mailer = new SmtpMailer();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!isAdministrator(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        try {
            List<ManagedUser> users = userDAO.findAllUsers();
            StringBuilder json = new StringBuilder("{\"csrfToken\":")
                    .append(quote(csrfToken(request))).append(",\"users\":[");
            for (int i = 0; i < users.size(); i++) {
                if (i > 0) json.append(',');
                ManagedUser user = users.get(i);
                json.append("{\"id\":").append(user.id())
                        .append(",\"fullName\":").append(quote(user.fullName()))
                        .append(",\"email\":").append(quote(user.email()))
                        .append(",\"administrator\":").append(user.administrator()).append('}');
            }
            response.getWriter().write(json.append("]}").toString());
        } catch (SQLException e) {
            getServletContext().log("Could not load users for administrator.", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!isAdministrator(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!validCsrf(request)) {
            response.sendRedirect("administrator.html?tab=users&userStatus=invalid");
            return;
        }
        String action = value(request, "action");
        long id = parseId(request.getParameter("id"));
        try {
            boolean success;
            String result;
            if (action.equals("update")) {
                String fullName = value(request, "fullName");
                String email = value(request, "email");
                if (id <= 0 || fullName.isBlank() || fullName.length() > 150
                        || email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {
                    response.sendRedirect("administrator.html?tab=users&userStatus=invalid");
                    return;
                }
                success = userDAO.updateUser(id, fullName, email);
                result = "saved";
            } else if (action.equals("delete")) {
                if (id <= 0) {
                    response.sendRedirect("administrator.html?tab=users&userStatus=invalid");
                    return;
                }
                success = userDAO.deleteUser(id);
                result = "deleted";
            } else if (action.equals("reset-password")) {
                if (id <= 0) {
                    response.sendRedirect("administrator.html?tab=users&userStatus=invalid");
                    return;
                }
                String recipient = userDAO.findEmailById(id);
                if (recipient == null) {
                    response.sendRedirect("administrator.html?tab=users&userStatus=invalid");
                    return;
                }
                String temporaryPassword = PasswordResetSupport.newTemporaryPassword();
                try {
                    mailer.sendPasswordReset(recipient, temporaryPassword);
                } catch (IOException e) {
                    getServletContext().log("Could not send the user password reset email.", e);
                    response.sendRedirect("administrator.html?tab=users&userStatus=email-failed");
                    return;
                }
                success = userDAO.setTemporaryPasswordById(id, PasswordResetSupport.hash(temporaryPassword));
                result = "password-sent";
            } else {
                response.sendRedirect("administrator.html?tab=users&userStatus=invalid");
                return;
            }
            response.sendRedirect(success
                    ? "administrator.html?tab=users&userStatus=" + result
                    : "administrator.html?tab=users&userStatus=protected");
        } catch (SQLException e) {
            getServletContext().log("Could not update administrator-managed user.", e);
            response.sendRedirect("administrator.html?tab=users&userStatus=failed");
        }
    }

    private boolean isAdministrator(HttpServletRequest request) {
        return request.getSession(false) != null
                && "admin".equals(request.getSession(false).getAttribute("role"));
    }

    private String csrfToken(HttpServletRequest request) {
        Object existing = request.getSession().getAttribute(CSRF_KEY);
        if (existing instanceof String value) return value;
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        request.getSession().setAttribute(CSRF_KEY, token);
        return token;
    }

    private boolean validCsrf(HttpServletRequest request) {
        if (request.getSession(false) == null) return false;
        Object expected = request.getSession(false).getAttribute(CSRF_KEY);
        String supplied = request.getParameter("csrfToken");
        return expected instanceof String token && supplied != null
                && MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
    }

    private String value(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value.trim();
    }

    private long parseId(String value) {
        try {
            return value == null ? 0 : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String quote(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> {
                    if (c < 0x20) result.append(String.format("\\u%04x", (int) c));
                    else result.append(c);
                }
            }
        }
        return result.append('"').toString();
    }
}
