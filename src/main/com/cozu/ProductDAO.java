package com.cozu;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class ProductDAO {
    public record Product(long id, String name, String category, String style,
                          String footwearFunction, String materials, String careInstructions,
                          String countryOrigin, String manufacturedAndMarketedBy,
                          String technology, String insole, int minimumOrderQuantity,
                          String samplingLeadTime, String bulkProductionLeadTime,
                          int monthlyCapacity, String pictureContentType, boolean hasPicture,
                          boolean featured, String status, byte[] pictureData, int pictureCount,
                          List<ProductImage> images) {}

    public record ProductImage(String contentType, byte[] data) {}

    private static final String PRODUCT_COLUMNS = "id, name, category, style, footwear_function, "
            + "materials, care_instructions, country_origin, manufactured_and_marketed_by, "
            + "technology, insole, minimum_order_quantity, sampling_lead_time, "
            + "bulk_production_lead_time, monthly_capacity, image_content_type, "
            + "(image_data IS NOT NULL) AS has_picture, featured, status, "
            + "(SELECT COUNT(*) FROM product_images pi WHERE pi.product_id = products.id) AS picture_count";

    public List<Product> findPublished() throws SQLException {
        String sql = "SELECT " + PRODUCT_COLUMNS + " FROM products WHERE status = 'published' "
                + "ORDER BY (SELECT display_order FROM product_categories c WHERE c.category_key = products.category), "
                + "(SELECT display_order FROM product_styles s WHERE s.category_key = products.category "
                + "AND s.style_key = products.style), name";
        return query(sql, null);
    }

    public List<Product> findOwnedBy(String ownerEmail) throws SQLException {
        String sql = "SELECT " + PRODUCT_COLUMNS + " FROM products WHERE owner_email = ? "
                + "ORDER BY (SELECT display_order FROM product_categories c WHERE c.category_key = products.category), "
                + "(SELECT display_order FROM product_styles s WHERE s.category_key = products.category "
                + "AND s.style_key = products.style), name";
        return query(sql, ownerEmail);
    }

    public List<Product> findAll() throws SQLException {
        String sql = "SELECT " + PRODUCT_COLUMNS + " FROM products "
                + "ORDER BY (SELECT display_order FROM product_categories c WHERE c.category_key = products.category), "
                + "(SELECT display_order FROM product_styles s WHERE s.category_key = products.category "
                + "AND s.style_key = products.style), name";
        return query(sql, null);
    }

    public List<Product> findFeatured() throws SQLException {
        String sql = "SELECT " + PRODUCT_COLUMNS + " FROM products "
                + "WHERE status = 'published' AND featured = 1 "
                + "ORDER BY (SELECT display_order FROM product_categories c WHERE c.category_key = products.category), "
                + "(SELECT display_order FROM product_styles s WHERE s.category_key = products.category "
                + "AND s.style_key = products.style), name";
        return query(sql, null);
    }

    public boolean create(String ownerEmail, Product product) throws SQLException {
        String sql = "INSERT INTO products (owner_email, name, category, style, footwear_function, "
                + "materials, care_instructions, country_origin, manufactured_and_marketed_by, "
                + "technology, insole, minimum_order_quantity, sampling_lead_time, "
                + "bulk_production_lead_time, monthly_capacity, image_content_type, image_data, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'draft')";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, ownerEmail);
            int imageIndex = bindProductDetails(stmt, product, 2);
            ProductImage first = product.images() == null || product.images().isEmpty() ? null : product.images().get(0);
            if (first == null) {
                stmt.setNull(imageIndex++, Types.VARCHAR);
                stmt.setNull(imageIndex, Types.BLOB);
            } else {
                stmt.setString(imageIndex++, first.contentType());
                stmt.setBytes(imageIndex, first.data());
            }
            if (stmt.executeUpdate() != 1) return false;
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (!keys.next()) return false;
                saveImages(conn, keys.getLong(1), product.images());
            }
            return true;
        }
    }

    public boolean update(String ownerEmail, long id, Product product) throws SQLException {
        return update(ownerEmail, id, product, false);
    }

    public boolean update(String ownerEmail, long id, Product product, boolean administrator) throws SQLException {
        String sql = "UPDATE products SET name = ?, category = ?, style = ?, footwear_function = ?, "
                + "materials = ?, care_instructions = ?, country_origin = ?, "
                + "manufactured_and_marketed_by = ?, technology = ?, insole = ?, "
                + "minimum_order_quantity = ?, sampling_lead_time = ?, bulk_production_lead_time = ?, "
                + "monthly_capacity = ? WHERE id = ?"
                + (administrator ? "" : " AND owner_email = ?");
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (!administrator && !isOwnedBy(conn, id, ownerEmail)) return false;
            bindProductDetails(stmt, product, 1);
            stmt.setLong(15, id);
            if (!administrator) stmt.setString(16, ownerEmail);
            if (stmt.executeUpdate() == 0) return false;
            if (product.images() != null && !product.images().isEmpty()) saveImages(conn, id, product.images());
            return true;
        }
    }

    public boolean setStatus(String ownerEmail, long id, String status) throws SQLException {
        return setStatus(ownerEmail, id, status, false);
    }

    public boolean setStatus(String ownerEmail, long id, String status, boolean administrator) throws SQLException {
        String sql = "UPDATE products SET status = ?, featured = CASE WHEN ? = 'published' "
                + "THEN featured ELSE 0 END WHERE id = ?"
                + (administrator ? "" : " AND owner_email = ?");
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (!administrator && !isOwnedBy(conn, id, ownerEmail)) return false;
            stmt.setString(1, status);
            stmt.setString(2, status);
            stmt.setLong(3, id);
            if (!administrator) stmt.setString(4, ownerEmail);
            stmt.executeUpdate();
            return true;
        }
    }

    public boolean setFeatured(String ownerEmail, long id, boolean featured) throws SQLException {
        return setFeatured(ownerEmail, id, featured, false);
    }

    public boolean setFeatured(String ownerEmail, long id, boolean featured, boolean administrator) throws SQLException {
        String sql = "UPDATE products SET featured = ? WHERE id = ? AND owner_email = ? "
                + "AND status = 'published'";
        if (administrator) sql = "UPDATE products SET featured = ? WHERE id = ? AND status = 'published'";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setBoolean(1, featured);
            stmt.setLong(2, id);
            if (!administrator) stmt.setString(3, ownerEmail);
            return stmt.executeUpdate() == 1;
        }
    }

    public boolean updateFeatured(List<Long> featuredIds) throws SQLException {
        List<Long> ids = featuredIds == null ? List.of() : featuredIds;
        if (ids.size() > 1000) return false;
        String placeholders = ids.stream().map(id -> "?").collect(Collectors.joining(","));
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (!ids.isEmpty()) {
                    try (PreparedStatement validate = conn.prepareStatement(
                            "SELECT COUNT(*) FROM products WHERE status = 'published' AND id IN (" + placeholders + ")")) {
                        for (int i = 0; i < ids.size(); i++) validate.setLong(i + 1, ids.get(i));
                        try (ResultSet rs = validate.executeQuery()) {
                            if (!rs.next() || rs.getInt(1) != ids.size()) {
                                conn.rollback();
                                return false;
                            }
                        }
                    }
                }
                try (PreparedStatement clear = conn.prepareStatement(
                        "UPDATE products SET featured = 0 WHERE status = 'published'")) {
                    clear.executeUpdate();
                }
                if (!ids.isEmpty()) {
                    try (PreparedStatement feature = conn.prepareStatement(
                            "UPDATE products SET featured = 1 WHERE status = 'published' AND id IN (" + placeholders + ")")) {
                        for (int i = 0; i < ids.size(); i++) feature.setLong(i + 1, ids.get(i));
                        feature.executeUpdate();
                    }
                }
                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public boolean publishOwned(String ownerEmail, List<Long> ids) throws SQLException {
        return publishOwned(ownerEmail, ids, false);
    }

    public boolean publishOwned(String ownerEmail, List<Long> ids, boolean administrator) throws SQLException {
        if (ids == null || ids.isEmpty()) return false;
        String placeholders = ids.stream().map(id -> "?").collect(Collectors.joining(","));
        String sql = "UPDATE products SET status = 'published' WHERE "
                + (administrator ? "" : "owner_email = ? AND ")
                + "status <> 'published' AND id IN (" + placeholders + ")";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            int start = 1;
            if (!administrator) stmt.setString(start++, ownerEmail);
            for (int i = 0; i < ids.size(); i++) stmt.setLong(i + start, ids.get(i));
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean hideOwned(String ownerEmail, List<Long> ids) throws SQLException {
        return hideOwned(ownerEmail, ids, false);
    }

    public boolean hideOwned(String ownerEmail, List<Long> ids, boolean administrator) throws SQLException {
        if (ids == null || ids.isEmpty()) return false;
        String placeholders = ids.stream().map(id -> "?").collect(Collectors.joining(","));
        String sql = "UPDATE products SET status = 'hidden', featured = 0 WHERE "
                + (administrator ? "" : "owner_email = ? AND ")
                + "status = 'published' AND id IN (" + placeholders + ")";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            int start = 1;
            if (!administrator) stmt.setString(start++, ownerEmail);
            for (int i = 0; i < ids.size(); i++) stmt.setLong(i + start, ids.get(i));
            return stmt.executeUpdate() > 0;
        }
    }

    public ProductImage findImage(long id, int imageIndex, String ownerEmail) throws SQLException {
        String sql = "SELECT pi.content_type, pi.image_data FROM product_images pi JOIN products p ON p.id = pi.product_id WHERE p.id = ? AND pi.image_index = ? AND "
                + (ownerEmail == null ? "p.status = 'published'" : "(p.status = 'published' OR p.owner_email = ?)");
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.setInt(2, imageIndex);
            if (ownerEmail != null) stmt.setString(3, ownerEmail);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return null;
                byte[] data = rs.getBytes("image_data");
                return data == null ? null : new ProductImage(rs.getString("content_type"), data);
            }
        }
    }

    private List<Product> query(String sql, String ownerEmail) throws SQLException {
        List<Product> products = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            if (ownerEmail != null) stmt.setString(1, ownerEmail);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    products.add(new Product(
                            rs.getLong("id"), rs.getString("name"), rs.getString("category"),
                            rs.getString("style"), rs.getString("footwear_function"),
                            rs.getString("materials"), rs.getString("care_instructions"),
                            rs.getString("country_origin"), rs.getString("manufactured_and_marketed_by"),
                            rs.getString("technology"), rs.getString("insole"),
                            rs.getInt("minimum_order_quantity"), rs.getString("sampling_lead_time"),
                            rs.getString("bulk_production_lead_time"), rs.getInt("monthly_capacity"),
                            rs.getString("image_content_type"), rs.getBoolean("has_picture"),
                            rs.getBoolean("featured"), rs.getString("status"), null,
                            rs.getInt("picture_count"), null));
                }
            }
        }
        return products;
    }

    private void saveImages(Connection conn, long productId, List<ProductImage> images) throws SQLException {
        if (images == null || images.isEmpty()) return;
        try (PreparedStatement delete = conn.prepareStatement("DELETE FROM product_images WHERE product_id = ?")) {
            delete.setLong(1, productId);
            delete.executeUpdate();
        }
        try (PreparedStatement insert = conn.prepareStatement(
                "INSERT INTO product_images (product_id, image_index, content_type, image_data) VALUES (?, ?, ?, ?)")) {
            for (int i = 0; i < images.size(); i++) {
                ProductImage image = images.get(i);
                insert.setLong(1, productId);
                insert.setInt(2, i);
                insert.setString(3, image.contentType());
                insert.setBytes(4, image.data());
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private boolean isOwnedBy(Connection conn, long id, String ownerEmail) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT 1 FROM products WHERE id = ? AND owner_email = ?")) {
            stmt.setLong(1, id);
            stmt.setString(2, ownerEmail);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private int bindProductDetails(PreparedStatement stmt, Product product, int start) throws SQLException {
        int i = start;
        stmt.setString(i++, product.name());
        stmt.setString(i++, product.category());
        stmt.setString(i++, product.style());
        stmt.setString(i++, product.footwearFunction());
        stmt.setString(i++, product.materials());
        stmt.setString(i++, product.careInstructions());
        stmt.setString(i++, product.countryOrigin());
        stmt.setString(i++, product.manufacturedAndMarketedBy());
        stmt.setString(i++, product.technology());
        stmt.setString(i++, product.insole());
        stmt.setInt(i++, product.minimumOrderQuantity());
        stmt.setString(i++, product.samplingLeadTime());
        stmt.setString(i++, product.bulkProductionLeadTime());
        stmt.setInt(i++, product.monthlyCapacity());
        return i;
    }
}
