# Spring AI Session 2.1.1 迁移验证

这是独立的最小验证工程，不属于主工程 Maven reactor，也不会改变主工程依赖。

已验证：

- Spring Boot 4.2.1 + Spring AI Session JDBC 2.1.1 可在 Java 21 下构建和运行。
- Spring AI Alibaba DashScope starter 2.1.0.1 在 Spring AI BOM 2.1.1 覆盖下能启动并创建 `ChatModel` bean；依赖树中 Spring AI 模块解析到 2.1.1。
- `SessionAdvisors` 可基于 `SessionService` 组装会话记忆和轮次 advisor。
- H2 上的 JDBC SessionRepository 可跨 service 实例恢复会话。
- `UserMessage`、带 tool call 的 `AssistantMessage`、`ToolResponseMessage` 能作为完整的一轮消息持久化和恢复。
- Session metadata 可持久化，样例包含 owner 标记。

运行：

```bash
sh ./mvnw -f experiments/session-jdbc/pom.xml test
```

尚未验证：DashScope 真实 API 请求、DashScope embedding 与向量检索链路；PostgreSQL 真实 schema/并发行为；旧 Cassandra ChatMemory 导出和迁移。Alibaba starter 2.1.0.1 本身声明的 Spring AI 组件版本是 2.1.0，本 spike 用 Spring AI BOM 2.1.1 统一覆盖后验证了 bean 启动和当前依赖树；完整 provider 功能与生产支持矩阵仍需确认。样例里的 `ownerId` 只是 metadata 演示，不构成访问控制。主工程的 Spring AI 1.0.0 运行路径目前没有切换。
