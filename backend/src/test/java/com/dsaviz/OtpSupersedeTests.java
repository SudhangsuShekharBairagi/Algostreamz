package com.dsaviz;

import com.dsaviz.config.OtpProperties;
import com.dsaviz.entity.OtpCode;
import com.dsaviz.entity.OtpPurpose;
import com.dsaviz.repository.OtpCodeRepository;
import com.dsaviz.service.EmailService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Covers the case the default cooldown makes untestable: what happens to a code once a
 * newer one has been emailed. The cooldown is zeroed here so a resend can actually happen
 * inside a single test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "app.otp.resend-cooldown-seconds=0",
        "app.otp.max-per-hour-per-email=50"
})
class OtpSupersedeTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OtpCodeRepository otpCodeRepository;

    @Autowired
    private OtpProperties otpProperties;

    @MockBean
    private EmailService emailService;

    @Test
    void issuingANewCodeRetiresThePrevious() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"linus@example.com","password":"correct-horse-battery"}"""))
                .andExpect(status().isCreated());
        String first = codeFromLastEmail();

        mockMvc.perform(post("/api/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"linus@example.com"}"""))
                .andExpect(status().isAccepted());
        String second = codeFromLastEmail();
        assertThat(second).isNotEqualTo(first);

        // The superseded code must no longer redeem.
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"linus@example.com","code":"%s"}""".formatted(first)))
                .andExpect(status().isBadRequest());

        // The current one must.
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"linus@example.com","code":"%s"}""".formatted(second)))
                .andExpect(status().isOk());
    }

    @Test
    void fiveWrongGuessesBurnTheCode() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"margaret@example.com","password":"correct-horse-battery"}"""))
                .andExpect(status().isCreated());
        String real = codeFromLastEmail();
        String wrong = real.equals("000000") ? "111111" : "000000";

        for (int attempt = 1; attempt <= 5; attempt++) {
            mockMvc.perform(post("/api/auth/verify-email")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"margaret@example.com","code":"%s"}""".formatted(wrong)))
                    .andExpect(status().isBadRequest());
        }

        // Locked out: the genuine code no longer works either.
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"margaret@example.com","code":"%s"}""".formatted(real)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void codesAreNotStoredInPlaintext() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"donald@example.com","password":"correct-horse-battery"}"""))
                .andExpect(status().isCreated());
        String emailed = codeFromLastEmail();

        // A database dump must not be replayable as a valid login, so only a digest is kept.
        List<OtpCode> rows = otpCodeRepository.findAllByEmailIgnoreCaseAndConsumedAtIsNull("donald@example.com");
        assertThat(rows).hasSize(1);
        OtpCode stored = rows.get(0);

        assertThat(stored.getCodeHash()).isNotEqualTo(emailed).doesNotContain(emailed);
        assertThat(stored.getCodeHash()).matches("[0-9a-f]{64}");
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(otpProperties.getPepper().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        assertThat(stored.getCodeHash()).isEqualTo(
                HexFormat.of().formatHex(mac.doFinal(emailed.getBytes(StandardCharsets.UTF_8))));
    }

    private String codeFromLastEmail() {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendOtpEmail(
                anyString(), captor.capture(), anyInt(), any(OtpPurpose.class));
        var codes = captor.getAllValues();
        return codes.get(codes.size() - 1);
    }
}
