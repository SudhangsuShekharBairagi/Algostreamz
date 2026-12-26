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

//    private void sendThroughSmtp(String toEmail, String code, int ttlMinutes, OtpPurpose purpose) {
//        JavaMailSender mailSender = mailSenders.getIfAvailable();
//        if (mailSender == null) {
//            throw new MailDeliveryException(DELIVERY_ERROR, null);
//        }
//        try {
//            MimeMessage message = mailSender.createMimeMessage();
//            MimeMessageHelper helper = new MimeMessageHelper(message, false, UTF_8);
//            helper.setFrom(properties.getFromName() + " <" + properties.getFromEmail() + ">");
//            helper.setTo(toEmail);
//            helper.setSubject(subjectFor(purpose));
//            helper.setText(plainTextBody(code, ttlMinutes, purpose), false);
//            helper.setText(htmlBody(code, ttlMinutes, purpose), true);
//
//            mailSender.send(message);
//            log.info("Sent {} OTP to {}", labelFor(purpose), mask(toEmail));
//        } catch (MailException | jakarta.mail.MessagingException ex) {
//            log.error("Failed to send OTP email to {}", mask(toEmail));
//            throw new MailDeliveryException(DELIVERY_ERROR, ex);
//        }
//    }

    private void sendThroughSmtp(String toEmail, String code, int ttlMinutes, OtpPurpose purpose) {
        JavaMailSender mailSender = mailSenders.getIfAvailable();
        if (mailSender == null) {
            throw new MailDeliveryException(DELIVERY_ERROR, null);
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            // true = multipart, so plain text and HTML can both be sent
            MimeMessageHelper helper = new MimeMessageHelper(message, true, UTF_8);
            helper.setFrom(properties.getFromName() + " <" + properties.getFromEmail() + ">");
            helper.setTo(toEmail);
            helper.setSubject(subjectFor(purpose));
            helper.setText(plainTextBody(code, ttlMinutes, purpose), htmlBody(code, ttlMinutes, purpose));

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

//    private String subjectFor(OtpPurpose purpose) {
//        return switch (purpose) {
//            case LOGIN -> properties.getAppName() + " login code";
//            case EMAIL_VERIFICATION -> "Verify your " + properties.getAppName() + " email address";
//            case PASSWORD_RESET -> "Reset your " + properties.getAppName() + " password";
//        };
//    }

    private String subjectFor(OtpPurpose purpose) {
        String app = properties.getAppName();
        return switch (purpose) {
            case LOGIN -> "Your " + app + " login verification code";
            case EMAIL_VERIFICATION -> "Your " + app + " email verification code";
            case PASSWORD_RESET -> "Your " + app + " password reset verification code";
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

        // %1$s app, %2$s heading, %3$s code, %4$s intro, %5$d minutes
        return """
                <!doctype html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                </head>
                <body style="margin:0;padding:0;background:#eef2ff;font-family:-apple-system,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;">
                  <div style="display:none;max-height:0;overflow:hidden;opacity:0;">Your %1$s verification code is inside. It expires in %5$d minutes.</div>
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#eef2ff;">
                    <tr><td align="center" style="padding:32px 16px;">
                      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:480px;background:#ffffff;border-radius:16px;overflow:hidden;">
                        <tr><td style="background:#1e1b4b;padding:20px 32px;font-size:18px;font-weight:700;color:#ffffff;">%1$s</td></tr>
                        <tr><td style="padding:32px;">
                          <h1 style="margin:0 0 8px;font-size:24px;color:#0f172a;">%2$s</h1>
                          <p style="margin:0 0 24px;font-size:15px;line-height:1.6;color:#475569;">%4$s</p>
                          <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                            <tr><td align="center" style="background:#f5f3ff;border:2px dashed #6366f1;border-radius:12px;padding:20px 8px;">
                              <span style="display:inline-block;font-family:Consolas,Menlo,'Courier New',monospace;font-size:36px;font-weight:700;letter-spacing:8px;color:#312e81;-webkit-user-select:all;user-select:all;">%3$s</span>
                              <div style="margin-top:8px;font-size:13px;color:#4f46e5;">Press and hold, or double-click, the code to copy it</div>
                            </td></tr>
                          </table>
                          <p style="margin:24px 0 0;font-size:14px;line-height:1.6;color:#475569;">This code expires in <strong>%5$d minutes</strong>. Never share it with anyone.</p>
                          <p style="margin:20px 0 0;padding-top:20px;border-top:1px solid #e2e8f0;font-size:13px;line-height:1.6;color:#64748b;">If you did not request this code, you can safely ignore this email.</p>
                        </td></tr>
                      </table>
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
