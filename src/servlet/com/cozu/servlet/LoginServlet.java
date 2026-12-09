
package com.cozu.servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.regex.Pattern;

import com.cozu.UserDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {
	private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
	private final UserDAO userDAO = new UserDAO();

	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response)
			throws ServletException, IOException {
		if (request.getSession(false) != null
				&& request.getSession(false).getAttribute("user") != null) {
			response.sendRedirect("index.html");
			return;
		}

		String loginName = request.getParameter("email");
		String password = request.getParameter("password");
		String account = loginName == null ? "" : loginName.trim();
		boolean administratorUsername = "admin".equalsIgnoreCase(account);
		if (administratorUsername) account = "admin";

		if ((!administratorUsername && !EMAIL_PATTERN.matcher(account).matches())
				|| !userDAO.authenticate(account, password)) {
			response.sendRedirect("login.html?error=1");
			return;
		}

		{
			boolean administrator;
			boolean mustChangePassword;
			try {
				administrator = userDAO.isAdministrator(account);
				mustChangePassword = userDAO.mustChangePassword(account);
			} catch (SQLException e) {
				getServletContext().log("Could not load account permissions.", e);
				response.sendRedirect("login.html?error=1");
				return;
			}
			if (request.getSession(false) != null) {
				request.getSession(false).invalidate();
			}
			request.getSession(true).setAttribute("user", account);
			request.getSession().setAttribute("role", administrator ? "admin" : "user");
			request.getSession().setAttribute("mustChangePassword", mustChangePassword);
			response.sendRedirect(mustChangePassword ? "change-password" : "index.html");
		}
	}
}
