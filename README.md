<div align="center">

# RelaMind

![RelaMind Logo](docs/screenshots/RelaMind.png)

**记录生活，回顾经历，从自己的成长中找到线索。**

</div>

[![Star History Chart](https://api.star-history.com/svg?repos=El-12stu/RelaMind&type=Date)](https://star-history.com/#El-12stu/RelaMind&type=Date)

RelaMind 是一个面向个人记录与回顾的 AI 应用原型。它结合日记、可重建的向量检索、带来源的个人资料分析和用户确认式短片任务。项目当前适合单用户本地体验与技术验证，尚无登录认证，不能作为公开的多用户日记服务。

## 产品入口

| 入口 | 当前能力 |
| --- | --- |
| **智能对话** | 普通交流、日记 RAG 回顾，或提交个人资料回顾任务。可手动选择模式；自动模式可选用 Ollama `DecisionModel` 分类。 |
| **成长日记** | 记录正文、心情与标签；查看、编辑和删除记录；生成 7、30 或 90 天的统计和带来源的 AI 观察。 |
| **创作** | 导入个人资料进行多轮回顾；按日对齐标准格式的运动 CSV 与日记；选择日记和资料制作回忆短片。 |

## 手机界面

### 首页
![RelaMind 首页](docs/screenshots/home-mobile.png)

### 智能对话
![RelaMind 对话页](docs/screenshots/chat-mobile.png)

### 成长日记
![RelaMind 日记页](docs/screenshots/diary-mobile.png)

### 记忆创作室
![RelaMind 记忆创作室](docs/screenshots/memory-studio-mobile.png)

## 系统架构

RelaMind 采用单体 Spring Boot 后端和手机优先的 Vue 单页应用。聊天、日记、任务和创作按业务包组织；关系数据库保存日记和任务状态，向量库只负责语义检索。模型供应商通过 Spring AI 接口接入。

```mermaid
flowchart LR
  subgraph Client["客户端"]
    User["手机或桌面浏览器"] --> Web["Vue 3 单页应用<br/>Vite · Vue Router · Axios"]
    Web -->|JSON / SSE| API["Spring Boot REST API"]
    Web -. "浏览器本地提取 PDF 文本" .-> PDF["PDF.js"]
  end

  subgraph App["应用模块"]
    API --> Chat["chat<br/>模式路由 · ChatClient · Session"]
    API --> Diary["diary<br/>日记 CRUD · 周期回顾 · RAG"]
    API --> Tasks["agent/task<br/>任务校验 · 队列 · SSE 事件"]
    Tasks --> Worker["TaskWorker<br/>定时领取 · Java 21 virtual threads"]
    Worker --> React["ReactAgent<br/>个人资料只读回顾"]
    Worker --> Graph["StateGraph<br/>短片分镜 · 审批 · 生成"]
    Graph --> VideoService["MemoryVideoService"]
    Guard["PiiRedactor / 模型出口遮盖"]
  end

  subgraph Data["数据层"]
    SQL["H2（本地）<br/>PostgreSQL 16（Compose）<br/>日记 · Session · 任务 · 事件 · 检查点"]
    Vector["SimpleVectorStore（本地进程内）<br/>PgVector + HNSW（Compose）"]
  end

  subgraph Providers["模型与外部运行时"]
    ChatModel["DashScope 默认<br/>也可配置 OpenAI 兼容模型"]
    EmbedModel["DashScope Embedding"]
    Decision["Ollama DecisionModel<br/>可选，本地意图分类"]
    Gemini["Gemini Omni<br/>可选，视频生成"]
    FFmpeg["FFmpeg<br/>移除生成视频音轨"]
  end

  Chat --> SQL
  Diary --> SQL
  Diary --> Vector
  Tasks --> SQL
  React --> SQL
  React --> Vector
  Graph --> Tasks
  Chat --> Guard
  React --> Guard
  VideoService --> Guard
  Guard --> ChatModel
  Guard --> EmbedModel
  Chat -. "AUTO 模式可选调用" .-> Decision
  VideoService --> Gemini
  Gemini --> FFmpeg
```

本地 `local` profile 默认使用 H2 和进程内 `SimpleVectorStore`；Compose 的 `docker` profile 使用 PostgreSQL 与 PgVector。Graph 检查点根据当前 DataSource 选择 H2Saver 或 PostgresSaver。Ollama 和 Gemini 都是可选服务，不会由当前 Compose 自动启动。

## 核心流程

### 智能对话与意图路由

```mermaid
flowchart TD
  A["POST /api/ai/chat<br/>消息 + AUTO / CHAT / DIARY_REVIEW / TASK"] --> B{"用户指定模式？"}
  B -->|CHAT| C["ChatClient 普通对话"]
  B -->|DIARY_REVIEW| D["日记 RAG"]
  B -->|TASK| E["创建个人资料回顾任务"]
  B -->|AUTO| F{"DecisionModel 已配置？"}
  F -->|否，或调用失败| C
  F -->|是| G{"分类与置信度门槛"}
  G -->|NORMAL_CHAT| C
  G -->|RAG_QUERY| D
  G -->|TOOL_CALL| E
  C --> H["Advisor + JDBC Session"]
  D --> I["查询改写 → 带 ownerId 过滤的向量检索"]
  I --> J["ChatClient 基于检索片段生成回答"]
  E --> K["TaskStore 持久化并返回 task id"]
  H --> L["聊天 SSE token / done"]
  J --> L
  K --> M["任务进度 SSE"]
```

自动分类由 Spring AI `DecisionModel` 完成，当前可选 Ollama 轻量模型。未配置、分类失败或 RAG/工具置信度未过门槛时，系统回退到普通聊天。用户也可以直接选择四种前端模式。

### 日记保存与 RAG

```mermaid
flowchart LR
  A["创建 / 编辑 / 删除日记"] --> B["关系数据库事务<br/>日记为规范数据"]
  B --> C["同事务写入索引 outbox"]
  C --> D["事务提交后尝试同步"]
  D --> E["TokenTextSplitter<br/>220 tokens · overlap 35"]
  E --> F["EmbeddingModel"]
  F --> G["VectorStore<br/>按 ownerId 和 diary 类型隔离"]
  Q["用户的历史回顾问题"] --> R["查询改写"]
  R --> G
  G --> S["取回相关片段"]
  S --> T["ChatClient + 来源上下文"]
  T --> U["流式回答"]
```

日记原文始终保存在关系数据库，向量索引可重建。RAG 检索不是把所有日记一次性塞进提示词：查询会按相似度取回有限片段，并按当前 owner 和日记类型过滤。本地向量索引存在于进程内，重启后不会自动恢复；当前任务 Agent 的日记检索会触发重建，聊天 RAG 的启动恢复尚未实现。需要持久化向量检索时使用 Compose 的 PgVector profile。

### 个人资料回顾 Agent

```mermaid
flowchart TD
  A["提交回顾问题、日期范围和所选资料"] --> B["校验范围、长度与处理确认"]
  B --> C["TaskStore 写入持久任务"]
  C --> D["TaskWorker 定时领取"]
  D --> E["Spring AI Alibaba ReactAgent"]
  E --> F{"根据问题选择只读工具"}
  F --> G["search_diary_passages<br/>日期范围内语义检索"]
  F --> H["read_imported_source<br/>分段读取当前导入资料"]
  F --> I["get_period_stats<br/>SQL 精确心情计数"]
  F --> J["get_activity_timeline<br/>运动 CSV 按日统计"]
  F --> K["read_diary_on_date<br/>核对同日日记内容"]
  G --> L["按本次读取结果建立证据集合"]
  H --> L
  I --> L
  J --> L
  K --> L
  L --> M["验证回答引用 ID"]
  M --> N["保存结果与事件<br/>前端通过 SSE 查看"]
```

Agent 根据当前任务动态启用工具；没有运动 CSV 时不会提供运动工具。它最多进行 9 次工具调用、单个工具最多 4 次，每次工具执行上限 40 秒。结果引用必须来自本轮实际读取的证据；运动记录与日记日期相同并不代表日记写了这项运动。

### 短片 StateGraph

```mermaid
stateDiagram-v2
  [*] --> Draft
  Draft: 读取用户选择的日记与导入资料
  Draft: ChatModel 生成标题、分镜和画面提示
  Draft --> AwaitApproval: 保存检查点并暂停
  AwaitApproval: 展示分镜预览
  AwaitApproval --> Render: 用户确认当前分镜版本
  Render: 提交 Gemini Omni 视频请求
  Render: FFmpeg 移除音轨
  Render --> Completed: MP4 保存到任务数据
  Render --> Failed: 错误或结果待核对
  Completed --> [*]
  Failed --> [*]
```

短片流程由 Spring AI Alibaba `StateGraph` 编排。分镜生成和视频生成是两个阶段；未经确认不会进入视频提交阶段。每次最多选 20 篇日记和 5 份导入资料。当前输出是一条约 10 秒、720p、9:16 的静音视频，不支持多镜头素材剪辑、本人配音或音色克隆。供应商调用结果不确定时任务会进入待核对状态，避免自动重复提交。

## 技术栈

| 层次 | 技术 | 在项目中的职责 |
| --- | --- | --- |
| 前端 | Vue 3、Vite、Vue Router、Axios | 手机优先 SPA、页面路由与 REST/SSE 请求 |
| 浏览器文件处理 | PDF.js | 本地提取可选中文本的 PDF；不做扫描件 OCR |
| 后端运行时 | Java 21、Spring Boot 4.2.1、Spring Web | REST API、业务模块和运行配置 |
| 流式通信 | Reactor `Flux`、Server-Sent Events | 聊天 token 与可恢复任务进度事件 |
| 任务并发 | Java 21 `newVirtualThreadPerTaskExecutor()` | 数据库任务队列领取回顾任务后，在虚拟线程中等待 Agent 执行结果 |
| Spring AI | Spring AI 2.1.1 | `ChatClient`、Advisor、JDBC Session、RAG、Embedding、PgVector |
| Agent 编排 | Spring AI Alibaba Agent Framework 2.1.0.1 | `ReactAgent` 工具循环、结构化输出、`StateGraph` 检查点和暂停恢复 |
| 主对话与 Embedding | DashScope 默认；另有 OpenAI 兼容模型依赖 | 普通聊天、回顾、分镜和向量化 |
| 本地意图路由 | Ollama `DecisionModel`，默认关闭 | 可选轻量分类，不承载主要聊天 |
| 视频生成 | Gemini Omni API，默认未配置 | 用户确认分镜后生成短片 |
| 数据访问 | Spring JDBC、Flyway | 关系数据访问、版本化 schema migration |
| 关系存储 | H2 本地文件 / PostgreSQL 16 | 日记、Session、任务队列、事件、Graph checkpoint 和视频文件 |
| 向量存储 | Spring AI `SimpleVectorStore` / PgVector | 本地进程内检索 / Compose 持久化检索 |
| 视频后处理 | FFmpeg | 移除生成视频的音轨 |
| 测试 | Spring Boot Test、JUnit Jupiter、Testcontainers PostgreSQL | 单元/集成测试与 PostgreSQL 集成测试 |
| 本地编排 | Docker Compose、GHCR 镜像 | PostgreSQL、后端和前端容器；Ollama 仍需单独配置 |

当前异步任务由数据库状态和租约驱动，回顾任务使用虚拟线程执行；项目没有以 `CompletableFuture` 编排多模型并发调用，也没有可复现的并发压测基准。

### 代码目录

| 路径 | 职责 |
| --- | --- |
| `src/main/java/io/el12stu/relamind/chat/` | 聊天 API、模式路由、会话上下文 |
| `src/main/java/io/el12stu/relamind/diary/` | 日记 API、关系存储、回顾和 RAG |
| `src/main/java/io/el12stu/relamind/agent/task/` | 持久任务、ReactAgent、工具和视频 StateGraph |
| `src/main/java/io/el12stu/relamind/creative/` | 分镜与 Gemini 视频服务适配 |
| `src/main/java/io/el12stu/relamind/privacy/` | 模型与 Embedding 出口文本遮盖 |
| `src/main/resources/db/migration/` | Flyway 数据库迁移 |
| `ai-agent-frontend/src/` | Vue 页面、组件、路由和 API 客户端 |
| `docs/` | 技术说明、运行依赖和产品架构文档 |

### 主要 API

| 方法与路径 | 用途 |
| --- | --- |
| `POST /api/ai/chat` | 智能对话，SSE 返回 token 或任务 ID |
| `POST /api/diary/save`、`GET /api/diary` | 创建和列出日记 |
| `GET /api/diary/{id}`、`PUT /api/diary/{id}`、`DELETE /api/diary/{id}` | 单条日记读取、编辑和删除 |
| `POST /api/diary/review` | 生成 1–90 天的统计与来源支持的观察 |
| `POST /api/tasks`、`GET /api/tasks/{id}` | 创建或读取个人回顾/短片任务 |
| `GET /api/tasks/{id}/events` | 订阅并续读持久化的任务 SSE 事件 |
| `POST /api/tasks/{id}/approval`、`POST /api/tasks/{id}/cancel` | 确认分镜或停止任务 |
| `GET /api/tasks/{id}/video` | 获取成功生成的 MP4 |

OpenAPI UI 默认位于 `http://localhost:8123/api/swagger-ui.html`。

## 导入格式

一般资料在浏览器本地提取文本后随用户确认的回顾任务提交。可选中文本的 PDF、TXT、Markdown、CSV 和 JSON 均会作为文本资料交给 AI；这一路径不会将所有格式都解析为结构化日期事件。最多 5 份、合计 12,000 字；PDF 只读文本层，扫描件需要先 OCR。

运动时间线使用单独的 CSV 格式，支持最多 500 条记录：

```csv
date,activity,duration_minutes
2025-06-03,Running,30
2025-06-03,"Strength, upper body",20
2025-06-05,Walking,45
```

日期采用 `YYYY-MM-DD`，`duration_minutes` 为 1–1440 的整数。可以下载[示例 CSV](ai-agent-frontend/public/activity-sample.csv)。没有 CSV 记录不代表当天没有运动；同日日记仍需阅读正文才能核对内容。

## 数据与产品边界

- 日记正文、心情和标签保存在关系数据库；向量索引是可重建的辅助数据。SQL 写入后会尝试同步索引并记录失败 outbox 项，但当前没有独立的定时重试器。
- 创作页在提交资料回顾或短片任务前提供单独的 AI 处理确认。智能对话中的 `TASK` 模式以及 AUTO 自动路由到任务时，目前会直接创建回顾任务，没有额外确认步骤。
- 任务运行期间，导入资料和运动记录暂存于任务数据；任务完成或取消时，原始输入和标准化运动行会清除。已完成回顾保留回答、引用证据和运动时间线；短片任务保留分镜预览及生成的视频文件。
- 模型出口会遮盖常见手机号、邮箱、校验通过的大陆身份证号、Luhn 校验卡号，以及明确标注或配置的姓名；这是有限的数据最小化措施，不是完整脱敏保证。
- `RELAMIND_SESSION_OWNER_ID` 是单用户部署的数据命名空间，不是认证或访问控制。
- 项目没有实现差分隐私、Laplace 噪声、Spark 批处理、通用第三方数据连接器、照片生成视频、多场景剪辑或本人音色克隆。
- 默认 Compose 使用预构建 GHCR 镜像编排 PostgreSQL、后端和前端；它没有随应用启动 Ollama、初始化本地模型或完成生产级认证配置。

## 本地运行

### 环境

- JDK 21+
- Node.js 与 npm；依赖通过 `npm ci` 按 lockfile 安装
- 聊天模型 API Key
- Docker Compose 为可选；仅在启用 Ollama 意图分类时需要安装 Ollama 和拉取相应模型

### 启动后端

本地默认 profile 使用 H2 和 DashScope。先设置 `SPRING_AI_DASHSCOPE_API_KEY`：

```bash
SPRING_AI_DASHSCOPE_API_KEY='your-key' sh ./mvnw spring-boot:run
```

可选本地意图分类需要先启动 Ollama，并拉取配置所用的 `d1-omni:600m` 模型：

```bash
ollama pull d1-omni:600m
SPRING_AI_DASHSCOPE_API_KEY='your-key' \
SPRING_AI_MODEL_DECISION=ollama \
sh ./mvnw spring-boot:run
```

### 启动前端

另开终端：

```bash
cd ai-agent-frontend
npm ci
npm run dev
```

打开 `http://localhost:3000`；后端 API 默认在 `http://localhost:8123/api`。如果使用其他兼容 OpenAI 的模型供应商，请按 [本地运行资源说明](docs/local-development-prerequisites.md) 配置本机 profile 或环境变量。密钥不要提交到 Git。

### Docker Compose

Compose 当前使用 GHCR 预构建镜像。复制 `env.example` 为 `.env`，设置镜像仓库变量和 `DASHSCOPE_API_KEY`，再运行：

```bash
docker compose up -d
docker compose ps
docker compose logs -f backend
```

首次部署前应检查 `docker-compose.yml` 的镜像地址和端口配置。更详细的本地依赖、代理和发布约束见[运行资源说明](docs/local-development-prerequisites.md)与[配置文档](CONFIGURATION.md)。

## 测试

运行不依赖真实模型和外部服务的测试：

```bash
sh ./mvnw test
```

Docker 可用时运行 PostgreSQL 16 集成测试：

```bash
sh ./mvnw -Ppostgres-integration \
  -Dtest=TaskPostgresIntegrationTest,DiaryRepositoryPostgresIntegrationTest test
```

前端生产构建：

```bash
cd ai-agent-frontend
npm run build
```

外部模型或联网服务测试需要相应密钥和服务配置。任务框架及边界详见[Spring AI Alibaba 任务说明](docs/spring-ai-alibaba-modernization.md)；产品后续方向见[产品与架构路线](docs/product-architecture-roadmap.md)。

## 许可证

[MIT](LICENSE)
