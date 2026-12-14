package com.reddit.notification.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Verifies that the Flyway migrations apply cleanly to a real PostgreSQL
 * instance and produce the schema the service relies on.
 */
@Testcontainers
@DisplayName("Flyway migrations")
class FlywayMigrationTest {

    /** Keep in sync with the PostgreSQL version used in production. */
    private static final String POSTGRES_IMAGE = "postgres:16-alpine";
    private static final String MIGRATION_LOCATION = "classpath:db/migration";

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(POSTGRES_IMAGE);

    private Flyway flyway;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        DataSource dataSource = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());

        flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations(MIGRATION_LOCATION)
                .failOnMissingLocations(true) // a typo in the location must not pass silently
                .cleanDisabled(false)         // test database only
                .load();
        jdbc = new JdbcTemplate(dataSource);

        flyway.clean(); // every test starts from an empty database
    }

    @Test
    @DisplayName("apply successfully to an empty database")
    void appliesAllMigrations() {
        MigrateResult result = flyway.migrate();

        assertThat(result.success).isTrue();
        assertThat(result.migrationsExecuted).isEqualTo(flyway.info().all().length);
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("do nothing when run a second time")
    void isIdempotent() {
        flyway.migrate();

        MigrateResult secondRun = flyway.migrate();

        assertThat(secondRun.success).isTrue();
        assertThat(secondRun.migrationsExecuted).isZero();
    }

    @Test
    @DisplayName("pass Flyway validation after being applied")
    void passesValidation() {
        flyway.migrate();

        flyway.validate();
    }

    @Test
    @DisplayName("create the expected tables")
    void createsExpectedTables() {
        flyway.migrate();

        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
                String.class);

        assertThat(tables).contains("user_contacts", "notifications");
    }

    @ParameterizedTest(name = "{0}.{1} is NOT NULL")
    @CsvSource({
            "user_contacts, username",
            "user_contacts, email",
            "notifications, event_id",
            "notifications, recipient_user_id",
            "notifications, type",
            "notifications, subject",
            "notifications, status",
            "notifications, created_at"
    })
    @DisplayName("declare mandatory columns as NOT NULL")
    void mandatoryColumnsAreNotNullable(String table, String column) {
        flyway.migrate();

        String nullable = jdbc.queryForObject(
                """
                SELECT is_nullable FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ? AND column_name = ?
                """,
                String.class, table, column);

        assertThat(nullable).isEqualTo("NO");
    }

    @Test
    @DisplayName("reject a user contact without an email")
    void rejectsUserContactWithoutEmail() {
        flyway.migrate();

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO user_contacts (user_id, username, email) VALUES (?, ?, NULL)", 1L, "alice"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("reject a second contact for the same user id")
    void rejectsDuplicateUserContact() {
        flyway.migrate();
        insertUserContact(1L);

        assertThatThrownBy(() -> insertUserContact(1L))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("generate notification ids automatically")
    void generatesNotificationIds() {
        flyway.migrate();

        long first = insertNotification(UUID.randomUUID());
        long second = insertNotification(UUID.randomUUID());

        assertThat(second).isGreaterThan(first);
    }

    @Test
    @DisplayName("reject a notification for an already processed event id")
    void rejectsDuplicateEventId() {
        flyway.migrate();
        UUID eventId = UUID.randomUUID();
        insertNotification(eventId);

        assertThatThrownBy(() -> insertNotification(eventId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insertUserContact(long userId) {
        jdbc.update("INSERT INTO user_contacts (user_id, username, email) VALUES (?, ?, ?)",
                userId, "user" + userId, "user" + userId + "@example.com");
    }

    private long insertNotification(UUID eventId) {
        return jdbc.queryForObject(
                """
                INSERT INTO notifications (event_id, recipient_user_id, type, subject, status, created_at)
                VALUES (?, 1, 'COMMENT', 'New comment', 'SENT', now())
                RETURNING id
                """,
                Long.class, eventId);
    }
}