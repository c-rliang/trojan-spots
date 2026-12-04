package servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import dao.LocationDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import model.Location;
import model.User;

@WebServlet("/api/locations")
public class LocationServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final LocationDAO locationDAO = new LocationDAO();
	private final Gson gson = new Gson();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		try {
			Integer locationID = parseInt(request.getParameter("locationID"));
			if (request.getParameter("locationID") != null && locationID == null) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID must be an integer.");
				return;
			}
			if (locationID != null) {
				Location location = locationDAO.getById(locationID);
				if (location == null) {
					sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
					return;
				}
				sendJson(response, HttpServletResponse.SC_OK, location);
				return;
			}

			String type = blankToNull(request.getParameter("type"));
			String name = blankToNull(request.getParameter("name"));
			Double minRating = parseDouble(request.getParameter("minRating"));
			if (request.getParameter("minRating") != null && minRating == null) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST, "minRating must be a number.");
				return;
			}
			List<Location> locations = locationDAO.search(type, minRating, name);
			sendJson(response, HttpServletResponse.SC_OK, locations);
		} catch (SQLException e) {
			serverError(response, e);
		}
	}

	@Override
	protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (!requireAdmin(request, response)) {
			return;
		}
		Integer locationID = parseInt(request.getParameter("locationID"));
		if (locationID == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID is required.");
			return;
		}

		JsonObject body;
		try {
			body = gson.fromJson(request.getReader(), JsonObject.class);
		} catch (JsonParseException e) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "Request body must be valid JSON.");
			return;
		}
		if (body == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "Request body is required.");
			return;
		}

		String locationName = jsonString(body, "locationName");
		String address = jsonString(body, "address");
		List<String> locationTypes;
		try {
			locationTypes = gson.fromJson(body.get("locationTypes"),
					new TypeToken<List<String>>() { }.getType());
		} catch (RuntimeException e) {
			locationTypes = null;
		}
		String validationError = validate(locationName, address, locationTypes);
		if (validationError != null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, validationError);
			return;
		}

		try {
			Location existing = locationDAO.getById(locationID);
			if (existing == null) {
				sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
				return;
			}
			existing.setLocationName(locationName.trim());
			existing.setAddress(address.trim());
			existing.setLocationTypes(locationTypes);
			locationDAO.update(existing);
			sendJson(response, HttpServletResponse.SC_OK, existing);
		} catch (SQLException e) {
			if (e.getErrorCode() == 1062) {
				sendError(response, HttpServletResponse.SC_CONFLICT,
						"A location with that name and address already exists.");
				return;
			}
			serverError(response, e);
		}
	}

	@Override
	protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (!requireAdmin(request, response)) {
			return;
		}
		Integer locationID = parseInt(request.getParameter("locationID"));
		if (locationID == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID is required.");
			return;
		}
		try {
			if (!locationDAO.delete(locationID)) {
				sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
				return;
			}
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("deleted", true);
			body.put("locationID", locationID);
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			serverError(response, e);
		}
	}

	private String validate(String name, String address, List<String> types) {
		if (name == null || name.isBlank()) {
			return "Location name is required.";
		}
		if (address == null || address.isBlank()) {
			return "Address is required.";
		}
		if (types == null || types.isEmpty()) {
			return "At least one location type is required.";
		}
		for (String type : types) {
			if (!LocationDAO.ALLOWED_TYPES.contains(type)) {
				return "Location type must be Restaurant, Study Spot, or Cafe.";
			}
		}
		return null;
	}

	private boolean requireAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
		HttpSession session = request.getSession(false);
		if (session == null || currentUserID(session) == null) {
			sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "You must be logged in.");
			return false;
		}
		if (!isAdmin(session)) {
			sendError(response, HttpServletResponse.SC_FORBIDDEN, "Admin access required.");
			return false;
		}
		return true;
	}

	private static Integer currentUserID(HttpSession session) {
		Object user = session.getAttribute("user");
		if (user instanceof User) {
			return ((User) user).getId();
		}
		Object id = session.getAttribute("userID");
		return id instanceof Integer ? (Integer) id : null;
	}

	private static boolean isAdmin(HttpSession session) {
		Object user = session.getAttribute("user");
		if (user instanceof User) {
			return ((User) user).getAdminStatus();
		}
		return Boolean.TRUE.equals(session.getAttribute("adminStatus"))
				|| Boolean.TRUE.equals(session.getAttribute("isAdmin"));
	}

	private static String jsonString(JsonObject json, String key) {
		return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsString() : null;
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private static Integer parseInt(String value) {
		try {
			return value == null ? null : Integer.valueOf(value.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Double parseDouble(String value) {
		try {
			return value == null ? null : Double.valueOf(value.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void sendJson(HttpServletResponse response, int status, Object body) throws IOException {
		response.setStatus(status);
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(gson.toJson(body));
	}

	private void sendError(HttpServletResponse response, int status, String message) throws IOException {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("error", message);
		sendJson(response, status, body);
	}

	private void serverError(HttpServletResponse response, SQLException e) throws IOException {
		e.printStackTrace();
		sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
				"Database error. Please try again.");
	}
}
