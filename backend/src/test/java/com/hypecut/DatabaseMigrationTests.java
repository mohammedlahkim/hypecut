package com.hypecut;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies that Liquibase migrations ran against a real PostgreSQL
 * and that the database enforces its own integrity rules.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DatabaseMigrationTests {

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanTable() {
        jdbc.update("DELETE FROM streams");
    }

    @Test
    void liquibaseAppliedInitialChangeset() {
        Integer applied = jdbc.queryForObject(
                "SELECT COUNT(*) FROM databasechangelog WHERE id = '001-create-streams-table'",
                Integer.class);

        assertThat(applied).isEqualTo(1);
    }

    @Test
    void validStreamIsAccepted() {
        insertStream("TWITCH", "LIVE", "some_channel");

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM streams", Integer.class)).isEqualTo(1);
    }

    @Test
    void sameStreamCannotBeRegisteredTwice() {
        insertStream("TWITCH", "LIVE", "some_channel");

        assertThatThrownBy(() -> insertStream("TWITCH", "LIVE", "some_channel"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_streams_owner_platform_source_external_id");
    }

    @Test
    void unknownPlatformIsRejected() {
        assertThatThrownBy(() -> insertStream("DAILYMOTION", "LIVE", "some_channel"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_streams_platform");
    }

    private void insertStream(String platform, String sourceType, String externalId) {
        jdbc.update("""
                INSERT INTO streams (id, platform, source_type, external_id, created_at, updated_at)
                VALUES (?, ?, ?, ?, now(), now())
                """, UUID.randomUUID(), platform, sourceType, externalId);
    }
}
