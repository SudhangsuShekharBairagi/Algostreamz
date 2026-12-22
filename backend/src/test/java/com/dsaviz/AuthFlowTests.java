package com.dsaviz;

import com.dsaviz.dto.ChangePasswordRequest;
import com.dsaviz.entity.User;
import com.dsaviz.entity.Role;
import com.dsaviz.entity.OtpPurpose;
import com.dsaviz.repository.UserRepository;
<<<<<<< HEAD
import com.dsaviz.service.EmailService;
=======
import com.dsaviz.security.JwtService;
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
<<<<<<< HEAD
=======
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowTests {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private EmailService emailService;

    @BeforeEach
    void reset() {
        userRepository.deleteAll();
    }

    @Test
    void registerThenVerifyThenUseToken() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"Ada@Example.com","password":"%s"}""".formatted(PASSWORD))))
                .andExpect(status().isCreated());

        User stored = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        assertThat(stored.isEmailVerified()).isFalse();
        assertThat(stored.getPasswordHash()).isNotEqualTo(PASSWORD);

        String code = capturedCode();

        // Unverified accounts cannot sign in yet.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"ada@example.com","password":"%s"}""".formatted(PASSWORD))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"ada@example.com","code":"000000"}""")))
                .andExpect(status().isBadRequest());

        MvcResult verified = mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"ada@example.com","code":"%s"}""".formatted(code))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.emailVerified").value(true))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.authProvider").value("LOCAL"))
                .andReturn();

        String token = body(verified).get("token").asText();
        assertThat(token).isNotBlank();
        assertThat(userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow().isEmailVerified())
                .isTrue();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"ada@example.com","password":"%s"}""".formatted(PASSWORD))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"));

        User user = userRepository.findByEmailIgnoreCase("ada@example.com").orElseThrow();
        mockMvc.perform(get("/api/admin/ping").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        user.setRole(Role.ADMIN);
        userRepository.save(user);
        mockMvc.perform(get("/api/admin/ping").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("pong"));

        user.setEnabled(false);
        userRepository.save(user);

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointRejectsMissingAndForgedTokens() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesTheCurrentToken() throws Exception {
        Account account = createVerifiedAccount("logout@example.com", PASSWORD);

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(account.token())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/logout").header("Authorization", bearer(account.token())))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(account.token())))
                .andExpect(status().isUnauthorized());
        assertThat(userRepository.findById(account.userId()).orElseThrow().getTokenVersion()).isEqualTo(1);
    }

    @Test
    void passwordChangeRevokesTheCurrentToken() throws Exception {
        Account account = createVerifiedAccount("password-change@example.com", PASSWORD);

        mockMvc.perform(put("/api/profile/password")
                .header("Authorization", bearer(account.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                        new ChangePasswordRequest(PASSWORD, "new-password", "new-password"))))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(account.token())))
                .andExpect(status().isUnauthorized());

        User changed = userRepository.findById(account.userId()).orElseThrow();
        assertThat(changed.getTokenVersion()).isEqualTo(1);
        assertThat(passwordEncoder.matches("new-password", changed.getPasswordHash())).isTrue();
    }

    @Test
    void unknownEmailAndWrongPasswordAreIndistinguishable() throws Exception {
        register("grace@example.com", PASSWORD);

        String unknown = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"nobody@example.com","password":"whatever-password"}""")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        String wrongPassword = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"grace@example.com","password":"wrong-password-here"}""")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        // Identical apart from the timestamp: the endpoint must not reveal which emails
        // are registered. (The cost of the BCrypt check is equalised elsewhere.)
        assertThat(withoutTimestamp(unknown)).isEqualTo(withoutTimestamp(wrongPassword));
    }

    @Test
    void duplicateRegistrationConflicts() throws Exception {
        register("alan@example.com", PASSWORD);
        String code = capturedCode();
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"alan@example.com","code":"%s"}""".formatted(code))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"alan@example.com","password":"another-password"}""")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Registration could not be completed."));
    }

    @Test
    void resendIsRateLimitedByCooldown() throws Exception {
        register("edsger@example.com", PASSWORD);

        // Registration already consumed the cooldown window, so an immediate "resend" -
        // the click someone makes when the first email looks lost - still has the same
        // public response as a resend for an address with no account.
        mockMvc.perform(post("/api/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"edsger@example.com"}""")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(
                        "If that address needs a code, one is on its way."));
    }

    @Test
    void resendForUnknownAddressStillReportsSuccess() throws Exception {
        mockMvc.perform(post("/api/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"ghost@example.com"}""")))
                .andExpect(status().isAccepted());

        verify(emailService, never()).sendOtpEmail(
                anyString(), anyString(), anyInt(), any(OtpPurpose.class));
    }

    @Test
    void passwordlessSignInWithSingleUseCode() throws Exception {
        register("barbara@example.com", PASSWORD);
        String verifyCode = capturedCode();

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"barbara@example.com","code":"%s"}""".formatted(verifyCode))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/otp/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"barbara@example.com"}""")))
                .andExpect(status().isAccepted());

        String loginCode = capturedCode();
        assertThat(loginCode).isNotEqualTo(verifyCode);
        assertThat(capturedPurpose()).isEqualTo(OtpPurpose.LOGIN);

        mockMvc.perform(post("/api/auth/otp/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"barbara@example.com"}""")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value(
                        "If that address needs a code, one is on its way."));
        assertThat(capturedCode()).isEqualTo(loginCode);

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"barbara@example.com","code":"%s"}""".formatted(loginCode))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"barbara@example.com","code":"%s"}""".formatted(loginCode))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        // Replaying a spent code must fail.
        mockMvc.perform(post("/api/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"barbara@example.com","code":"%s"}""".formatted(loginCode))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void validationRejectsMalformedInput() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"not-an-email","password":"short"}""")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"ada@example.com","password":"short"}""")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    private Account createVerifiedAccount(String email, String password) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setEmailVerified(true);
        User saved = userRepository.save(user);
        return new Account(saved.getId(), jwtService.issue(saved));
    }

    private void register(String email, String password) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("""
                                {"email":"%s","password":"%s"}""".formatted(email, password))))
                .andExpect(status().isCreated());
    }

    private String capturedCode() {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendOtpEmail(
                anyString(), captor.capture(), anyInt(), any(OtpPurpose.class));
        List<String> codes = captor.getAllValues();
        return codes.get(codes.size() - 1);
    }

    private OtpPurpose capturedPurpose() {
        ArgumentCaptor<OtpPurpose> captor = ArgumentCaptor.forClass(OtpPurpose.class);
        verify(emailService, atLeastOnce()).sendOtpEmail(
                anyString(), anyString(), anyInt(), captor.capture());
        List<OtpPurpose> purposes = captor.getAllValues();
        return purposes.get(purposes.size() - 1);
    }

    /** JSON ignores whitespace, so text blocks can be passed through as-is. */
    private String json(String body) {
        return body.strip();
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    /** Drops the one field that legitimately differs between two otherwise equal errors. */
    private String withoutTimestamp(String json) throws Exception {
        ObjectNode node = (ObjectNode) objectMapper.readTree(json);
        node.remove("timestamp");
        return node.toString();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private record Account(Long userId, String token) {
    }
}
