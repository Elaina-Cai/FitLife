# FitLife

大学生健身打卡与饮食记录管理系统（JavaFX 桌面客户端 + JDK HttpServer 轻量服务端 + MySQL 数据库的三层 C/S 架构）

## 技术栈

- Java 27
- JavaFX 27.0.1（FXML + CSS）
- JDK 内置 `com.sun.net.httpserver.HttpServer`（服务端）与 `java.net.http.HttpClient`（客户端通信）
- JDBC（mysql-connector-j，仅服务端使用）
- MySQL 8.0+（本机开发环境 MySQL 9.6）
- Maven
- JUnit 5（`mvn test` 运行核心纯逻辑单元测试）

## 项目说明

FitLife 是一款面向大学生的健身和饮食记录管理系统，包含**首页仪表盘、饮食管理、运动管理、健身目标、数据统计、AI 分析建议、食物管理、个人中心**八个页面，以及登录/注册页；支持注册登录、运动/饮食记录、目标管理、统计分析与 AI 健康建议。

架构上采用**客户端 + 服务端 + 数据库**三层结构：业务校验、数据库访问、AI 模型调用、自定义图片存储全部集中在服务端，客户端只通过 HTTP 调用服务端接口，**不直连数据库**，因此只要服务端部署在能被访问到的机器上，其他网络下的客户端也能直接使用（登录页「服务器设置」填写服务端地址即可）。

### 主要功能

- **首页仪表盘**：今日摄入/目标、净摄入（扣除运动消耗）、今日运动、体重变化、本周运动达成、营养供能比饼图、本周运动柱状图；搜索框可带关键字跳转食物管理页；右上角铃铛根据真实数据生成提醒（今日饮食/运动/净摄入、本周小结、目标到期提示、最新体重）。
- **饮食管理**：按日期查看当日记录与营养汇总，记录按早餐/午餐/晚餐/加餐分组并显示每组小计热量；添加饮食时最近吃过的食物排在前面；每条记录行尾提供「编辑」「删除」，编辑可修改食物、餐次、重量、日期、时间并按新重量重算营养，删除前有确认；所有操作按 `user_id` 校验归属。
- **运动管理**：训练记录与运动推荐两个页签；推荐模板来自 `exercise_template` 表并按目标方向（减脂/维持/增肌）过滤，消耗按 MET × 体重 × 时长实时计算；记录运动可带入推荐项目的名称/类型/时长；每条运动记录行尾提供「编辑」「删除」，修改后按 MET 重新计算消耗；统计卡与周趋势图来自真实记录。
- **健身目标**：目标名称、周期、方向（减脂/维持/增肌）、目标体重、每周运动天数、每日运动时长、每日热量与三大营养素目标；支持按个人资料用 Mifflin-St Jeor 公式计算推荐目标，并提示“还差多少”。
- **数据统计**：体重 / 运动时长 / 摄入热量三种指标切换，时间轴与纵轴自适应；记录体重与体脂率并同步到 `body_metric` 与 `user.weight`。
- **AI 分析建议**：把用户资料、健身目标、今日饮食/运动、净热量、本周运动与近 7 天体重整理成数据快照，调用用户自己配置的大模型生成综合评估 / 饮食优化 / 运动计划建议。
  - 模型配置入口在「AI 分析建议 - 模型设置」或侧边栏「设置 - AI 模型设置」：填写 API 请求地址与 API Key，点击「检索可用模型」一键获取模型列表（也可手动输入模型名）并保存，配置按账号保存在 `ai_config` 表；模型请求由**服务端**发起（云端 API 直接可用；本机部署的 Ollama / LM Studio 地址需从服务端所在机器可访问，例如服务端与模型在同一台机器时填 `http://localhost:11434/v1`）。
  - 支持 OpenAI 兼容的云端接口（如 DeepSeek `https://api.deepseek.com/v1`、OpenAI `https://api.openai.com/v1`），也支持本机部署的模型端口（Ollama `http://localhost:11434/v1`、LM Studio `http://localhost:1234/v1`、vLLM `http://localhost:8000/v1`，本地模型 API Key 可留空）；程序会依次尝试 `/models`、`/v1/models`、Ollama 原生 `/api/tags` 检索模型，对话兼容 `/chat/completions`、`/v1/chat/completions` 与 `/api/chat`。
  - **流式输出**：服务端以 `stream=true` 请求模型，兼容 OpenAI SSE（`data: {...}` 逐段取 `choices[0].delta.content`）、Ollama NDJSON（`/api/chat` 逐行取 `message.content`），并兜底不支持流式、直接返回整段 JSON 的接口；服务端再通过 NDJSON（每行 `{"delta":"..."}`，结束 `{"done":true,"content":"..."}`）转发给客户端，结果区边生成边逐字追加并自动滚动到底部，结束后统一做 Markdown 清理。若模型接口对流式请求返回 400/404/405/422 或空内容，服务端会自动回退为普通非流式请求。
  - 对话超时 300 秒以适配本地大模型；模型回复展示前会做轻量 Markdown 清理（去掉 `#`、`**`、反引号等标记，列表转圆点）；每次成功生成的分析结果自动保存到 `ai_history` 表，可通过「历史记录」查看、载入到结果区或删除。
- **食物管理**：系统内置食物 + 当前账号自定义食物按 `user_id` 隔离（`user_id IS NULL` 为内置，所有账号可见；非空为个人自定义，仅本人可见）；支持忽略大小写的关键字搜索、按类别筛选、按热量/蛋白质排序；自定义食物卡片带「自定义」角标，可编辑、更换图片、删除（被饮食记录引用时提示引用条数，可选择连同相关饮食记录一并删除）；添加自定义食物时可选配图。
- **个人中心**：头像自定义（选择本地图片后上传到服务端裁剪为 256×256 PNG 保存到服务端 `~/.fitlife/avatars`，客户端下载到本机缓存 `~/.fitlife/avatars` 展示，右键可恢复默认头像）；编辑资料（昵称/身高/体重/体脂率/年龄/性别）；修改密码；**导出备份（JSON）与导入恢复**（备份当前账号的自定义食物、饮食记录、运动记录、体重记录与健身目标；导入时覆盖当前账号数据，不影响其他账号）；关于与退出登录。
- **账号与安全**：密码使用随机盐 + SHA-256 加盐哈希存储（格式 `盐$摘要`），兼容旧版无盐哈希并在登录成功后自动升级；登录后服务端签发随机 token，后续请求通过 `Authorization: Bearer <token>` 鉴权，用户身份一律以 token 为准；AI 的 API Key 使用 AES-256-GCM 加密后存入 `ai_config.api_key`，读取时自动解密并兼容升级旧版明文；客户端启动时检测服务端与数据库连通性并给出友好提示；服务端启动时清理未被数据库引用的自定义头像/食物图片文件。

## 系统架构

三层 C/S 架构：客户端（JavaFX）通过 HTTP/JSON 访问服务端（JDK HttpServer），服务端再通过 JDBC 访问 MySQL。

```
┌──────────────────────── 客户端（JavaFX 桌面端）────────────────────────┐
│ view/*.fxml + css/main.css      controller/*Controller（页面/对话框）     │
│ service/*Service（HTTP 客户端，保持原业务方法签名）  remote/ApiClient     │
│ remote/ServerConfig（服务端地址配置）   util/JsonUtil、MarkdownUtil        │
└───────────────────────────────┬────────────────────────────────────────┘
                                │ HTTP/JSON（Bearer token 鉴权，AI 分析为 NDJSON 流式）
┌───────────────────────────────▼────────────────────────────────────────┐
│                     服务端 FitLifeServer（JDK HttpServer）                │
│ server/ApiServer：路由分发、token 会话、参数解析、权限校验、错误映射        │
│ server/service/*Service：业务校验、营养/MET/目标计算、AI 调用、备份恢复    │
│ util/ApiJson、CryptoUtil、DBUtil                                        │
└───────────────────────────────┬────────────────────────────────────────┘
                                │ JDBC（PreparedStatement 参数化 SQL）
┌───────────────────────────────▼────────────────────────────────────────┐
│ dao/*DAO：按 user_id 做数据隔离，事务与引用统计                           │
└───────────────────────────────┬────────────────────────────────────────┘
                                │
                     MySQL 数据库 fitlife_db
```

代码包结构（`src/main/java/com/fitlife/`）：

- `entity`：与数据表对应的实体类（`User`、`Food`、`DietRecord`、`ExerciseRecord`、`ExerciseMet`、`ExerciseTemplate`、`FitnessGoal`、`BodyMetric`、`AiConfig`、`AiHistory`、`DailyNutritionSummary`），客户端与服务端共用
- `dao`：数据访问对象（仅服务端使用），统一 `throws SQLException`，内部使用 `conn / ps / rs` 与私有 `mapRow(ResultSet)`
- `server`：服务端入口 `FitLifeServer`、REST 接口分发 `ApiServer`、以及服务端业务层 `server/service/*Service`（`UserService`、`DietService`、`ExerciseService`、`ExerciseMetService`、`ExerciseTemplateService`、`FitnessGoalService`、`BodyMetricService`、`AiService`、`AiAnalysisService`、`AiConfigService`、`AiHistoryService`、`AvatarService`、`FoodImageService`、`BackupService`、`MaintenanceService`）
- `service`：客户端业务服务（HTTP 调用，方法签名与服务端一致，控制器无需感知通信细节）：`UserService`、`DietService`、`ExerciseService`、`ExerciseMetService`、`ExerciseTemplateService`、`FitnessGoalService`、`BodyMetricService`、`FoodService`、`AiService`、`AiAnalysisService`、`AiConfigService`、`AiHistoryService`、`AvatarService`、`FoodImageService`、`BackupService`、`EnergyCalculator`
- `remote`：`ServerConfig`（服务端地址解析与保存）、`ApiClient`（HTTP 请求、token、错误映射、图片上传下载、流式读取）
- `controller`：页面与对话框控制器；`UiUtil` 统一图片加载/圆角裁切/对话框样式/日期限制；`LoginController` 含登录页「服务器设置」对话框
- `util`：`DBUtil`（服务端数据库连接）、`JsonUtil`（自写 JSON 解析与序列化）、`ApiJson`（实体与 JSON 互转）、`CryptoUtil`（AES-GCM 加解密）、`MarkdownUtil`

### 服务端接口概览（均为 `/api/*`，除健康检查/注册/登录外均需登录 token）

| 模块 | 接口 |
| --- | --- |
| 基础 | `GET /api/health`、`POST /api/auth/register`、`POST /api/auth/login`、`POST /api/auth/logout` |
| 用户 | `GET/POST /api/user/profile`、`POST /api/user/nickname`、`POST /api/user/weight`、`POST /api/user/password` |
| 头像 | `POST /api/avatar?name=文件.png`、`DELETE /api/avatar`、`GET /api/avatar/{文件名}` |
| 食物 | `GET/POST /api/foods`、`GET /api/foods/lookup?name=`、`GET/PUT/DELETE /api/foods/{id}`、`GET /api/foods/{id}/references` |
| 食物图片 | `POST /api/food-images?name=文件.png`、`GET/DELETE /api/food-images/{文件名}` |
| 饮食 | `GET/POST/DELETE /api/diet/records`、`PUT/DELETE /api/diet/records/{id}`、`GET /api/diet/recent-foods`、`/summary`、`/calories`、`/weekly-days`、`/weekly-calories`、`/range` |
| 运动 | `GET/POST /api/exercise/records`、`PUT/DELETE /api/exercise/records/{id}`、`/daily-duration`、`/weekly-duration`、`/weekly-count`、`/weekly-change`、`/daily-calories`、`/streak`、`/current-weight`、`/duration-range`、`/met`、`/templates`、`/templates/image` |
| 目标 | `GET/POST /api/goal`、`GET /api/goal/weekly-reached`、`GET /api/goal/daily-reached` |
| 体重 | `GET/POST /api/metrics`、`GET /api/metrics/latest`、`GET /api/metrics/change` |
| AI | `GET/POST/DELETE /api/ai/config`、`POST /api/ai/models`、`GET /api/ai/summary`、`POST /api/ai/analyze`、`POST /api/ai/analyze/stream`、`GET /api/ai/history`、`DELETE /api/ai/history/{id}` |
| 备份 | `GET /api/backup/export`、`POST /api/backup/import` |

## 数据库设计

建表脚本见 `sql/schema.sql`，初始化数据见 `sql/seed.sql`。核心表与关系：

```mermaid
erDiagram
    USER ||--o{ FOOD : "自定义食物 user_id"
    USER ||--o{ DIET_RECORD : "记录饮食"
    USER ||--o{ EXERCISE_RECORD : "记录运动"
    USER ||--|| FITNESS_GOAL : "健身目标"
    USER ||--o{ BODY_METRIC : "体重/体脂"
    USER ||--o| AI_CONFIG : "模型配置"
    USER ||--o{ AI_HISTORY : "分析历史"
    FOOD ||--o{ DIET_RECORD : "food_id"
    FOOD }o--o| USER : "user_id NULL=内置"
```

| 表 | 说明 |
| --- | --- |
| `user` | 账号、加盐密码哈希、昵称、身高/体重/年龄/性别、头像（内置文件名或 `custom:文件名`） |
| `food` | 食物营养（每 100g/100ml）、图片、单位；`user_id` 为 NULL 是内置食物，非 NULL 是个人自定义食物 |
| `diet_record` | 饮食记录：食物、餐次、重量、热量/三大营养素快照、日期与时间 |
| `exercise_met` | 运动 MET 系数（Compendium of Physical Activities），按项目名或运动类型取默认值 |
| `exercise_template` | 运动推荐模板（名称/类型/时长/描述/图片/适用目标方向） |
| `exercise_record` | 运动记录：名称、类型、时长、MET 与消耗快照、日期、备注 |
| `fitness_goal` | 每个用户一条目标：名称、周期、方向、目标体重、每周运动天数、每日运动时长与营养目标 |
| `body_metric` | 每日体重与体脂率（`user_id + record_date` 唯一） |
| `ai_config` | 每个用户一条 AI 配置：`base_url`、加密后的 `api_key`、`model` |
| `ai_history` | AI 分析历史：类型、模型、回复内容、时间 |

## 核心流程示例

- **添加饮食并计算营养**：客户端 `POST /api/diet/records` → 服务端校验食物对当前账号可见 → `DietService.addDiet` 校验重量（0 < 重量 ≤ 5000g）、日期不晚于今天 → 按 `重量 / 100 × 每 100g 营养` 计算并写入 `diet_record` → 客户端刷新分组、小计与饼图。
- **记录/修改运动**：客户端提交名称、类型、时长、日期、备注 → 服务端校验时长（1–600 分钟）、日期不晚于今天、备注 ≤ 500 字 → `ExerciseMetService` 按名称/类型查 MET → `消耗 = MET × 3.5 × 体重 ÷ 200 × 时长` 作为快照写入 → 修改时重新计算。
- **AI 分析**：客户端 `POST /api/ai/analyze/stream` → 服务端读取当前账号 `ai_config`（自动解密 Key）→ 组装数据快照与系统/用户提示词 → 以流式请求模型（兼容 OpenAI SSE / Ollama NDJSON，失败回退非流式）→ 服务端逐行输出 `{"delta":"..."}` → 客户端后台线程读取并切回 FX 线程追加到结果区 → 结束后服务端保存 `ai_history`，客户端清理 Markdown 展示完整内容。
- **备份/恢复**：服务端导出当前账号的自定义食物、饮食（按食物名称）、运动、体重、目标为 JSON 返回客户端保存；导入时客户端上传 JSON，服务端校验文件标识后按外键顺序清空当前账号旧数据并逐条恢复。
- **自定义图片**：客户端选择图片并本地校验格式/大小后上传原始字节 → 服务端裁剪（头像 256×256、食物图 768×480 PNG）保存到服务端 `~/.fitlife/avatars` 或 `~/.fitlife/foods`，数据库记录 `custom:文件名` → 客户端按需下载到本机缓存目录展示；删除时同步清理服务端与本地缓存。

## 测试

- 运行单元测试（不依赖数据库、服务端与界面）：

```bash
mvn test
```

`surefire` 仅运行 `CoreUnitTest`（覆盖 JSON 解析、AES-GCM 加解密、Markdown 清理、接口地址规范化、营养计算等纯逻辑）。

- 端到端接口自测 `ServerApiTest`：在进程内启动服务端与模拟大模型服务，客户端全部 Service 走 HTTP，覆盖注册登录、资料、头像、食物与图片、饮食、运动、目标、体重、AI 配置/检索/流式分析/历史、备份恢复、账号隔离与未授权访问（共 101 项检查）：

```bash
mvn -q test-compile
java -cp "target/classes;target/test-classes;<mysql-connector-j.jar>" com.fitlife.ServerApiTest
```

- 服务端业务/DAO 自测类位于 `src/test/java/com/fitlife/`，使用 `main` 方法直接运行（需先启动 MySQL 并执行 `sql/schema.sql` 与 `sql/seed.sql`），例如：

```bash
mvn -q test-compile
java -cp "target/classes;target/test-classes;<mysql-connector-j.jar>" com.fitlife.DietEditTest
```

常见自测类：`AiServiceTest`（本地 HttpServer 模拟 OpenAI/Ollama 接口）、`AiStreamTest`（模拟 SSE 分片、Ollama NDJSON、非流式 JSON 兜底与 401 提示）、`AiIntegrationTest`、`AvatarServiceTest`、`FoodIsolationTest`、`DietEditTest`、`ExerciseServiceTest`、`FitnessGoalServiceTest`、`UserServiceTest`、`BodyMetricServiceTest`、`EnergyCalculatorTest`、`JsonUtilTest`。这些测试会使用本机数据库并在结束后清理自己创建的测试数据。

## 开发人员

- Developer A：Elaina-Cai（系统框架 + 运动模块）
- Developer B：reking-yu

## 演示账号

- 用户名：`testuser`，密码：`123456`（`seed.sql` 会确保该账号存在，并写入最近 30 天的演示饮食、运动、体重与目标数据；首次登录后密码哈希自动升级为加盐格式）

## 启动方式

### 1. 初始化数据库

1. 配置 JDK 27。
2. 配置 MySQL，执行 `sql/schema.sql` 与 `sql/seed.sql` 初始化表结构、食物数据与演示数据（`seed.sql` 会写入 MET 系数表 `exercise_met`、运动推荐模板表 `exercise_template`、食物图片/单位、演示账号 `testuser` 及其头像，并只为 `testuser` 写入最近 30 天的体重、饮食、运动、目标记录，其他账号保持为空；重跑 `seed.sql` 只会重建 `testuser` 的最近 30 天演示记录，不会删除其他账号已有的数据，可重复执行）。
   旧库升级需补齐以下结构：
   - `user`：新增 `avatar` 列；`fitness_goal`：新增 `goal_name / start_date / end_date` 列，以及 `goal_type / target_weight` 列（目标方向与目标体重）；
   - `food`：新增 `image_name / unit` 列，以及 `user_id` 列（默认 NULL 表示系统内置食物，非空表示该账号自定义食物，并加外键 `fk_food_user` 与索引 `idx_food_user`）；`diet_record`：新增 `record_time` 列；
   - `exercise_record`：新增 `met / calories` 列；`exercise_template`：新增 `goal_mode` 列（模板适合的目标方向，默认 `通用`）；
   - 新建表 `body_metric`、`exercise_met`、`exercise_template`、`ai_config`、`ai_history`（建表语句见 `schema.sql`）；`ai_config.api_key` 扩展为 `VARCHAR(512)` 以存放加密后的 Key；
   - `user.password_hash` 保持 `VARCHAR(255)` 即可（加盐哈希约 97 个字符），旧版无盐哈希无需手动迁移，登录成功后自动升级。
3. 配置 `src/main/resources/application.properties`：`db.*` 为服务端数据库连接；`server.port` 为服务端端口（默认 8080）；`server.url` 为客户端默认连接的服务端地址（默认 `http://localhost:8080`）。

### 2. 本地一键启动（推荐，只在自己电脑上用）

- 在 IDEA 右上角的运行配置里选择「**FitLife（一键启动）**」，点击运行即可：`com.fitlife.FitLifeLauncher` 会在同一个进程里先启动内嵌服务端，再打开客户端并自动连接本机服务端；关闭窗口后内嵌服务端自动停止。
- 内嵌服务端默认只监听 `127.0.0.1:8080`（端口取 `application.properties` 的 `server.port`，被其他程序占用时自动改用随机空闲端口；若该端口已有 FitLife 服务端在运行则直接复用），局域网其他机器无法访问，也不会弹出防火墙提示。
- 如果想让**同一局域网**的其他电脑访问你电脑上的服务端，改选运行配置「**FitLife（一键启动·局域网可访问）**」（等价于加 VM 参数 `-Dfitlife.server.host=0.0.0.0` 或环境变量 `FITLIFE_SERVER_HOST=0.0.0.0`）：服务端改为监听 `0.0.0.0`，控制台会打印本机局域网访问地址，防火墙放行 8080 后别人在「服务器设置」填 `http://<你的局域网IP>:8080` 即可。
- 跨网络让别人访问仍用内网穿透（frp/cpolar/Tailscale 等）把公网地址映射到本机 8080，或把服务端部署到公网云主机；具体见下方「分别启动服务端与客户端」。
- 命令行等价方式：`mvn javafx:run`（需局域网访问时加 `-Dfitlife.server.host=0.0.0.0`）。
- 运行配置已随项目共享在 `.idea/runConfigurations/`（`FitLife（一键启动）`、`FitLife（一键启动·局域网可访问）` 与 `FitLife 服务端`）；若 IDEA 运行列表里没出现，执行 File → Reload All from Disk 或重新打开项目即可。
- 一键启动模式下客户端强制连接本机内嵌服务端，登录页「服务器设置」中保存的地址不生效；需要连接其他服务器时请用下面的分别启动方式。
- 之后使用演示账号 `testuser / 123456` 登录即可。

### 3. 分别启动服务端与客户端（跨网络 / 多人使用）

**启动服务端：**

```bash
mvn -q compile
java -cp "target/classes;<mysql-connector-j.jar>" com.fitlife.server.FitLifeServer 8080
```

- 端口优先级：命令行参数 > 环境变量 `FITLIFE_SERVER_PORT` > 系统属性 `fitlife.server.port` > `application.properties` 的 `server.port` > 默认 `8080`。
- 启动后访问 `http://127.0.0.1:8080/api/health` 应返回 `{"app":"FitLife","version":1,"time":"...","ok":true}`。
- 服务端默认监听 `0.0.0.0`，同一局域网的其他电脑可直接访问 `http://<服务端IP>:8080`；跨网络使用需把服务端部署在有公网 IP 的服务器/云主机上，并在安全组或防火墙放行对应 TCP 端口（MySQL 只需服务端本机可访问，**无需对外开放 3306**）。
- 也可在 IDEA 中运行共享配置「FitLife 服务端」。

**启动客户端：**

- 使用 IDEA 运行 `com.fitlife.FitLifeApplication`。
- 客户端启动时会请求服务端 `/api/health`；连不上会弹窗提示，并在登录页底部显示当前服务器地址。
- 点击登录页底部「服务器：http://...（点击修改）」打开「服务器设置」，可填写服务端地址、点击「测试连接」确认服务端与数据库均可用后保存（保存到本机 `~/.fitlife/client.properties`，立即生效）。
- 之后使用演示账号 `testuser / 123456` 登录即可。

## 安全说明

- 密码：随机 16 字节盐 + SHA-256 加盐哈希；旧版无盐哈希登录成功后自动升级。
- 登录态：登录成功由服务端签发随机 token，客户端后续请求携带 `Authorization: Bearer <token>`；服务端所有业务接口都以 token 对应的账号为准，不信任客户端传入的 `userId`；退出登录会注销 token，服务端重启后 token 失效需重新登录。
- 数据库不暴露：只有服务端直连 MySQL，客户端无法直接访问数据库；接口层对食物修改/删除、自定义图片读取/删除额外校验归属，越权请求返回中文错误。
- API Key：AES-256-GCM 加密存储（密文前缀 `enc:v1:`），读取时自动解密；旧版明文读取后自动升级为密文；模型请求由服务端发起。
- 数据隔离：饮食、运动、体重、目标、AI 配置与历史、自定义食物均按 `user_id` 校验归属，DAO 的修改/删除语句均带 `user_id` 条件，防止越权操作他人数据。
- 文件安全：自定义头像/食物图片仅接受常见图片扩展名、校验文件内容与 5 MB 大小上限，文件名由程序生成且拒绝路径穿越；服务端启动时清理未被数据库引用的孤儿图片。
- 隐私提示：AI 分析会把页面左侧展示的「数据快照」发送给所配置的模型服务，请自行确认服务来源；程序不会把账号密码、API Key 或完整数据库信息发送给模型。
