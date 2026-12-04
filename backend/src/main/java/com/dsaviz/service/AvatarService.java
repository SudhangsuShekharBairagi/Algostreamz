package com.dsaviz.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.dsaviz.dto.UserResponse;
import com.dsaviz.entity.User;
import com.dsaviz.exception.BadRequestException;
import com.dsaviz.exception.ForbiddenException;
import com.dsaviz.exception.PayloadTooLargeException;
import com.dsaviz.exception.ServiceUnavailableException;
import com.dsaviz.exception.UnauthorizedException;
import com.dsaviz.repository.UserRepository;
import com.dsaviz.security.AuthPrincipal;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

@Service
public class AvatarService {

    private static final long MAX_AVATAR_BYTES = 2L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final ObjectProvider<Cloudinary> cloudinaryProvider;
    private final UserRepository userRepository;

    public AvatarService(ObjectProvider<Cloudinary> cloudinaryProvider, UserRepository userRepository) {
        this.cloudinaryProvider = cloudinaryProvider;
        this.userRepository = userRepository;
    }

    @Transactional
    public UserResponse upload(AuthPrincipal principal, MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose a non-empty image file.");
        }
        if (file.getSize() > MAX_AVATAR_BYTES) {
            throw new PayloadTooLargeException("Avatar images must be 2 MB or smaller.");
        }

        String contentType = file.getContentType();
        if (!ALLOWED_TYPES.contains(contentType)) {
            throw new BadRequestException("Avatar must be a JPEG, PNG, or WebP image.");
        }

        byte[] bytes = file.getBytes();
        String detectedType = detectImageType(bytes);
        if (!contentType.equals(detectedType)) {
            throw new BadRequestException("Avatar file contents do not match the declared image type.");
        }

        Cloudinary cloudinary = cloudinaryProvider.getIfAvailable();
        if (cloudinary == null) {
            throw new ServiceUnavailableException("Avatar uploads are not configured.");
        }

        User user = userRepository.findByIdForUpdate(principal.id())
                .orElseThrow(() -> new UnauthorizedException("Account no longer exists"));
        if (!user.isEnabled()) {
            throw new ForbiddenException("This account has been disabled.");
        }

        Map<?, ?> uploadResult = cloudinary.uploader().upload(bytes, ObjectUtils.asMap(
                "folder", "users/" + user.getId() + "/avatars",
                "public_id", "avatar",
                "overwrite", true,
                "resource_type", "image"));
        if (uploadResult == null) {
            throw new IllegalStateException("Cloudinary returned no avatar upload result.");
        }
        Object secureUrl = uploadResult.get("secure_url");
        if (!(secureUrl instanceof String avatarUrl) || avatarUrl.isBlank()) {
            throw new IllegalStateException("Cloudinary did not return a secure avatar URL.");
        }

        user.setAvatarUrl(avatarUrl);
        return UserResponse.from(userRepository.save(user));
    }

    private static String detectImageType(byte[] bytes) {
        if (bytes.length >= 3
                && unsigned(bytes[0]) == 0xff
                && unsigned(bytes[1]) == 0xd8
                && unsigned(bytes[2]) == 0xff) {
            return "image/jpeg";
        }
        if (bytes.length >= 8
                && unsigned(bytes[0]) == 0x89
                && bytes[1] == 'P'
                && bytes[2] == 'N'
                && bytes[3] == 'G'
                && bytes[4] == 0x0d
                && bytes[5] == 0x0a
                && bytes[6] == 0x1a
                && bytes[7] == 0x0a) {
            return "image/png";
        }
        if (bytes.length >= 12
                && asciiAt(bytes, 0, "RIFF")
                && asciiAt(bytes, 8, "WEBP")) {
            return "image/webp";
        }
        return null;
    }

    private static int unsigned(byte value) {
        return value & 0xff;
    }

    private static boolean asciiAt(byte[] bytes, int offset, String expected) {
        byte[] signature = expected.getBytes(StandardCharsets.US_ASCII);
        if (bytes.length < offset + signature.length) return false;
        for (int index = 0; index < signature.length; index++) {
            if (bytes[offset + index] != signature[index]) return false;
        }
        return true;
    }
}
