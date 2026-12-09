package com.cozu.servlet;

import java.io.IOException;
import java.util.regex.Pattern;

import com.cozu.ContactDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/contact")
public class ContactServlet extends HttpServlet {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@<>]+@[^\\s@<>]+\\.[^\\s@<>]+$");
    private final ContactDAO contactDAO = new ContactDAO();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        String name = trim(request.getParameter("name"));
        String companyName = trim(request.getParameter("compName"));
        String email = trim(request.getParameter("email"));
        String contactNo = trim(request.getParameter("contact"));
        String mobileNo = trim(request.getParameter("mobile"));
        String message = trim(request.getParameter("message"));

        if (name.isEmpty() || companyName.isEmpty() || email.isEmpty()
                || contactNo.isEmpty() || mobileNo.isEmpty() || message.isEmpty()
                || name.length() > 100 || companyName.length() > 150 || email.length() > 254
                || !EMAIL_PATTERN.matcher(email).matches() || contactNo.length() > 150
                || mobileNo.length() > 150 || message.length() > 5000) {
            response.sendRedirect("contact.html?status=invalid");
            return;
        }

        boolean saved = contactDAO.saveMessage(name, companyName, email,
                contactNo, mobileNo, message);
        if (!saved) {
            response.sendRedirect("contact.html?status=failed");
            return;
        }

        response.sendRedirect("contact.html?status=saved");
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
