# RelaMind 本地运行与构建准备清单

本文记录当前仓库实际使用的运行环境、启动方式和外部配置。版本号以仓库文件为准；未在仓库固定的工具版本会明确标注。

## 必需软件

| 软件 | 仓库要求或已核实版本 | 用途 |
| --- | --- | --- |
| macOS | 当前机器为 26.7.4，Apple Silicon (`arm64`) | 本地开发系统 |
| 内存/磁盘 | 当前机器 24 GiB 内存；根卷约 340 GiB 可用 | Java、浏览器和可选本地模型共享资源 |
| JDK | Java 21；当前机器为 21.0.11 | 运行 Spring Boot 后端 |
| Maven | 仓库 Maven Wrapper 固定为 3.9.9；首次运行可能需要下载 Maven | 后端依赖解析、启动和构建 |
| Node.js | 前端 README 要求 16+；当前机器为 24.24.0 | 运行 Vue/Vite 开发服务器 |
| npm | 前端 README 要求 7+；仓库跟踪 `package-lock.json` | 安装前端依赖 |
| Docker Desktop | 可选 | 使用仓库 Docker/Compose 配置时运行服务 |

仓库没有 `.nvmrc` 或 `.node-version`，也没有固定 Maven 之外的系统级工具版本。前端依赖用 `npm ci` 按锁文件安装。

## 本地服务和数据

- 后端默认监听 `8123`，API context path 是 `/api`。
- 前端 Vite 开发服务器监听 `3000`，浏览器访问 `http://localhost:3000`。
- 本地关系数据库默认是 H2 文件 `./relamind-session.mv.db`。该文件包含本地数据，排障时不要删除或覆盖。
- 日记关系表由 `src/main/resources/db/migration/` 中的 Flyway 迁移创建。PostgreSQL 是 Compose/部署场景的可选数据库；日记 CRUD 本地运行不要求启动 PostgreSQL。
- `local` profile 默认向量存储是进程内 `SimpleVectorStore`，重启后可从关系型日记重建；Docker Compose 的 `docker` profile 使用 PostgreSQL PgVector。DeepSeek 本地配置关闭了 embedding 和 RAG 向量组件，因此它们不是保存、读取日记的前置条件。
- 意图路由的 DecisionModel 默认关闭。要启用本地分类，需额外安装 Ollama 并下载分类模型；这与日记保存、普通聊天无关。
- 搜索 API 仅在实际调用联网搜索工具时需要；MCP 配置样例不代表默认聊天已启用 MCP。

## 模型与密钥配置

当前本地 DeepSeek profile 由未跟踪的 `src/main/resources/application-deepseek.yml` 启用，并从项目根目录 `.env` 读取 `DEEPSEEK_API_KEY`。`.env` 已被 Git 忽略，不要提交密钥或把密钥复制进文档。

默认 DashScope profile 和联网搜索配置目前也在 `application.yml` 声明 API key 字段。提交前确认这些字段是环境变量引用或无效示例值；如果曾经填入真实密钥并推送到远端，应在对应服务商处撤销并重新生成。此文档不记录任何密钥值。

DeepSeek profile 当前关闭了 embedding 和向量 RAG，所以日记保存/列表不需要 embedding API；如果需要历史日记语义检索，需另行配置兼容的 embedding 模型和向量存储。

### 可选：本地意图分类器

当前路由使用 Spring AI `DecisionModel`，默认模型为 `d1-omni:600m`。本机需要安装并运行 Ollama；启用后，意图分类请求在本机处理，不增加一次 DeepSeek 分类请求。主对话仍由当前聊天 provider 处理。

| 资源 | 需要量/用途 | 当前机器状态 |
| --- | --- | --- |
| Ollama macOS 应用 | 本地推理服务与 `localhost:11434` API | 已安装 0.40.26；服务运行中，API 返回正常 |
| `d1-omni:600m` | Ollama 模型，下载约 0.85 GB；用于三分类，不承担主对话 | 已下载并通过 SHA-256 校验；默认服务已识别 |
| 可用内存 | 模型推理与 IDE/浏览器共用；模型实际占用随上下文和后端变化 | 机器总内存 24 GiB；未将其误写成模型空闲内存 |
| Ollama 模型目录 | 默认 `~/.ollama/models`，存放下载权重 | 需为模型另留至少约 0.85 GB，并额外计入运行缓存 |

该模型页面列出的文件大小约 0.85 GB。它是 Spring AI Ollama DecisionModel 默认选择，并不代表已证明它最适合中文用户表达；需用脱敏中文样本评测误路由后再决定是否保留。

Ollama 拉取模型需要访问 `registry.ollama.ai`，并跟随模型 blob 的 HTTPS 重定向访问 `*.r2.cloudflarestorage.com`。2026-12-28 在本机验证时，系统 DNS 把这些域名解析为保留的 fake-IP（例如 `198.18.0.76`），Ollama 的安全校验因此拒绝直接下载。改为让临时 Ollama 进程显式使用本机 HTTPS 代理 `127.0.0.1:12450` 后，模型清单和两个大文件均成功下载并通过 SHA-256 校验；默认服务随后已识别 `d1-omni:600m`，模型目录实际占用约 810 MB。

**当前结果：**`ollama list` 和 `/api/tags` 均显示 `d1-omni:600m`（849 MB，能力包含 `decision`）。不使用 `--insecure`，也没有修改系统 DNS。

```bash
brew install --cask ollama
open -a Ollama
HTTPS_PROXY=http://127.0.0.1:12450 \
HTTP_PROXY=http://127.0.0.1:12450 \
ollama pull d1-omni:600m
ollama list
```

确认 `ollama list` 出现 `d1-omni:600m` 后，重启后端并启用分类器：

```bash
JAVA_TOOL_OPTIONS='-Dhttp.nonProxyHosts=localhost|127.*|[::1] -Dhttps.nonProxyHosts=localhost|127.*|[::1] -DsocksNonProxyHosts=localhost|127.*|[::1]' \
SPRING_AI_MODEL_DECISION=ollama \
sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=deepseek
```

`JAVA_TOOL_OPTIONS` 是为了让 Java 访问本机 Ollama 时绕过 macOS 系统代理；否则 JVM 可能把 `localhost:11434` 错误发送到 `127.0.0.1:12450`。2026-12-28 已用真实 `POST /api/ai/chat/sync` 验证：本地 `DecisionModel` 返回 `NORMAL_CHAT`，置信度约 `0.988`，随后正常完成对话。

可用 `RELAMIND_INTENT_MODEL` 更换 DecisionModel，`RELAMIND_INTENT_RAG_CONFIDENCE` 和 `RELAMIND_INTENT_TOOL_CONFIDENCE` 调整检索/工具门槛。默认值 `0.72` 与 `0.88` 只是待校准的初值。Ollama 未启动、模型缺失或分类失败时，路由安全地退回普通聊天；不会用正则词表接管。

模型出口的本地 PII guard 默认启用。可在未跟踪的本机配置中设置 `RELAMIND_PII_KNOWN_NAMES`，用逗号分隔补充需要识别的姓名；不要把真实姓名提交到仓库。自动检测覆盖常见手机号、校验通过的大陆身份证、Luhn 卡号和邮箱，姓名识别依赖词表或明确标签，不应视为完整 PII 检测。

复杂任务每轮工具调用总数默认上限为 20，可用 `RELAMIND_AGENT_MAX_TOOL_CALLS` 设置为 1–100。旧 Manus SSE 接口在超时或连接异常时会中断执行虚拟线程；第三方 HTTP 请求是否立即停止仍取决于对应客户端是否响应线程中断。

### 后续发布约束：Docker Compose

本地调试阶段可以按组件独立启动和验证；面向用户发布时，使用 Docker/Docker Compose 统一编排前端、后端、PostgreSQL、Ollama 及其模型卷，避免用户逐项安装和启动。仓库已有基础 `Dockerfile`、前端镜像文件和 `docker-compose.yml`，后续应在此基础上补齐 Ollama 服务、模型初始化、健康检查、持久化卷、密钥注入和一键启动文档。当前工作只记录该发布目标，不把 Docker 集成宣称为已完成。

## 启动命令

在仓库根目录启动后端（使用本地 DeepSeek profile）：

```bash
sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=deepseek
```

另开终端启动前端：

```bash
cd ai-agent-frontend
npm ci
npm run dev
```

打开 `http://localhost:3000`。前端开发环境直接请求 `http://localhost:8123/api`。关闭后端进程会停止 API，但 H2 文件保留。

`spring-boot:run` 会为运行应用编译所需源代码；这与执行 `package` 生成最终交付包不同。本次修复按约定不运行 `package`、Docker 镜像构建或前端 `npm run build`。

## 运行检查

1. `GET http://localhost:8123/api/diary` 应返回 HTTP 200 和日记数组（新数据库可为空）。
2. 日记页能够加载；可用一条明确标记为测试的记录检查保存、刷新和读取，再在页面中删除该测试记录。
3. 普通对话接口可用 `POST /api/ai/chat/sync` 检查模型连接。
4. 复杂任务助手使用 SSE：`GET /api/ai/manus?message=...`。HTTP 200 只代表 SSE 连接建立；还要确认事件显示有效步骤和最终结果。若模型或工具调用失败，当前 Agent 代码会把部分异常转成通用消息，因此需要同时查看后端日志。
5. 若已启用 Ollama 分类器，先确认 `http://localhost:11434/api/tags` 可用，再通过普通对话、明确的历史查询和明确的联网请求核验分流。Ollama 不可用时应仍能正常对话；该行为已有离线单元测试，但小模型中文分类质量尚未完成真实样本评测。

## 已知排障记录

- 2026-12-28，本地日记列表和保存均因 H2 中缺少 `relamind_diary_entries` 表返回 500。仓库已有 Flyway 迁移脚本，但原依赖未包含 Spring Boot 4 的 Flyway starter，导致迁移未自动运行。本次修复在 `pom.xml` 添加该 starter；重新启动后端时应由 Flyway 执行尚未应用的迁移。
- 同日，普通 DeepSeek 对话和标准工具调用接口返回正常；Manus SSE 可建立连接，但各步骤均显示模型处理失败的通用消息。修复让 Manus 沿用模型自身的工具选项，并在 DeepSeek 的工具请求中关闭 thinking mode；该代码尚未重新启动验证。不要把 SSE 的 HTTP 200 当作复杂任务已成功。
- 用户当前工作区原有多个未提交的 DeepSeek 适配修改。本次文档不记录其密钥，也不应把未提交配置一并提交。
