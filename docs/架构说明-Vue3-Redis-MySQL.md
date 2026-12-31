# 拾味 · Vue 3 + Redis + MySQL 接入说明

> 对应版本：第七版（2026-12-31）。本文说明接入后的前后端职责、核心数据表、主要 API、Redis 缓存用途与失效策略、新增/修改的配置与模块，以及原架构的兼容冲突与最小调整范围。

## 1. 总体架构与职责划分

```text
浏览器
  │  Vue 3 SPA（frontend/ → Vite 构建 → src/main/resources/static）
  │  Vue Router（hash 路由）· 组件化页面 · 复用 api.js / i18n.js / 主题 CSS
  ▼  HTTP /api/**（同源，JSON，Bearer Token）
Spring Boot 3（Controller → Service → Mapper）
  ├─ AuthInterceptor → SessionStore ──► Redis（会话缓存） ──► MySQL user_token（持久化兜底）
  ├─ 业务 Service ──► CacheService ──► Redis（详情/统计/提示词缓存）
  ├─ 规则与算法（生成流水线、营养核算、餐单编排、冰箱匹配、过敏原）—— 纯 Java 本地执行
  └─ MyBatis ──► MySQL 8（业务数据唯一持久化来源）
```

### 前后端职责

| 层 | 职责 | 明确不做的事 |
| --- | --- | --- |
| Vue 3 前端 | 页面渲染与交互（登录注册、工作台、写菜谱、菜谱库/详情、改写、烹饪模式、餐单、购物清单、冰箱匹配、社区、个人主页、记录、写作设置、模型评测、中英文切换、明暗主题）；请求封装与 401 失效处理；本地保存 token、主题、语言 | 不计算营养/餐单/匹配结果，不做权限判断（仅隐藏入口），不直连数据库 |
| Spring Boot 后端 | REST API、鉴权与角色隔离、业务规则与算法、提示词与 LLM 调用、事务与数据一致性、缓存读写与失效、统一异常响应 | 不渲染页面（只托管 Vue 构建产物），不依赖前端状态 |
| MySQL 8 | 所有业务数据的持久化：用户/令牌、菜谱/食材/步骤、收藏/点赞/评论/关注、改写记录、生成记录、提示词版本、餐单/购物车勾选、偏好、评测报告 | 不承担缓存（无 Redis 数据表） |
| Redis | 登录会话缓存、菜谱详情缓存、工作台统计缓存、生效提示词缓存；短 TTL、可随时清空 | 不作为唯一数据源：任何 key 丢失都能从 MySQL 重建 |

## 2. 核心数据表（MySQL，`schema.sql` 幂等建表）

| 表 | 作用 | 关键字段/约束 |
| --- | --- | --- |
| `sys_user` | 用户与角色 | `username` 唯一；`password_hash`（PBKDF2）；`role` = USER/ADMIN |
| `user_token` | 登录令牌持久化（Redis 会话的事实来源） | `token` 主键存 SHA-256 摘要；`expires_at`；`user_id` |
| `recipe` | 菜谱主表 | 标题、简介、菜系、难度、时长、份量、热量/三大营养素、标签、小贴士、`source`（AI/SEED/MANUAL）、`owner_id`、收藏数/浏览数、状态 |
| `recipe_ingredient` | 菜谱食材 | `recipe_id`、名称、用量、单位、备注、排序 |
| `recipe_step` | 烹饪步骤 | `recipe_id`、`step_no`、动作、时长 |
| `favorite` | 收藏 | `(user_id, recipe_id)` 唯一 |
| `recipe_like` | 点赞 | `(user_id, recipe_id)` 唯一 |
| `recipe_comment` | 评论 | `recipe_id`、`user_id`、`content`（≤500） |
| `user_follow` | 关注关系 | 主键 `(follower_id, followee_id)` |
| `recipe_revision` | 菜谱改写记录与版本链 | `source_recipe_id`、`new_recipe_id`、指令、状态、模型、Token、耗时、尝试次数 |
| `generation_record` | 写菜谱记录（成功/失败、校验原因、Token、耗时） | `user_id`、`status`、`recipe_id`（可空）、请求 JSON |
| `prompt_template` | 提示词模板及版本 | `system_prompt`、`user_prompt_template`、`temperature`、`max_tokens`、`version`、`is_active` |
| `meal_plan` / `meal_plan_item` | 一周餐单与每日餐次 | 天数、人数、目标热量、限制、忌口；`(plan_id, day_no, meal_type)` 唯一 |
| `shopping_check` | 购物清单勾选状态 | `(plan_id, item_key)` 唯一 |
| `seed_recipe` | 示例菜谱种子台账 | `seed_title` 唯一，旧库增量补种、不重复 |
| `user_preference` | 饮食偏好档案 | `user_id` 主键 |
| `eval_run` | 模型评测报告 | `provider`（mock/real）、`model`、`result_json`（LONGTEXT） |

> 说明：MySQL 没有新增"缓存表"；Redis 仅保存派生数据。

## 3. 主要 API（REST，统一 `{code,message,data}`；除登录注册健康检查外均需 `Authorization: Bearer <token>`）

| 模块 | 方法与路径 | 说明 |
| --- | --- | --- |
| 认证 | `POST /api/auth/register`、`POST /api/auth/login`、`POST /api/auth/logout`、`GET /api/auth/me` | 登录/注册签发 token（写 `user_token` + Redis 会话）；退出同时删库与 Redis |
| 健康检查 | `GET /api/health` | 返回 `database`、`cacheProvider/ cacheAvailable / cacheDegraded / cacheHits / cacheMisses`、LLM 模式 |
| 菜谱 | `GET /api/recipes`（分页/关键词/菜系/难度/标签/收藏/我的/排序）、`GET /api/recipes/{id}`、`POST /api/recipes`、`PUT /api/recipes/{id}`、`DELETE /api/recipes/{id}`、`POST /api/recipes/{id}/favorite`、`POST /api/recipes/{id}/like`、`GET /api/recipes/{id}/export` | 详情读缓存；写操作递增菜谱版本号 |
| 菜谱扩展 | `GET /api/recipes/{id}/versions`、`GET /api/recipes/{id}/origin`、`GET /api/recipes/{id}/similar?limit=4`、`POST /api/recipes/{id}/revise` | 版本链、改写来源、相似推荐（0 Token）、改写生成新菜谱 |
| 写菜谱 | `POST /api/generations`、`GET /api/generations?page=&size=` | 生成流水线（校验/重试/入库）；请求含 `lang` 控制英文输出 |
| 提示词（管理员） | `GET /api/admin/prompt`、`PUT /api/admin/prompt`、`POST /api/admin/prompt/reset` | 更新/恢复默认后清除 `prompt:active` 缓存 |
| 模型评测（管理员） | `GET /api/admin/eval/latest`、`POST /api/admin/eval/run?provider=mock|real` | 固定 10 条任务对比 Mock 与真实模型，结果写 `eval_run` |
| 餐单 | `GET/POST /api/meal-plans`、`GET/DELETE /api/meal-plans/{id}`、`POST /api/meal-plans/{id}/replace-meal`、`GET /api/meal-plans/{id}/shopping-list`、`POST /api/meal-plans/{id}/shopping-list/check` | 本地算法编排、单餐替换、购物清单合并与勾选 |
| 冰箱匹配 | `POST /api/recommendations/by-ingredients` | 按主料覆盖率与限制过滤推荐 |
| 社区 | `GET /api/recipes/{id}/comments`、`POST /api/recipes/{id}/comments`、`DELETE /api/comments/{id}`、`POST /api/users/{id}/follow`、`GET /api/users/{id}/profile`、`GET /api/community/feed` | 评论/关注/个人主页/动态 |
| 偏好与统计 | `GET/PUT /api/preferences`、`GET /api/stats/overview` | 偏好档案；工作台统计（读缓存，写操作版本失效） |

API 路径与请求/响应结构保持不变，Vue 前端通过 `frontend/src/lib/api.js` 调用。

## 4. Redis 缓存用途、Key 设计与失效策略

统一前缀 `shiwu:`（`app.cache.key-prefix`），值用 JSON（`StringRedisTemplate` + Jackson）。所有缓存操作经 `CacheService`，捕获连接异常并自动降级，不阻断业务。

| Key | 用途 | TTL | 读写路径 | 失效策略 |
| --- | --- | --- | --- | --- |
| `auth:session:{tokenHash}` | 登录会话：`userId:expiresEpochMs` | 与 token 剩余有效期一致（默认 7 天，上限 `session-ttl-seconds`） | `AuthInterceptor` 每请求 `SessionStore.resolve`：先读 Redis，未命中查 `user_token` 并回填；登录/注册写入 | 退出登录 `DEL`；过期 token 删除并 `DEL`；Redis 清空后自动回源 MySQL |
| `recipe:detail:{id}:v{ver}:u{userId}` | 菜谱详情（食材、步骤、营养核算、过敏原、点赞/收藏状态等） | 180 秒（`detail-ttl-seconds`） | `RecipeService.detail` 读缓存；未命中查库、浏览数 +1 后写入 | 编辑/删除/收藏/点赞/评论时 `INCR recipe:ver:{id}`，key 中的 `v{ver}` 变化使旧缓存立即失效；旧 key 由 TTL 自然淘汰（不 SCAN） |
| `stats:overview:v{ver}:{userId}:{admin}` | 工作台聚合统计（计数、近 7 天趋势、菜系分布、最近上新） | 60 秒（`stats-ttl-seconds`） | `StatsService.overview` 读缓存；未命中聚合后写入 | 菜谱增删改、收藏、生成记录写入、用户注册时 `INCR stats:ver` |
| `prompt:active` | 当前生效的提示词模板（每次生成都会读） | 600 秒（`prompt-ttl-seconds`） | `PromptService.getActiveEntity` 读缓存；未命中查 `prompt_template`（无则建默认）并写入 | 管理员保存或恢复默认时主动 `DEL` |
| `recipe:ver:{id}` / `stats:ver` | 版本号计数器（无 TTL） | 永久 | `INCR` / `GET` | 仅递增；Redis 重启后归零，与旧缓存 key 一起丢失，无脏读 |

设计要点：

- **版本号失效代替删除集合**：避免维护 key 集合、避免 `SCAN/KEYS`；旧 key 不可达并由 TTL 回收。
- **Redis 是加速层**：MySQL 是唯一事实来源；关闭缓存（`CACHE_ENABLED=false`）或 Redis 宕机时直接读库，结果一致。
- **口径说明**：详情缓存命中期间不重复累加浏览数（同 viewer 的浏览计数在 TTL 内合并）；TTL 180 秒，属可接受的近似统计。
- **降级**：`CacheService` 首次连接失败记录一条 WARN 并置 `degraded=true`，后续直接跳过 Redis；`/api/health` 给出 `cacheAvailable`、`cacheDegraded` 便于演示与排查。

## 5. 新增/修改的依赖、配置与模块

### 5.1 依赖

| 位置 | 变更 |
| --- | --- |
| `pom.xml` | 新增 `org.springframework.boot:spring-boot-starter-data-redis`（携带 Lettuce 6.6、Spring Data Redis 3.5）；MySQL 驱动 `mysql-connector-j` 与 H2 原有保留 |
| `frontend/package.json` | 新增 `vue ^3.5`、`vue-router ^4.5`；开发依赖 `vite ^6`、`@vitejs/plugin-vue ^5` |

### 5.2 配置文件

| 文件 | 变更 |
| --- | --- |
| `src/main/resources/application.yml` | 新增 `spring.profiles.default=${APP_PROFILE:local}`、`spring.data.redis.*`、`app.cache.*`；数据源配置移入 profile 文件 |
| `application-local.yml`（新增） | 默认开发 profile：MySQL `127.0.0.1:3307/recipe_ai`（root 空密码、Hikari 连接池）、`schema.sql` 初始化 |
| `application-mysql.yml`（修改） | 标准 MySQL 3306（`MYSQL_*` 环境变量覆盖）、Hikari、`schema.sql` 初始化、`rewriteBatchedStatements` |
| `application-h2.yml`（新增） | 零依赖 H2 文件库回退 profile（`APP_PROFILE=h2`） |
| `application-test.yml`（修改） | 增加 `app.cache.enabled=false`，测试继续使用 H2 内存库、不依赖 Redis |
| `schema.sql`（修改） | `eval_run.result_json` 由 H2 的 `CLOB` 改为 MySQL/H2 通用的 `LONGTEXT` |
| `frontend/vite.config.js`、`frontend/index.html`（新增） | 构建输出到 `src/main/resources/static`；开发服务器 5173 代理 `/api` 到 8080 |
| `frontend/public/css/*.css` | 复用原五份样式（app/refresh/premium/theme/layout），书卷风与深浅主题保持 |
| `scripts/start-infra.cmd`、`scripts/stop-infra.cmd`（新增） | 启停项目专用 MySQL(3307) 与 Redis(6379) |

### 5.3 后端新增/修改模块

| 类型 | 文件 | 说明 |
| --- | --- | --- |
| 新增 | `config/CacheProperties.java` | `app.cache` 属性（开关、前缀、各 TTL） |
| 新增 | `service/CacheService.java` | Redis 读写、JSON 序列化、版本号 `bump/version`、健康检查、异常降级与命中统计 |
| 新增 | `service/SessionStore.java` | 会话 `resolve/cacheSession/delete`，Redis + `user_token` 双层 |
| 修改 | `config/AuthInterceptor.java` | 改为通过 `SessionStore` 校验会话 |
| 修改 | `service/AuthService.java` | 签发 token 后写会话缓存；退出删除会话；注册递增统计版本 |
| 修改 | `service/RecipeService.java` | 详情缓存读/写；更新、删除、收藏、点赞后失效相关缓存 |
| 修改 | `service/SocialService.java` | 评论新增/删除后递增菜谱版本 |
| 修改 | `service/GenerationService.java` | 生成记录写入后递增统计版本 |
| 修改 | `service/StatsService.java` | 工作台统计缓存 |
| 修改 | `service/PromptService.java` | 生效提示词缓存与主动失效 |
| 修改 | `controller/HealthController.java` | 返回数据库类型、缓存开关/可用/降级/命中数 |

### 5.4 前端新增/修改模块

| 类型 | 文件 | 说明 |
| --- | --- | --- |
| 新工程 | `frontend/`（Vite + Vue 3） | `package.json`、`vite.config.js`、`index.html`、`src/main.js`、`src/App.vue`、`src/router.js` |
| 组件 | `src/components/`：`AuthView.vue`、`AppShell.vue`、`RecipeCard.vue`、`Pagination.vue`、`CookOverlay.vue`、`PrefToggles.vue`、`Icon.vue` | 登录注册、侧栏外壳、菜谱卡片、分页、烹饪模式、主题/语言开关、SVG 图标 |
| 页面 | `src/views/`：`Dashboard`、`Generate`、`Recipes`、`Detail`、`Editor`、`Plans`、`PlanDetail`、`Pantry`、`History`、`Prompt`、`Eval`、`Community`、`Profile`、`NotFound`（均 `.vue`） | 覆盖原全部页面与交互（13 个页面） |
| 复用库 | `src/lib/api.js`、`ui.js`、`i18n.js`、`content-en.js`、`prefs.js` | 请求封装、图标/格式化/Toast/确认框、DOM 词典中英文切换、主题持久化；新增 `store.js` 管理登录态与启动流程 |
| 构建产物 | `src/main/resources/static/` | `index.html` + `assets/index-*.js` + `css/*.css`（由 `npm run build` 生成，随 jar 发布） |
| 备份 | `legacy-frontend/` | 原原生 JS SPA 完整备份，不参与构建与打包 |

## 6. 兼容冲突与最小调整范围

| 冲突点 | 原因 | 最小调整 |
| --- | --- | --- |
| 原前端为无构建的原生 ES Modules SPA | Vue 3 需要单文件组件与构建链；直接替换会影响所有页面 | 新建 `frontend/` 独立工程，保持 `/api/**`、hash 路由（`#/recipes/1`）与全部 CSS 类名不变；只重写视图层为 `.vue` 组件；原前端移至 `legacy-frontend/` 备查；Vite 产物直接覆盖 `static/`，Spring Boot 无需改动映射 |
| 原默认数据源为 H2、`application.yml` 内含数据源 | 切换 MySQL 需要 profile 化，且测试必须继续用 H2 | 把数据源移入 `application-local.yml`（MySQL 3307 默认）、`application-mysql.yml`（3306 标准）、`application-h2.yml`（回退）；`application-test.yml` 保持 H2 内存库；测试不依赖 MySQL/Redis |
| `schema.sql` 使用 H2 的 `CLOB` | MySQL 8 不支持 `CLOB` 类型，启动建表会报错 | 仅把 `eval_run.result_json` 改为 `LONGTEXT`（H2 MySQL 模式兼容）；其余 DDL 原本通用；不新增/改名表，旧数据无需迁移 |
| 本机 3306 已被现有 MySQL 占用且密码未知 | 直接改用户已有库有数据风险 | 默认 `local` profile 使用独立实例（端口 3307、数据目录 `D:\java_program\mysql-local\data`），完全不影响已有 3306；要连自己的库用 `APP_PROFILE=mysql` + `MYSQL_*` 环境变量 |
| 原接口逐请求查 `user_token` 与 `sys_user` | 引入 Redis 后需保证会话在缓存失效时不丢 | 保留 `user_token` 表为事实来源；`SessionStore` 未命中回源并回填；退出同时删两处；测试环境关闭缓存仍走原逻辑 |
| 写操作与缓存一致性 | 收藏/点赞/评论/编辑/删除都会影响详情与统计 | 用版本号计数器（`recipe:ver:{id}`、`stats:ver`）递增失效，避免维护 key 集合与 `SCAN`；提示词用主动 `DEL` |
| Redis 不可用（未安装/未启动/测试） | 不能让缓存成为单点故障 | `CacheService` 全方法捕获异常并降级直读 MySQL；`app.cache.enabled=false` 时完全不触达 Redis；新增 2 个单元测试验证降级 |
| 中英文切换原为 DOM 词典遍历 | 迁移到 Vue 后重写词典成本高、易漏 | 复用原 `i18n.js`（MutationObserver + 词典/规则 + `content-en.js`）与 `prefs.js`，Vue 模板继续写中文原文，由观察器统一翻译；避免改动 1200+ 行词典与 580 条内容翻译 |
| 原视图持有模块级状态（如写菜谱草稿） | Vue 组件卸载会丢失局部状态 | 把草稿与偏好加载标记放在 `Generate.vue` 模块级；面包屑/查询参数沿用 hash query |
| 现有测试与打包 | 引入 Redis 依赖后需保持 `mvn test` 离线可跑 | 测试 profile 设置 `app.cache.enabled=false`；Redis 相关行为由 `CacheServiceTest`（Mockito）覆盖；`mvn clean package` 仍产出单一可执行 jar |
| 旧数据（H2 `data/recipeai.mv.db`） | 切到 MySQL 后旧 H2 数据不会自动迁移 | 业务数据以 MySQL 重新播种（2 个演示账号 + 39 道示例菜谱）；如需保留旧 H2 数据，可先用 `APP_PROFILE=h2` 启动并通过接口导出，或手工迁移；不在本次最小范围 |

**最小调整范围一句话**：保留全部 REST API、业务规则、MyBatis 映射与 CSS 视觉层；只把"视图层"换成 Vue 3 工程、把"数据源"默认换成 MySQL（加 H2 回退）、把"会话与热点读"加上 Redis（可降级），不改业务表结构与核心算法。

## 7. 启动与验证

```powershell
# 1) 启动项目本地 MySQL(3307) + Redis(6379)
scripts\start-infra.cmd

# 2) 后端（IDEA 直接运行 RecipeAiApplication，默认 local profile）
mvn clean package
java -jar target\recipe-ai.jar

# 3) 前端（已构建进 jar；修改前端后重新构建）
cd frontend
npm install
npm run build
```

验证结果（2026-12-31 实测）：

- `mvn test`：**64 个测试全部通过**（原 62 个 + `CacheServiceTest` 2 个），H2 内存库、缓存关闭，不依赖 MySQL/Redis。
- `mvn clean package` 成功；启动后 `/api/health` 返回 `database=MySQL`、`cacheProvider=redis`、`cacheAvailable=true`。
- 缓存实测：登录后生成 `shiwu:auth:session:*`（TTL 7 天）；菜谱详情第二次请求命中缓存（浏览数不重复增加）；切换收藏后 `recipe:ver` 递增、详情立即反映新收藏状态；统计缓存 TTL 60 秒；提示词缓存 TTL 600 秒；退出登录后旧 token 返回 401。
- 降级实测：停止 Redis 后 `/api/health` 显示 `cacheAvailable=false`；登录、菜谱详情仍正常返回（直读 MySQL）；Redis 恢复后自动回到缓存模式。
- 界面实测：无头 Chrome 走通登录、工作台、菜谱库、详情、写菜谱、餐单列表/详情、冰箱、社区、历史、收藏、管理员评测（Mock 评测 10/10、2 张报告卡、逐题对照 10 行），并验证烹饪模式开关、换一道菜、深色主题、英文切换；**0 条 JS 报错**。
