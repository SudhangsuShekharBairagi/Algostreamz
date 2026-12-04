package com.dsaviz;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.dsaviz.entity.User;
import com.dsaviz.repository.OtpCodeRepository;
import com.dsaviz.repository.UserProgressRepository;
import com.dsaviz.repository.UserRepository;
import com.dsaviz.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "cloudinary.url=")
@AutoConfigureMockMvc
class AvatarUploadTests {

    private static final byte[] PNG_HEADER = {
            (byte) 0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a
    };
    private static final String SECURE_URL = "https://res.cloudinary.com/test/image/upload/avatar.png";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OtpCodeRepository otpCodeRepository;

    @Autowired
    private UserProgressRepository progressRepository;

    @Autowired
    private JwtService jwtService;

    @MockBean
    private Cloudinary cloudinary;

    @MockBean
    private JavaMailSender mailSender;

    private Uploader uploader;

    @BeforeEach
    void reset() throws Exception {
        progressRepository.deleteAll();
        otpCodeRepository.deleteAll();
        userRepository.deleteAll();
        uploader = mock(Uploader.class);
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(byte[].class), anyMap())).thenReturn(Map.of("secure_url", SECURE_URL));
    }

    @Test
    void uploadsAvatarToAUserScopedOverwritingCloudinaryAsset() throws Exception {
        Account account = createAccount("avatar-upload@example.com");
        MockMultipartFile file = new MockMultipartFile(
                "file", "avatar.png", MediaType.IMAGE_PNG_VALUE, PNG_HEADER);

        mockMvc.perform(multipart("/api/profile/avatar")
                .file(file)
                .header("Authorization", bearer(account.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(account.userId()))
                .andExpect(jsonPath("$.avatarUrl").value(SECURE_URL));

        assertThat(userRepository.findById(account.userId()).orElseThrow().getAvatarUrl())
                .isEqualTo(SECURE_URL);
        org.mockito.ArgumentCaptor<Map> options = org.mockito.ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(any(byte[].class), options.capture());
        assertThat(options.getValue())
                .containsEntry("folder", "users/" + account.userId() + "/avatars")
                .containsEntry("public_id", "avatar")
                .containsEntry("overwrite", true)
                .containsEntry("resource_type", "image");
    }

    private Account createAccount(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("test-password-hash");
        user.setEmailVerified(true);
        User saved = userRepository.save(user);
        return new Account(saved.getId(), jwtService.issue(saved));
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private record Account(Long userId, String token) {
    }
}
