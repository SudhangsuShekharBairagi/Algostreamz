package com.dsaviz.service;

import com.dsaviz.config.MailProperties;
import com.dsaviz.entity.OtpPurpose;
import com.dsaviz.exception.MailDeliveryException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

@ExtendWith(OutputCaptureExtension.class)
class EmailServiceTests {

    @Test
    void sendsThroughBrevoWhenApiKeyIsConfigured() {
        MailProperties properties = mailProperties();
        properties.setBrevoApiKey("test-api-key");
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.brevo.com/v3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectProvider<JavaMailSender> mailSenders = mailSenderProvider(null);
        EmailService service = new EmailService(
                builder.build(), mailSenders, properties, mailEnvironment("test-api-key", "from@example.com"));
        service.loadTemplate();

        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "test-api-key"))
                .andRespond(withSuccess());

        service.sendOtpEmail("person@example.com", "123456", 10, OtpPurpose.LOGIN);

        server.verify();
    }

    @Test
    void fallsBackToSmtpWhenApiKeyIsNotConfigured() throws Exception {
        MailProperties properties = mailProperties();
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);
        ObjectProvider<JavaMailSender> mailSenders = mailSenderProvider(mailSender);
        EmailService service = new EmailService(
                RestClient.builder().baseUrl("https://api.brevo.com/v3").build(),
                mailSenders,
                properties,
                new MockEnvironment());
        service.loadTemplate();

        service.sendOtpEmail("person@example.com", "123456", 10, OtpPurpose.LOGIN);

        verify(mailSender).send(message);
        assertThat(message.getAllRecipients()).hasSize(1);
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("person@example.com");
    }

    @Test
    void logsHttpStatusAndRedactedResponseBodyTruncatedTo300Characters(CapturedOutput output) {
        String recipient = "person@example.com";
        String responseBody = "Rejected recipient " + recipient + ": " + "x".repeat(400);
        MailProperties properties = mailProperties();
        properties.setBrevoApiKey("test-api-key");
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.brevo.com/v3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailService service = new EmailService(
                builder.build(),
                mailSenderProvider(null),
                properties,
                mailEnvironment("test-api-key", "from@example.com"));
        service.loadTemplate();
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body(responseBody));

        assertThatThrownBy(() -> service.sendOtpEmail(recipient, "123456", 10, OtpPurpose.LOGIN))
                .isInstanceOf(MailDeliveryException.class)
                .hasMessage("Email delivery failed. Please try again later.");

        String outputText = output.getOut();
        assertThat(outputText).contains("status=400");
        assertThat(outputText).contains("Rejected recipient [redacted email]");
        assertThat(outputText).doesNotContain(recipient, "test-api-key");
        String logLine = outputText.lines()
                .filter(line -> line.contains("Brevo API request failed (status=400"))
                .findFirst()
                .orElseThrow();
        String loggedBody = logLine.substring(
                logLine.indexOf("responseBody=") + "responseBody=".length(),
                logLine.length() - 1);
        assertThat(loggedBody).hasSize(300);
        server.verify();
    }

    @Test
    void logsMailConfigurationAsBooleansWithoutValues(CapturedOutput output) {
        String apiKey = "test-api-key";
        String senderEmail = "sender@example.com";
        EmailService service = new EmailService(
                RestClient.builder().baseUrl("https://api.brevo.com/v3").build(),
                mailSenderProvider(null),
                mailProperties(),
                mailEnvironment(apiKey, senderEmail));

        service.loadTemplate();

        assertThat(output.getOut()).contains(
                "BREVO_API_KEY set=true, MAIL_FROM_EMAIL set=true");
        assertThat(output.getOut()).doesNotContain(apiKey, senderEmail);
    }

    @Test
    void logsAbsentMailConfigurationAsFalse(CapturedOutput output) {
        EmailService service = new EmailService(
                RestClient.builder().baseUrl("https://api.brevo.com/v3").build(),
                mailSenderProvider(null),
                mailProperties(),
                new MockEnvironment());

        service.loadTemplate();

        assertThat(output.getOut()).contains(
                "BREVO_API_KEY set=false, MAIL_FROM_EMAIL set=false");
    }

    private static MailProperties mailProperties() {
        MailProperties properties = new MailProperties();
        properties.setFromEmail("no-reply@example.com");
        properties.setFromName("Algostreamz");
        properties.setAppName("Algostreamz");
        return properties;
    }

    private static ObjectProvider<JavaMailSender> mailSenderProvider(JavaMailSender mailSender) {
        StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
        if (mailSender != null) {
            beanFactory.addBean("mailSender", mailSender);
        }
        return beanFactory.getBeanProvider(JavaMailSender.class);
    }

    private static Environment mailEnvironment(String apiKey, String fromEmail) {
        return new MockEnvironment()
                .withProperty("BREVO_API_KEY", apiKey)
                .withProperty("MAIL_FROM_EMAIL", fromEmail);
    }
}
