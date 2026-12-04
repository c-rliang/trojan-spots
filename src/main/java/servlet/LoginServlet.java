package servlet;

import java.io.IOException;
import java.io.Reader;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dao.UserDAO;
import dao.VerificationDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.User;
import util.EmailVerification;
import util.SessionUser;

@WebServlet("/api/login")
public class LoginServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final UserDAO userDAO = new UserDAO();
	private final VerificationDAO verificationDAO = new VerificationDAO();
	private final Gson gson = new Gson();

	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
		String contentType = request.getContentType();
		if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json")) {
			sendError(response, HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE, "Send the login details as JSON.");
			return;
		}
		JsonObject json = readJson(request);
		if (json == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "The request body must be a JSON object.");
			return;
		}
		String identifier = stringOrNull(json.get("identifier"));
		String password = stringOrNull(json.get("password"));
		if (identifier == null || identifier.isBlank() || password == null || password.isEmpty()) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "Please enter your username or USC email and password.");
			return;
		}
		try {
			User user = userDAO.login(identifier.trim(), password);
			if (user == null) {
				sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Incorrect username, email, or password.");
				return;
			}
			if (!user.getEmailVerification()) {
				// Right password, but the email isn't verified yet: send a code if there isn't a working one,
				// and tell the page to go to verify.html (403 with needsVerification)
				if (!verificationDAO.hasActiveCode(user.getId())) {
					EmailVerification.sendNewCode(user);
				}
				Map<String, Object> body = new LinkedHashMap<>();
				body.put("error", "Please verify your USC email first. Enter the code we emailed you.");
				body.put("needsVerification", true);
				body.put("email", user.getEmail());
				sendJson(response, HttpServletResponse.SC_FORBIDDEN, body);
				return;
			}
			SessionUser.logIn(request, user);
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("user", CurrentUserServlet.toJson(user));
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

// helpers

	private static JsonObject readJson(HttpServletRequest request) throws IOException {
		if (request.getCharacterEncoding() == null) {
			request.setCharacterEncoding("UTF-8");
		}
		try (Reader reader = request.getReader()) {
			JsonElement json = JsonParser.parseReader(reader);
			return json.isJsonObject() ? json.getAsJsonObject() : null;
		} catch (JsonParseException | IllegalStateException e) {
			return null;
		}
	}

	private static String stringOrNull(JsonElement value) {
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
			return null;
		}
		return value.getAsString();
	}

	private void sendJson(HttpServletResponse response, int status, Object body) throws IOException {
		response.setStatus(status);
		response.setHeader("Cache-Control", "no-store");
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(gson.toJson(body));
	}

	private void sendError(HttpServletResponse response, int status, String message) throws IOException {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("error", message);
		sendJson(response, status, body);
	}
}
