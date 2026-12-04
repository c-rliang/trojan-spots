package util;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dao.VerificationDAO;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import model.User;

/*
 * Email verification codes: a 6-digit code is emailed to the user, who types it into verify.html.
 *
 * The email is sent through the SMTP account set in db.properties (see db.properties.example):
 *   mail.smtp.host, mail.smtp.port, mail.username, mail.password, mail.from (optional)
 * For Gmail that's smtp.gmail.com, port 587, the Gmail address and a Gmail "app password".
 *
 * Without those settings, or if sending fails, the code is printed to the server console
 * (the Eclipse Console tab) instead, so verification can still be tested.
 */
public final class EmailVerification {
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final VerificationDAO verificationDAO = new VerificationDAO();

	// Sends in the background so signing up doesn't wait for the mail server
	private static final ExecutorService SENDER = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "TrojanSpots-email");
		thread.setDaemon(true);
		return thread;
	});

	private EmailVerification() {}

	// A random code from 000000 to 999999
	public static String newCode() {
		return String.format("%06d", RANDOM.nextInt(1_000_000));
	}

	public static boolean emailConfigured() {
		return AppConfig.get("mail.smtp.host") != null && AppConfig.get("mail.username") != null
				&& AppConfig.get("mail.password") != null;
	}

	// Makes a new code for this (unverified) account, saves it and emails it
	public static void sendNewCode(User user) throws SQLException {
		String code = newCode();
		verificationDAO.saveCode(user.getId(), code);
		if (!emailConfigured()) {
			System.out.println("[TrojanSpots] Email isn't set up in db.properties, so here is the verification code for "
					+ user.getEmail() + ": " + code);
			return;
		}
		SENDER.submit(() -> {
			try {
				send(user, code);
				System.out.println("[TrojanSpots] Sent a verification code to " + user.getEmail());
			} catch (MessagingException | RuntimeException e) {
				System.err.println("[TrojanSpots] Couldn't email the verification code to " + user.getEmail() + ": " + e
						+ "\n  Check the mail.* settings in db.properties. The code is: " + code);
			}
		});
	}

	private static void send(User user, String code) throws MessagingException {
		String host = AppConfig.get("mail.smtp.host");
		String port = AppConfig.get("mail.smtp.port") == null ? "587" : AppConfig.get("mail.smtp.port");
		String username = AppConfig.get("mail.username");
		// Gmail shows app passwords in groups of four ("abcd efgh ijkl mnop"); the spaces aren't part of it
		String password = AppConfig.get("mail.password").replace(" ", "");
		String from = AppConfig.get("mail.from") == null ? username : AppConfig.get("mail.from");

		Properties props = new Properties();
		props.put("mail.smtp.host", host);
		props.put("mail.smtp.port", port);
		props.put("mail.smtp.auth", "true");
		if ("465".equals(port)) {
			props.put("mail.smtp.ssl.enable", "true");
		} else {
			props.put("mail.smtp.starttls.enable", "true");
			props.put("mail.smtp.starttls.required", "true");
		}
		props.put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
		props.put("mail.smtp.connectiontimeout", "10000");
		props.put("mail.smtp.timeout", "10000");
		props.put("mail.smtp.writetimeout", "10000");

		Session session = Session.getInstance(props, new Authenticator() {
			@Override
			protected PasswordAuthentication getPasswordAuthentication() {
				return new PasswordAuthentication(username, password);
			}
		});

		String name = user.getFirstName() == null || user.getFirstName().isBlank() ? "Trojan" : user.getFirstName();
		int minutes = VerificationDAO.CODE_MINUTES;
		String text = "Hi " + name + ",\n\n"
				+ "Your Trojan Spots verification code is:\n\n"
				+ "    " + code + "\n\n"
				+ "Enter it on the Verify Email page. It works for " + minutes + " minutes.\n\n"
				+ "If you didn't create a Trojan Spots account, you can ignore this email.\n\n"
				+ "Fight On!\nTrojan Spots";
		String html = "<div style=\"font-family:Arial,Helvetica,sans-serif;max-width:520px;color:#1c1a14\">"
				+ "<div style=\"background:#990000;color:#ffffff;padding:16px 20px;border-radius:12px 12px 0 0;"
				+ "font-size:20px;font-weight:bold\">Trojan Spots</div>"
				+ "<div style=\"background:#fff6d7;padding:20px;border-radius:0 0 12px 12px\">"
				+ "<p>Hi " + escape(name) + ",</p>"
				+ "<p>Your Trojan Spots verification code is:</p>"
				+ "<p style=\"font-size:34px;font-weight:bold;letter-spacing:8px;color:#990000;margin:18px 0\">"
				+ code + "</p>"
				+ "<p>Enter it on the Verify Email page. It works for " + minutes + " minutes.</p>"
				+ "<p style=\"font-size:13px;color:#6b6250\">If you didn't create a Trojan Spots account, you can ignore this email.</p>"
				+ "</div></div>";

		MimeBodyPart textPart = new MimeBodyPart();
		textPart.setText(text, "UTF-8");
		MimeBodyPart htmlPart = new MimeBodyPart();
		htmlPart.setContent(html, "text/html; charset=UTF-8");
		MimeMultipart body = new MimeMultipart("alternative");
		body.addBodyPart(textPart);
		body.addBodyPart(htmlPart);

		MimeMessage message = new MimeMessage(session);
		try {
			message.setFrom(new InternetAddress(from, "Trojan Spots", "UTF-8"));
		} catch (java.io.UnsupportedEncodingException e) {
			message.setFrom(new InternetAddress(from));
		}
		message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(user.getEmail()));
		message.setSubject(code + " is your Trojan Spots verification code", "UTF-8");
		message.setContent(body);
		Transport.send(message);
	}

	private static String escape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}
}
