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
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import dao.LocationDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.Location;
import model.OpeningHours;
import service.TrendingService;
import util.SessionUser;

/*
 * Locations API for the Explore map (reading needs no login; all responses are JSON):
 *   GET /api/locations                 -> {"locations": [...]}  every location, best rated first
 *   GET /api/locations?locationID=3    -> {"location": {...}}   one location, or 404
 *
 * Admin dashboard (admins only, JSON in and out):
 *   PUT    /api/locations?locationID=3  {"locationName", "address", "zipcode", "latitude", "longitude",
 *                                       "locationTypes": [...], "features": [...], "description"}
 *                                       -> {"location": {...}}  (features and description may be left out)
 *   DELETE /api/locations?locationID=3  -> {"deleted": true}  its reviews, hours and favorites go too
 *
 * Optional filters for the list (combine freely):
 *   q=leavey              name contains this text
 *   type=Cafe             repeat for several types; a location matches if it has ANY of them
 *   feature=Wi-Fi         repeat for several features; a location must have ALL of them
 *   minRating=4           average rating is at least this (0 to 5)
 * Allowed type/feature values are the standard tags in model.LocationTag (also served by GET /api/tags).
 *
 * Errors come back as {"error": "..."} with a 4xx/5xx status.
 */
@WebServlet("/api/locations")
public class LocationServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final LocationDAO locationDAO = new LocationDAO();
	private final Gson gson = new Gson();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		try {
			String idParam = request.getParameter("locationID");
			if (idParam != null) {
				Integer locationID = parseInt(idParam);
				if (locationID == null) {
					sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID must be a whole number.");
					return;
				}
				Location location = locationDAO.getById(locationID);
				if (location == null) {
					sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
					return;
				}
				Map<String, Object> body = new LinkedHashMap<>();
				body.put("location", toJson(location));
				sendJson(response, HttpServletResponse.SC_OK, body);
				return;
			}

			List<String> types = listParam(request, "type");
			if (!LocationDAO.ALLOWED_TYPES.containsAll(types)) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST,
						"type must be one of: " + String.join(", ", LocationDAO.ALLOWED_TYPES) + ".");
				return;
			}
			List<String> features = listParam(request, "feature");
			if (!LocationDAO.ALLOWED_FEATURES.containsAll(features)) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST,
						"feature must be one of: " + String.join(", ", LocationDAO.ALLOWED_FEATURES) + ".");
				return;
			}
			Double minRating = null;
			String ratingParam = trimToNull(request.getParameter("minRating"));
			if (ratingParam != null) {
				minRating = parseDouble(ratingParam);
				if (minRating == null || minRating < 0 || minRating > 5) {
					sendError(response, HttpServletResponse.SC_BAD_REQUEST, "minRating must be a number from 0 to 5.");
					return;
				}
			}
			String nameQuery = trimToNull(request.getParameter("q"));

			List<Map<String, Object>> list = new ArrayList<>();
			for (Location location : locationDAO.search(types, features, minRating, nameQuery)) {
				list.add(toJson(location));
			}
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("locations", list);
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

	@Override
	protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (!checkAdmin(request, response)) {
			return;
		}
		Integer locationID = parseInt(String.valueOf(request.getParameter("locationID")));
		if (locationID == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "locationID is required.");
			return;
		}
		// Only JSON is accepted, so a plain form on another site can't change a location
		String contentType = request.getContentType();
		if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json")) {
			sendError(response, HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE, "Send the changes as JSON.");
			return;
		}
		JsonObject json = readJson(request);
		if (json == null) {
			sendError(response, HttpServletResponse.SC_BAD_REQUEST, "The request body must be a JSON object.");
			return;
		}
		try {
			Location location = locationDAO.getById(locationID);
			if (location == null) {
				sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
				return;
			}
			String problem = applyChanges(location, json);
			if (problem != null) {
				sendError(response, HttpServletResponse.SC_BAD_REQUEST, problem);
				return;
			}
			try {
				if (!locationDAO.update(location)) {
					sendError(response, HttpServletResponse.SC_NOT_FOUND, "Location not found.");
					return;
				}
			} catch (SQLException e) {
				if (e.getErrorCode() == 1062) {
					sendError(response, HttpServletResponse.SC_CONFLICT,
							"Another location already has this name and address.");
					return;
				}
				throw e;
			}
			Map<String, Object> body = new LinkedHashMap<>();
			body.put("location", toJson(locationDAO.getById(locationID)));
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

	@Override
	protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (!checkAdmin(request, response)) {
			return;
		}
		Integer locationID = parseInt(String.valueOf(request.getParameter("locationID")));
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
			sendJson(response, HttpServletResponse.SC_OK, body);
		} catch (SQLException e) {
			e.printStackTrace();
			sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
		}
	}

	// ---------- admin helpers ----------

	// Sends 401 or 403 and returns false unless an admin is logged in
	private boolean checkAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (SessionUser.id(request) == null) {
			sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in.");
			return false;
		}
		if (!SessionUser.isAdmin(request)) {
			sendError(response, HttpServletResponse.SC_FORBIDDEN, "Admin access required.");
			return false;
		}
		return true;
	}

	// Checks the edited fields and copies them onto the location. Returns a message if something is wrong.
	private static String applyChanges(Location location, JsonObject json) {
		String name = trimToNull(stringOrNull(json.get("locationName")));
		if (name == null || name.length() > 100) {
			return "Please enter a name (up to 100 characters).";
		}
		String address = trimToNull(stringOrNull(json.get("address")));
		if (address == null || address.length() > 100) {
			return "Please enter an address (up to 100 characters).";
		}
		String zipcode = trimToNull(stringOrNull(json.get("zipcode")));
		if (zipcode == null || !zipcode.matches("\\d{5}")) {
			return "Zip codes are 5 digits.";
		}
		Double latitude = numberOrNull(json.get("latitude"));
		Double longitude = numberOrNull(json.get("longitude"));
		if (latitude == null || longitude == null || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
			return "Please place the location on the map.";
		}
		List<String> types = stringList(json.get("locationTypes"));
		if (types == null || types.isEmpty() || !LocationDAO.ALLOWED_TYPES.containsAll(types)) {
			return "Pick at least one location type (" + String.join(", ", LocationDAO.ALLOWED_TYPES) + ").";
		}
		List<String> features = json.has("features") ? stringList(json.get("features")) : new ArrayList<>();
		if (features == null || !LocationDAO.ALLOWED_FEATURES.containsAll(features)) {
			return "Features must be from: " + String.join(", ", LocationDAO.ALLOWED_FEATURES) + ".";
		}
		String description = trimToNull(stringOrNull(json.get("description")));
		if (description != null && description.length() > 500) {
			return "The description can be at most 500 characters.";
		}
		location.setLocationName(name);
		location.setAddress(address);
		location.setZipcode(zipcode);
		location.setLatitude(latitude);
		location.setLongitude(longitude);
		location.setLocationTypes(types);
		location.setFeatures(features);
		location.setDescription(description);
		return null;
	}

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

	private static Double numberOrNull(JsonElement value) {
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
			return null;
		}
		double d = value.getAsDouble();
		return Double.isFinite(d) ? d : null;
	}

	// The strings in a JSON array, without repeats; null if it isn't an array of strings
	private static List<String> stringList(JsonElement value) {
		if (value == null || !value.isJsonArray()) {
			return null;
		}
		List<String> list = new ArrayList<>();
		for (JsonElement item : value.getAsJsonArray()) {
			String text = stringOrNull(item);
			if (text == null) {
				return null;
			}
			if (!list.contains(text)) {
				list.add(text);
			}
		}
		return list;
	}

	// ---------- JSON helpers ----------

	// Field names match model.Location. createdTime is milliseconds since 1970 so JavaScript can do new Date(ms).
	static Map<String, Object> toJson(Location loc) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("locationID", loc.getLocationID());
		m.put("locationName", loc.getLocationName());
		m.put("address", loc.getAddress());
		m.put("city", loc.getCity());
		m.put("state", loc.getState());
		m.put("zipcode", loc.getZipcode());
		m.put("latitude", loc.getLatitude());
		m.put("longitude", loc.getLongitude());
		m.put("locationTypes", loc.getLocationTypes());
		m.put("features", loc.getFeatures());
		m.put("imageURL", loc.getImageURL());
		m.put("imageCredit", loc.getImageCredit());
		m.put("imageSourceURL", loc.getImageSourceURL());
		m.put("averageRating", loc.getAverageRating());
		m.put("reviewCount", loc.getReviewCount());
		// Trending this week (service.TrendingService, refreshed in the background)
		Integer recentReviews = TrendingService.recentReviews(loc.getLocationID());
		m.put("trending", recentReviews != null);
		m.put("recentReviews", recentReviews == null ? 0 : recentReviews);
		m.put("description", loc.getDescription());
		List<Map<String, Object>> hours = new ArrayList<>();
		for (OpeningHours h : loc.getHours()) {
			Map<String, Object> row = new LinkedHashMap<>();
			row.put("dayOfWeek", h.getDayOfWeek());
			row.put("openTime", h.getOpenTime());
			row.put("closeTime", h.getCloseTime());
			hours.add(row);
		}
		m.put("hours", hours);
		m.put("createdTime", loc.getCreatedTime() == null ? null : loc.getCreatedTime().getTime());
		return m;
	}

	// All non-blank values of a parameter that may be repeated, e.g. ?type=Cafe&type=Study%20Spot
	private static List<String> listParam(HttpServletRequest request, String name) {
		List<String> values = new ArrayList<>();
		String[] raw = request.getParameterValues(name);
		if (raw != null) {
			for (String value : raw) {
				String trimmed = trimToNull(value);
				if (trimmed != null && !values.contains(trimmed)) {
					values.add(trimmed);
				}
			}
		}
		return values;
	}

	private static String trimToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

	private static Integer parseInt(String value) {
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Double parseDouble(String value) {
		try {
			double d = Double.parseDouble(value.trim());
			return Double.isFinite(d) ? d : null;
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
}
