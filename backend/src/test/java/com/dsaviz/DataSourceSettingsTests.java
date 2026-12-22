package com.dsaviz;

import com.dsaviz.config.DataSourceSettings;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class DataSourceSettingsTests {

    @Test
    void invalidDatabaseUrlDoesNotExposeCredentials() {
        String databaseUrl = "postgres://db-user:secret@bad host:5432/database";
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", databaseUrl);

        IllegalStateException exception = catchThrowableOfType(
                () -> new DataSourceSettings(environment), IllegalStateException.class);

        assertThat(exception).hasMessage("DATABASE_URL is not a valid URL.")
                .hasNoCause()
                .hasMessageNotContaining("secret")
                .hasMessageNotContaining(databaseUrl);
    }
}
