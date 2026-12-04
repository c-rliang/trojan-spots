package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.User;
import util.SessionUser;

/*
 * Who is logged in, for page headers (JSON):
 *   GET /api/me -> {"loggedIn": false}
 *               or {"loggedIn": true, "user": {"userID", "username", "firstName", "lastName", "email",
 *                                              "userType", "adminStatus", "profilePictureURL",
 *                                              "emailVerified"}}
 * The password hash and verification token are never sent.
 */
@WebServlet("/api/me")
public class CurrentUserServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final Gson gson = new Gson();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Map<String, Object> body = new LinkedHashMap<>();
		int status = HttpServletResponse.SC_OK;
		try {
			User user = SessionUser.get(request);
			body.put("loggedIn", user != null);
			if (user != null) {
				body.put("user", toJson(user));
			}
		} catch (SQLException e) {
			e.printStackTrace();
			status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
			body.clear();
			body.put("error", "Database error. Please try again.");
		}
		response.setStatus(status);
		response.setHeader("Cache-Control", "no-store"); // different for every visitor
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(gson.toJson(body));
	}

	static Map<String, Object> toJson(User user) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("userID", user.getId());
		m.put("username", user.getUsername());
		m.put("firstName", user.getFirstName());
		m.put("lastName", user.getLastName());
		m.put("email", user.getEmail()); // only ever sent to the user themselves
		m.put("userType", user.getUserType());
		m.put("adminStatus", user.getAdminStatus());
		m.put("profilePictureURL", user.getProfilePicURL());
		m.put("emailVerified", user.getEmailVerification());
		return m;
	}
}
