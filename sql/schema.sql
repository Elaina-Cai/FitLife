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
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
    ) ENGINE=InnoDB;

-- 食物表
CREATE TABLE IF NOT EXISTS food (
                                    id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                    food_name VARCHAR(100) NOT NULL,
    category VARCHAR(50),
    calories DECIMAL(10,2) NOT NULL DEFAULT 0,
    protein DECIMAL(10,2) NOT NULL DEFAULT 0,
    carbohydrate DECIMAL(10,2) NOT NULL DEFAULT 0,
    fat DECIMAL(10,2) NOT NULL DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
    ) ENGINE=InnoDB;

-- 运动记录表
CREATE TABLE IF NOT EXISTS exercise_record (
                                               id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                               user_id BIGINT NOT NULL,
                                               exercise_name VARCHAR(100) NOT NULL,
    exercise_type VARCHAR(50),
    duration INT NOT NULL,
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
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_diet_user
    FOREIGN KEY (user_id) REFERENCES user(id),

    CONSTRAINT fk_diet_food
    FOREIGN KEY (food_id) REFERENCES food(id),

    CONSTRAINT chk_food_weight
    CHECK (food_weight > 0),

    INDEX idx_diet_user_date(user_id, record_date)
    ) ENGINE=InnoDB;