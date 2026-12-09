package com.cozu.servlet;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Base64;

import com.cozu.UserDAO;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.mindrot.jbcrypt.BCrypt;

@WebServlet("/change-password")
public class ChangePasswordServlet extends HttpServlet {
    private static final String CSRF_KEY = "changePasswordCsrfToken";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String email = signedInEmail(request);
        if (email == null) {
            response.sendRedirect("login.html");
            return;
        }
        try {
            if (!userDAO.mustChangePassword(email)) {
                response.sendRedirect("index.html");
                return;
            }
        } catch (SQLException e) {
            getServletContext().log("Could not verify password change requirement.", e);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }

        String token = csrfToken(request);
        response.setContentType("text/html; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        String error = switch (request.getParameter("error") == null ? "" : request.getParameter("error")) {
            case "mismatch" -> "The passwords do not match.";
            case "length" -> "Choose a password that is 8 to 72 UTF-8 bytes long.";
            case "failed" -> "The password could not be changed. Please try again.";
            default -> "";
        };
        response.getWriter().write("<!doctype html><html lang='en'><head><meta charset='UTF-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1'>"
                + "<title>Change password | COZU</title><link rel='stylesheet' href='css/styles.css'>"
                + "</head><body><main class='auth-container'><section class='auth-card'>"
                + "<h1>Change your password</h1><p>Your temporary password must be replaced before you continue.</p>"
                + (error.isEmpty() ? "" : "<p class='error' role='alert'>" + error + "</p>")
                + "<form method='post' action='change-password'><input type='hidden' name='csrfToken' value='"
                + token + "'><label for='newPassword'>New password</label>"
                + "<input id='newPassword' name='newPassword' type='password' minlength='8' maxlength='72' required autocomplete='new-password'>"
                + "<label for='confirmPassword'>Confirm new password</label>"
                + "<input id='confirmPassword' name='confirmPassword' type='password' minlength='8' maxlength='72' required autocomplete='new-password'>"
                + "<button class='button' type='submit'>Save new password</button></form>"
                + "<p><a href='logout'>Log out</a></p></section></main></body></html>");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String email = signedInEmail(request);
        if (email == null) {
            response.sendRedirect("login.html");
            return;
        }
        if (!validCsrf(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String password = request.getParameter("newPassword");
        String confirmation = request.getParameter("confirmPassword");
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            response.sendRedirect("change-password?error=length");
            return;
        }
        if (!password.equals(confirmation)) {
            response.sendRedirect("change-password?error=mismatch");
            return;
        }
        try {
            if (!userDAO.mustChangePassword(email)
                    || !userDAO.changePassword(email, BCrypt.hashpw(password, BCrypt.gensalt(12)))) {
                response.sendRedirect("change-password?error=failed");
                return;
            }
            request.getSession(false).invalidate();
            response.sendRedirect("login.html?passwordChanged=1");
        } catch (SQLException e) {
            getServletContext().log("Could not change account password.", e);
            response.sendRedirect("change-password?error=failed");
        }
    }

    private String signedInEmail(HttpServletRequest request) {
        Object user = request.getSession(false) == null
                ? null : request.getSession(false).getAttribute("user");
        return user instanceof String email && !email.isBlank() ? email : null;
    }

    private String csrfToken(HttpServletRequest request) {
        Object existing = request.getSession().getAttribute(CSRF_KEY);
        if (existing instanceof String token) return token;
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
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
}
