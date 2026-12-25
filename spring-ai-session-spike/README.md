# Spring AI Session 2.1.1 迁移验证

这是独立的最小验证工程，不属于主工程 Maven reactor，也不会改变主工程依赖。

已验证：

- Spring Boot 4.2.1 + Spring AI Session JDBC 2.1.1 可在 Java 21 下构建和运行。
- H2 上的 JDBC SessionRepository 可跨 service 实例恢复会话。
- `UserMessage`、带 tool call 的 `AssistantMessage`、`ToolResponseMessage` 能作为完整的一轮消息持久化和恢复。
- Session metadata 可持久化，样例包含 owner 标记。

运行：

```bash
bash ../mvnw -f pom.xml test
```

尚未验证：DashScope / Spring AI Alibaba 与 Boot 4.2.1、Spring AI 2.1.1 的兼容组合；PostgreSQL 真实 schema/并发行为；旧 Cassandra ChatMemory 导出和迁移。样例里的 `ownerId` 只是 metadata 演示，不构成访问控制。主工程的 Spring AI 1.0.0 运行路径目前没有切换。
