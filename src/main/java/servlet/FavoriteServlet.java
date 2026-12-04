package servlet;

import java.io.IOException;
import java.io.Reader;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import dao.FavoriteDAO;
import dao.LocationDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.Location;
import util.SessionUser;

/*
 * The logged-in user's favorite ("saved") spots. All responses are JSON.
 *   GET    /api/favorites                     -> {"favorites": [...]}  newest first; same fields as GET /api/locations
 *   POST   /api/favorites  {"locationID": 3}  -> {"locationID": 3, "favorite": true}
 *   DELETE /api/favorites?locationID=3        -> {"locationID": 3, "favorite": false}
 * Saving a spot twice, or removing one that isn't saved, is not an error.
 * Not logged in -> 401. Other errors come back as {"error": "..."} with a 4xx/5xx status.
 */
@WebServlet("/api/favorites")
public class FavoriteServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final FavoriteDAO favoriteDAO = new FavoriteDAO();
	private final LocationDAO locationDAO = new LocationDAO();
	private final Gson gson = new Gson();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Integer userID = SessionUser.id(request);
		if (userID == null) {
			sendNotLoggedIn(response);
			return;
		}
		try {
			List<Map<String, Object>> list = new ArrayList<>();
			for (Location location : favoriteDAO.getFavorites(userID)) {
				list.add(LocationServlet.toJson(location));
			}
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("favorites", list);
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Integer userID = SessionUser.id(request);
		if (userID == null) {
			sendNotLoggedIn(response);
			return;
		}
		// Only JSON is accepted, so a plain form on another site can't add favorites for someone
		String contentType = request.getContentType();
		if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json")) {
			sendError(response, HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE,
					"Send the spot as JSON, e.g. {\"locationID\": 3}.");
			return;
		}
		Integer locationID = readLocationID(request);
		if (locationID == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID must be a whole number.");
			return;
		}
		try {
			if (locationDAO.getById(locationID) == null) {
				sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
				return;
			}
			favoriteDAO.add(userID, locationID);
			sendResult(response, locationID, true);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

	@Override
	protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Integer userID = SessionUser.id(request);
		if (userID == null) {
			sendNotLoggedIn(response);
			return;
		}
		Integer locationID = parseInt(request.getParameter("locationID"));
		if (locationID == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID must be a whole number.");
			return;
		}
		try {
			favoriteDAO.remove(userID, locationID);
			sendResult(response, locationID, false);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

	// ---------- helpers ----------

	// The whole-number "locationID" of a JSON body like {"locationID": 3}, or null if there isn't one
	private static Integer readLocationID(HttpServletRequest request) throws IOException {
		if (request.getCharacterEncoding() == null) {
			request.setCharacterEncoding("UTF-8");
		}
		try (Reader reader = request.getReader()) {
			JsonElement json = JsonParser.parseReader(reader);
			if (!json.isJsonObject()) {
				return null;
			}
			JsonElement value = json.getAsJsonObject().get("locationID");
			if (value == null || !value.isJsonPrimitive()) {
				return null;
			}
			JsonPrimitive primitive = value.getAsJsonPrimitive();
			return primitive.isNumber() ? parseInt(primitive.getAsString()) : null;
		} catch (JsonParseException | IllegalStateException e) {
			return null;
		}
	}

	private static Integer parseInt(String value) {
		if (value == null) {
			return null;
		}
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void sendResult(HttpServletResponse response, int locationID, boolean favorite) throws IOException {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("locationID", locationID);
		body.put("favorite", favorite);
		sendJson(response, HttpServletResponse.SC_OK, body);
	}

	private void sendNotLoggedIn(HttpServletResponse response) throws IOException {
		sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to save spots.");
	}

	private void sendJson(HttpServletResponse response, int status, Object body) throws IOException {
		response.setStatus(status);
		response.setHeader("Cache-Control", "no-store"); // each user's own list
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
