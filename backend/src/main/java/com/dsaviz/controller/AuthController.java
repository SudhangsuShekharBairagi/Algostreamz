package com.dsaviz.controller;

import com.dsaviz.dto.AuthResponse;
import com.dsaviz.dto.ForgotPasswordRequest;
import com.dsaviz.dto.LoginRequest;
import com.dsaviz.dto.MessageResponse;
import com.dsaviz.dto.PasswordResetRequest;
import com.dsaviz.dto.RegisterRequest;
import com.dsaviz.dto.ResendOtpRequest;
import com.dsaviz.dto.UserResponse;
import com.dsaviz.dto.VerifyEmailRequest;
import com.dsaviz.security.AuthPrincipal;
import com.dsaviz.service.AuthRateLimitService;
import com.dsaviz.service.AuthService;
import com.dsaviz.util.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Email + password accounts, gated by a one-time code sent through Brevo.
 *
 * Contract documented in {@code docs/auth-api.md}. All responses share one error shape:
 * {@code {timestamp, status, error, message, path, fieldErrors}}.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** Deliberately identical for "unknown", "already verified" and "too soon". */
    private static final String GENERIC_EMAIL_SENT =
            "If that address needs a code, one is on its way.";

    /** Same anti-enumeration guarantee as {@link #GENERIC_EMAIL_SENT}. */
    private static final String GENERIC_RESET_SENT =
            "If that address has an account, a reset code is on its way.";

    private final AuthService authService;
    private final AuthRateLimitService rateLimitService;

    public AuthController(AuthService authService, AuthRateLimitService rateLimitService) {
        this.authService = authService;
        this.rateLimitService = rateLimitService;
    }

    @PostMapping("/register")
    public ResponseEntity<MessageResponse> register(@Valid @RequestBody RegisterRequest request,
                                                     HttpServletRequest servletRequest) {
        rateLimitService.check("register", ClientIpResolver.resolve(servletRequest), request.email());
        authService.register(request, ClientIpResolver.resolve(servletRequest));
        return ResponseEntity
                .created(URI.create("/api/auth/me"))
                .body(new MessageResponse(GENERIC_EMAIL_SENT));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<AuthResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request,
                                                    HttpServletRequest servletRequest) {
        rateLimitService.check("verify-email", ClientIpResolver.resolve(servletRequest), request.email());
        return ResponseEntity.ok(authService.verifyEmail(request));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<MessageResponse> resendVerification(@Valid @RequestBody ResendOtpRequest request,
                                                              HttpServletRequest servletRequest) {
        rateLimitService.check("resend-verification", ClientIpResolver.resolve(servletRequest), request.email());
        authService.resendVerificationEmail(request.email(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.accepted().body(new MessageResponse(GENERIC_EMAIL_SENT));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest servletRequest) {
        rateLimitService.check("login", ClientIpResolver.resolve(servletRequest), request.email());
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/otp/request")
    public ResponseEntity<MessageResponse> requestLoginOtp(@Valid @RequestBody ResendOtpRequest request,
                                                           HttpServletRequest servletRequest) {
        rateLimitService.check("otp-request", ClientIpResolver.resolve(servletRequest), request.email());
        authService.requestLoginOtp(request.email(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.accepted().body(new MessageResponse(GENERIC_EMAIL_SENT));
    }

    @PostMapping("/otp/verify")
    public ResponseEntity<AuthResponse> verifyLoginOtp(@Valid @RequestBody VerifyEmailRequest request,
                                                       HttpServletRequest servletRequest) {
        rateLimitService.check("otp-verify", ClientIpResolver.resolve(servletRequest), request.email());
        return ResponseEntity.ok(authService.verifyLoginOtp(request));
    }

    @PostMapping("/password/forgot")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request,
                                                          HttpServletRequest servletRequest) {
        authService.requestPasswordReset(request.email(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.accepted().body(new MessageResponse(GENERIC_RESET_SENT));
    }

    @PostMapping("/password/reset")
    public ResponseEntity<AuthResponse> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        return ResponseEntity.ok(authService.resetPassword(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok(authService.currentUser(principal));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal AuthPrincipal principal) {
        authService.logout(principal);
        return ResponseEntity.noContent().build();
    }
}
