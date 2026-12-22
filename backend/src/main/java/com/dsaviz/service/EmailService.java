package com.dsaviz.service;

import com.dsaviz.config.MailProperties;
import com.dsaviz.entity.OtpPurpose;
import com.dsaviz.exception.MailDeliveryException;
import jakarta.annotation.PostConstruct;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Sends transactional mail through Brevo's HTTPS API when configured, otherwise SMTP.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final String UTF_8 = "UTF-8";
    private static final String DELIVERY_ERROR = "Email delivery failed. Please try again later.";
    private static final Pattern EMAIL_ADDRESS =
            Pattern.compile("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", Pattern.CASE_INSENSITIVE);

    private final RestClient brevoRestClient;
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final MailProperties properties;
    private final Environment environment;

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
        boolean apiKeySet = StringUtils.hasText(environment.getProperty("BREVO_API_KEY"));
        boolean senderEmailSet = StringUtils.hasText(environment.getProperty("MAIL_FROM_EMAIL"))
                || StringUtils.hasText(environment.getProperty("BREVO_SENDER_EMAIL"));
        log.info("BREVO_API_KEY set={}, MAIL_FROM_EMAIL set={}", apiKeySet, senderEmailSet);
    }

    public void sendOtpEmail(String toEmail, String code, int ttlMinutes, OtpPurpose purpose) {
        if (StringUtils.hasText(properties.getBrevoApiKey())) {
            sendThroughBrevo(toEmail, code, ttlMinutes, purpose);
            return;
        }

        sendThroughSmtp(toEmail, code, ttlMinutes, purpose);
    }

    private void sendThroughBrevo(String toEmail, String code, int ttlMinutes, OtpPurpose purpose) {
        Map<String, Object> payload = Map.of(
                "sender", Map.of("name", properties.getFromName(), "email", properties.getFromEmail()),
                "to", List.of(Map.of("email", toEmail)),
                "subject", subjectFor(purpose),
                "htmlContent", htmlBody(code, ttlMinutes, purpose),
                "textContent", plainTextBody(code, ttlMinutes, purpose));
        try {
            brevoRestClient.post()
                    .uri("/smtp/email")
                    .header("api-key", properties.getBrevoApiKey())
                    .body(payload)
                    .exchange((request, response) -> {
                        if (response.getStatusCode().isError()) {
                            String body = new String(
                                    response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                            String safeBody = redactEmails(body)
                                    .replace(properties.getBrevoApiKey(), "[redacted]");
                            if (safeBody.length() > 300) {
                                safeBody = safeBody.substring(0, 300);
                            }
                            log.error("Brevo API request failed (status={}, responseBody={})",
                                    response.getStatusCode().value(), safeBody);
                            throw new MailDeliveryException(DELIVERY_ERROR, null);
                        }
                        return response.getStatusCode();
                    });
            log.info("Sent {} OTP to {}", labelFor(purpose), mask(toEmail));
        } catch (MailDeliveryException ex) {
            throw ex;
        } catch (RestClientException ex) {
            Throwable rootCause = rootCause(ex);
            String message = redactEmails(rootCause.getMessage() == null ? "" : rootCause.getMessage());
            String apiKey = properties.getBrevoApiKey();
            if (StringUtils.hasText(apiKey)) {
                message = message.replace(apiKey, "[redacted]");
            }
            log.error("Brevo API request failed without response (rootCauseClass={}, message={})",
                    rootCause.getClass().getName(), message);
            throw new MailDeliveryException(DELIVERY_ERROR, ex);
        }
    }

    private void sendThroughSmtp(String toEmail, String code, int ttlMinutes, OtpPurpose purpose) {
        JavaMailSender mailSender = mailSenders.getIfAvailable();
        if (mailSender == null) {
            throw new MailDeliveryException(DELIVERY_ERROR, null);
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, UTF_8);
            helper.setFrom(properties.getFromName() + " <" + properties.getFromEmail() + ">");
            helper.setTo(toEmail);
            helper.setSubject(subjectFor(purpose));
            helper.setText(plainTextBody(code, ttlMinutes, purpose), false);
            helper.setText(htmlBody(code, ttlMinutes, purpose), true);

            mailSender.send(message);
            log.info("Sent {} OTP to {}", labelFor(purpose), mask(toEmail));
        } catch (MailException | jakarta.mail.MessagingException ex) {
            log.error("Failed to send OTP email to {}", mask(toEmail));
            throw new MailDeliveryException(DELIVERY_ERROR, ex);
        }
    }

    private static Throwable rootCause(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }

    private static String redactEmails(String value) {
        return EMAIL_ADDRESS.matcher(value).replaceAll("[redacted email]");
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
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    private static String escapeHtml(String raw) {
        return raw.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
