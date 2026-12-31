# Spring AI Alibaba 任务助手

主工程使用 Spring Boot `4.2.1`、Spring AI `2.1.1` 和 Spring AI Alibaba Agent Framework `2.1.0.1`。SAA 官方发布基线为 Boot `4.2.0` / Spring AI `2.1.0`；本项目在当前补丁版组合上运行。普通聊天继续使用 `ChatClient`、Session JDBC 和现有 RAG。

## 调用方式

创作页 `/super-agent` 提交 `POST /api/tasks`。智能对话的 `TASK` 模式（或自动分类得到工具意图）进入同一任务服务，SSE 返回 `task` 事件及任务 ID。对话仅能发起资料回顾；视频由创作页显式提交。

| 任务 | 框架职责 | 应用职责 |
| --- | --- | --- |
| `PERSONAL_REVIEW` | `ReactAgent` 决定后续调用。工具预算为每个工具最多 4 次、每轮最多 9 次；`callStructured` 输出回答和证据 ID。 | 提供日记片段检索、授权资料分段读取和 SQL 区间统计；限制日期与 owner，校验引用，并保存结果。 |
| `MEMORY_VIDEO` | `StateGraph` 生成分镜后暂停；用户确认版本，再从 H2 或 PostgreSQL checkpoint 恢复到生成节点。 | 授权选材与外发，记录审批和生成提交，保存 MP4；提交后结果不明时不自动重发。 |

任务状态在关系数据库中持久化。Graph checkpoint 只保存任务 ID 和工作流状态；分镜、输入与结果由应用存储。导入文本在任务运行期间临时保存在输入记录中，任务结束或分镜就绪后清除；用户可见的引用、分镜与产物可保留。`GET /api/tasks/{id}/events` 支持 `Last-Event-ID` 续读；进度不包含完整工具参数、提示词或模型推理。

日记仍存于规范 SQL 表。Spring AI `TokenTextSplitter` 生成带稳定 ID 的向量片段，保存独立的原始日记 ID 和时间元数据。更新和删除按 owner 与原日记 ID 清除旧片段；首次任务检索可从原表重建索引。`local` 使用进程内向量库，`docker` 使用 PgVector；未配置 Embedding 时，任务仍可使用导入资料与 SQL 统计。

### 运动记录与日记对照

`PERSONAL_REVIEW` 可额外接收 `activityCsv: {name, text}`。只接受一份 UTF-8 CSV（可含 BOM，最多 500 条），列为 `date`（`YYYY-MM-DD`）、`activity`、`duration_minutes`（1–1440 的整数）。任务创建时解析并只保存所选区间的规范化记录；SQL 按日记时区和 owner 匹配日期。结束或取消时清理临时行；成功结果保留时间线、CSV 记录序号和引用。

这类任务额外提供 `get_activity_timeline` 与 `read_diary_on_date`。Agent 可先查日期及统计，再读同日日记开头或使用 RAG 补查。页面直接用数据库对齐后的结果展示时间线；同日存在日记不等于它记载了运动，CSV 缺某一天也不代表当天没运动。普通报告仍可作为文本导入；尚无外部应用的专用连接器。

## 验证与部署边界

- `sh ./mvnw test`：离线框架工具循环、引用、H2 Graph 恢复及任务状态测试。
- `sh ./mvnw -Ppostgres-integration -Dtest=TaskPostgresIntegrationTest,DiaryRepositoryPostgresIntegrationTest test`：需要可用 Docker；在 PostgreSQL 16 验证任务恢复、运动记录对齐与清理、日记索引队列。
- `cd ai-agent-frontend && npm run build`：前端编译。配置说明见 [CONFIGURATION.md](../CONFIGURATION.md)。
- 当前按单用户部署。`RELAMIND_SESSION_OWNER_ID` 是数据分区，不是认证。公开部署前需要身份隔离和数据保留/删除能力。视频供应商仍需密钥和 FFmpeg；没有开启通用 MCP 工具或多段并行渲染。

## 官方资料

- [Spring AI Alibaba 2.1.0.1](https://github.com/alibaba/spring-ai-alibaba/releases/tag/v2.1.0.1)
- [ReactAgent](https://java2ai.com/docs/frameworks/agent-framework/tutorials/agents/)
- [Graph 持久化](https://java2ai.com/docs/frameworks/graph-core/core/persistence/)
- [Graph 事件流](https://java2ai.com/docs/frameworks/graph-core/core/streaming/)
