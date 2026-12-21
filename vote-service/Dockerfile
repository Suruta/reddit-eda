# syntax=docker/dockerfile:1

# ---- Build stage ----
FROM maven:3.10.2-eclipse-temurin-27 AS build
WORKDIR /workspace

# Resolve dependencies first so this layer is cached until pom.xml changes
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 sh -c '\
    attempt=1; \
    until mvn -B -ntp dependency:go-offline; do \
      if [ "$attempt" -ge 5 ]; then exit 1; fi; \
      delay=$((attempt * 10)); \
      echo "Maven dependency download failed; retrying in ${delay}s (attempt $((attempt + 1))/5)..." >&2; \
      sleep "$delay"; \
      attempt=$((attempt + 1)); \
    done'

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 sh -c '\
    attempt=1; \
    until mvn -B -ntp package -DskipTests; do \
      if [ "$attempt" -ge 5 ]; then exit 1; fi; \
      delay=$((attempt * 10)); \
      echo "Maven package failed; retrying in ${delay}s (attempt $((attempt + 1))/5)..." >&2; \
      sleep "$delay"; \
      attempt=$((attempt + 1)); \
    done; \
    cp target/*.jar application.jar; \
    java -Djarmode=tools -jar application.jar extract --layers --destination extracted'

# ---- Runtime stage ----
FROM eclipse-temurin:25-jre AS runtime
WORKDIR /app

RUN groupadd --system app && useradd --system --gid app --no-create-home app

# Least-changing layers first for better cache reuse
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER app
EXPOSE 9003

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

ENTRYPOINT ["java", "-jar", "application.jar"]