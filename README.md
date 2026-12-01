# Reddit clone - Event-Driven Architecture with Apache Kafka

The former Spring Boot monolith, split into 4 independent services that communicate **only** through Kafka.

| Service | Port | Database | Produces | Consumes |
|---|---|---|---|---|
| `user-service` | 9001 | `user_db` (5433) | `user.registered` | - |
| `content-service` | 9002 | `content_db` (5434) | `post.created`, `comment.created` | `vote.cast` |
| `vote-service` | 9003 | `vote_db` (5435) | `vote.cast` | `post.created` |
| `notification-service` | 9004 | `notification_db` (5436) | - | `user.registered`, `comment.created` |

```
signup  -> user-service    --user.registered-->  notification-service  (activation mail)
post    -> content-service --post.created----->  vote-service          (remembers which posts exist)
comment -> content-service --comment.created->   notification-service  (mail to the post author)
vote    -> vote-service    --vote.cast------->   content-service       (updates posts.vote_count)
```

## Requirements covered

- 4 independent Spring Boot services, each with its own PostgreSQL database and Flyway migrations
- Kafka is the only channel between services (no REST calls, no shared tables)
- 3 producers (user, content, vote) and 3 consumer services (content, vote, notification)
- 4 business events: `UserRegistered`, `PostCreated`, `CommentCreated`, `VoteCast`

## Run it

Prerequisites: Docker, JDK 25 (as in the original `pom.xml`), Maven.

1. **Hosts entry (once).** Kafka advertises itself as `kafka-cluster`, so the host must resolve that name.
   Add this line to `C:\Windows\System32\drivers\etc\hosts` (Linux/macOS: `/etc/hosts`):
   ```
   127.0.0.1 kafka-cluster
   ```
2. **Start infrastructure:** `infra\start-infra.cmd` (Linux/macOS: `infra/start-infra.sh`).
   Kafka UI: http://localhost:8080 - Lenses UI: http://localhost:3030.
   Containers use `--rm`, so data is gone after `stop-infra`.
3. **Mail credentials.** Edit `notification-service/.env` and set `AGENTMAIL_USER` / `AGENTMAIL_API_KEY`
   (the other `.env` files already contain working dev values; the JWT secret is identical in
   user/content/vote, which is required).
4. **Start each service** in its own terminal:
   ```
   cd user-service && mvn spring-boot:run
   cd content-service && mvn spring-boot:run
   cd vote-service && mvn spring-boot:run
   cd notification-service && mvn spring-boot:run
   ```
5. Follow `requests.http`, and watch the topics in Kafka UI.

**Resilience demo:** stop `notification-service`, post a comment, start it again - the mail is sent
when it comes back, because the event waited in Kafka.

## How it works

- **JWT:** `user-service` signs tokens (claims: subject, `userId`, `role`). The other services validate
  them locally with the shared secret; no call to `user-service`.
- **No cross-service foreign keys:** posts/comments keep `author_id` + `author_username` from the JWT;
  `notification-service` keeps its own `user_contacts` table, filled from `user.registered`.
- **Publishing:** `EventPublisher` sends the event after the DB transaction commits.
- **Idempotent consumers:** `content-service` stores processed event ids, `notification-service`
  has a unique `event_id`, `vote-service` upserts by post id.
- **Errors:** a failing record is retried 3 times (1 s apart), then logged and skipped.
- **Events** are plain records, copied into each service that uses them (no shared library),
  serialized as JSON without type headers; each `@KafkaListener` declares the type it expects.

## Changes compared to the monolith

- `AuthService.signup` publishes `user.registered` instead of sending the mail itself.
- `CommentService` publishes `comment.created` instead of sending the mail itself.
- `VoteService` publishes `vote.cast`; `posts.vote_count` is updated by `content-service`.
  Switching a vote (up <-> down) now changes the score by 2 (it was 1 before).
- `MailService.sendMail` is no longer `@Async`, so failures reach the Kafka retry logic.
- `Post.description` uses `TEXT` instead of `@Lob`, and update endpoints no longer overwrite the author.
- `VoteType` now actually stores its `direction` (the original constructor ignored it).

## Known limitations

- Eventual consistency: voting right after creating a post can fail with "Post not found"
  until `vote-service` has consumed `post.created`.
- If Kafka is down at the moment of commit the event is lost. The Transactional Outbox pattern fixes this.
- No `post.deleted` event: deleted posts stay in `vote-service.known_posts`.
- No dead-letter topic; failed records are skipped after the retries.
