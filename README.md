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

## 架构视图

以下按 C4 Level 1–3 描述系统上下文、运行容器与后端组件。业务交互使用 UML 时序图，持久任务使用状态机图，核心关系使用 ER 图。图直接以 PNG 显示在 README 中，同时保留 Mermaid 源文件供维护。

### 系统上下文（C4 Level 1）

个人用户通过浏览器记录和回顾自己的内容。外部模型只在对应功能启用时调用；目前没有直接连接运动、音乐、外卖等第三方账户的连接器。

![RelaMind 系统上下文图](docs/architecture/system-context.png)

[查看 Mermaid 源文件](docs/architecture/system-context.mmd)

### 容器架构（C4 Level 2）

系统按可独立运行的应用容器和数据存储划分。前端开发时由 Vite 提供页面，浏览器直接请求后端；Compose 中由 Nginx 托管静态前端并将 `/api` 代理到后端。

![RelaMind 容器架构图](docs/architecture/container-view.png)

[查看 Mermaid 源文件](docs/architecture/container-view.mmd)

### 后端组件（C4 Level 3）

代码保持单体部署，模块依照业务边界分为 `chat`、`diary`、`agent/task`、`creative` 和 `privacy`。图中的依赖箭头表示运行时调用或数据访问方向。

![后端组件图](docs/architecture/backend-components.png)

[查看 Mermaid 源文件](docs/architecture/backend-components.mmd)

### 部署拓扑

本地与 Compose 的差别包括前端/API 网络路径、关系数据库和向量存储。Compose 当前不包含 Ollama，也不初始化本地模型。

![本地与 Docker Compose 部署图](docs/architecture/deployment-view.png)

[查看 Mermaid 源文件](docs/architecture/deployment-view.mmd)

本地 `local` profile 使用 H2 文件和进程内 `SimpleVectorStore`；Compose 的 `docker` profile 使用 PostgreSQL 16 与 PgVector。短片流程的 StateGraph checkpoint 使用与后端相同的 H2/PostgreSQL DataSource。

### 数据模型（ER）

日记表是原始记录的规范存储；标签与日记有外键关系。索引 outbox 用逻辑 `entry_id` 关联日记，但不设外键，以便日记删除后仍能保留待处理的索引删除操作。任务事件、运动记录和视频文件由任务外键关联。图中只列用于解释关系的主要字段，完整 schema 以 Flyway migration 为准；Spring AI Session 与 Alibaba StateGraph 的框架管理表未展开。

![核心关系数据 ER 图](docs/architecture/data-model.png)

[查看 Mermaid 源文件](docs/architecture/data-model.mmd)

## 交互与状态流程

### 日记保存与 RAG 索引同步时序

日记及索引 outbox 在同一关系库事务中写入；事务提交后再同步向量索引。向量索引失败时，outbox 保留待处理项；本地任务回顾可在首次检索前重建当前用户的日记索引。

![日记保存与 RAG 索引同步时序图](docs/architecture/diary-write-sequence.png)

[查看 Mermaid 源文件](docs/architecture/diary-write-sequence.mmd)

### 智能对话与 RAG 检索时序

该时序展示一次 `AUTO` 或显式历史回顾请求如何进入模式分类、查询改写、向量召回和流式回答。Agent 个人回顾中的证据复核是另一条任务链路，见下一张时序图。

![聊天与 RAG 检索时序图](docs/architecture/chat-rag-sequence.png)

[查看 Mermaid 源文件](docs/architecture/chat-rag-sequence.mmd)

当 `DecisionModel` 未配置、调用失败或 RAG/工具置信度低于门槛时，AUTO 路由退回普通聊天。用户也可以在前端直接选择聊天、日记回顾或任务模式。

### 个人资料回顾任务时序

该时序展开 HTTP 请求、持久队列、虚拟线程中的 Agent 执行、只读工具、证据校验与可续读的 SSE 事件。

![个人资料回顾任务时序图](docs/architecture/personal-review-sequence.png)

[查看 Mermaid 源文件](docs/architecture/personal-review-sequence.mmd)

Agent 按当前任务动态开放只读工具，最多调用工具 9 次、单个工具最多 4 次，工具执行上限 40 秒。引用必须来自本次工具实际返回的证据。运动 CSV 与日记同日出现不代表它们描述同一事件。

### 短片分镜与人工审批时序

![短片审批与生成时序图](docs/architecture/memory-video-workflow.png)

[查看 Mermaid 源文件](docs/architecture/memory-video-workflow.mmd)

StateGraph 在生成分镜后保存 checkpoint 并暂停；后端只接受用户确认的同一分镜版本，之后才重新入队恢复任务。

### 短片生成与结果处理时序

![短片生成与结果处理时序图](docs/architecture/memory-video-render-sequence.png)

[查看 Mermaid 源文件](docs/architecture/memory-video-render-sequence.mmd)

每次最多选择 20 篇日记和 5 份导入资料；当前输出约 10 秒、720p、9:16 的静音视频，不支持多镜头剪辑或用户音色克隆。

### 持久任务状态机

![个人任务状态机](docs/architecture/task-lifecycle.png)

[查看 Mermaid 源文件](docs/architecture/task-lifecycle.mmd)

`OUTCOME_UNKNOWN` 表示视频提交标记写入后任务异常，系统无法安全判断供应商是否已经完成请求，因此禁止自动重提；需要人工检查供应商结果。它和可直接重试的提交前 `FAILED` 是不同状态。

架构图使用 Mermaid CLI 生成；源图和 PNG 位于 `docs/architecture/`，生成命令见 [架构图维护说明](docs/architecture/README.md)。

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
