package com.cozu.servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.regex.Pattern;

import com.cozu.ContactDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/contact-settings")
public class ContactSettingsServlet extends HttpServlet {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final ContactDAO contactDAO = new ContactDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setContentType("text/html; charset=UTF-8");
        StringBuilder html = pageStart();
        if (!isSignedIn(request)) {
            html.append("<h1>Sign in required</h1><p>Sign in to update the contact notification email.</p>")
                .append("<p><a href='login.html'>Go to login</a></p>");
        } else {
            try {
                String recipient = escape(contactDAO.getNotificationEmail());
                html.append("<h1>Contact notification settings</h1>")
                    .append("<p>New contact messages will be sent to this address.</p>")
                    .append(statusMessage(request.getParameter("status")))
                    .append("<form method='post' action='contact-settings'>")
                    .append("<label for='email'>Notification email</label>")
                    .append("<input id='email' name='email' type='email' required maxlength='254' value='")
                    .append(recipient).append("'><button type='submit'>Save email</button></form>");
            } catch (SQLException e) {
                e.printStackTrace();
                html.append("<p class='error'>Could not load settings. Check the database setup.</p>");
            }
        }
        html.append("<p><a href='contact.html'>Back to contact page</a></p></main></body></html>");
        response.getWriter().write(html.toString());
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if (!isSignedIn(request)) {
            response.sendRedirect("login.html?error=1");
            return;
        }

        String email = request.getParameter("email");
        if (email == null || email.length() > 254 || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            response.sendRedirect("contact-settings?status=invalid");
            return;
        }
        response.sendRedirect(contactDAO.updateNotificationEmail(email.trim())
                ? "contact-settings?status=saved" : "contact-settings?status=failed");
    }

    private StringBuilder pageStart() {
        return new StringBuilder("<!doctype html><html lang='en'><head><meta charset='utf-8'>")
            .append("<meta name='viewport' content='width=device-width, initial-scale=1'>")
            .append("<title>Contact settings | COZU</title><style>")
            .append("body{font:16px Segoe UI,Arial,sans-serif;max-width:560px;margin:4rem auto;padding:0 1rem;color:#1d2733}")
            .append("label,input,button{display:block;width:100%;box-sizing:border-box;margin:.5rem 0 1rem;padding:.7rem}")
            .append("button{cursor:pointer;background:#1f6f78;color:white;border:0;border-radius:5px}")
            .append(".error{color:#b3261e}</style></head><body><main>");
    }

    private boolean isSignedIn(HttpServletRequest request) {
        return request.getSession(false) != null
                && request.getSession(false).getAttribute("user") != null;
    }

    private String statusMessage(String status) {
        if ("saved".equals(status)) return "<p role='status'>Notification email updated.</p>";
        if ("invalid".equals(status)) return "<p class='error' role='alert'>Enter a valid email address.</p>";
        if ("failed".equals(status)) return "<p class='error' role='alert'>Could not update the setting. Check the database setup.</p>";
        return "";
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("'", "&#39;")
                .replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
