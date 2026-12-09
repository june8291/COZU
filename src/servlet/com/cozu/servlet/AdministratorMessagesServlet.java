package com.cozu.servlet;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

import com.cozu.ContactDAO;
import com.cozu.ContactDAO.AdminMessage;
import com.cozu.SmtpMailer;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/administrator-messages")
public class AdministratorMessagesServlet extends HttpServlet {
    private static final String CSRF_KEY = "administratorMessagesCsrfToken";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@<>]+@[^\\s@<>]+\\.[^\\s@<>]+$");
    private final ContactDAO contactDAO = new ContactDAO();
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
            List<AdminMessage> messages = contactDAO.findAllMessages();
            StringBuilder json = new StringBuilder("{\"csrfToken\":")
                    .append(quote(csrfToken(request)))
                    .append(",\"recipientEmail\":").append(quote(contactDAO.getNotificationEmail()))
                    .append(",\"messages\":[");
            for (int i = 0; i < messages.size(); i++) {
                if (i > 0) json.append(',');
                AdminMessage message = messages.get(i);
                json.append("{\"id\":").append(message.id())
                        .append(",\"name\":").append(quote(message.name()))
                        .append(",\"companyName\":").append(quote(message.companyName()))
                        .append(",\"email\":").append(quote(message.email()))
                        .append(",\"contactNo\":").append(quote(message.contactNo()))
                        .append(",\"mobileNo\":").append(quote(message.mobileNo()))
                        .append(",\"message\":").append(quote(message.message()))
                        .append(",\"createdAt\":").append(quote(message.createdAt()))
                        .append(",\"processed\":").append(message.processed()).append('}');
            }
            writeJson(response, json.append("]}").toString());
        } catch (SQLException e) {
            getServletContext().log("Could not load public messages for administrator.", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!isAdministrator(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        if (!validCsrf(request)) {
            writeResult(response, HttpServletResponse.SC_FORBIDDEN, "invalid-csrf", "Your session expired. Reload this page and try again.");
            return;
        }

        String action = value(request, "action");
        try {
            switch (action) {
                case "save-processed" -> saveProcessed(request, response);
                case "send-selected" -> sendSelected(request, response);
                case "update-email" -> updateEmail(request, response);
                default -> writeResult(response, HttpServletResponse.SC_BAD_REQUEST, "invalid", "Unknown administrator action.");
            }
        } catch (SQLException e) {
            getServletContext().log("Could not update administrator message settings.", e);
            writeResult(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "failed", "The change could not be saved. Check the database setup.");
        }
    }

    private void saveProcessed(HttpServletRequest request, HttpServletResponse response) throws IOException, SQLException {
        String[] rawIds = request.getParameterValues("id");
        String[] states = request.getParameterValues("processed");
        if (rawIds == null || states == null || rawIds.length == 0 || rawIds.length != states.length) {
            writeResult(response, HttpServletResponse.SC_BAD_REQUEST, "invalid", "Select messages and try again.");
            return;
        }
        for (int i = 0; i < rawIds.length; i++) {
            long id = parseId(rawIds[i]);
            if (id <= 0 || !("true".equals(states[i]) || "false".equals(states[i]))
                    || !contactDAO.updateMessageProcessed(id, Boolean.parseBoolean(states[i]))) {
                writeResult(response, HttpServletResponse.SC_BAD_REQUEST, "failed", "A message status could not be updated. Reload and try again.");
                return;
            }
        }
        writeResult(response, HttpServletResponse.SC_OK, "saved", "Message processing status saved.");
    }

    private void sendSelected(HttpServletRequest request, HttpServletResponse response) throws IOException, SQLException {
        List<Long> ids = parseIds(request.getParameterValues("id"));
        if (ids.isEmpty()) {
            writeResult(response, HttpServletResponse.SC_BAD_REQUEST, "none-selected", "Select at least one message to email.");
            return;
        }
        List<AdminMessage> messages = contactDAO.findMessagesByIds(ids);
        if (messages.size() != ids.size()) {
            writeResult(response, HttpServletResponse.SC_BAD_REQUEST, "missing", "Some selected messages are no longer available. Reload the list.");
            return;
        }
        String recipient = contactDAO.getNotificationEmail();
        if (recipient == null || !EMAIL_PATTERN.matcher(recipient).matches()) {
            writeResult(response, HttpServletResponse.SC_BAD_REQUEST, "invalid-recipient", "Set a valid recipient email address in Manage email first.");
            return;
        }

        StringBuilder body = new StringBuilder("Selected COZU public messages\r\n\r\n");
        for (AdminMessage message : messages) {
            body.append("Received: ").append(message.createdAt()).append("\r\n")
                    .append("Company: ").append(message.companyName()).append("\r\n")
                    .append("Customer: ").append(message.name()).append("\r\n")
                    .append("Email: ").append(message.email()).append("\r\n")
                    .append("Contact: ").append(message.contactNo()).append("\r\n")
                    .append("Mobile: ").append(message.mobileNo()).append("\r\n\r\n")
                    .append("Message:\r\n").append(message.message()).append("\r\n\r\n")
                    .append("--------------------------------------------------\r\n\r\n");
        }
        try {
            mailer.sendAdminContactMessages(recipient, body.toString());
            writeResult(response, HttpServletResponse.SC_OK, "sent", "Selected messages were emailed to " + recipient + ".");
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            getServletContext().log("Could not send selected public messages.", e);
            writeResult(response, HttpServletResponse.SC_BAD_GATEWAY, "email-failed", "The email could not be sent. Check Gmail SMTP configuration and try again.");
        }
    }

    private void updateEmail(HttpServletRequest request, HttpServletResponse response) throws IOException, SQLException {
        String email = value(request, "recipientEmail");
        if (email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {
            writeResult(response, HttpServletResponse.SC_BAD_REQUEST, "invalid-email", "Enter a valid email address.");
            return;
        }
        if (!contactDAO.updateNotificationEmail(email)) {
            writeResult(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "failed", "The recipient email could not be saved.");
            return;
        }
        writeResult(response, HttpServletResponse.SC_OK, "email-saved", "Recipient email saved.");
    }

    private List<Long> parseIds(String[] values) {
        List<Long> ids = new ArrayList<>();
        if (values == null) return ids;
        for (String value : values) {
            long id = parseId(value);
            if (id > 0 && !ids.contains(id)) ids.add(id);
        }
        return ids;
    }

    private long parseId(String value) {
        try {
            return value == null ? 0 : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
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

    private void writeResult(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        writeJson(response, "{\"status\":" + quote(code) + ",\"message\":" + quote(message) + "}");
    }

    private void writeJson(HttpServletResponse response, String json) throws IOException {
        response.getWriter().write(json);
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
