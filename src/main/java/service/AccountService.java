package service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

/*
 * Rules for account details, shared by registration and the profile page's Account Settings.
 * Each validate method returns null when the value is fine, otherwise a message to show the user.
 */
public final class AccountService {

	public static final int USERNAME_MIN = 3;
	public static final int USERNAME_MAX = 30;
	public static final int PASSWORD_MIN = 8;
	public static final int PASSWORD_MAX = 128;
	public static final int PICTURE_URL_MAX = 500; // Users.profilePictureURL is VARCHAR(500)

	private static final Pattern USERNAME_CHARS = Pattern.compile("[A-Za-z0-9_.-]+");
	private static final Pattern HAS_LETTER = Pattern.compile(".*\\p{L}.*", Pattern.DOTALL);
	private static final Pattern HAS_DIGIT = Pattern.compile(".*\\d.*", Pattern.DOTALL);

	private AccountService() {}

	public static String validateUsername(String username) {
		if (username == null || username.isBlank()) {
			return "Please enter a username.";
		}
		if (username.length() < USERNAME_MIN || username.length() > USERNAME_MAX) {
			return "Usernames must be " + USERNAME_MIN + " to " + USERNAME_MAX + " characters long.";
		}
		if (!USERNAME_CHARS.matcher(username).matches()) {
			return "Usernames can only use letters, numbers, periods (.), dashes (-) and underscores (_).";
		}
		return null;
	}

	public static String validatePassword(String password) {
		if (password == null || password.length() < PASSWORD_MIN) {
			return "Passwords must be at least " + PASSWORD_MIN + " characters long.";
		}
		if (password.length() > PASSWORD_MAX) {
			return "Passwords can be at most " + PASSWORD_MAX + " characters long.";
		}
		if (!HAS_LETTER.matcher(password).matches() || !HAS_DIGIT.matcher(password).matches()) {
			return "Passwords need at least one letter and one number.";
		}
		return null;
	}

	// A link to a picture on the web (https://...). Uploading files isn't supported.
	public static String validatePictureURL(String url) {
		if (url.length() > PICTURE_URL_MAX) {
			return "That link is too long (at most " + PICTURE_URL_MAX + " characters).";
		}
		try {
			URI uri = new URI(url);
			String scheme = uri.getScheme();
			if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
					|| uri.getHost() == null) {
				return "Please enter a full web link to a picture, starting with https://";
			}
		} catch (URISyntaxException e) {
			return "That doesn't look like a web link. Please check it and try again.";
		}
		return null;
	}
}
