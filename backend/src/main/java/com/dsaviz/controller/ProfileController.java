package com.dsaviz.controller;

import com.dsaviz.dto.ChangePasswordRequest;
import com.dsaviz.dto.DeleteAccountRequest;
import com.dsaviz.dto.ProfileUpdateRequest;
import com.dsaviz.dto.UserResponse;
import com.dsaviz.security.AuthPrincipal;
<<<<<<< HEAD
import com.dsaviz.service.AuthRateLimitService;
=======
import com.dsaviz.service.AvatarService;
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312
import com.dsaviz.service.ProfileService;
import com.dsaviz.util.ClientIpResolver;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
<<<<<<< HEAD
import jakarta.servlet.http.HttpServletRequest;
=======
import org.springframework.web.multipart.MultipartFile;
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;
<<<<<<< HEAD
    private final AuthRateLimitService rateLimitService;

    public ProfileController(ProfileService profileService, AuthRateLimitService rateLimitService) {
        this.profileService = profileService;
        this.rateLimitService = rateLimitService;
=======
    private final AvatarService avatarService;

    public ProfileController(ProfileService profileService, AvatarService avatarService) {
        this.profileService = profileService;
        this.avatarService = avatarService;
>>>>>>> 7601b8a78aa732990d9f9aec16e6dea2d2b15312
    }

    @GetMapping
    public ResponseEntity<UserResponse> getProfile(@AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok(profileService.getProfile(principal));
    }

    @PutMapping
    public ResponseEntity<UserResponse> updateProfile(@AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody ProfileUpdateRequest request) {
        return ResponseEntity.ok(profileService.updateProfile(principal, request));
    }

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserResponse> uploadAvatar(@AuthenticationPrincipal AuthPrincipal principal,
            @RequestPart("file") MultipartFile file) throws IOException {
        return ResponseEntity.ok(avatarService.upload(principal, file));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest servletRequest) {
        rateLimitService.check("change-password", ClientIpResolver.resolve(servletRequest), principal.email());
        profileService.changePassword(principal, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(@AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody DeleteAccountRequest request) {
        profileService.deleteAccount(principal, request);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}