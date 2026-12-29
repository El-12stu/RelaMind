<div align="center">

# RelaMind - AI 个人成长伙伴

![RelaMind Logo](docs/screenshots/RelaMind.png)

> 记录成长，理解自己，成为更好的你

</div>

RelaMind 是一个基于 Spring AI 的个人日记与反思助手原型。它提供聊天、个人日记 CRUD、按时间范围生成的来源可核对回顾，以及一个可选的 ReAct 任务助手。当前适合单用户本地试用和技术验证；它还没有登录认证，`RELAMIND_SESSION_OWNER_ID` 只是单用户部署命名空间，不能保护公开的多用户服务。

项目的重构方向、Spring AI 2.1.1 迁移策略、已完成切片和后续验收标准见[产品与架构路线](docs/product-architecture-roadmap.md)。本地运行所需的软件、配置和启动检查见[本地运行准备清单](docs/local-development-prerequisites.md)。当前已实现手动、带来源的周期回顾；目标实验、长期记忆确认和量化评测仍是后续工作。
[![Star History Chart](https://api.star-history.com/svg?repos=El-12stu/RelaMind&type=Date)](https://star-history.com/#El-12stu/RelaMind&type=Date)

## 🗓️ 最近版本更新

当前 `main` 分支最近两次提交把项目从“旧版页面 + 规则优先路由”推进到了“可验证的日记闭环 + 可选本地意图分类”：

- `d102b84`：重做成长日记页面，加入八种心情选择、标签、编辑/删除、7/30/90 天周期回顾和来源证据展示；意图路由改为可选的 Spring AI `DecisionModel`，低置信度或模型不可用时安全回到普通聊天。
- `92368bc`：补充 Ollama `d1-omni:600m` 的本地安装、代理绕过和启动说明，并明确 Docker Compose 统一编排前端、后端、PostgreSQL、Ollama 与模型卷是下一阶段发布目标。

本次 README 和截图更新用于把下面的功能说明与当前代码同步；没有把尚未实现的差分隐私、Spark 批处理、认证隔离或 Docker 一键发布写成已完成能力。

## 📸 效果展示

### 主页
![主页](docs/screenshots/home.png)
*主页展示三个核心功能：智能对话、成长日记、任务助手，采用现代化的渐变设计和动画效果*

### 智能对话 - 智能路由功能

智能对话系统支持自动识别用户意图，智能路由到最合适的处理方式：

#### 普通聊天模式
![普通聊天](docs/screenshots/Normal_Chat.png)
*日常陪伴聊天，情感支持，引导记录*

#### RAG 历史查询模式
![RAG查询](docs/screenshots/Rag_Query.png)
*自动检索历史记录，回答"我的日记里写过什么呢？"等问题*

#### 工具调用模式
![工具调用](docs/screenshots/Tool_Call.png)
*自动调用搜索、下载、生成文件等工具完成任务*

### 智能路由识别过程

系统会自动识别用户意图并路由到对应模式：

#### 普通聊天路由
![普通聊天路由](docs/screenshots/smartroute_Normal_Chat.png)
*系统识别为普通聊天意图，使用日常陪伴模式*

#### RAG 查询路由
![RAG查询路由](docs/screenshots/smartroute_Rag_Query.png)
*系统识别为历史查询意图，自动使用 RAG 检索模式*

#### 工具调用路由
![工具调用路由](docs/screenshots/smartroute_Tool_Call.png)
*系统识别为工具调用意图，自动调用相应工具*

### 成长日记
![成长日记](docs/screenshots/diary.png)
*当前页面提供带动画背景的心情选择、标签、长文本记录、编辑/删除，以及 7/30/90 天带来源证据的周期回顾*

### Manus 任务助手 🤖

Manus 是 RelaMind 的高级智能体，基于 ReAct（Reasoning and Acting）模式，能够自主规划复杂任务并执行多步骤操作。

#### 任务执行流程展示

**步骤 1：任务分析和规划**
![Manus 步骤1](docs/screenshots/manus_part1.png)
*Manus 分析用户需求，制定执行计划，展示思考过程和调用的工具*

**步骤 2：信息收集和处理**
![Manus 步骤2](docs/screenshots/manus_part2.png)
*Manus 自动调用搜索、网页抓取等工具收集信息，实时显示执行进度*

**步骤 3：内容生成和文件创建**
![Manus 步骤3](docs/screenshots/manus_part3.png)
*Manus 整理信息并生成文件，支持 txt、PDF 等多种格式，提供下载链接*

**步骤 4：任务完成和结果展示**
![Manus 步骤4](docs/screenshots/manus_part4.png)
*任务完成后，Manus 展示最终结果和生成的文件，用户可直接下载*

**核心特性**：
- **流式输出**：每执行完一步立即显示，实时反馈任务进度
- **思考过程可视化**：清晰展示 AI 的思考内容和决策过程
- **工具调用透明化**：显示调用的工具名称，隐藏技术细节
- **文件自动生成**：支持生成 txt、PDF 等格式文件，并提供下载链接
- **多步骤协作**：自动协调多个工具完成复杂任务

### 敏感词检测 🛡️

系统内置敏感词检测功能，确保内容安全和合规性。

![敏感词检测](docs/screenshots/sensitive_word_detect.png)
*当用户输入包含敏感词时，系统会立即拦截并提示，不调用大模型 API，保护系统安全*

**技术特点**：
- **Trie 树算法**：基于前缀树实现高效的敏感词匹配
- **零 API 调用**：检测到敏感词时直接拦截，不消耗大模型 API 资源
- **实时检测**：在请求发送到大模型前进行检测，响应速度快
- **可配置词库**：支持从配置文件加载敏感词库，便于维护和更新


## ✨ 产品定位

RelaMind 的目标是帮助用户通过记录和回顾生活来理解自己。当前代码提供：

- **日常陪伴**：倾听用户心声，给予情感支持和理解
- **引导记录**：鼓励用户记录生活点滴，养成记录习惯
- **历史检索**：个人日记向量文档按配置 owner 和 diary 类型过滤；默认向量库是进程内存储，重启后可从关系型日记重建
- **周期回顾**：确定性时间窗口与自报心情统计，加上必须关联日记来源 ID 的 AI 观察

日记的规范数据保存在关系型数据库中，向量索引只用于检索并可重建。用户可主动生成 7、30 或 90 天回顾：心情统计来自用户自报，AI 观察需要引用本次分析中可核对的日记 ID，最多分析最近 20 篇。回顾不是诊断，也不会自动保存为长期画像。应用自定义日志不输出提示词和完整回答。应用没有独立用户认证/授权层，因此不能作为公开的多用户日记服务。Spring AI Session 保存会话事件，不等同于经用户确认、可编辑的长期个人记忆。

## 🎯 核心功能

### 1. 智能对话 💬

**功能特点**：
- **智能路由**：自动识别用户意图（普通聊天 / 历史查询 / 工具调用），选择最合适的处理方式
- **日常陪伴**：多轮对话、情感支持、引导记录
- **历史检索**：通过派生向量索引检索个人记录，并过滤日记类型和当前配置 owner；这不是认证用户级隔离
- **工具调用**：自动调用搜索、下载、生成文件等工具
- **对话历史**：基于 Spring AI Session API 持久化会话事件；本地使用 H2，Compose 使用 PostgreSQL；不包含经过验证的用户画像或长期记忆管理

**使用场景**：
- 日常聊天："今天心情不错"
- 历史查询："我去年这个时候在做什么？"
- 工具调用："帮我搜索一下今天的天气"

### 2. 成长日记 📝

**功能特点**：
- **心情记录**：8种心情选择（开心、兴奋、平静、疲惫、难过、焦虑、生气、困惑）
- **标签管理**：自定义标签 + 常用标签，便于分类和检索
- **规范数据**：正文、心情和标签保存在 H2/PostgreSQL；列表、详情、编辑、删除读写同一份规范数据
- **派生索引**：SQL 提交后尽力更新向量索引；跨 SQL 与向量库没有事务性保证或自动对账任务
- **纵向回顾**：选择 7、30 或 90 天，查看统计、AI 观察及对应日记摘录

**使用场景**：
- 记录日常感想和心情
- 构建个人成长知识库
- 为后续的 RAG 检索提供数据源

### 3. Manus 任务助手 🤖

**功能特点**：
- **自主规划**：基于 ReAct（Reasoning and Acting）模式，自主推理和行动
- **多工具协作**：自动调用多个工具完成复杂任务（搜索、抓取、文件生成等）
- **多步骤执行**：支持复杂的多步骤任务规划，最多支持 10 步
- **流式输出**：每执行完一步立即显示，实时反馈任务进度
- **思考可视化**：清晰展示 AI 的思考过程和决策逻辑
- **文件生成**：自动生成 txt、PDF 等格式文件，并提供下载链接
- **工具调用透明化**：显示调用的工具名称，隐藏技术细节

**使用场景**：
- 制定完整的计划（如"帮我制定一个周末计划"）
- 信息收集和整理（如"帮我搜索学习健身的建议，以 PDF 格式返回"）
- 需要多步骤操作的任务（如"帮我搜索今天的新闻，整理成文档"）
- 复杂的信息处理（如"帮我分析某个主题，生成报告"）

**执行流程**：
1. **思考阶段**：分析用户需求，制定执行计划
2. **行动阶段**：调用相应工具（搜索、抓取、文件操作等）
3. **迭代执行**：根据结果继续思考，执行下一步
4. **任务完成**：生成最终结果和文件，提供下载链接

### 4. 智能意图识别 🧠

**技术特点**：
- **可选本地分类器**：使用 Spring AI `DecisionModel` 把请求分为 `NORMAL_CHAT`、`RAG_QUERY`、`TOOL_CALL`
- **当前默认行为**：仓库默认关闭 `DecisionModel`；设置 `SPRING_AI_MODEL_DECISION=ollama` 后使用本地 Ollama `d1-omni:600m`
- **安全回退**：模型不可用、返回未知结果或低于路由阈值时回到普通聊天，不用正则表达式抢占用户输入
- **独立模型职责**：意图分类器只负责路由，主对话仍使用当前聊天模型；中文误路由评测集仍待补齐

### 5. 敏感词检测 🛡️

**功能特点**：
- **Trie 树算法**：基于前缀树实现高效的敏感词匹配，时间复杂度 O(n)
- **零 API 调用**：检测到敏感词时直接拦截，不消耗大模型 API 资源
- **实时检测**：在请求发送到大模型前进行检测，响应速度快
- **可配置词库**：支持从 `sensitive_words.txt` 配置文件加载敏感词库
- **Advisor 拦截**：通过 Spring AI Advisor 机制，在调用链早期拦截

**技术实现**：
- 使用 `SensitiveWordAdvisor` 作为最高优先级 Advisor（order = -100）
- 基于 Trie 树的多模式匹配算法
- 支持中英文敏感词检测
- 自动加载和初始化敏感词库

**使用场景**：
- 防止用户输入不当内容
- 保护系统安全，避免恶意请求
- 节省 API 调用成本

### 6. 工具调用能力 🔧

- **联网搜索**：实时搜索最新信息
- **文件操作**：保存、读取用户文件
- **网页抓取**：提取网页内容
- **资源下载**：下载图片、文档等资源
- **PDF 生成**：生成个性化报告
- **终端操作**：终端工具实现仍在代码库中，但不再注册到默认工具集合。不要将其重新暴露给模型，除非实现隔离沙箱、命令白名单、资源限制和用户审批

### 7. MCP 服务集成 🌐

- 项目包含 MCP 客户端依赖和配置样例
- 默认聊天路径当前未启用 MCP tool callbacks；不要将配置样例视为开箱即用的产品能力

## 🛠️ 技术栈

### 后端技术

- **Java 21** + **Spring Boot 4.2.1**
- **Spring AI 2.1.1** + Spring AI Alibaba DashScope starter 2.1.0.1
- LangChain4j 仅用于演示/实验代码，不是核心聊天运行时
- **Spring AI Session JDBC**：结构化会话事件、工具调用轮次与窗口压缩
- **H2 / PostgreSQL**：本地日记和 Session 数据库 / Compose 日记和 Session 数据库
- **PgVector**：向量数据库，用于 RAG 检索
- **Spring AI ChatClient**：会话 Advisor、RAG 与标准工具调用
- **Spring AI RAG**：知识库检索增强生成
- **Spring AI Tool Calling**：工具调用能力
- **Spring AI MCP**：模型上下文协议支持

### AI 能力

- **大模型接入**：支持多种 AI 大模型（通义千问、GPT 等）
- **Prompt 工程**：优化的提示词设计
- **结构化输出**：使用 Entity 进行结构化数据提取
- **流式响应**：SSE 流式传输，提升用户体验
- **当前输入范围**：以文本对话为主；仓库未实现通用图片理解链路

### 工具与库

- **Kryo**：高性能序列化
- **Jsoup**：网页抓取
- **iText**：PDF 生成
- **Knife4j**：API 文档生成

### 前端技术

- **Vue 3**：前端框架
- **Vite**：构建工具
- **SSE**：服务器推送事件，实现流式响应

### 部署

- **Docker**：容器化部署
- **部署方式**：提供 Docker 与 Docker Compose 配置

## 📁 项目结构

```
RelaMind/
├── src/main/java/io/el12stu/RelaMind/
│   ├── app/                    # 核心应用逻辑
│   │   └── RelaMindApp.java    # 智能路由、RAG、工具调用
│   ├── agent/                  # AI 智能体
│   │   ├── Manus.java          # 自主规划智能体
│   │   └── ReActAgent.java     # ReAct 模式智能体
│   ├── advisor/                # Spring AI Advisor
│   │   ├── SensitiveWordAdvisor.java
│   │   └── ...
│   ├── chatmemory/             # 会话边界与 owner 命名空间
│   │   └── SessionChatContext.java
│   ├── rag/                    # RAG 相关
│   │   ├── RelaMindAppDocumentLoader.java
│   │   ├── QueryRewriter.java
│   │   └── ...
│   ├── service/                # 业务服务
│   │   ├── IntentDetectionService.java  # 意图识别
│   │   ├── DiaryService.java            # 日记存储服务
│   │   └── SensitiveWordService.java
│   ├── tools/                  # 工具定义
│   │   ├── WebSearchTool.java
│   │   ├── FileOperationTool.java
│   │   ├── PDFGenerationTool.java
│   │   └── ...
│   └── controller/             # API 接口
│       ├── AiController.java   # 智能对话接口
│       └── DiaryController.java # 日记记录接口
├── src/main/resources/
│   ├── application.yml         # 配置文件
│   └── document/               # 知识库文档
└── ai-agent-frontend/          # 前端项目
    └── src/
        ├── views/
        │   ├── Home.vue        # 主页（三个功能卡片）
        │   ├── RelaMind.vue    # 智能对话页面
        │   ├── Diary.vue       # 成长日记页面
        │   └── SuperAgent.vue  # 任务助手页面
        ├── components/
        │   └── ChatRoom.vue    # 聊天室组件
        └── api/
            └── index.js        # API 调用封装
```

## 当前状态与下一步

这个仓库把几个 AI 能力放在一个单用户原型里，还不具备多用户生产环境所需的认证边界。主聊天现在通过 POST JSON 和结构化 SSE 事件工作，浏览器断开时可以取消响应流。已完成的核心闭环包括关系型日记 CRUD、owner-scoped RAG 和有来源 ID 的周期回顾。当前本地意图路由已经可以接入 Ollama 小模型，但这仍是可选实验能力，默认配置不会依赖它。后续优先级如下：

1. 建立认证身份，并从服务端身份解析用户；Session 当前用配置的单用户 `RELAMIND_SESSION_OWNER_ID` 隔离会话命名空间，这不是认证或真实多用户隔离。
2. 为日记、Session 和向量索引实现真正的认证主体隔离，并对删除后的派生数据建立可重试对账。
3. 增加日记导出、保留期限和显式数据删除流程；评估目前启动时创建表的方式是否要迁移到版本化数据库迁移工具。
4. 用小型脱敏评测集验证意图路由、检索命中率和回答是否有日记证据；在此之前不宣称“准确率持续优化”。
5. 对网页抓取、下载、文件写入和 MCP 工具增加目标地址校验、超时/大小上限及按动作区分的审批；默认工具集合不包含终端执行。

当前 Session API 已接入主聊天路径，工具调用 Agent 也改为通过 Spring AI 的 `ChatModel` 和 `ToolCallingManager` 执行。离线测试覆盖 H2 日记 CRUD、RAG owner 过滤和回顾来源校验。DashScope 真实请求、PostgreSQL 部署行为和旧 Cassandra 数据导出后的导入尚未完成验证。

## 🚀 快速开始

### 环境要求

- JDK 21+
- Maven 3.9+（也可以直接使用仓库中的 `./mvnw`）
- Node.js 16+ 和 npm 7+
- 聊天模型 API Key；本地已验证的 DeepSeek 配置见[本地运行准备清单](docs/local-development-prerequisites.md)
- Ollama 0.40+ 和 `d1-omni:600m`（仅在启用本地意图分类时需要）
- PostgreSQL 仅用于 Compose 场景；本地开发默认使用持久化 H2

### 配置说明

1. 不要把真实密钥提交到仓库。推荐在本地 profile 或环境变量中配置聊天模型密钥。
2. 本地默认使用 H2；Compose 通过环境变量连接 PostgreSQL。
3. 默认向量存储是进程内可重建索引；PgVector 配置仍是可选项，不是当前日记 CRUD 的前置条件。

### 运行项目

#### 方式一：本地开发运行

```bash
# 后端（使用本地 DeepSeek profile；密钥从未跟踪的本地配置或环境变量读取）
JAVA_TOOL_OPTIONS='-Dhttp.nonProxyHosts=localhost|127.*|[::1] -Dhttps.nonProxyHosts=localhost|127.*|[::1] -DsocksNonProxyHosts=localhost|127.*|[::1]' \
SPRING_AI_MODEL_DECISION=ollama \
./mvnw spring-boot:run -Dspring-boot.run.profiles=deepseek

# 另开终端启动前端
cd ai-agent-frontend
npm ci
npm run dev
```

打开 `http://localhost:3000`。如果不需要本地意图分类，可以去掉 `SPRING_AI_MODEL_DECISION=ollama`；如果使用 Ollama，请先启动 Ollama 并确认 `ollama list` 中有 `d1-omni:600m`。

#### 方式二：Docker Compose 基线

仓库当前的 `docker-compose.yml` 可以编排 PostgreSQL、后端和前端，但使用的是预构建 GHCR 镜像，尚未包含 Ollama 服务、模型初始化和健康检查。它适合验证现有容器基线，不代表最终的一键发布方案。

**前置要求**：
- 安装 Docker 和 Docker Compose
- 配置 `DASHSCOPE_API_KEY`

```bash
cp env.example .env
docker compose up -d
docker compose ps
docker compose logs -f backend
```

访问应用：
- 前端：http://localhost
- 后端 API：http://localhost:8123/api
- Swagger 文档：http://localhost:8123/api/swagger-ui.html

详细的模型、代理、数据库和 Docker 约束见 [本地运行准备清单](docs/local-development-prerequisites.md) 与 [CONFIGURATION.md](CONFIGURATION.md)。

---

### 🛠️ 常用命令

```bash
# 启动服务
docker compose up -d

# 停止服务
docker compose down

# 停止并删除数据卷（⚠️ 会删除所有数据）
docker compose down -v

# 查看日志
docker compose logs -f backend

# 重启服务
docker compose restart backend

# 修改配置后重启
# 1. 修改 .env 文件
# 2. 重启服务
docker compose restart backend
```

---

### 📦 Docker 文件说明

- `Dockerfile`：后端应用镜像（多阶段构建，优化镜像大小）
- `ai-agent-frontend/Dockerfile`：前端应用镜像（Nginx 托管）
- `docker-compose.yml`：当前 Compose 基线，使用预构建后端和前端镜像，并编排 PostgreSQL
- `.dockerignore`：优化构建速度，排除不必要的文件

---

### ⚠️ 注意事项

1. **镜像地址**：`docker-compose.yml` 默认指向 `ghcr.io/${GITHUB_USER}/${GITHUB_REPO}`，需要先确认镜像已经发布且仓库名变量正确。
2. **端口占用**：确保端口 80、8123、5432 未被占用。
3. **数据持久化**：
   - 数据存储在 Docker volumes 中
   - 删除容器不会丢失数据
   - 使用 `docker-compose down -v` 会删除所有数据
4. **当前发布缺口**：Compose 尚未自动启动 Ollama，也没有模型卷、模型预热或认证层；这些属于下一阶段改造。

---

### 📚 更多文档

- [CONFIGURATION.md](CONFIGURATION.md) - 详细配置说明
- [docs/local-development-prerequisites.md](docs/local-development-prerequisites.md) - 本地运行、Ollama 和 Docker 约束
- [docs/product-architecture-roadmap.md](docs/product-architecture-roadmap.md) - 产品与架构路线

## 📝 使用示例

### 智能对话示例

**普通聊天**：
```
用户：今天心情不错
AI：太好了！能分享一下是什么让你心情这么好吗？要不要记录下来，这样以后可以回顾一下这些美好的时刻。
```

**历史记录查询（自动使用 RAG）**：
```
用户：我去年这个时候在做什么？
AI：系统在检测到明确的历史检索请求后才进入 RAG 路径；回答会受到当前向量索引配置和可用日记证据影响。
```

**工具调用（自动调用工具）**：
```
用户：帮我搜索一下今天的天气
AI：[自动调用搜索工具] 根据搜索结果，今天天气晴朗，温度...
```

### 成长日记示例

用户可以通过界面记录：
- 选择心情：😊 开心
- 添加标签：工作、思考
- 输入内容：今天完成了一个重要项目，感觉很有成就感...

保存后，记录会先写入 H2/PostgreSQL 中的规范日记表，再尽力更新可重建的向量索引。默认进程内向量索引重启后需要从规范数据重建；当前也没有认证用户之间的隔离保证。

### Manus 任务助手示例

**示例 1：生成学习建议文档**
```
用户：我想学习健身，给我一些建议，以txt文件格式返回。

Manus 执行流程：
━━━ 步骤 1 ━━━
💭 思考：用户希望学习健身并获得一些建议，最终以txt格式返回。需要先收集关于学习健身的有效建议，然后生成txt文件。
🔧 调用的工具：searchWeb

━━━ 步骤 2 ━━━
💭 思考：已获取搜索结果，需要抓取相关网页内容获取详细信息。
🔧 调用的工具：scrapeWebPage

━━━ 步骤 3 ━━━
💭 思考：已收集足够信息，现在需要整理并生成txt文件。
🔧 调用的工具：writeFile

━━━ 步骤 4 ━━━
💭 思考：文件已成功生成，任务完成。
✅ 任务完成，调用的工具：doTerminate

📁 生成的文件：
1. 健身建议.txt [点击下载]
```

**示例 2：生成 PDF 报告**
```
用户：帮我搜索今天的新闻，整理成PDF格式返回。

Manus 执行流程：
1. 搜索新闻 → 2. 抓取网页内容 → 3. 整理信息 → 4. 生成PDF → 5. 任务完成
📁 生成的文件：今日新闻.pdf [点击下载]
```

### 敏感词检测示例

```
用户输入：包含敏感词的内容
系统响应：[系统安全提示]：您的输入包含敏感内容，请求已被拦截。

特点：
- 零 API 调用：直接拦截，不消耗大模型资源
- 实时响应：毫秒级检测速度
- 安全可靠：保护系统免受不当内容影响
```

## 🎨 产品特色

1. **Spring AI 主线**：使用 ChatClient、Advisor、RAG 和 Tool Calling 组合应用能力
2. **可运行原型**：包含聊天、日记写入和 ReAct 工具调用的基础路径
3. **明确产品边界**：真实用户使用前，优先补齐认证主体隔离、派生索引对账和评测

## 🔄 功能流程

### 完整使用流程

1. **记录阶段**：用户在"成长日记"中记录感想和心情
2. **存储阶段**：日记写入关系型规范数据，并尽力更新可重建的向量索引
3. **对话阶段**：用户在"智能对话"中与 AI 交流
4. **检索阶段**：当用户询问历史时，系统自动通过 RAG 检索相关记录
5. **回顾阶段**：用户主动选择时间范围，查看确定性统计、带来源日记的 AI 观察和原始摘录

### 智能路由流程

```
用户输入
    ↓
意图识别（可选 DecisionModel）
    ↓
┌─────────┬──────────┬──────────┐
│普通聊天  │ RAG查询  │ 工具调用  │
└─────────┴──────────┴──────────┘
    ↓
智能回复
```

默认配置关闭本地分类器；启用 Ollama 后，只有置信度达到对应阈值才会进入 RAG 或工具调用，其他情况回到普通聊天。


## 🧪 测试

默认运行 `bash ./mvnw test` 执行不依赖真实模型、外部数据库或第三方 API 的测试；Session repository 使用测试内 H2。需要 DashScope、PostgreSQL 或联网搜索等外部服务的集成测试使用 `external` 标签，配置好相应环境后可运行 `bash ./mvnw -Pexternal-tests test`。旧 Cassandra 会话数据的导出边界见 [`docs/cassandra-session-migration.md`](docs/cassandra-session-migration.md)。


## 📄 许可证

本项目采用 [MIT License](LICENSE) 许可证。



---

**RelaMind** - 记录成长，理解自己，成为更好的你 ✨

