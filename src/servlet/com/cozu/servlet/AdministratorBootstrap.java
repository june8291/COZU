package com.cozu.servlet;

import com.cozu.UserDAO;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public class AdministratorBootstrap implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent event) {
        try {
            new UserDAO().ensureDefaultAdministrator();
        } catch (Exception e) {
            event.getServletContext().log(
                    "Could not initialize the administrator account. Run database/administrator-migration.sql.", e);
        }
    }
}
