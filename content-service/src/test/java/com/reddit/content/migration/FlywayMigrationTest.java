package com.reddit.content.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
class FlywayMigrationTest {

    private static final String MIGRATION_LOCATION = "classpath:db/migration";

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    private Flyway flyway;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        var dataSource = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());

        flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations(MIGRATION_LOCATION)
                .cleanDisabled(false)
                .load();
        jdbc = new JdbcTemplate(dataSource);

        flyway.clean(); // every test starts from an empty database
    }

    @Test
    void appliesAllMigrationsSuccessfully() {
        MigrateResult result = flyway.migrate();

        assertThat(result.success).isTrue();
        assertThat(result.migrationsExecuted).isEqualTo(flyway.info().all().length);
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void isIdempotentWhenRunTwice() {
        flyway.migrate();

        MigrateResult secondRun = flyway.migrate();

        assertThat(secondRun.success).isTrue();
        assertThat(secondRun.migrationsExecuted).isZero();
    }

    @Test
    void passesFlywayValidation() {
        flyway.migrate();

        flyway.validate();
    }

    @Test
    void createsExpectedTables() {
        flyway.migrate();

        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
                String.class);

        assertThat(tables).contains("subreddits", "posts", "comments", "processed_events");
    }

    @Test
    void postVoteCountDefaultsToZero() {
        flyway.migrate();
        long subredditId = insertSubreddit("java");

        long postId = insertPost("first post", subredditId);

        Integer voteCount = jdbc.queryForObject(
                "SELECT vote_count FROM posts WHERE post_id = ?", Integer.class, postId);
        assertThat(voteCount).isZero();
    }

    @Test
    void rejectsDuplicateSubredditName() {
        flyway.migrate();
        insertSubreddit("java");

        assertThatThrownBy(() -> insertSubreddit("java"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsDuplicatePostName() {
        flyway.migrate();
        long subredditId = insertSubreddit("java");
        insertPost("same title", subredditId);

        assertThatThrownBy(() -> insertPost("same title", subredditId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsPostForUnknownSubreddit() {
        flyway.migrate();

        assertThatThrownBy(() -> insertPost("orphan post", 999L))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_posts_subreddit");
    }

    @Test
    void rejectsCommentForUnknownPost() {
        flyway.migrate();

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO comments (text, post_id) VALUES (?, ?)", "orphan comment", 999L))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_comments_post");
    }

    @Test
    void rejectsCommentWithoutText() {
        flyway.migrate();
        long postId = insertPost("a post", insertSubreddit("java"));

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO comments (text, post_id) VALUES (NULL, ?)", postId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsDuplicateProcessedEvent() {
        flyway.migrate();
        UUID eventId = UUID.randomUUID();
        insertProcessedEvent(eventId);

        assertThatThrownBy(() -> insertProcessedEvent(eventId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private long insertSubreddit(String name) {
        return jdbc.queryForObject(
                "INSERT INTO subreddits (name) VALUES (?) RETURNING subreddit_id", Long.class, name);
    }

    private long insertPost(String name, long subredditId) {
        return jdbc.queryForObject(
                "INSERT INTO posts (post_name, subreddit_id) VALUES (?, ?) RETURNING post_id",
                Long.class, name, subredditId);
    }

    private void insertProcessedEvent(UUID eventId) {
        jdbc.update("INSERT INTO processed_events (event_id, processed_at) VALUES (?, now())", eventId);
    }
}
