package com.cozu.servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Set;

import com.cozu.ProductDAO;
import com.cozu.ProductDAO.ProductImage;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/product-image")
public class ProductImageServlet extends HttpServlet {
    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private final ProductDAO productDAO = new ProductDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        long id;
        int index;
        try {
            id = Long.parseLong(request.getParameter("id"));
            index = Integer.parseInt(request.getParameter("index"));
            if (index < 0 || index > 6) throw new NumberFormatException();
        } catch (RuntimeException e) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String ownerEmail = null;
        if (request.getSession(false) != null) {
            Object user = request.getSession(false).getAttribute("user");
            if (user instanceof String email) ownerEmail = email;
        }
        try {
            ProductImage image = productDAO.findImage(id, index, ownerEmail);
            if (image == null || !IMAGE_TYPES.contains(image.contentType())) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setContentType(image.contentType());
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("Cache-Control", "private, max-age=3600");
            response.setContentLength(image.data().length);
            response.getOutputStream().write(image.data());
        } catch (SQLException e) {
            getServletContext().log("Could not load product picture.", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}
