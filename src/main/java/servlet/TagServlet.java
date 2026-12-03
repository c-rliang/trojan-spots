package servlet;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.LocationTag;

/*
 * The standard location tags (model.LocationTag), grouped by category, for any page that shows
 * or picks tags: the Explore filters and chips today, an Add Location form later.
 *
 *   GET /api/tags -> {"categories": [
 *       {"key": "type", "label": "Location Type", "match": "any",
 *        "tags": [{"value": "Cafe", "label": "Cafe"}, {"value": "Restaurant", "label": "Food"}, ...]},
 *       {"key": "feature", "label": "Features", "match": "all", "tags": [...]}
 *   ]}
 *
 * "key" is the /api/locations query parameter for that category (?type=Cafe&feature=Wi-Fi);
 * "match" says whether a location needs any or all of the selected tags.
 */
@WebServlet("/api/tags")
public class TagServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;

	private final Gson gson = new Gson();

	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
		List<Map<String, Object>> categories = new ArrayList<>();
		for (LocationTag.Category category : LocationTag.Category.values()) {
			List<Map<String, Object>> tags = new ArrayList<>();
			for (LocationTag tag : LocationTag.inCategory(category)) {
				Map<String, Object> t = new LinkedHashMap<>();
				t.put("value", tag.getValue());
				t.put("label", tag.getLabel());
				tags.add(t);
			}
			Map<String, Object> c = new LinkedHashMap<>();
			c.put("key", category.getKey());
			c.put("label", category.getLabel());
			c.put("match", category.isMatchAll() ? "all" : "any");
			c.put("tags", tags);
			categories.add(c);
		}
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("categories", categories);

		response.setStatus(HttpServletResponse.SC_OK);
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(gson.toJson(body));
	}
}
