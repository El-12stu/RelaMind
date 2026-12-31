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

## AI 任务

个人资料回顾使用 Spring AI Alibaba `ReactAgent`，按当前任务动态提供只读工具。Agent 最多调用工具 9 次、单个工具最多 4 次；回顾结果校验引用只能指向本次实际读取的证据。

- **日记检索**：在任务允许的日期范围内做向量检索，并复查日记归属和更新时间。
- **导入资料读取**：从用户本次导入的文本中分段读取；工具不访问第三方应用。
- **确定性统计**：统计所选时段内有记录的日记心情类别，不推断未记录的日期。
- **运动日记对照**：解析日期、活动和分钟数，按日记时区汇总并匹配同日日记。Agent 可以先查运动时间线，再读取关键日期的日记。日期重合本身不证明日记提到了该项运动。
- **记忆短片**：Spring AI Alibaba `StateGraph` 先产生标题和分镜并保存检查点。用户确认后才提交一条约 10 秒的静音竖屏视频生成请求；它不是多场景剪辑器。

日记检索使用 H2 对应的进程内索引或 Docker profile 的 PgVector；索引是辅助数据，不替代关系数据库中的日记正文。未配置 Embedding 时，导入资料回顾和 SQL 统计仍可使用，但日记语义检索不可用。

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

## 技术架构

| 区域 | 当前实现 |
| --- | --- |
| 后端 | Java 21、Spring Boot 4.2.1、Spring AI 2.1.1、Spring AI Alibaba Agent Framework 2.1.0.1 |
| 主对话 | Spring AI `ChatClient`、JDBC Session、Advisor、SSE |
| 任务 Agent | Spring AI Alibaba `ReactAgent`、受限 Tool Calling、结构化回答及来源校验 |
| 可恢复流程 | Spring AI Alibaba `StateGraph`、H2/PostgreSQL checkpoint、数据库持久任务和 SSE 进度事件 |
| 日记 | H2 或 PostgreSQL 规范数据、Spring AI RAG、内存向量索引或 PgVector |
| 前端 | Vue 3、Vite、手机优先界面、PDF.js 浏览器文本提取 |
| 模型 | 默认通过 Spring AI 接入 DashScope/通义；其他兼容模型可在本机单独配置；Ollama 可选作轻量意图分类器；视频生成需要单独配置 Gemini |

## 数据与产品边界

- 日记正文和心情保存在关系数据库；向量索引可从原始日记重建。索引更新与 SQL 之间没有分布式事务或自动对账。
- 用户同意后，任务输入才会发送给配置的文本模型。运动 CSV 规范化数据只在任务运行期间保存在数据库，任务结束或取消时清理；已完成的任务结果可以保留来源和回顾证据。
- 模型出口遮盖若干可识别的手机号、邮箱、有效身份证号、银行卡号及显式配置姓名；它不是完整脱敏保证。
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
