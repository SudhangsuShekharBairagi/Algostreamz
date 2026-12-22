package com.dsaviz.service;

import com.dsaviz.config.MailProperties;
import com.dsaviz.entity.OtpPurpose;
import com.dsaviz.exception.MailDeliveryException;
import jakarta.annotation.PostConstruct;
import jakarta.mail.MessagingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final Pattern EMAIL_ADDRESS_PATTERN =
            Pattern.compile("(?i)[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}");
    private static final int MAX_RESPONSE_BODY_CHARS = 300;
    private static final int MAX_RESPONSE_BODY_BYTES = 4096;
    private static final String GENERIC_DELIVERY_ERROR = "Email delivery failed. Please try again later.";

    private final RestClient brevoRestClient;
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final MailProperties properties;
    private final Environment environment;
    private String htmlTemplate;

    public EmailService(
            RestClient brevoRestClient,
            ObjectProvider<JavaMailSender> mailSenders,
            MailProperties properties,
            Environment environment) {
        this.brevoRestClient = brevoRestClient;
        this.mailSenders = mailSenders;
        this.properties = properties;
        this.environment = environment;
    }

    @PostConstruct
    void loadTemplate() {
        try (var input = new ClassPathResource("templates/otp-email.html").getInputStream()) {
            htmlTemplate = new String(
                    input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not load the OTP email template.", ex);
        }
        log.info("Mail configuration: BREVO_API_KEY set={}, MAIL_FROM_EMAIL set={}",
                StringUtils.hasText(environment.getProperty("BREVO_API_KEY")),
                StringUtils.hasText(environment.getProperty("MAIL_FROM_EMAIL")));
    }

    public void sendOtpEmail(String toEmail, String code, int ttlMinutes, OtpPurpose purpose) {
        String fromEmail = mailFromEmail();
        if (!StringUtils.hasText(fromEmail)) {
            throw new MailDeliveryException("Mail sender email is not configured.", null);
        }

        if (StringUtils.hasText(properties.getBrevoApiKey())) {
            sendWithBrevo(toEmail, fromEmail, code, ttlMinutes, purpose);
        } else {
            sendWithSmtp(toEmail, fromEmail, code, ttlMinutes, purpose);
        }
    }

<<<<<<< HEAD
    private void sendWithBrevo(
            String toEmail,
            String fromEmail,
            String code,
            int ttlMinutes,
            OtpPurpose purpose) {
        String title = purposeTitle(purpose);
        Map<String, Object> payload = Map.of(
                "sender", Map.of(
                        "name", properties.getFromName(),
                        "email", fromEmail),
                "to", List.of(Map.of("email", toEmail)),
                "subject", subject(purpose),
                "textContent", plainTextBody(code, ttlMinutes, purpose),
                "htmlContent", htmlBody(code, ttlMinutes, title));

=======
    public void sendOtpEmail(String toEmail, String code, int ttlMinutes, OtpPurpose purpose) {
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312
        try {
            brevoRestClient.post()
                    .uri("/smtp/email")
                    .header("api-key", properties.getBrevoApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .exchange((request, response) -> {
                        if (response.getStatusCode().isError()) {
                            String responseBody = new String(
                                    response.getBody().readNBytes(MAX_RESPONSE_BODY_BYTES),
                                    StandardCharsets.UTF_8);
                            log.error("Brevo API request failed (status={}, responseBody={})",
                                    response.getStatusCode().value(),
                                    safeResponseBody(responseBody, toEmail));
                            throw new MailDeliveryException(GENERIC_DELIVERY_ERROR, null);
                        }
                        return null;
                    });
            log.info("Sent {} OTP email to recipient domain {}",
                    purpose.name().toLowerCase(), domainOf(toEmail));
        } catch (RestClientException ex) {
            log.error("Brevo API request failed before an HTTP response was received.");
            Throwable root = ex;
            while (root.getCause() != null) root = root.getCause();
            log.error("Brevo API request failed before a response: {} - {}",
                    root.getClass().getSimpleName(), root.getMessage());
            throw new MailDeliveryException(GENERIC_DELIVERY_ERROR, null);
        }
    }

    private void sendWithSmtp(
            String toEmail,
            String fromEmail,
            String code,
            int ttlMinutes,
            OtpPurpose purpose) {
        JavaMailSender mailSender = mailSenders.getIfAvailable();
        if (mailSender == null) {
            throw new MailDeliveryException("SMTP mail server is not configured.", null);
        }

        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(fromEmail, properties.getFromName());
            helper.setTo(toEmail);
<<<<<<< HEAD
            helper.setSubject(subject(purpose));
            helper.setText(plainTextBody(code, ttlMinutes, purpose), htmlBody(code, ttlMinutes,
                    purposeTitle(purpose)));
            mailSender.send(message);
            log.info("Sent {} OTP email to recipient domain {} via SMTP",
                    purpose.name().toLowerCase(), domainOf(toEmail));
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            log.error("SMTP email delivery failed for recipient domain {} (purpose={})",
                    domainOf(toEmail), purpose.name().toLowerCase());
            throw new MailDeliveryException("SMTP could not deliver the email. Check the mail server settings.", ex);
        }
    }

    private String mailFromEmail() {
        String configuredFromEmail = environment.getProperty("MAIL_FROM_EMAIL");
        return StringUtils.hasText(configuredFromEmail)
                ? configuredFromEmail
                : properties.getFromEmail();
    }

    private static String safeResponseBody(String body, String recipientEmail) {
        String safeBody = EMAIL_ADDRESS_PATTERN.matcher(body).replaceAll("[redacted email]");
        if (StringUtils.hasText(recipientEmail)) {
            safeBody = Pattern.compile(Pattern.quote(recipientEmail), Pattern.CASE_INSENSITIVE)
                    .matcher(safeBody)
                    .replaceAll("[redacted email]");
=======
            helper.setSubject(subjectFor(purpose));
            helper.setText(plainTextBody(code, ttlMinutes, purpose), false);
            helper.setText(htmlBody(code, ttlMinutes, purpose), true);

            mailSender.send(message);
            log.info("Sent {} OTP to {}", labelFor(purpose), mask(toEmail));
        } catch (MailException | jakarta.mail.MessagingException ex) {
            log.error("Failed to send OTP email to {}", mask(toEmail), ex);
            throw new MailDeliveryException("Could not send the email. Please try again shortly.", ex);
        }
    }

    private String subjectFor(OtpPurpose purpose) {
        return switch (purpose) {
            case LOGIN -> properties.getAppName() + " login code";
            case EMAIL_VERIFICATION -> "Verify your " + properties.getAppName() + " email address";
            case PASSWORD_RESET -> "Reset your " + properties.getAppName() + " password";
        };
    }

    private static String labelFor(OtpPurpose purpose) {
        return switch (purpose) {
            case LOGIN -> "login";
            case EMAIL_VERIFICATION -> "verification";
            case PASSWORD_RESET -> "password reset";
        };
    }

    private static String actionFor(OtpPurpose purpose) {
        return switch (purpose) {
            case LOGIN -> "sign in to your account";
            case EMAIL_VERIFICATION -> "finish creating your account";
            case PASSWORD_RESET -> "choose a new password";
        };
    }

    private static String headingFor(OtpPurpose purpose) {
        return switch (purpose) {
            case LOGIN -> "Your sign-in code";
            case EMAIL_VERIFICATION -> "Verify your email";
            case PASSWORD_RESET -> "Reset your password";
        };
    }

    private static String introFor(OtpPurpose purpose) {
        return switch (purpose) {
            case LOGIN -> "Enter this code on the sign-in screen to finish.";
            case EMAIL_VERIFICATION -> "Enter this code to finish setting up your account.";
            case PASSWORD_RESET -> "Enter this code to choose a new password.";
        };
    }

    private String plainTextBody(String code, int ttlMinutes, OtpPurpose purpose) {
        return "Your " + properties.getAppName() + " verification code is:\n\n"
                + "    " + code + "\n\n"
                + "Use this code to " + actionFor(purpose) + ". "
                + "The code expires in " + ttlMinutes + " minutes.\n\n"
                + "If you did not request this code you can safely ignore this email - "
                + "it will stop working on its own.\n";
    }

    private String htmlBody(String code, int ttlMinutes, OtpPurpose purpose) {
        String app = escapeHtml(properties.getAppName());

        return """
                <!doctype html>
                <html lang="en">
                <body style="margin:0;padding:32px 16px;background:#f1f5f9;font-family:-apple-system,Segoe UI,Roboto,Helvetica,Arial,sans-serif;">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:480px;margin:0 auto;background:#ffffff;border-radius:12px;padding:32px;">
                    <tr><td>
                      <h1 style="margin:0 0 4px;font-size:20px;color:#0f172a;">%1$s</h1>
                      <p style="margin:0 0 24px;font-size:14px;color:#64748b;">%2$s</p>
                      <div style="font-size:34px;font-weight:700;letter-spacing:10px;text-align:center;color:#0f172a;background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:20px 12px;">%3$s</div>
                      <p style="margin:24px 0 0;font-size:14px;line-height:1.6;color:#475569;">%4$s
                        This code expires in <strong>%5$d minutes</strong>.</p>
                      <p style="margin:16px 0 0;font-size:13px;line-height:1.6;color:#94a3b8;">
                        If you did not request this code you can safely ignore this email - it will stop working on its own.</p>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(app, headingFor(purpose), escapeHtml(code), introFor(purpose), ttlMinutes);
    }

    /** Logs the local part only partially, to keep addresses out of logs. */
    private static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***" + (at >= 0 ? email.substring(at) : "");
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312
        }
        safeBody = safeBody.replaceAll("[\\r\\n\\t]", " ");
        return safeBody.length() > MAX_RESPONSE_BODY_CHARS
                ? safeBody.substring(0, MAX_RESPONSE_BODY_CHARS)
                : safeBody;
    }

    private String subject(OtpPurpose purpose) {
        return switch (purpose) {
            case EMAIL_VERIFICATION -> "Verify your " + properties.getAppName() + " email address";
            case LOGIN -> properties.getAppName() + " login code";
            case PASSWORD_RESET -> properties.getAppName() + " password reset code";
        };
    }

    private String plainTextBody(String code, int ttlMinutes, OtpPurpose purpose) {
        String action = switch (purpose) {
            case EMAIL_VERIFICATION -> "finish creating your account";
            case LOGIN -> "sign in to your account";
            case PASSWORD_RESET -> "reset your password";
        };
        return "Your " + properties.getAppName() + " " + purposeTitle(purpose).toLowerCase()
                + " code is: " + code + "\n\nUse this code to " + action + ". "
                + "The code expires in " + ttlMinutes + " minutes. If you did not request this code, "
                + "you can safely ignore this email.";
    }

    private String htmlBody(String code, int ttlMinutes, String purposeTitle) {
        return htmlTemplate
                .replace("{{OTP}}", escapeHtml(code))
                .replace("{{PURPOSE_TITLE}}", escapeHtml(purposeTitle))
                .replace("{{EXPIRY_MINUTES}}", Integer.toString(ttlMinutes));
    }

    private static String purposeTitle(OtpPurpose purpose) {
        return switch (purpose) {
            case EMAIL_VERIFICATION -> "Verify your email";
            case LOGIN -> "Your sign-in code";
            case PASSWORD_RESET -> "Reset your password";
        };
    }

<<<<<<< HEAD
    private static String domainOf(String email) {
        int at = email.indexOf('@');
        return at < 0 ? "unknown" : email.substring(at + 1);
    }

=======
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312
    private static String escapeHtml(String raw) {
        return raw.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
