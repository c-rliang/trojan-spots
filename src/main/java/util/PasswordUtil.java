package util;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class PasswordUtil {
	private static final int ITERATIONS = 65536;
	private static final int KEY_LENGTH = 256;

	// Turns a plain password into "salt:hash" text that is safe to store
	public static String hash(String password) {
		try {
			byte[] salt = new byte[16];
			new SecureRandom().nextBytes(salt);
			byte[] hash = pbkdf2(password.toCharArray(), salt);
			return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(hash);
		} catch (Exception e) {
			throw new RuntimeException("Could not hash password", e);
		}
	}

	// Checks a typed password against a stored "salt:hash"
	public static boolean verify(String password, String stored) {
		try {
			String[] parts = stored.split(":");
			byte[] salt = Base64.getDecoder().decode(parts[0]);
			byte[] expected = Base64.getDecoder().decode(parts[1]);
			byte[] actual = pbkdf2(password.toCharArray(), salt);
			return MessageDigest.isEqual(expected, actual);
		} 
        catch (Exception e) {
			return false;
		}
	}

	private static byte[] pbkdf2(char[] password, byte[] salt) throws Exception {
		KeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH);
		return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
	}
}