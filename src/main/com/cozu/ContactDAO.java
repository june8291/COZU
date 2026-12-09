package com.cozu;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class ContactDAO {

    public record AdminMessage(long id, String name, String companyName, String email,
                               String contactNo, String mobileNo, String message,
                               String createdAt, boolean processed) {}

    public boolean saveMessage(String name, String companyName, String email,
                               String contactNo, String mobileNo, String message) {
        String sql = "INSERT INTO `message` "
                + "(name, company_name, email, contact_no, mobile_no, message) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, name);
            stmt.setString(2, companyName);
            stmt.setString(3, email);
            stmt.setString(4, contactNo);
            stmt.setString(5, mobileNo);
            stmt.setString(6, message);
            stmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public String getNotificationEmail() throws SQLException {
        String sql = "SELECT setting_value FROM app_settings WHERE setting_key = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, "contact_notification_email");
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString("setting_value") : "june8291@gmail.com";
            }
        }
    }

    public boolean updateNotificationEmail(String email) {
        String sql = "INSERT INTO app_settings (setting_key, setting_value) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE setting_value = VALUES(setting_value)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, "contact_notification_email");
            stmt.setString(2, email);
            stmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<AdminMessage> findAllMessages() throws SQLException {
        String sql = "SELECT id, name, company_name, email, contact_no, mobile_no, message, created_at, processed "
                + "FROM `message` ORDER BY created_at DESC, company_name ASC, name ASC";
        List<AdminMessage> messages = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) messages.add(readMessage(rs));
        }
        return messages;
    }

    public List<AdminMessage> findMessagesByIds(List<Long> ids) throws SQLException {
        if (ids == null || ids.isEmpty()) return List.of();
        String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        String sql = "SELECT id, name, company_name, email, contact_no, mobile_no, message, created_at, processed "
                + "FROM `message` WHERE id IN (" + placeholders + ") "
                + "ORDER BY created_at DESC, company_name ASC, name ASC";
        List<AdminMessage> messages = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < ids.size(); i++) stmt.setLong(i + 1, ids.get(i));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) messages.add(readMessage(rs));
            }
        }
        return messages;
    }

    public boolean updateMessageProcessed(long id, boolean processed) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE `message` SET processed = ? WHERE id = ?")) {
            stmt.setBoolean(1, processed);
            stmt.setLong(2, id);
            return stmt.executeUpdate() == 1;
        }
    }

    private AdminMessage readMessage(ResultSet rs) throws SQLException {
        Timestamp createdAt = rs.getTimestamp("created_at");
        return new AdminMessage(rs.getLong("id"), rs.getString("name"),
                rs.getString("company_name"), rs.getString("email"),
                rs.getString("contact_no"), rs.getString("mobile_no"),
                rs.getString("message"), createdAt == null ? "" : createdAt.toLocalDateTime().toString(),
                rs.getBoolean("processed"));
    }
}
