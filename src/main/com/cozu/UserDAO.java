
package com.cozu;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.mindrot.jbcrypt.BCrypt;

public class UserDAO {
    public record ManagedUser(long id, String fullName, String email, boolean administrator) {}

    public boolean registerUser(String fullName,
                                String email,
                                String password) {

        String sql = "INSERT INTO users "
                   + "(full_name, email, password_hash) "
                   + "VALUES (?, ?, ?)";

        String hashedPassword = BCrypt.hashpw(
            password, BCrypt.gensalt(12)
        );

        System.out.println("XXX test connecting dbb");
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, fullName);
            stmt.setString(2, email);
            stmt.setString(3, hashedPassword);

            return stmt.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean emailExists(String email) {

        String sql = "SELECT id FROM users WHERE email = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, email);

            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean authenticate(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return false;
        }

        String sql = "SELECT password_hash FROM users WHERE email = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, email.trim());

            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }

                String passwordHash = rs.getString("password_hash");
                return passwordHash != null && BCrypt.checkpw(password, passwordHash);
            }

        } catch (SQLException | IllegalArgumentException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean isAdministrator(String email) throws SQLException {
        String sql = "SELECT is_admin FROM users WHERE email = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getBoolean("is_admin");
            }
        }
    }

    public boolean mustChangePassword(String email) throws SQLException {
        String sql = "SELECT must_change_password FROM users WHERE email = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getBoolean("must_change_password");
            }
        }
    }

    public String findEmailById(long id) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT email FROM users WHERE id = ?")) {
            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString("email") : null;
            }
        }
    }

    public boolean setTemporaryPasswordById(long id, String passwordHash) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE users SET password_hash = ?, must_change_password = 1 WHERE id = ?")) {
            stmt.setString(1, passwordHash);
            stmt.setLong(2, id);
            return stmt.executeUpdate() == 1;
        }
    }

    public boolean setTemporaryPasswordByEmail(String email, String passwordHash) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE users SET password_hash = ?, must_change_password = 1 WHERE email = ?")) {
            stmt.setString(1, passwordHash);
            stmt.setString(2, email.trim());
            return stmt.executeUpdate() == 1;
        }
    }

    public boolean changePassword(String email, String passwordHash) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE users SET password_hash = ?, must_change_password = 0 WHERE email = ?")) {
            stmt.setString(1, passwordHash);
            stmt.setString(2, email.trim());
            return stmt.executeUpdate() == 1;
        }
    }

    public void ensureDefaultAdministrator() throws SQLException {
        String sql = "SELECT id, is_admin FROM users WHERE email = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement find = conn.prepareStatement(sql)) {
            find.setString(1, "admin");
            try (ResultSet rs = find.executeQuery()) {
                if (rs.next()) {
                    if (!rs.getBoolean("is_admin")) {
                        try (PreparedStatement promote = conn.prepareStatement(
                                "UPDATE users SET full_name = ?, password_hash = ?, is_admin = 1 WHERE id = ?")) {
                            promote.setString(1, "Administrator");
                            promote.setString(2, BCrypt.hashpw("qwerASDF1234", BCrypt.gensalt(12)));
                            promote.setLong(3, rs.getLong("id"));
                            promote.executeUpdate();
                        }
                    }
                    return;
                }
            }
            try (PreparedStatement insert = conn.prepareStatement(
                    "INSERT INTO users (full_name, email, password_hash, is_admin) VALUES (?, ?, ?, 1)")) {
                insert.setString(1, "Administrator");
                insert.setString(2, "admin");
                insert.setString(3, BCrypt.hashpw("qwerASDF1234", BCrypt.gensalt(12)));
                insert.executeUpdate();
            }
        }
    }

    public List<ManagedUser> findAllUsers() throws SQLException {
        List<ManagedUser> users = new ArrayList<>();
        String sql = "SELECT id, full_name, email, is_admin FROM users ORDER BY is_admin DESC, id";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                users.add(new ManagedUser(rs.getLong("id"), rs.getString("full_name"),
                        rs.getString("email"), rs.getBoolean("is_admin")));
            }
        }
        return users;
    }

    public boolean updateUser(long id, String fullName, String email) throws SQLException {
        String sql = "UPDATE users SET full_name = ?, email = ? WHERE id = ? AND is_admin = 0";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, fullName);
            stmt.setString(2, email);
            stmt.setLong(3, id);
            stmt.executeUpdate();
            try (PreparedStatement find = conn.prepareStatement(
                    "SELECT 1 FROM users WHERE id = ? AND is_admin = 0")) {
                find.setLong(1, id);
                try (ResultSet rs = find.executeQuery()) {
                    return rs.next();
                }
            }
        }
    }

    public boolean deleteUser(long id) throws SQLException {
        String sql = "DELETE FROM users WHERE id = ? AND is_admin = 0 AND email <> 'admin'";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            return stmt.executeUpdate() == 1;
        }
    }
}
