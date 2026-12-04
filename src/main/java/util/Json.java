package util;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/*
 * Small JSON helpers shared by the account and report servlets.
 * Errors are sent the same way as everywhere else on the site: {"error": "..."} with a 4xx/5xx status.
 */
public final class Json {
	private static final Gson GSON = new Gson();

	private Json() {}

	// The request body as a JSON object, or null if it isn't one
	public static JsonObject read(HttpServletRequest request) throws IOException {
		StringBuilder sb = new StringBuilder();
		request.setCharacterEncoding("UTF-8");
		try (BufferedReader reader = request.getReader()) {
			String line;
			while ((line = reader.readLine()) != null) {
				sb.append(line).append('\n');
			}
		}
		try {
			JsonElement el = JsonParser.parseString(sb.toString());
			return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
		} catch (JsonParseException e) {
			return null;
		}
	}

	// A text field, trimmed; null when missing
	public static String string(JsonObject json, String key) {
		JsonElement el = json.get(key);
		if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
			return null;
		}
		return el.getAsString().trim();
	}

	// A text field exactly as typed (for passwords, where spaces count); null when missing
	public static String raw(JsonObject json, String key) {
		JsonElement el = json.get(key);
		if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
			return null;
		}
		return el.getAsString();
	}

	public static Integer integer(JsonObject json, String key) {
		JsonElement el = json.get(key);
		if (el == null || el.isJsonNull() || !el.isJsonPrimitive()) {
			return null;
		}
		try {
			double value = el.getAsDouble();
			return value == Math.rint(value) ? (int) value : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public static Integer parseInt(String value) {
		if (value == null) {
			return null;
		}
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public static void send(HttpServletResponse response, int status, Object body) throws IOException {
		response.setStatus(status);
		response.setHeader("Cache-Control", "no-store");
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(GSON.toJson(body));
	}

	public static void error(HttpServletResponse response, int status, String message) throws IOException {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("error", message);
		send(response, status, body);
	}

	public static void serverError(HttpServletResponse response, Exception e) throws IOException {
		e.printStackTrace();
		error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error. Please try again.");
	}
}
