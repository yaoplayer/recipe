CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    nickname VARCHAR(50) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS user_token (
    token VARCHAR(100) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS recipe (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    summary VARCHAR(500),
    cuisine VARCHAR(40),
    difficulty VARCHAR(20),
    prep_minutes INT NOT NULL DEFAULT 0,
    cook_minutes INT NOT NULL DEFAULT 0,
    servings INT NOT NULL DEFAULT 2,
    calories_per_serving INT,
    protein_per_serving DECIMAL(8,1),
    fat_per_serving DECIMAL(8,1),
    carbs_per_serving DECIMAL(8,1),
    tags VARCHAR(300),
    tips TEXT,
    source VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    ai_model VARCHAR(80),
    owner_id BIGINT NOT NULL,
    favorite_count INT NOT NULL DEFAULT 0,
    view_count INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS recipe_ingredient (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipe_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    amount DECIMAL(10,2),
    unit VARCHAR(20),
    note VARCHAR(160),
    sort_order INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS recipe_step (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipe_id BIGINT NOT NULL,
    step_no INT NOT NULL,
    action TEXT NOT NULL,
    duration_minutes INT,
    sort_order INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS favorite (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    recipe_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_favorite_user_recipe UNIQUE (user_id, recipe_id)
);

CREATE TABLE IF NOT EXISTS generation_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    request_json TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    recipe_id BIGINT,
    provider VARCHAR(40),
    model VARCHAR(80),
    prompt_version INT,
    attempts INT NOT NULL DEFAULT 0,
    latency_ms BIGINT NOT NULL DEFAULT 0,
    prompt_tokens INT,
    completion_tokens INT,
    error_message VARCHAR(600),
    raw_excerpt TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS prompt_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    system_prompt TEXT NOT NULL,
    user_prompt_template TEXT NOT NULL,
    temperature DECIMAL(4,2) NOT NULL DEFAULT 0.70,
    max_tokens INT NOT NULL DEFAULT 2200,
    is_active TINYINT NOT NULL DEFAULT 1,
    version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS recipe_revision (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_recipe_id BIGINT NOT NULL,
    new_recipe_id BIGINT,
    user_id BIGINT NOT NULL,
    instruction VARCHAR(300) NOT NULL,
    status VARCHAR(20) NOT NULL,
    provider VARCHAR(40),
    model VARCHAR(80),
    attempts INT NOT NULL DEFAULT 0,
    latency_ms BIGINT NOT NULL DEFAULT 0,
    prompt_tokens INT,
    completion_tokens INT,
    error_message VARCHAR(600),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS meal_plan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    start_date DATE NOT NULL,
    days INT NOT NULL,
    servings INT NOT NULL DEFAULT 2,
    target_calories INT,
    cuisine VARCHAR(30),
    dietary VARCHAR(300),
    avoid VARCHAR(300),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS meal_plan_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    day_no INT NOT NULL,
    meal_date DATE NOT NULL,
    meal_type VARCHAR(20) NOT NULL,
    recipe_id BIGINT NOT NULL,
    servings INT NOT NULL DEFAULT 2,
    sort_order INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_meal_plan_slot UNIQUE (plan_id, day_no, meal_type)
);

CREATE TABLE IF NOT EXISTS shopping_check (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    item_key VARCHAR(300) NOT NULL,
    checked TINYINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_shopping_check UNIQUE (plan_id, item_key)
);

-- 示例菜谱种子台账：记录哪些示例菜谱已经写入过，旧库升级时只补新增的示例，不重复插入，
-- 也不会在用户删除某道示例菜谱后每次重启又把它加回来。
CREATE TABLE IF NOT EXISTS seed_recipe (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    seed_title VARCHAR(80) NOT NULL,
    recipe_id BIGINT,
    seeded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_seed_recipe_title UNIQUE (seed_title)
);

-- 用户饮食偏好档案：记住最近一次写菜谱时使用的口味、份数、限制与忌口，下次自动带入。
CREATE TABLE IF NOT EXISTS user_preference (
    user_id BIGINT PRIMARY KEY,
    cuisine VARCHAR(30),
    taste VARCHAR(30),
    difficulty VARCHAR(20),
    meal_type VARCHAR(20),
    servings INT,
    max_calories INT,
    max_minutes INT,
    dietary VARCHAR(300),
    avoid VARCHAR(300),
    extra VARCHAR(300),
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 社区：菜谱点赞、评论与用户关注。
CREATE TABLE IF NOT EXISTS recipe_like (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    recipe_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_recipe_like UNIQUE (user_id, recipe_id)
);

CREATE TABLE IF NOT EXISTS recipe_comment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipe_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    content VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_follow (
    follower_id BIGINT NOT NULL,
    followee_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (follower_id, followee_id)
);

-- 模型评测：保存 Mock 与真实模型对比实验结果。
CREATE TABLE IF NOT EXISTS eval_run (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    provider VARCHAR(20) NOT NULL,
    model VARCHAR(80),
    result_json LONGTEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
