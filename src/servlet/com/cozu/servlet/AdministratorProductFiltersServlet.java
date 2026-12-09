package com.cozu.servlet;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

import com.cozu.ProductFilterDAO;
import com.cozu.ProductFilterDAO.Category;
import com.cozu.ProductFilterDAO.Style;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/administrator-product-filters")
public class AdministratorProductFiltersServlet extends HttpServlet {
    private static final String CSRF_KEY = "administratorProductFiltersCsrfToken";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern KEY_PATTERN = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");
    private final ProductFilterDAO filterDAO = new ProductFilterDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!isAdministrator(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        try {
            StringBuilder json = new StringBuilder("{\"csrfToken\":")
                    .append(quote(csrfToken(request))).append(",\"categories\":[");
            List<Category> categories = filterDAO.findAll();
            for (int i = 0; i < categories.size(); i++) {
                if (i > 0) json.append(',');
                Category category = categories.get(i);
                json.append("{\"key\":").append(quote(category.key()))
                        .append(",\"name\":").append(quote(category.name())).append(",\"styles\":[");
                for (int j = 0; j < category.styles().size(); j++) {
                    if (j > 0) json.append(',');
                    Style style = category.styles().get(j);
                    json.append("{\"key\":").append(quote(style.key()))
                            .append(",\"name\":").append(quote(style.name())).append('}');
                }
                json.append("]}");
            }
            response.getWriter().write(json.append("]}").toString());
        } catch (SQLException e) {
            getServletContext().log("Could not load administrator product filter levels.", e);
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
            result(response, HttpServletResponse.SC_FORBIDDEN, "Your session expired. Reload and try again.");
            return;
        }

        String action = value(request, "action");
        String name = value(request, "name");
        String categoryKey = value(request, "categoryKey");
        String styleKey = value(request, "styleKey");
        try {
            boolean changed;
            switch (action) {
                case "create-category" -> {
                    if (!validName(name)) { result(response, HttpServletResponse.SC_BAD_REQUEST, "Enter a category name up to 100 characters."); return; }
                    changed = filterDAO.createCategory(name);
                }
                case "update-category" -> {
                    if (!validKey(categoryKey) || !validName(name)) { result(response, HttpServletResponse.SC_BAD_REQUEST, "Check the category name and try again."); return; }
                    changed = filterDAO.updateCategory(categoryKey, name);
                }
                case "delete-category" -> {
                    if (!validKey(categoryKey)) { result(response, HttpServletResponse.SC_BAD_REQUEST, "Select a valid category."); return; }
                    if (filterDAO.categoryUsed(categoryKey)) { result(response, HttpServletResponse.SC_CONFLICT, "This category still has products. Move or remove those products before deleting it."); return; }
                    changed = filterDAO.deleteCategory(categoryKey);
                }
                case "create-style" -> {
                    if (!validKey(categoryKey) || !validName(name)) { result(response, HttpServletResponse.SC_BAD_REQUEST, "Choose a category and enter a style name up to 100 characters."); return; }
                    changed = filterDAO.createStyle(categoryKey, name);
                }
                case "update-style" -> {
                    if (!validKey(categoryKey) || !validKey(styleKey) || !validName(name)) { result(response, HttpServletResponse.SC_BAD_REQUEST, "Check the style name and try again."); return; }
                    changed = filterDAO.updateStyle(categoryKey, styleKey, name);
                }
                case "delete-style" -> {
                    if (!validKey(categoryKey) || !validKey(styleKey)) { result(response, HttpServletResponse.SC_BAD_REQUEST, "Select a valid category and style."); return; }
                    if (filterDAO.styleUsed(categoryKey, styleKey)) { result(response, HttpServletResponse.SC_CONFLICT, "This style still has products. Change those products before deleting it."); return; }
                    changed = filterDAO.deleteStyle(categoryKey, styleKey);
                }
                default -> { result(response, HttpServletResponse.SC_BAD_REQUEST, "Unknown filter management action."); return; }
            }
            result(response, changed ? HttpServletResponse.SC_OK : HttpServletResponse.SC_NOT_FOUND,
                    changed ? "Product filter level saved." : "The selected filter level no longer exists.");
        } catch (SQLException e) {
            getServletContext().log("Could not update administrator product filter levels.", e);
            result(response, HttpServletResponse.SC_CONFLICT, "The name may already be in use, or the database change could not be saved.");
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

    private boolean validName(String name) { return !name.isBlank() && name.length() <= 100; }
    private boolean validKey(String key) { return KEY_PATTERN.matcher(key).matches() && key.length() <= 100; }

    private String value(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value.trim();
    }

    private void result(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"message\":" + quote(message) + "}");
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
