# Spring AI Alibaba 采用方案

核对日期：2026-12-31。Spring AI Alibaba 最新发布版为 `2.1.0.1`，Spring AI 最新发布版为 `2.1.1`。仓库当前使用 Spring Boot `4.2.1`、Spring AI `2.1.1` 和 Spring AI Alibaba `2.1.0.1`。SAA 发布说明的对齐组合是 Spring Boot `4.2.0` / Spring AI `2.1.0`；仓库通过 BOM 覆盖到更新的 Spring AI patch 版本。Session 和 Graph 各自有独立兼容性验证，但尚未验证所有模型提供方、Graph 生产数据库和完整任务链路。

## 当前代码基线

- 聊天使用 Spring AI `ChatClient`、Session JDBC 和 Advisor；本地意图分类是可选的 `DecisionModel`。
- 日记正文以关系型数据库为准；RAG 使用 Spring AI `RetrievalAugmentationAdvisor` 和 `VectorStoreDocumentRetriever`，按 `ownerId` 与 `type=diary` 过滤。
- 当前每篇日记写成一个向量文档，还没有长日记切块或混合检索。`local` profile 用进程内 `SimpleVectorStore`；Docker profile 配置 PgVector。索引任务表支持失败重试和重建，但不等同于已验证的多用户隔离。PgVector 还会保存原始 Document 文本；现有 PII guard 只遮盖模型/Embedding 请求，不会遮盖向量库中的正文。
- Manus 通过 Spring AI `ToolCallingAdvisor` 在单个请求内循环调用工具，最多 20 次；任务、审批与事件没有跨请求持久化。代码显式使用 `ObservationRegistry.NOOP`。
- [`experiments/session-jdbc`](../experiments/session-jdbc/README.md) 验证 H2 上的 Session 恢复和 DashScope bean 创建；[`experiments/graph-checkpoint`](../experiments/graph-checkpoint/README.md) 只验证 H2 文件上的基础 Graph checkpoint 恢复。

## SAA 2.1.x 能力映射

| 能力 | 对 RelaMind 的用途 | 采用决定 |
| --- | --- | --- |
| Agent Framework Graph 与 Agent | 条件路由、并行步骤、明确状态、checkpoint 恢复和节点事件 | 用 Graph 编排可恢复的短片/资料长任务；普通聊天不迁移 |
| ReactAgent 与多 Agent 模式 | 面向开放式任务的模型规划、handoff 与子 Agent | 暂不替换 Manus。SAA 文档把自己的 ReactAgent 定位在 Graph runtime 和 Spring 集成/多 Agent 编排；更通用的模型驱动 ReAct 方向指向 AgentScope。先按确定工作流选择 Graph，只有受限只读子任务经评测有收益时再做隔离 PoC |
| 工具审批、工具预算和 typed events | 写操作确认、工具循环限额、前端进度和运行审计 | 保留当前 Tool Calling 的预算；短任务写操作评估 Spring AI tool confirmation，长任务使用持久 Graph interrupt。对外只发白名单状态事件 |
| Skills、渐进式工具披露与 deferred tools | 按任务装载“日记回顾/资料解析/创作”等专用指令和工具 | 等认证、工具权限和审计完成后再引入；skill 描述不等于授权，不允许它扩大本次任务的权限 |
| Session Memory 与偏好记忆 | 保存对话轮次；未来保存用户批准的有限偏好 | 现有 JDBC Session 继续承担会话历史。偏好记忆另设授权命名空间、版本、改正/删除与审批，不能从日记自动推断后永久保存 |
| Spring AI 模型与 RAG 抽象 | 统一 DashScope/OpenAI/Ollama、Embedding、VectorStore 与检索链路 | 延续 Spring AI 标准抽象；先改善日记 chunk 和召回评测，不接入云端百炼知识库替代规范日记库 |

## 采用边界

Spring AI Alibaba 的 Agent Framework 提供 Graph 工作流、checkpoint、事件流、工具与人工介入等能力。当前产品里，普通聊天和一次性工具任务仍由现有 Spring AI `ChatClient` 负责；只有需要跨步骤、耗时、可恢复的创作任务才引入 Graph。这样把框架能力落到“选择日记与资料 → 证据整理 → 分镜 → 用户确认 → 并行生成片段 → 合成与交付”的真实产品流程，避免为了使用 Agent 名称而重写稳定的聊天链路。

SAA 文档把 Graph 描述为显式状态和节点编排方案，也把 ReactAgent 作为模型驱动的 Agent 方案。项目不应先把 Manus 整体替换成 ReactAgent：当前 Manus 已使用 Spring AI 的多轮 Tool Calling；Graph 更适合补齐确定节点、状态恢复、人工确认和失败重试。先完成 Graph 与 PostgreSQL checkpoint 的生产验证，再决定是否引入 ReactAgent 或多 Agent。普通对话不经过 Agent Framework。

## 目标链路

### 日记检索

继续使用 Spring AI RAG，而不是直接改成 GraphRAG。把一篇日记按 token 预算切成稳定的 chunk，每个 chunk 保存 `ownerId`、`diaryId`、日期、心情、标签和 chunk 序号；chunk ID 稳定且可重建。检索先强制应用 owner 与时间范围过滤，再做语义召回；后续若评测证明有收益，再加入 PostgreSQL 全文检索并做 RRF 或同类融合。合并重复 diaryId 后把来源日期和记录 ID 返回给回答，确保用户能打开原始日记。

更新与删除需按 `ownerId + diaryId` 删除旧 chunk 后重建。现有 SQL outbox 可继续作为重试入口，但要补充“单篇多 chunk、部分失败、重复重放、重建后 ID 一致”的测试。所有回顾仍从 SQL 读取规范数据；向量库只负责定位相关片段，不取代原始日记。远程 PgVector 上线前必须决定原文是否加密、遮盖或不保存，并以 threat model 验证，不能把模型出口遮盖当成 at-rest 加密。

### 记忆创作室与长任务

用 Spring AI Alibaba Graph 描述有界工作流：校验用户授权和日期范围、读取已选日记与导入资料、提取带来源的事实、生成分镜草稿、等待用户批准、并行生成片段、合成和发布结果。图状态只放任务 ID、来源 ID、生成参数和有限的中间结构；不把整份日记或私密报告复制进 checkpoint。

业务任务表与事件表负责用户可见状态、幂等键、重试次数和审计；PostgreSQL Graph checkpoint 负责恢复图运行。节点要有超时、重试上限和幂等策略，外部生成服务调用前要检查任务取消状态和用户确认。断线后由任务 ID 查询进度并恢复 SSE，不依赖进程内 Reactor 或单个模型调用继续存活。

### 工具与外部连接器

保留 MCP 作为未来连接器协议，不把“连接成功”当作授权。先实现登录身份和每用户授权，再允许显式 allowlist、按工具只读/写入分类、调用超时与审计。需要用户确认的写入操作要进入显式审批节点；未获授权的工具不可暴露给模型。SAA 的 deferred tool、Skills 和权限/人工确认机制可在此阶段评估，不能代替项目自己的身份隔离。

### 记忆、事件和可观测性

Session 继续保存对话轮次，不把它称为长期个人画像。将来若加入 SAA 的 scoped memory 或偏好记忆，只保存用户主动确认的偏好，支持查看、修改、撤回和删除，并和原始日记分开授权。

接入 Micrometer/OTel 后，替换 Manus 中的 `ObservationRegistry.NOOP`，为模型调用、检索、工具和 Graph 节点记录耗时、成功率、失败类别与 token/费用指标。日志和 trace 不写入日记全文、模型输入、PII 明文或完整工具参数。SSE 只发 UI 进度和结果状态，不发推理文本。

## 分阶段实施与验收

1. **结构清理（本次）**：功能目录与测试目录镜像；删除未引用 demo、未注册终端工具、旧静态恋爱知识库和无效图片搜索样例；把兼容性 spike 移到 `experiments/`；让 local SimpleVectorStore 与 Docker PgVector 走明确 profile。
2. **RAG 质量与存储（第一项功能改造）**：切块、稳定 chunk ID、元数据过滤和来源回链；覆盖长记录、跨日期查询、同义表达、删除/更新/重放/重建的离线评测。上线门槛是无越权文档、来源 ID 可打开、重建前后召回 ID 一致，并报告 Recall@k、MRR 与延迟。
3. **可恢复创作任务**：先完成 PostgreSQL Graph checkpoint 兼容验证，再落任务表、事件表、幂等、取消、人工批准与恢复接口；用模拟视频 provider 验收失败重试和重复事件，最后接真实供应商。
4. **身份与工具审批**：认证主体成为日记、Session、RAG、MCP 和任务 owner 的唯一来源；测试跨用户拒绝、撤权、写入确认、工具超时及审计脱敏。
5. **运行指标和模型评测**：增加 Micrometer/OTel、脱敏路由集、RAG 证据集、任务轨迹回放和成本/时延基线。性能结论必须来自可复现的并发测试，不再仅凭虚拟线程或 `CompletableFuture` 推断高并发。

## 本阶段不采用

- 不把 Spark 加入日常回顾：当前是用户主动请求的小规模窗口统计；只有数据规模和批量指标证明需要时再引入批处理平台。
- 不把差分隐私当成单用户日记脱敏方案：它保护的是聚合统计，不解决原文 PII 外发或认证隔离。模型出口继续做字段识别与遮盖，并用明确的保留和删除策略保护原文。
- 不同时部署多个 Agent 框架，也不先做 GraphRAG、多 Agent 自主协商或“让模型自行挑选所有连接器”。这些会扩大故障面，却没有当前产品验收收益。

## 官方资料

- [Spring AI Alibaba 文档总览](https://java2ai.com/docs/overview)
- [Spring AI Alibaba 2.1.x 发布说明](https://java2ai.com/docs/release-highlights/)
- [Spring AI Alibaba Agent Framework](https://java2ai.com/docs/frameworks/agent-framework/tutorials/agents/)
- [Spring AI Alibaba Agent Memory](https://java2ai.com/docs/frameworks/agent-framework/advanced/memory/)
- [Spring AI Alibaba Skills](https://java2ai.com/docs/frameworks/agent-framework/tutorials/skills/)
- [Spring AI Alibaba GitHub Releases](https://github.com/alibaba/spring-ai-alibaba/releases)
- [Spring AI GitHub Releases](https://github.com/spring-projects/spring-ai/releases)
