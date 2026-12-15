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
包含首页仪表盘、饮食管理、运动管理、健身目标、数据统计、食物管理、个人中心七个页面，支持注册登录、运动/饮食记录、目标管理与统计分析。
模块联动：体重在个人中心/统计页/目标页单点维护并同步，目标支持目标方向与目标体重（按资料用 Mifflin-St Jeor 公式计算并提示“还差多少”），首页与饮食页展示扣除运动消耗后的净热量，统计页可在体重 / 运动时长 / 摄入热量三种指标间切换，运动推荐按目标方向（减脂 / 维持 / 增肌）过滤模板。

## 开发人员

- Developer A：Elaina-Cai
- Developer B：reking-yu

## 启动方式

1. 配置 JDK 27。
2. 配置 MySQL，执行 `sql/schema.sql` 与 `sql/seed.sql` 初始化表结构、食物数据与演示数据（`seed.sql` 会写入 MET 系数表 `exercise_met`、运动推荐模板表 `exercise_template`、食物图片/单位、用户头像，并只为演示账号 `testuser` 写入最近 30 天的体重、饮食、运动、目标记录，其他账号保持为空，可重复执行）。
   旧库升级需补齐以下结构：
   - `user`：新增 `avatar` 列；`fitness_goal`：新增 `goal_name / start_date / end_date` 列，以及 `goal_type / target_weight` 列（目标方向与目标体重）；
   - `food`：新增 `image_name / unit` 列；`diet_record`：新增 `record_time` 列；
   - `exercise_record`：新增 `met / calories` 列；`exercise_template`：新增 `goal_mode` 列（模板适合的目标方向，默认 `通用`）；
   - 新建表 `body_metric`、`exercise_met`、`exercise_template`（建表语句见 `schema.sql`）。
3. 配置数据库连接信息（`src/main/resources/application.properties`）。
4. 使用 IDEA 打开 Maven 项目。
5. 运行 `FitLifeApplication`（或在命令行执行 `mvn javafx:run`）。
