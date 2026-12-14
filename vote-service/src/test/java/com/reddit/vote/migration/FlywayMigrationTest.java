package com.reddit.vote.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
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

        assertThat(tables).contains("known_posts", "votes");
    }

    @ParameterizedTest(name = "{0}.{1} is NOT NULL")
    @CsvSource({
            "votes, post_id",
            "votes, user_id",
            "votes, vote_type"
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

    // known posts

    @Test
    @DisplayName("reject a known post that is registered twice")
    void rejectsDuplicateKnownPost() {
        flyway.migrate();
        insertKnownPost(1L);

        assertThatThrownBy(() -> insertKnownPost(1L))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // votes

    @Test
    @DisplayName("generate vote ids automatically")
    void generatesVoteIds() {
        flyway.migrate();

        long first = insertVote(1L, 1L, "UPVOTE");
        long second = insertVote(1L, 2L, "UPVOTE");

        assertThat(second).isGreaterThan(first);
    }

    @Test
    @DisplayName("reject a second vote from the same user on the same post")
    void rejectsDuplicateVoteByUserOnPost() {
        flyway.migrate();
        insertVote(1L, 1L, "UPVOTE");

        assertThatThrownBy(() -> insertVote(1L, 1L, "DOWNVOTE"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_votes_post_user");
    }

    @Test
    @DisplayName("allow the same user to vote on different posts")
    void allowsSameUserOnDifferentPosts() {
        flyway.migrate();
        insertVote(1L, 1L, "UPVOTE");

        assertThatCode(() -> insertVote(2L, 1L, "UPVOTE")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("allow different users to vote on the same post")
    void allowsDifferentUsersOnSamePost() {
        flyway.migrate();
        insertVote(1L, 1L, "UPVOTE");

        assertThatCode(() -> insertVote(1L, 2L, "UPVOTE")).doesNotThrowAnyException();
    }

    // helpers

    private void insertKnownPost(long postId) {
        jdbc.update("INSERT INTO known_posts (post_id) VALUES (?)", postId);
    }

    private long insertVote(long postId, long userId, String voteType) {
        return jdbc.queryForObject(
                "INSERT INTO votes (post_id, user_id, vote_type) VALUES (?, ?, ?) RETURNING vote_id",
                Long.class, postId, userId, voteType);
    }
}