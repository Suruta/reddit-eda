package com.reddit.user.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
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

    // migration process

    @Test
    @DisplayName("apply successfully to an empty database")
    void appliesAllMigrations() {
        MigrateResult result = flyway.migrate();

        assertThat(result.success).isTrue();
        assertThat(result.migrationsExecuted).isEqualTo(flyway.info().all().length);
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("apply one version at a time")
    void appliesEachVersionIncrementally() {
        List<MigrationInfo> migrations = List.of(flyway.info().pending());
        assertThat(migrations).isNotEmpty();

        for (MigrationInfo migration : migrations) {
            Flyway upToVersion = Flyway.configure()
                    .configuration(flyway.getConfiguration())
                    .target(migration.getVersion())
                    .load();

            assertThat(upToVersion.migrate().success)
                    .as("migration to version %s", migration.getVersion())
                    .isTrue();
        }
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

    // schema

    @Test
    @DisplayName("create the expected tables")
    void createsExpectedTables() {
        flyway.migrate();

        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
                String.class);

        assertThat(tables).contains("users", "tokens", "refresh_tokens");
    }

    @ParameterizedTest(name = "{0}.{1} is NOT NULL")
    @CsvSource({
            "users, username",
            "users, password",
            "users, email",
            "users, enabled",
            "users, role",
            "tokens, token",
            "refresh_tokens, token",
            "refresh_tokens, created_date",
            "refresh_tokens, user_id"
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

    // users

    @Test
    @DisplayName("default a new user to disabled with the USER role")
    void appliesUserDefaults() {
        flyway.migrate();
        long userId = insertUser("alice", "alice@example.com");

        var user = jdbc.queryForMap("SELECT enabled, role FROM users WHERE user_id = ?", userId);

        assertThat(user)
                .containsEntry("enabled", false)
                .containsEntry("role", "USER");
    }

    @Test
    @DisplayName("reject a duplicate username")
    void rejectsDuplicateUsername() {
        flyway.migrate();
        insertUser("alice", "alice@example.com");

        assertThatThrownBy(() -> insertUser("alice", "other@example.com"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("reject a duplicate email")
    void rejectsDuplicateEmail() {
        flyway.migrate();
        insertUser("alice", "alice@example.com");

        assertThatThrownBy(() -> insertUser("bob", "alice@example.com"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // verification tokens

    @Test
    @DisplayName("reject a verification token for an unknown user")
    void rejectsTokenForUnknownUser() {
        flyway.migrate();

        assertThatThrownBy(() -> insertToken("abc", 999L))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_tokens_user");
    }

    @Test
    @DisplayName("reject a duplicate verification token")
    void rejectsDuplicateToken() {
        flyway.migrate();
        long userId = insertUser("alice", "alice@example.com");
        insertToken("abc", userId);

        assertThatThrownBy(() -> insertToken("abc", userId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // refresh tokens

    @Test
    @DisplayName("reject a refresh token for an unknown user")
    void rejectsRefreshTokenForUnknownUser() {
        flyway.migrate();

        assertThatThrownBy(() -> insertRefreshToken("abc", 999L))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_refresh_tokens_user");
    }

    @Test
    @DisplayName("reject a duplicate refresh token")
    void rejectsDuplicateRefreshToken() {
        flyway.migrate();
        long userId = insertUser("alice", "alice@example.com");
        insertRefreshToken("abc", userId);

        assertThatThrownBy(() -> insertRefreshToken("abc", userId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // helpers

    private long insertUser(String username, String email) {
        return jdbc.queryForObject(
                "INSERT INTO users (username, password, email) VALUES (?, 'secret', ?) RETURNING user_id",
                Long.class, username, email);
    }

    private void insertToken(String token, long userId) {
        jdbc.update("INSERT INTO tokens (token, user_id) VALUES (?, ?)", token, userId);
    }

    private void insertRefreshToken(String token, long userId) {
        jdbc.update("INSERT INTO refresh_tokens (token, created_date, user_id) VALUES (?, now(), ?)",
                token, userId);
    }
}