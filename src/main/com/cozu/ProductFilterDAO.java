package com.cozu;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ProductFilterDAO {
    public record Style(String key, String name, int displayOrder) {}
    public record Category(String key, String name, int displayOrder, List<Style> styles) {}

    public List<Category> findAll() throws SQLException {
        String sql = "SELECT c.category_key, c.category_name, c.display_order AS category_order, "
                + "s.style_key, s.style_name, s.display_order AS style_order "
                + "FROM product_categories c LEFT JOIN product_styles s ON s.category_key = c.category_key "
                + "ORDER BY c.display_order, c.category_name, s.display_order, s.style_name";
        Map<String, CategoryBuilder> categories = new LinkedHashMap<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                String key = rs.getString("category_key");
                CategoryBuilder builder = categories.get(key);
                if (builder == null) {
                    builder = new CategoryBuilder(key, rs.getString("category_name"), rs.getInt("category_order"));
                    categories.put(key, builder);
                }
                String styleKey = rs.getString("style_key");
                if (styleKey != null) builder.styles.add(new Style(styleKey, rs.getString("style_name"), rs.getInt("style_order")));
            }
        }
        return categories.values().stream().map(CategoryBuilder::build).toList();
    }

    public boolean hasValidPair(String categoryKey, String styleKey) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT 1 FROM product_styles WHERE category_key = ? AND style_key = ?")) {
            stmt.setString(1, categoryKey);
            stmt.setString(2, styleKey);
            try (ResultSet rs = stmt.executeQuery()) { return rs.next(); }
        }
    }

    public boolean createCategory(String name) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            String key = uniqueKey(conn, "product_categories", "category_key", null, name);
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO product_categories (category_key, category_name, display_order) VALUES (?, ?, ?)")) {
                stmt.setString(1, key);
                stmt.setString(2, name);
                stmt.setInt(3, nextOrder(conn, "product_categories", null));
                return stmt.executeUpdate() == 1;
            }
        }
    }

    public boolean updateCategory(String key, String name) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE product_categories SET category_name = ? WHERE category_key = ?")) {
            stmt.setString(1, name);
            stmt.setString(2, key);
            return stmt.executeUpdate() == 1;
        }
    }

    public boolean categoryUsed(String key) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM products WHERE category = ? LIMIT 1")) {
            stmt.setString(1, key);
            try (ResultSet rs = stmt.executeQuery()) { return rs.next(); }
        }
    }

    public boolean deleteCategory(String key) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("DELETE FROM product_categories WHERE category_key = ?")) {
            stmt.setString(1, key);
            return stmt.executeUpdate() == 1;
        }
    }

    public boolean createStyle(String categoryKey, String name) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            String key = uniqueKey(conn, "product_styles", "style_key", categoryKey, name);
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO product_styles (category_key, style_key, style_name, display_order) VALUES (?, ?, ?, ?)")) {
                stmt.setString(1, categoryKey);
                stmt.setString(2, key);
                stmt.setString(3, name);
                stmt.setInt(4, nextOrder(conn, "product_styles", categoryKey));
                return stmt.executeUpdate() == 1;
            }
        }
    }

    public boolean updateStyle(String categoryKey, String key, String name) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE product_styles SET style_name = ? WHERE category_key = ? AND style_key = ?")) {
            stmt.setString(1, name);
            stmt.setString(2, categoryKey);
            stmt.setString(3, key);
            return stmt.executeUpdate() == 1;
        }
    }

    public boolean styleUsed(String categoryKey, String styleKey) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT 1 FROM products WHERE category = ? AND style = ? LIMIT 1")) {
            stmt.setString(1, categoryKey);
            stmt.setString(2, styleKey);
            try (ResultSet rs = stmt.executeQuery()) { return rs.next(); }
        }
    }

    public boolean deleteStyle(String categoryKey, String key) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "DELETE FROM product_styles WHERE category_key = ? AND style_key = ?")) {
            stmt.setString(1, categoryKey);
            stmt.setString(2, key);
            return stmt.executeUpdate() == 1;
        }
    }

    private String uniqueKey(Connection conn, String table, String keyColumn, String categoryKey, String name) throws SQLException {
        String base = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (base.isBlank()) base = "filter";
        if (base.length() > 80) base = base.substring(0, 80).replaceAll("-$", "");
        String sql = "SELECT 1 FROM " + table + " WHERE " + keyColumn + " = ?"
                + (categoryKey == null ? "" : " AND category_key = ?");
        String candidate = base;
        int suffix = 2;
        while (keyExists(conn, sql, candidate, categoryKey)) {
            String tail = "-" + suffix++;
            candidate = base.substring(0, Math.min(base.length(), 100 - tail.length())) + tail;
        }
        return candidate;
    }

    private boolean keyExists(Connection conn, String sql, String key, String categoryKey) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, key);
            if (categoryKey != null) stmt.setString(2, categoryKey);
            try (ResultSet rs = stmt.executeQuery()) { return rs.next(); }
        }
    }

    private int nextOrder(Connection conn, String table, String categoryKey) throws SQLException {
        String sql = "SELECT COALESCE(MAX(display_order), 0) + 1 FROM " + table
                + (categoryKey == null ? "" : " WHERE category_key = ?");
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (categoryKey != null) stmt.setString(1, categoryKey);
            try (ResultSet rs = stmt.executeQuery()) { return rs.next() ? rs.getInt(1) : 1; }
        }
    }

    private static class CategoryBuilder {
        private final String key;
        private final String name;
        private final int displayOrder;
        private final List<Style> styles = new ArrayList<>();

        private CategoryBuilder(String key, String name, int displayOrder) {
            this.key = key;
            this.name = name;
            this.displayOrder = displayOrder;
        }

        private Category build() { return new Category(key, name, displayOrder, List.copyOf(styles)); }
    }
}
