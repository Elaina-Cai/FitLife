CREATE DATABASE IF NOT EXISTS fitlife_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE fitlife_db;

-- 用户表
CREATE TABLE IF NOT EXISTS user (
                                    id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    nickname VARCHAR(50),
    height DECIMAL(5,1) DEFAULT NULL,
    weight DECIMAL(5,2) DEFAULT NULL,
    age INT DEFAULT NULL,
    gender VARCHAR(10) DEFAULT NULL,
    avatar VARCHAR(100) DEFAULT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
    ) ENGINE=InnoDB;

-- 食物表：user_id 为 NULL 表示系统内置食物（所有账号可见），
-- 非 NULL 表示该账号自己添加的食物（仅本人可见，实现按账号隔离）
CREATE TABLE IF NOT EXISTS food (
                                    id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                    food_name VARCHAR(100) NOT NULL,
    category VARCHAR(50),
    calories DECIMAL(10,2) NOT NULL DEFAULT 0,
    protein DECIMAL(10,2) NOT NULL DEFAULT 0,
    carbohydrate DECIMAL(10,2) NOT NULL DEFAULT 0,
    fat DECIMAL(10,2) NOT NULL DEFAULT 0,
    image_name VARCHAR(100) DEFAULT NULL,
    unit VARCHAR(20) NOT NULL DEFAULT '100g',
    user_id BIGINT DEFAULT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_food_user
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,

    INDEX idx_food_user(user_id)
    ) ENGINE=InnoDB;

-- 运动 MET 系数表（来源：Compendium of Physical Activities）
-- name 既可以是具体项目（如 慢跑），也可以是运动类型的默认值（如 有氧）
CREATE TABLE IF NOT EXISTS exercise_met (
                                              id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                              name VARCHAR(50) NOT NULL UNIQUE,
    category VARCHAR(50) NOT NULL,
    met DECIMAL(4,1) NOT NULL,
    CONSTRAINT chk_met_positive CHECK (met > 0)
    ) ENGINE=InnoDB;

-- 运动推荐模板表（推荐页内容入库，消耗按 MET × 体重 × 时长实时计算）
CREATE TABLE IF NOT EXISTS exercise_template (
                                                 id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                                 name VARCHAR(50) NOT NULL UNIQUE,
    category VARCHAR(50) NOT NULL,
    duration INT NOT NULL,
    description VARCHAR(100),
    image_name VARCHAR(100) DEFAULT NULL,
    goal_mode VARCHAR(10) NOT NULL DEFAULT '通用',
    sort_order INT NOT NULL DEFAULT 0,
    CONSTRAINT chk_template_duration CHECK (duration > 0)
    ) ENGINE=InnoDB;

-- 运动记录表
CREATE TABLE IF NOT EXISTS exercise_record (
                                               id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                               user_id BIGINT NOT NULL,
                                               exercise_name VARCHAR(100) NOT NULL,
    exercise_type VARCHAR(50),
    duration INT NOT NULL,
    met DECIMAL(4,1) DEFAULT NULL,
    calories DECIMAL(7,1) DEFAULT NULL,
    exercise_date DATE NOT NULL,
    remark VARCHAR(500),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_exercise_user
    FOREIGN KEY (user_id) REFERENCES user(id),

    CONSTRAINT chk_exercise_duration
    CHECK (duration > 0),

    INDEX idx_exercise_user_date(user_id, exercise_date)
    ) ENGINE=InnoDB;

-- 饮食记录表
CREATE TABLE IF NOT EXISTS diet_record (
                                           id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                           user_id BIGINT NOT NULL,
                                           food_id BIGINT NOT NULL,
                                           meal_type VARCHAR(20),
    food_weight DECIMAL(10,2) NOT NULL,
    calories DECIMAL(10,2) NOT NULL,
    protein DECIMAL(10,2) NOT NULL,
    carbohydrate DECIMAL(10,2) NOT NULL,
    fat DECIMAL(10,2) NOT NULL,
    record_date DATE NOT NULL,
    record_time TIME DEFAULT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_diet_user
    FOREIGN KEY (user_id) REFERENCES user(id),

    CONSTRAINT fk_diet_food
    FOREIGN KEY (food_id) REFERENCES food(id),

    CONSTRAINT chk_food_weight
    CHECK (food_weight > 0),

    INDEX idx_diet_user_date(user_id, record_date)
    ) ENGINE=InnoDB;

-- 健身目标表
CREATE TABLE IF NOT EXISTS fitness_goal (
                                           id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                           user_id BIGINT NOT NULL UNIQUE,
                                           goal_name VARCHAR(50) DEFAULT '减脂塑形',
    start_date DATE DEFAULT NULL,
    end_date DATE DEFAULT NULL,
    goal_type VARCHAR(10) DEFAULT NULL,
    target_weight DECIMAL(5,2) DEFAULT NULL,
    weekly_exercise_days INT NOT NULL DEFAULT 3,
    daily_exercise_minutes INT NOT NULL DEFAULT 30,
    daily_calories_goal DECIMAL(10,2) NOT NULL DEFAULT 0,
    daily_protein_goal DECIMAL(10,2) NOT NULL DEFAULT 0,
    daily_carbohydrate_goal DECIMAL(10,2) NOT NULL DEFAULT 0,
    daily_fat_goal DECIMAL(10,2) NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_goal_user
    FOREIGN KEY (user_id) REFERENCES user(id),

    CONSTRAINT chk_goal_weekly_days
    CHECK (weekly_exercise_days BETWEEN 1 AND 7),

    CONSTRAINT chk_goal_daily_minutes
    CHECK (daily_exercise_minutes > 0)
    ) ENGINE=InnoDB;

-- 身体指标表（每日体重 / 体脂率，用于首页体重与统计、目标趋势图）
CREATE TABLE IF NOT EXISTS body_metric (
                                           id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                           user_id BIGINT NOT NULL,
                                           record_date DATE NOT NULL,
                                           weight DECIMAL(5,2) DEFAULT NULL,
    body_fat DECIMAL(4,1) DEFAULT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_metric_user
    FOREIGN KEY (user_id) REFERENCES user(id),

    CONSTRAINT uq_metric_user_date
    UNIQUE (user_id, record_date)
    ) ENGINE=InnoDB;

-- AI 模型配置表（每个用户一份，支持 OpenAI 兼容接口与本地部署模型端口）
CREATE TABLE IF NOT EXISTS ai_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL UNIQUE,
    base_url VARCHAR(255) NOT NULL,
    api_key VARCHAR(512) DEFAULT NULL,
    model VARCHAR(100) DEFAULT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_ai_config_user
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE
    ) ENGINE=InnoDB;

-- AI 分析历史表（保存每次成功生成的分析结果，支持回看与删除）
CREATE TABLE IF NOT EXISTS ai_history (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    analysis_type VARCHAR(20) NOT NULL,
    model VARCHAR(100) DEFAULT NULL,
    content TEXT NOT NULL,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ai_history_user
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,

    INDEX idx_ai_history_user(user_id, create_time)
    ) ENGINE=InnoDB;