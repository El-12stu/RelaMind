# Spring AI Alibaba Graph compatibility spike

This isolated module checks `spring-ai-alibaba-graph-core` 2.1.0.1 against the versions used by the app: Spring Boot 4.2.1, Spring AI 2.1.1, and Java 21. It does not add Agent Framework dependencies to the main application.

The test pauses a small graph after its analysis node, creates a new graph and H2 saver against the same file-backed checkpoint database, then resumes the pending node. This validates dependency compatibility and basic checkpoint recovery only. It does not prove PostgreSQL deployment behavior, owner authorization, application task/event persistence, idempotency, approval handling, or provider behavior.

Run it with:

```bash
sh ./mvnw -f experiments/graph-checkpoint/pom.xml test
```
