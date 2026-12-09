
package com.cozu;

import java.sql.Connection;

public class TestDBConnection {

    public static void main(String[] args) {

        try (Connection connection = DBConnection.getConnection()) {

            System.out.println("COZU database connected successfully!");

        } catch (Exception e) {

            e.printStackTrace();

        }
    }
}
