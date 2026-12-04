package util;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/*
 * Local settings from src/main/java/db.properties (copy db.properties.example). The file is ignored by
 * git, so passwords stay on each teammate's computer. Eclipse copies it next to the compiled classes,
 * where it is read once when the app starts. Restart Tomcat after changing it.
 */
public final class AppConfig {
	private static final Properties PROPS = new Properties();

	static {
		try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream("db.properties")) {
			if (in != null) {
				PROPS.load(in);
			} else {
				System.err.println("[TrojanSpots] db.properties not found. Copy src/main/java/db.properties.example "
						+ "to db.properties, fill it in, then Project > Clean in Eclipse.");
			}
		} catch (IOException e) {
			System.err.println("[TrojanSpots] Could not read db.properties: " + e.getMessage());
		}
	}

	private AppConfig() {}

	// The setting, trimmed, or null when it's missing or blank
	public static String get(String key) {
		String value = PROPS.getProperty(key);
		if (value == null) {
			return null;
		}
		value = value.trim();
		return value.isEmpty() ? null : value;
	}

	// The setting exactly as written (for passwords), or null when it's missing
	public static String raw(String key) {
		return PROPS.getProperty(key);
	}
}
