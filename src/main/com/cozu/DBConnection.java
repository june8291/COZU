
package com.cozu;

import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;

public class DBConnection {

    private static final String URL =
        "jdbc:mysql://localhost:3306/cozu_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    private static final String USER = "root";

    private static final String PASSWORD = "MySql@123";

    public static Connection getConnection() throws SQLException {
    	try {
            System.out.println("===== COZU JDBC TEST =====");

            // Test whether the driver class can be found
            Class<?> driverClass =
                Class.forName("com.mysql.cj.jdbc.Driver");

            System.out.println("DRIVER CLASS FOUND!");
            System.out.println("Driver location: " +
                driverClass.getProtectionDomain()
                           .getCodeSource()
                           .getLocation());

            // List registered JDBC drivers
            Enumeration<Driver> drivers =
                DriverManager.getDrivers();

            while (drivers.hasMoreElements()) {
                Driver driver = drivers.nextElement();
                System.out.println("Registered driver: " +
                    driver.getClass().getName());
            }

            System.out.println("Connecting to MySQL...");

            return DriverManager.getConnection(
                URL, USER, PASSWORD
            );

        } catch (ClassNotFoundException e) {

            System.out.println("DRIVER CLASS NOT FOUND!");
            e.printStackTrace();

            throw new SQLException(
                "Cannot load MySQL JDBC driver", e
            );
        }
    }
}
