package com.dsaviz;

import com.dsaviz.config.AppProperties;
import com.dsaviz.exception.GlobalExceptionHandler;
import com.dsaviz.exception.TooManyRequestsException;
import com.dsaviz.service.AuthRateLimitService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class AuthRateLimitServiceTests {

    @Test
    void limitsByIpAndIdentifierAndReturnsRetryAfter() {
        AppProperties properties = new AppProperties();
        properties.getRateLimit().setWindowSeconds(30);
        properties.getRateLimit().setMaxRequestsPerIp(2);
        properties.getRateLimit().setMaxRequestsPerIdentifier(1);
        AuthRateLimitService service = new AuthRateLimitService(properties);

        service.check("login", "192.0.2.1", "first@example.test");
        TooManyRequestsException identifierLimit = catchThrowableOfType(
                () -> service.check("login", "192.0.2.2", "first@example.test"),
                TooManyRequestsException.class);
        assertThat(identifierLimit).isNotNull();
        assertThat(identifierLimit.getRetryAfterSeconds()).isBetween(1L, 30L);

        service.check("login", "192.0.2.1", "second@example.test");
        TooManyRequestsException ipLimit = catchThrowableOfType(
                () -> service.check("login", "192.0.2.1", "third@example.test"),
                TooManyRequestsException.class);
        assertThat(ipLimit).isNotNull();

        var response = new GlobalExceptionHandler().handleApi(
                ipLimit, new MockHttpServletRequest("POST", "/api/auth/login"));
        assertThat(response.getStatusCode().value()).isEqualTo(429);
        assertThat(response.getHeaders().getFirst("Retry-After")).isNotBlank();
        assertThat(response.getBody().status()).isEqualTo(429);
        assertThat(response.getBody().path()).isEqualTo("/api/auth/login");
    }
}
