package servlet;

import java.io.IOException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import util.SessionUser;

/*
 * POST /api/logout -> {"loggedOut": true}. Safe to call when nobody is logged in.
 * Only POST (not a plain link), so another site can't log people out by embedding the URL.
 * The page then goes wherever it likes, e.g. back to map.html.
 */
@WebServlet("/api/logout")
public class LogoutServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
		SessionUser.logOut(request);
		response.setHeader("Cache-Control", "no-store");
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write("{\"loggedOut\":true}");
	}
}
