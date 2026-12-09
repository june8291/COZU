
package com.cozu.servlet;

import java.io.IOException;

import com.cozu.UserDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    private UserDAO userDAO = new UserDAO();

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
                          throws ServletException, IOException {

        if (request.getSession(false) != null
                && request.getSession(false).getAttribute("user") != null) {
            response.sendRedirect("index.html");
            return;
        }

        request.setCharacterEncoding("UTF-8");

        String fullName = request.getParameter("fullName");
        String email = request.getParameter("email");
        String password = request.getParameter("password");
        String confirmPassword =
            request.getParameter("confirmPassword");

        
        if (fullName == null || email == null ||
            password == null || confirmPassword == null ||
            fullName.isBlank() || email.isBlank() ||
            password.isBlank()) {

            response.sendRedirect("register.html?error=empty");
            return;
        }

        if (!password.equals(confirmPassword)) {
            response.sendRedirect("register.html?error=password");
            return;
        }

        if (password.length() < 8) {
            response.sendRedirect("register.html?error=weak");
            return;
        }

        if (userDAO.emailExists(email)) {
            response.sendRedirect("register.html?error=exists");
            return;
        }

        if (userDAO.registerUser(fullName, email, password)) {
            response.sendRedirect("login.html?registered=success");
        } else {
            response.sendRedirect("register.html?error=failed");
        }
    }
}
