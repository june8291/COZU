package com.cozu.servlet;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Base64;

import com.cozu.ProductDAO;
import com.cozu.ProductDAO.Product;
import com.cozu.ProductFilterDAO;
import com.cozu.ProductFilterDAO.Category;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.Part;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/products")
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 36 * 1024 * 1024)
public class ProductServlet extends HttpServlet {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String CSRF_KEY = "productCsrfToken";
    private final ProductDAO productDAO = new ProductDAO();
    private final ProductFilterDAO productFilterDAO = new ProductFilterDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String ownerEmail = signedInEmail(request);
        boolean administrator = isAdministrator(request);
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        try {
            List<Product> published = productDAO.findPublished();
            List<Product> featured = productDAO.findFeatured();
            List<Product> managed = administrator ? productDAO.findAll() : List.of();
            List<Category> filterLevels = productFilterDAO.findAll();
            StringBuilder json = new StringBuilder("{\"authenticated\":")
                    .append(ownerEmail != null)
                    .append(",\"isAdministrator\":").append(administrator)
                    .append(",\"csrfToken\":").append(quote(ownerEmail == null ? "" : csrfToken(request)))
                    .append(",\"publicProducts\":");
            appendProducts(json, published);
            json.append(",\"managedProducts\":");
            appendProducts(json, managed);
            json.append(",\"featuredProducts\":");
            appendProducts(json, featured);
            json.append(",\"filterLevels\":");
            appendFilterLevels(json, filterLevels);
            json.append('}');
            response.getWriter().write(json.toString());
        } catch (SQLException e) {
            getServletContext().log("Could not load product catalogue.", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Could not load products");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String ownerEmail = signedInEmail(request);
        boolean administrator = isAdministrator(request);
        if (ownerEmail == null) {
            response.sendRedirect("login.html");
            return;
        }
        if (!administrator) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!validCsrfToken(request)) {
            response.sendRedirect("administrator.html?status=invalid");
            return;
        }

        String action = value(request, "action");
        try {
            boolean success;
            switch (action) {
                case "create" -> success = productDAO.create(ownerEmail, readProduct(request));
                case "update" -> {
                    long id = parseId(request.getParameter("id"));
                    success = id > 0 && productDAO.update(ownerEmail, id, readProduct(request), true);
                }
                case "publish", "hide" -> {
                    long id = parseId(request.getParameter("id"));
                    success = id > 0 && productDAO.setStatus(ownerEmail, id,
                            action.equals("publish") ? "published" : "hidden", true);
                }
                case "set-featured" -> {
                    long id = parseId(request.getParameter("id"));
                    String featured = value(request, "featured");
                    if (!featured.equals("true") && !featured.equals("false")) {
                        throw new IllegalArgumentException("Invalid featured value");
                    }
                    success = id > 0 && productDAO.setFeatured(ownerEmail, id, featured.equals("true"), true);
                }
                case "update-featured-selected" -> {
                    String[] selected = request.getParameterValues("featuredProductIds");
                    if (selected != null && selected.length > 1000) {
                        throw new IllegalArgumentException("Too many featured products selected");
                    }
                    List<Long> ids = parseSelectedIds(selected);
                    success = productDAO.updateFeatured(ids);
                }
                case "publish-selected" -> {
                    List<Long> ids = parseSelectedIds(request.getParameterValues("productIds"));
                    if (ids.isEmpty()) {
                        response.sendRedirect("administrator.html?status=select-products");
                        return;
                    }
                    success = productDAO.publishOwned(ownerEmail, ids, true);
                }
                case "hide-selected" -> {
                    List<Long> ids = parseSelectedIds(request.getParameterValues("hideProductIds"));
                    if (ids.isEmpty()) {
                        response.sendRedirect("administrator.html?status=select-hide");
                        return;
                    }
                    success = productDAO.hideOwned(ownerEmail, ids, true);
                }
                default -> {
                    response.sendRedirect("administrator.html?status=invalid");
                    return;
                }
            }
            String result = switch (action) {
                case "publish-selected" -> "published";
                case "hide-selected", "hide" -> "hidden";
                case "set-featured" -> value(request, "featured").equals("true") ? "featured" : "unfeatured";
                case "update-featured-selected" -> "features-updated";
                default -> "saved";
            };
            response.sendRedirect(success ? "administrator.html?status=" + result : "administrator.html?status=failed");
        } catch (IllegalArgumentException e) {
            response.sendRedirect("administrator.html?status=invalid");
        } catch (IllegalStateException e) {
            response.sendRedirect("administrator.html?status=invalid");
        } catch (SQLException e) {
            getServletContext().log("Could not save product.", e);
            response.sendRedirect("administrator.html?status=failed");
        }
    }

    private Product readProduct(HttpServletRequest request) throws IOException, ServletException, SQLException {
        String name = value(request, "name");
        String category = value(request, "category");
        String style = value(request, "style");
        String footwearFunction = value(request, "footwearFunction");
        String materials = value(request, "materials");
        String careInstructions = value(request, "careInstructions");
        String countryOrigin = value(request, "countryOrigin");
        String manufacturedAndMarketedBy = value(request, "manufacturedAndMarketedBy");
        String technology = value(request, "technology");
        String insole = value(request, "insole");
        String samplingLeadTime = value(request, "samplingLeadTime");
        String bulkProductionLeadTime = value(request, "bulkProductionLeadTime");
        int minimumOrderQuantity = parseInt(request.getParameter("minimumOrderQuantity"), 1);
        int monthlyCapacity = parseInt(request.getParameter("monthlyCapacity"), 0);
        List<ProductDAO.ProductImage> pictures = readPictures(request.getParts());

        if (name.isBlank() || name.length() > 150 || category.isBlank() || category.length() > 100
                || style.isBlank() || style.length() > 100 || !productFilterDAO.hasValidPair(category, style)
                || footwearFunction.isBlank() || footwearFunction.length() > 4000
                || materials.isBlank() || materials.length() > 2000 || careInstructions.isBlank()
                || careInstructions.length() > 3000 || countryOrigin.isBlank() || countryOrigin.length() > 100
                || manufacturedAndMarketedBy.isBlank() || manufacturedAndMarketedBy.length() > 200
                || technology.isBlank() || technology.length() > 4000 || insole.isBlank() || insole.length() > 2000
                || minimumOrderQuantity < 1 || monthlyCapacity < 0
                || samplingLeadTime.isBlank() || samplingLeadTime.length() > 100
                || bulkProductionLeadTime.isBlank() || bulkProductionLeadTime.length() > 100) {
            throw new IllegalArgumentException("Invalid product data");
        }
        return new Product(0, name, category, style, footwearFunction, materials, careInstructions,
                countryOrigin, manufacturedAndMarketedBy, technology, insole, minimumOrderQuantity,
                samplingLeadTime, bulkProductionLeadTime, monthlyCapacity,
                pictures.isEmpty() ? null : pictures.get(0).contentType(),
                !pictures.isEmpty(), false, "draft", pictures.isEmpty() ? null : pictures.get(0).data(),
                pictures.size(), pictures);
    }

    private List<ProductDAO.ProductImage> readPictures(java.util.Collection<Part> parts) throws IOException {
        List<ProductDAO.ProductImage> pictures = new ArrayList<>();
        for (Part part : parts) {
            if (!"pictures".equals(part.getName()) || part.getSize() == 0) continue;
            if (pictures.size() >= 7) throw new IllegalArgumentException("Select no more than seven pictures");
            if (part.getSize() > 5L * 1024 * 1024) throw new IllegalArgumentException("Picture is too large");
            byte[] data;
            try (var input = part.getInputStream()) {
                data = input.readNBytes(5 * 1024 * 1024 + 1);
            }
            String contentType = detectImageType(data);
            if (data.length > 5 * 1024 * 1024 || contentType == null) {
                throw new IllegalArgumentException("Picture contents do not match its image type");
            }
            pictures.add(new ProductDAO.ProductImage(contentType, data));
        }
        return pictures;
    }

    private String detectImageType(byte[] data) {
        if (data.length >= 3 && (data[0] & 0xff) == 0xff && (data[1] & 0xff) == 0xd8
                && (data[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        if (data.length >= 8) {
            byte[] signature = {(byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G', 13, 10, 26, 10};
            boolean isPng = true;
            for (int i = 0; i < signature.length; i++) isPng &= data[i] == signature[i];
            if (isPng) return "image/png";
        }
        if (data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private String signedInEmail(HttpServletRequest request) {
        if (request.getSession(false) == null) return null;
        Object user = request.getSession(false).getAttribute("user");
        return user instanceof String email && !email.isBlank() ? email : null;
    }

    private boolean isAdministrator(HttpServletRequest request) {
        return request.getSession(false) != null
                && "admin".equals(request.getSession(false).getAttribute("role"));
    }

    private String csrfToken(HttpServletRequest request) {
        Object token = request.getSession().getAttribute(CSRF_KEY);
        if (token instanceof String value) return value;
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        request.getSession().setAttribute(CSRF_KEY, value);
        return value;
    }

    private boolean validCsrfToken(HttpServletRequest request) {
        if (request.getSession(false) == null) return false;
        Object expected = request.getSession(false).getAttribute(CSRF_KEY);
        String supplied = request.getParameter("csrfToken");
        return expected instanceof String token && supplied != null
                && MessageDigest.isEqual(token.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        supplied.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private String value(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value.trim();
    }

    private int parseInt(String value, int defaultValue) {
        try {
            return value == null || value.isBlank() ? defaultValue : Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number", e);
        }
    }

    private long parseId(String value) {
        try {
            return value == null ? 0 : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private List<Long> parseSelectedIds(String[] values) {
        if (values == null || values.length == 0 || values.length > 1000) return List.of();
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        for (String value : values) {
            long id = parseId(value);
            if (id <= 0) throw new IllegalArgumentException("Invalid product id");
            ids.add(id);
        }
        return new ArrayList<>(ids);
    }

    private void appendProducts(StringBuilder json, List<Product> products) {
        json.append('[');
        boolean first = true;
        for (Product product : products) {
            if (!first) json.append(',');
            first = false;
            json.append("{\"id\":").append(product.id())
                    .append(",\"name\":").append(quote(product.name()))
                    .append(",\"category\":").append(quote(product.category()))
                    .append(",\"style\":").append(quote(product.style()))
                    .append(",\"footwearFunction\":").append(quote(product.footwearFunction()))
                    .append(",\"materials\":").append(quote(product.materials()))
                    .append(",\"careInstructions\":").append(quote(product.careInstructions()))
                    .append(",\"countryOrigin\":").append(quote(product.countryOrigin()))
                    .append(",\"manufacturedAndMarketedBy\":").append(quote(product.manufacturedAndMarketedBy()))
                    .append(",\"technology\":").append(quote(product.technology()))
                    .append(",\"insole\":").append(quote(product.insole()))
                    .append(",\"minimumOrderQuantity\":").append(product.minimumOrderQuantity())
                    .append(",\"samplingLeadTime\":").append(quote(product.samplingLeadTime()))
                    .append(",\"bulkProductionLeadTime\":").append(quote(product.bulkProductionLeadTime()))
                    .append(",\"monthlyCapacity\":").append(product.monthlyCapacity())
                    .append(",\"pictureUrl\":").append(quote(product.pictureCount() > 0 ? "product-image?id=" + product.id() + "&index=0" : ""))
                    .append(",\"pictureUrls\":[");
            for (int imageIndex = 0; imageIndex < product.pictureCount(); imageIndex++) {
                if (imageIndex > 0) json.append(',');
                json.append(quote("product-image?id=" + product.id() + "&index=" + imageIndex));
            }
            json.append(']')
                    .append(",\"featured\":").append(product.featured())
                    .append(",\"status\":").append(quote(product.status())).append('}');
        }
        json.append(']');
    }

    private void appendFilterLevels(StringBuilder json, List<Category> categories) {
        json.append('[');
        for (int i = 0; i < categories.size(); i++) {
            if (i > 0) json.append(',');
            Category category = categories.get(i);
            json.append("{\"key\":").append(quote(category.key()))
                    .append(",\"name\":").append(quote(category.name()))
                    .append(",\"styles\":[");
            for (int j = 0; j < category.styles().size(); j++) {
                if (j > 0) json.append(',');
                var style = category.styles().get(j);
                json.append("{\"key\":").append(quote(style.key()))
                        .append(",\"name\":").append(quote(style.name())).append('}');
            }
            json.append("]}");
        }
        json.append(']');
    }

    private String quote(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\b' -> result.append("\\b");
                case '\f' -> result.append("\\f");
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
