# RelaMind 本地运行与构建准备清单

本文记录当前仓库实际使用的运行环境、启动方式和外部配置。版本号以仓库文件为准；未在仓库固定的工具版本会明确标注。

## 必需软件

| 软件 | 仓库要求或已核实版本 | 用途 |
| --- | --- | --- |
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
- 默认向量存储是进程内存储，重启后可从关系型日记重建。DeepSeek 本地配置关闭了 embedding 和 RAG 向量组件，因此它们不是保存、读取日记的前置条件。
- 搜索 API 仅在实际调用联网搜索工具时需要；MCP 配置样例不代表默认聊天已启用 MCP。

## 模型与密钥配置

当前本地 DeepSeek profile 由未跟踪的 `src/main/resources/application-deepseek.yml` 启用，并从项目根目录 `.env` 读取 `DEEPSEEK_API_KEY`。`.env` 已被 Git 忽略，不要提交密钥或把密钥复制进文档。

默认 DashScope profile 和联网搜索配置目前也在 `application.yml` 声明 API key 字段。提交前确认这些字段是环境变量引用或无效示例值；如果曾经填入真实密钥并推送到远端，应在对应服务商处撤销并重新生成。此文档不记录任何密钥值。

DeepSeek profile 当前关闭了 embedding 和向量 RAG，所以日记保存/列表不需要 embedding API；如果需要历史日记语义检索，需另行配置兼容的 embedding 模型和向量存储。

## 启动命令

在仓库根目录启动后端（使用本地 DeepSeek profile）：

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=deepseek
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

## 已知排障记录

- 2026-12-28，本地日记列表和保存均因 H2 中缺少 `relamind_diary_entries` 表返回 500。仓库已有 Flyway 迁移脚本，但原依赖未包含 Spring Boot 4 的 Flyway starter，导致迁移未自动运行。本次修复在 `pom.xml` 添加该 starter；重新启动后端时应由 Flyway 执行尚未应用的迁移。
- 同日，普通 DeepSeek 对话和标准工具调用接口返回正常；Manus SSE 可建立连接，但各步骤均显示模型处理失败的通用消息。修复让 Manus 沿用模型自身的工具选项，并在 DeepSeek 的工具请求中关闭 thinking mode；该代码尚未重新启动验证。不要把 SSE 的 HTTP 200 当作复杂任务已成功。
- 用户当前工作区原有多个未提交的 DeepSeek 适配修改。本次文档不记录其密钥，也不应把未提交配置一并提交。
