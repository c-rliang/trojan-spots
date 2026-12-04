package service;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class RegistrationServiceTest {

	private String validate(String username, String email, String password, String confirmation) {
		return RegistrationService.validate("Tommy", "Trojan", username, email, password, confirmation);
	}

	@Test
	void acceptsValidDetailsAndUppercaseUSCDomain() {
		assertNull(validate("tommy_trojan", "Tommy.Trojan+spots@USC.EDU", "Trojan12", "Trojan12"));
	}

	@Test
	void requiresEachName() {
		assertNotNull(RegistrationService.validate(null, "Trojan", "tommy", "tommy@usc.edu", "Trojan12", "Trojan12"));
		assertNotNull(RegistrationService.validate("Tommy", " ", "tommy", "tommy@usc.edu", "Trojan12", "Trojan12"));
	}

	@Test
	void respectsNameAndEmailDatabaseLengths() {
		assertNull(RegistrationService.validate("a".repeat(50), "b".repeat(50), "tommy", "tommy@usc.edu",
				"Trojan12", "Trojan12"));
		assertNotNull(RegistrationService.validate("a".repeat(51), "Trojan", "tommy", "tommy@usc.edu",
				"Trojan12", "Trojan12"));
		assertNotNull(RegistrationService.validate("Tommy", "b".repeat(51), "tommy", "tommy@usc.edu",
				"Trojan12", "Trojan12"));
		assertNull(validate("tommy", "a".repeat(92) + "@usc.edu", "Trojan12", "Trojan12"));
		assertNotNull(validate("tommy", "a".repeat(93) + "@usc.edu", "Trojan12", "Trojan12"));
	}

	@Test
	void preservesUsernameRules() {
		for (String username : new String[] { "", "ab", "a".repeat(31), "tommy trojan", "tommy@usc.edu" }) {
			assertNotNull(validate(username, "tommy@usc.edu", "Trojan12", "Trojan12"), username);
		}
		assertNull(validate("t.t-123_", "tommy@usc.edu", "Trojan12", "Trojan12"));
	}

	@Test
	void rejectsMalformedAndLookalikeEmails() {
		for (String email : new String[] { "", "tommy", "tommy@gmail.com", "tommy@notusc.edu",
				"tommy@usc.edu.evil.com", "tommy@sub.usc.edu", "tommy@@usc.edu", "@usc.edu",
				".tommy@usc.edu", "tommy.@usc.edu", "tommy..trojan@usc.edu", "tom my@usc.edu" }) {
			assertNotNull(validate("tommy", email, "Trojan12", "Trojan12"), email);
		}
	}

	@Test
	void preservesExistingPasswordLengthAndCompositionRules() {
		for (String password : new String[] { "", "Abc12", "Trojan1", "abcdefgh", "12345678", "!!!!!!!!",
				"a1" + "x".repeat(127) }) {
			assertNotNull(validate("tommy", "tommy@usc.edu", password, password));
		}
		assertNull(validate("tommy", "tommy@usc.edu", "Trojan12", "Trojan12"));
		String maximum = "a1" + "x".repeat(126);
		assertNull(validate("tommy", "tommy@usc.edu", maximum, maximum));
		assertNull(validate("tommy", "tommy@usc.edu", "ééééééé1", "ééééééé1"));
	}

	@Test
	void rejectsMissingAndMismatchedPasswords() {
		assertNotNull(validate("tommy", "tommy@usc.edu", null, null));
		assertNotNull(validate("tommy", "tommy@usc.edu", "Trojan12", null));
		assertNotNull(validate("tommy", "tommy@usc.edu", "Trojan12", "Different12"));
	}

	@Test
	void comparesPasswordsWithoutTrimming() {
		assertNull(validate("tommy", "tommy@usc.edu", " Trojan12 ", " Trojan12 "));
		assertNotNull(validate("tommy", "tommy@usc.edu", " Trojan12 ", "Trojan12"));
	}
}
