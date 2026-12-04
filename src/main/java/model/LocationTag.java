package model;

import java.util.ArrayList;
import java.util.List;

/*
 * The standard set of tags a location can have, in display order. This is the one list used by:
 *   - the Explore page's filters and the tag chips on each location (served by GET /api/tags)
 *   - LocationServlet, to check ?type= and ?feature= filter values
 *   - later: any form that creates or requests a location, so it offers the same choices
 *
 * "value" is what the database stores; "label" is what people see (e.g. Restaurant shows as "Food").
 * Values must match the SET definitions of Locations.locationType and Locations.features in
 * database/TrojanSpots.sql. To add a tag, add it here AND to that SET.
 */
public enum LocationTag {
	CAFE(Category.TYPE, "Cafe", "Cafe"),
	STUDY_SPOT(Category.TYPE, "Study Spot", "Study Spot"),
	RESTAURANT(Category.TYPE, "Restaurant", "Food"),

	WIFI(Category.FEATURE, "Wi-Fi", "Wi-Fi"),
	OUTLETS(Category.FEATURE, "Outlets", "Outlets"),
	OUTDOOR_SEATING(Category.FEATURE, "Outdoor Seating", "Outdoor Seating");

	public enum Category {
		// Locations.locationType: a location matches a filter if it has ANY of the selected types
		TYPE("type", "Location Type", false),
		// Locations.features: a location must have ALL of the selected features
		FEATURE("feature", "Features", true);

		private final String key;       // query parameter name in /api/locations
		private final String label;     // heading shown above the filter group
		private final boolean matchAll;

		Category(String key, String label, boolean matchAll) {
			this.key = key;
			this.label = label;
			this.matchAll = matchAll;
		}

		public String getKey() { return key; }
		public String getLabel() { return label; }
		public boolean isMatchAll() { return matchAll; }
	}

	private final Category category;
	private final String value;
	private final String label;

	LocationTag(Category category, String value, String label) {
		this.category = category;
		this.value = value;
		this.label = label;
	}

	public Category getCategory() { return category; }
	public String getValue() { return value; }
	public String getLabel() { return label; }

	// All tags in one category, in display order
	public static List<LocationTag> inCategory(Category category) {
		List<LocationTag> tags = new ArrayList<>();
		for (LocationTag tag : values()) {
			if (tag.category == category) {
				tags.add(tag);
			}
		}
		return tags;
	}

	// The stored values of one category, e.g. ["Cafe", "Study Spot", "Restaurant"]
	public static List<String> valuesIn(Category category) {
		List<String> result = new ArrayList<>();
		for (LocationTag tag : inCategory(category)) {
			result.add(tag.value);
		}
		return result;
	}

	public static boolean isValid(Category category, String value) {
		return valuesIn(category).contains(value);
	}
}
