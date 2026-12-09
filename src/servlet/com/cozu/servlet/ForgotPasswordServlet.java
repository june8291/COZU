package com.cozu.servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.regex.Pattern;

import com.cozu.SmtpMailer;
import com.cozu.UserDAO;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/forgot-password")
public class ForgotPasswordServlet extends HttpServlet {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final UserDAO userDAO = new UserDAO();
    private final SmtpMailer mailer = new SmtpMailer();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        String email = request.getParameter("email");
        email = email == null ? "" : email.trim();
        if (email.length() <= 254 && EMAIL_PATTERN.matcher(email).matches()) {
            try {
                if (userDAO.emailExists(email)) {
                    String temporaryPassword = PasswordResetSupport.newTemporaryPassword();
                    mailer.sendPasswordReset(email, temporaryPassword);
                    if (!userDAO.setTemporaryPasswordByEmail(email,
                            PasswordResetSupport.hash(temporaryPassword))) {
                        getServletContext().log("Password reset email was sent but the account was not updated.");
                    }
                }
            } catch (SQLException | IOException | RuntimeException e) {
                getServletContext().log("Could not complete password reset request.", e);
            }
        }
        response.sendRedirect("forgot-password.html?submitted=1");
    }
}
