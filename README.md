# FitLife

大学生健身打卡与饮食记录管理系统

## 技术栈

- Java 27
- JavaFX 27（FXML + CSS）
- JDBC
- MySQL 8.x
- Maven

## 项目说明

FitLife 是一款面向大学生的健身和饮食记录管理系统。
包含首页仪表盘、饮食管理、运动管理、健身目标、数据统计、AI 分析建议、食物管理、个人中心八个页面，支持注册登录、运动/饮食记录、目标管理、统计分析与 AI 健康建议。
模块联动：体重在个人中心/统计页/目标页单点维护并同步，目标支持目标方向与目标体重（按资料用 Mifflin-St Jeor 公式计算并提示“还差多少”），首页与饮食页展示扣除运动消耗后的净热量，统计页可在体重 / 运动时长 / 摄入热量三种指标间切换，运动推荐按目标方向（减脂 / 维持 / 增肌）过滤模板。
AI 分析建议：把用户资料、健身目标、今日饮食/运动、净热量、本周运动与近 7 天体重整理成数据快照，调用用户自己配置的大模型生成综合评估 / 饮食优化 / 运动计划建议。
模型配置入口在「AI 分析建议 - 模型设置」或侧边栏「设置 - AI 模型设置」：填写 API 请求地址与 API Key，点击「检索可用模型」一键获取模型列表（也可手动输入模型名）并保存，配置按账号保存在 `ai_config` 表。
支持 OpenAI 兼容的云端接口（如 DeepSeek `https://api.deepseek.com/v1`、OpenAI `https://api.openai.com/v1`），也支持本机部署的模型端口（Ollama `http://localhost:11434/v1`、LM Studio `http://localhost:1234/v1`、vLLM `http://localhost:8000/v1`，本地模型 API Key 可留空）；程序会依次尝试 `/models`、`/v1/models`、Ollama 原生 `/api/tags` 检索模型，对话兼容 `/chat/completions`、`/v1/chat/completions` 与 `/api/chat`。API Key 仅保存在本机数据库 `ai_config.api_key` 中，请勿在公共电脑上保存私人 Key。
自定义头像：在「个人中心」点击头像或「更换头像」按钮选择本地图片（支持 PNG / JPG / JPEG / GIF / BMP，不超过 5 MB），程序会自动居中裁剪为正方形并缩放为 256×256 PNG，保存到本机 `~/.fitlife/avatars`，`user.avatar` 中记录 `custom:文件名`；右键头像可「恢复默认头像」。自定义头像同步显示在个人中心与首页顶栏，换头像时会自动清理旧文件。
食物管理与账号隔离：`food` 表通过 `user_id` 区分归属——`user_id` 为 NULL 的是系统内置食物（所有账号可见），非 NULL 的是用户自己添加的自定义食物，只有本人能在「食物管理」和「添加饮食记录」中看到，其他账号登录不会看到别人新增的食物；同名校验也只在当前账号可见范围内进行（不同账号可以各自添加同名自定义食物）。添加自定义食物时可选配图（PNG / JPG / JPEG / GIF / BMP，不超过 5 MB），程序会自动居中裁剪为 16:10 并缩放为 768×480 PNG，保存到本机 `~/.fitlife/foods`，`food.image_name` 中记录 `custom:文件名`；自定义食物卡片带「自定义」角标，卡片底部与右键菜单提供「编辑 / 更换图片 / 删除」（内置食物只读，不可修改或删除；已被饮食记录引用的自定义食物不可删除），自定义图片同样会显示在饮食记录缩略图中。
饮食记录编辑与删除：每条饮食记录行尾提供「编辑」「删除」按钮——编辑可修改食物、餐次、重量、日期与时间，保存时按新重量重新计算热量与三大营养素；删除前有确认提示；所有修改与删除均按 `user_id` 校验归属，只能操作自己的记录。

## 开发人员

- Developer A：Elaina-Cai
- Developer B：reking-yu

## 启动方式

1. 配置 JDK 27。
2. 配置 MySQL，执行 `sql/schema.sql` 与 `sql/seed.sql` 初始化表结构、食物数据与演示数据（`seed.sql` 会写入 MET 系数表 `exercise_met`、运动推荐模板表 `exercise_template`、食物图片/单位、用户头像，并只为演示账号 `testuser` 写入最近 30 天的体重、饮食、运动、目标记录，其他账号保持为空；重跑 `seed.sql` 只会重建 `testuser` 的最近 30 天演示记录，不会删除其他账号已有的数据，可重复执行）。
   旧库升级需补齐以下结构：
   - `user`：新增 `avatar` 列；`fitness_goal`：新增 `goal_name / start_date / end_date` 列，以及 `goal_type / target_weight` 列（目标方向与目标体重）；
   - `food`：新增 `image_name / unit` 列，以及 `user_id` 列（默认 NULL 表示系统内置食物，非空表示该账号自定义食物，并加外键 `fk_food_user` 与索引 `idx_food_user`）；`diet_record`：新增 `record_time` 列；
   - `exercise_record`：新增 `met / calories` 列；`exercise_template`：新增 `goal_mode` 列（模板适合的目标方向，默认 `通用`）；
   - 新建表 `body_metric`、`exercise_met`、`exercise_template`、`ai_config`（AI 模型配置，每个用户一条，建表语句见 `schema.sql`）。
3. 配置数据库连接信息（`src/main/resources/application.properties`）。
4. 使用 IDEA 打开 Maven 项目。
5. 运行 `FitLifeApplication`（或在命令行执行 `mvn javafx:run`）。
