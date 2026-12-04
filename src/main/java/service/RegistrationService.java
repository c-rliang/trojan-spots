package service;

import java.util.regex.Pattern;

// Registration rules. Username and password rules come from the existing account settings.
public final class RegistrationService {

	private static final Pattern USC_EMAIL = Pattern.compile(
			"[A-Za-z0-9!#$%&'*+/=?^_\\x60{|}~-]+(?:\\.[A-Za-z0-9!#$%&'*+/=?^_\\x60{|}~-]+)*@usc\\.edu",
			Pattern.CASE_INSENSITIVE);

	private RegistrationService() {}

	// Returns null when the details are valid, otherwise a message to show on the form.
	// The caller trims names, username and email, but never passwords.
	public static String validate(String firstName, String lastName, String username, String email,
			String password, String confirmPassword) {
		if (firstName == null || firstName.isBlank()) {
			return "Please enter your first name.";
		}
		if (lastName == null || lastName.isBlank()) {
			return "Please enter your last name.";
		}
		if (firstName.length() > 50 || lastName.length() > 50) {
			return "First and last names can each be at most 50 characters long.";
		}
		String problem = AccountService.validateUsername(username);
		if (problem != null) {
			return problem;
		}
		if (email == null || email.length() > 100 || !USC_EMAIL.matcher(email).matches()) {
			return "Please enter a valid USC email address ending in @usc.edu.";
		}
		problem = AccountService.validatePassword(password);
		if (problem != null) {
			return problem;
		}
		if (!password.equals(confirmPassword)) {
			return "The passwords don't match.";
		}
		return null;
	}
}
