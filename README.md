# 拾味 · 基于大语言模型的菜谱自动化生产系统

> 计算机专业本科毕业设计项目（Java 17 / Spring Boot 3 / MyBatis / MySQL 8 / Redis / Vue 3）

拾味把“用户的一句做菜想法”自动转换为一份结构完整、可执行、可校验、可追溯的菜谱：
构建提示词 → 调用大模型 → 解析 JSON → 清洗归一化 → 规则校验 → 失败修复重试 → 入库 → 记录与统计。

项目默认内置 **39 道精选示例菜谱**，覆盖 **16 个菜系/分类**（家常菜、川菜、粤菜、湘菜、鲁菜、苏菜、浙菜、闽菜、徽菜、东北菜、西北菜、云南菜、日韩料理、东南亚菜、西餐、轻食），并内置一个 **离线模拟引擎**，不配置任何 API Key 也能完整演示整条流水线；
配置 `LLM_MOCK=false` 与 `LLM_API_KEY` 后，同一套代码会调用 DeepSeek 等 OpenAI 兼容大模型。

![工作台](docs/screenshots/02-dashboard.png)

## 一、功能特性

- **智能菜谱生成**：输入菜品想法、现有食材、菜系 / 口味 / 难度 / 餐次、用餐人数、每份热量上限、总时长上限、饮食限制、忌口过敏食材与补充要求，生成结构化菜谱。
- **多菜系示例菜谱库**：从 21 道扩充到 **39 道**，新增湘菜（剁椒鱼头、农家小炒肉）、鲁菜（糖醋里脊、葱烧豆腐）、苏菜（扬州炒饭、清炖狮子头）、浙菜（龙井虾仁、西湖牛肉羹）、闽菜（海蛎煎）、徽菜（笋干烧肉）、东北菜（锅包肉、地三鲜）、西北菜（新疆大盘鸡、西红柿疙瘩汤）、云南菜（过桥米线）、日韩料理（日式照烧鸡腿饭、韩式泡菜豆腐汤）、东南亚菜（泰式冬阴功汤）等 **11 个新菜系**；新增 **18 个 `Blueprint`**，离线 mock 也能用新菜系的关键词生成；旧数据库启动时会自动补齐新增示例，不重复写入、不覆盖用户数据。
- **可追溯的生产流水线**：每次生成记录模型、Prompt 版本、尝试次数、耗时、Token 用量、成功 / 失败原因；提示词模板支持管理员在后台修改、自动递增版本、可恢复默认。
- **规则引擎兜底**：不只依赖提示词。Java 代码会再次校验 JSON 结构、食材与步骤数量、份数、难度、时长上限、热量上限，以及忌口 / 过敏食材和素食、纯素、无乳制品、无蛋、无麸质、清真、不吃辣、无坚果、无海鲜等饮食限制；不通过时把**具体错误原因**带回给模型自动修复并重试，仍不通过则记录为 FAILED。
- **解析容错**：兼容 Markdown 代码块包围、JSON 前后夹杂说明文字、`"约 10 分钟"`、`"2 个"`、`"适量"`、对象形式的用量、顶层营养字段别名等大模型常见“不听话”输出。
- **菜谱库**：搜索、菜系 / 难度 / 标签筛选、排序、只看我的、分页、收藏、详情、份量换算（仅换算显示）、食材勾选、Markdown 导出、打印。
- **菜谱改写（多轮调整）**：在详情页输入“做成素食版”“少油少盐一点”“份量改成 3 人份”等要求，系统在原菜谱基础上生成**一份新的菜谱**并保存；原菜谱保持不变。新菜谱会显示“改写自「原菜谱」”和改写要求，`recipe_revision` 表记录每次改写的指令、模型、尝试次数、耗时与结果。改写的份数、素食/无麸质/不吃辣等饮食限制仍经过规则校验，不通过会重试。
- **一周餐单**：选择开始日期、1/3/7 天、人数、每日热量参考、菜系偏好、饮食限制、忌口，系统从菜谱库自动编排每天的早/午/晚餐并保存；不调用大模型、**0 Token**。算法会过滤不符合饮食限制/忌口的菜、为早餐优先选早餐类菜谱、按早 25% / 午 40% / 晚 35% 分配热量预算、尽量错开重复和同名菜。
- **购物清单**：根据餐单与人数把食材用量按比例放大，同名同单位的食材合并数量，按蔬菜水果、肉蛋、水产、乳制品、主食、干货、调味料、其他分组；支持勾选已买（状态存入 `shopping_check`）、全部取消、导出 Markdown 购物清单、打印餐单。
- **冰箱食材匹配**：输入冰箱里现有食材，系统按“主料覆盖率”给菜谱排序，显示已有食材、还差几样、具体缺什么、匹配百分比；支持“西红柿=番茄”“马铃薯=土豆”“牛腩=牛肉”“蛋=鸡蛋”等别名归一。同样**不调用大模型、0 Token**；盐、油、糖等常备调味料和清水不计入缺少食材。
- **改写版本链**：每次改写都会形成一条可追溯的版本链，详情页展示 `v1 → v2 → v3` 版本条，可随时点回任意版本；改写记录仍保留操作人、指令、时间与产物。
- **营养交叉核算（可信度提示）**：内置约 120 种常见食材的成分表与克/毫升/个/根等份量换算，按配料用量独立估算每份热量，再与菜谱标注值比对，给出“数值自洽 / 偏差待核 / 样本不足”三档提示（软校验，不阻断生成）。**不调用大模型**，用于发现明显偏高的热量估算。
- **饮食偏好档案**：成功生成一次菜谱后会自动记住这次的口味、难度、份数、热量/时长上限、饮食限制与忌口；下次进入“写菜谱”自动带入，可随时修改。数据保存在 `user_preference` 表。
- **一周餐单增强**：每天增加蛋白质/脂肪/碳水合计；每张餐卡下方有“换一道”，在不改变饮食限制、忌口与热量预算的前提下单独替换某一餐，并尽量不与当天其它餐或本周其它天重复。
- **购物清单增强**：盐、食用油、酱油、醋、糖、淀粉、基础香料等常备调料自动归入折叠区，不计入采购进度；每项仍可勾选“已有 / 已买”。
- **冰箱食材一键创作**：在冰箱推荐页选好食材与限制后，可一键带入“写菜谱”，由大模型围绕现有食材创作一道新菜。
- **相似菜谱推荐**：详情页底部基于主料重合、标签、菜系与热量接近度推荐相似菜谱，本地算法、不消耗 Token。
- **社区互动**：菜谱支持点赞、评论（作者可删自己的评论、管理员可管所有评论）；可关注/取消关注其他厨友，社区页提供“全部动态 / 关注动态”，个人主页展示粉丝数、关注数与 TA 的菜谱；菜谱卡片与详情页展示点赞数、评论数与作者。
- **中英文切换（双层国际化）**：界面右上可一键切换简体中文 / English，无需刷新页面。第一层是响应式 `langRef` + DOM 词典翻译（静态文案、按钮、提示、导航、表单、错误状态、标签正则、CSS 伪元素 `content` 英文覆盖），第二层是 **LLM 动态内容双向翻译与缓存**（`TranslationService` + `GET /api/i18n/content?lang=en|zh`）：把库内中文菜谱的标题、简介、标签、小贴士、食材（名称/单位/备注）与步骤批量英译供英文界面使用（`lang=en`，示例菜谱已有静态精译不重复调用），并把英文模式下生成的英文菜谱同类字段批量译回中文供中文界面使用（`lang=zh`，反向词典 `ZH`）；结果缓存 Redis（30 天）+ 进程内存，前端注入词典后由 MutationObserver 自动替换，新生成菜谱增量补翻、不重复消耗 Token。
- **过敏原自动识别**：菜谱详情页自动扫描菜名、简介、食材、备注、步骤与小贴士，识别 8 类常见过敏原（麸质、蛋、乳制品、甲壳类、鱼类、花生、大豆、坚果），以“含：蛋、大豆”标签提示；支持中英文关键词，纯本地规则、不消耗 Token。
- **模型对比评测（管理员）**：固定 10 条典型需求分别跑离线 Mock 与真实模型，统计一次通过率、最终通过率、平均尝试次数、平均耗时、Token 消耗与营养交叉核算偏差数，结果存库可回看，用于论文实验与答辩对比。
- **英文模式生成闭环**：英文界面下写菜谱与改写会携带 `lang=en`，提示词追加英文输出要求；饮食限制、忌口扫描、营养成分表（英文别名）与食材分类均支持英文；菜系、难度保持中文标准值以兼容筛选与校验。
- **烹饪模式**：详情页“开始烹饪”进入沉浸式步骤引导，一次只显示一步，支持每步倒计时、上一步/下一步、食材勾选与完成页。
- **布局重构（layout.css）**：打破所有页面左右两栏的单调结构——写菜谱改为居中单列 + 底部五步横向流水线，冰箱与餐单改为通栏表单 + 横向说明/卡片网格，Prompt 与编辑器改为单列 + 横向说明条，详情页改为食材/营养横排卡带 + 步骤通栏，餐单详情改为餐次通栏 + 购物清单多列；适配深浅主题、中英文与移动端。
- **明暗主题切换**：一键在“宣纸书卷（浅色）”与“墨夜（深色）”之间切换，偏好保存在本地，登录页与登录后均可用。
- **手动录入 / 编辑 / 删除**：动态食材与步骤行，与 AI 菜谱使用同一套数据结构；只有作者或管理员可以修改、删除。
- **生成记录**：成功与失败都有记录；展示请求约束、模型、尝试次数、耗时、Token、Prompt 版本与关联菜谱。
- **工作台数据**：菜谱总数、收藏数、生成次数、成功率、近 7 天趋势、菜系分布、最近上新、最近生成。
- **账号与权限**：注册 / 登录 / 退出；密码 PBKDF2-HMAC-SHA256 加盐存储；登录令牌只在数据库中保存 SHA-256 摘要；普通用户 / 管理员角色隔离。
- **更家常的界面**：整体字号放大（正文 17px，表单、按钮、卡片同步放大），标题改用楷体/宋体，按钮为陶土红实色，弱化“AI 科技感”；品牌为“拾味 · 家常菜谱与一周餐单”，保留菜谱本与一日三餐的温暖感；桌面侧边栏 + 移动端抽屉导航，空状态、加载骨架、Toast、确认弹窗齐全。
- **中餐书卷视觉（premium.css）**：切换为高端中餐菜单 / 线装菜谱气质——宣纸米黄底、朱砂红与松烟墨绿、文武双线边框、朱印与竖排题签、超大宋体标题、扁平方角控件；去掉渐变发光、重投影与过度圆角，与常见的“AI 模板风”明显区分。
- **工作台今日推荐轮播**：横幅卡一组四道菜，每 5 秒自动切换（悬停暂停），底部圆点指示器与左右箭头；右侧竖排「换一换」重新随机抽一批，点击时刷新图标旋转并做 1.5 秒节流与最短 700ms 动画展示，防高并发重复请求。
- **游客模式（免登录体验）**：登录页「先不登录，随便逛逛菜谱」进入游客态——可浏览菜谱库 / 详情 / 相似推荐 / 评论、社区动态、厨友主页，可体验 **AI 生成菜谱**（强制走本地 Mock 预览、不落库、不消耗真实模型额度）与**手写菜谱编辑**（保存时引导登录）；个人页（工作台、收藏、餐单、记录）与点赞/收藏/评论/关注等互动统一弹出登录引导弹窗并**留在当前页**，不粗暴跳转。后端白名单精确放行只读与预览接口，个人数据仍严格鉴权。
- **体验细节（产品化打磨）**：写菜谱页样例想法 chips 与生成中分阶段进度条（当前阶段 + 已等待秒数）；详情页食材可勾选并显示「已备 x / y」，烹饪模式通过 Wake Lock 保持屏幕常亮、记录烹饪进度并支持「继续烹饪 · 第 N 步」断点恢复；工作台「连续下厨 N 天」打卡；菜谱库筛选条件显示为可单枚移出的 chips 并带结果数与「清除全部」；收藏/社区/记录空状态配小猫插画与行动按钮。
- **常驻小猫与时令小配件**：全站小猫眼球跟随鼠标、点击弹跳并播放真实猫叫（密码输入时捂眼），冷知识 32 条以「想象气泡」从右上角缓缓冒出并停留 3 秒；支持连点排队逐条显示、700ms 连点节流提示防刷屏；待机时每 7~13 秒随机做一个小动作——伸懒腰打哈欠、趴下睡觉（飘 zZz）、站起来左右散步、举爪扒拉绕飞的小飞虫、掏出小鱼干啃、眯眼脸红冒爱心（六种动作洗牌轮换不重复，尊重系统「减少动态效果」偏好）；宽屏时小猫坐在「冬进补，春打虎」时令竖签下方（英文自动横排）；右下角悬浮「抽一道」随机选菜。
- **评测趋势与系统仪表盘（管理员）**：评测页新增 SVG 四线趋势图（通过率 / 首轮通过率 / 平均耗时 / Token）与实时系统仪表盘（缓存命中率、生成质量、本周统计、18 张数据表行数分布）。
- **一周饮食周报、历史对比与语音播报**：工作台可查看 / 生成每周成功菜谱的营养汇总周报（缓存 1 小时）；生成记录支持勾选 ≤3 条横向对比结果、尝试次数、耗时、Token、模型与模板；烹饪模式支持逐步语音播报（可开关）。
- **开箱即用的演示与测试**：离线 mock 可完整演示；**64** 个单元测试与集成测试覆盖解析、校验、约束、OpenAI 兼容客户端、鉴权、游客白名单、菜谱 CRUD、生成、失败记录、修复重试、Prompt 版本管理、菜谱改写、版本链、一周餐单与单餐替换、购物清单勾选与常备调料、冰箱食材匹配、营养交叉核算、饮食偏好档案、相似菜谱、社区点赞/评论/关注/动态/个人主页，以及示例菜谱库完整性和旧库增量补种。

## 二、界面预览

| 登录页 | 写菜谱结果 |
| --- | --- |
| ![登录页](docs/screenshots/01-auth.png) | ![写菜谱结果](docs/screenshots/03-generate-result.png) |

| 菜谱库 | 菜谱详情 |
| --- | --- |
| ![菜谱库](docs/screenshots/04-recipes.png) | ![菜谱详情](docs/screenshots/05-recipe-detail.png) |

| 生成记录 | 写作设置（管理员） |
| --- | --- |
| ![生成记录](docs/screenshots/06-history.png) | ![写作设置](docs/screenshots/07-prompt-studio.png) |

| 一周餐单 + 购物清单 | 冰箱食材匹配 |
| --- | --- |
| ![一周餐单](docs/screenshots/08-weekly-plan.png) | ![冰箱匹配](docs/screenshots/09-pantry-match.png) |

| 多菜系筛选（湘菜） |
| --- |
| ![多菜系筛选](docs/screenshots/10-cuisine-xiang.png) |

## 三、技术栈

| 层次 | 选型 |
| --- | --- |
| 运行环境 | JDK 17、Spring Boot 3.5.7、Maven 3.9.x |
| 持久层 | MyBatis 3（注解 SQL + 动态 SQL）、**MySQL 8.0**（默认，业务数据持久化）；H2 2.2 仅用于自动化测试与离线回退（`h2` profile） |
| 缓存/会话 | **Redis 7/8** + Spring Data Redis（Lettuce、`StringRedisTemplate`）：登录会话、菜谱详情、工作台统计、生效提示词；Redis 不可用时自动降级读 MySQL |
| 校验 | Jakarta Bean Validation + 自研 `RecipeValidator` / `DietaryRules` 规则层 |
| 大模型接入 | JDK 17 `HttpClient` 调用 OpenAI 兼容 `/chat/completions`（DeepSeek、通义千问兼容模式、Moonshot 等）；离线 `MockLlmClient` |
| 安全 | PBKDF2 密码哈希、SHA-256 令牌摘要、HandlerInterceptor 鉴权、角色隔离；会话缓存于 Redis，`user_token` 表持久化兜底 |
| 前端 | **Vue 3（Composition API）+ Vue Router 4 + Vite 6**，构建产物写入 `src/main/resources/static`，由 Spring Boot 同源托管；样式为手写 CSS（书卷风视觉层） |
| 测试 | JUnit 5、AssertJ、Spring Boot Test、MockMvc、Mockito、JDK `HttpServer` 桩服务 |

## 四、系统架构

```text
┌────────────────────── 前端：Vue 3 + Vue Router + Vite（frontend/） ──────────────────────┐
│ 登录/注册 · 游客模式 · 工作台（抽签/推荐轮播/周报） · 写菜谱 · 菜谱库 · 详情/烹饪模式/语音  │
│ 改写 · 一周餐单 · 购物清单 · 冰箱匹配 · 社区/个人主页 · 记录/对比 · 写作设置 · 模型评测/仪表盘 │
│ 中英文切换 · 明暗主题 · 常驻小猫与时令签                                                  │
└───────────────────────────────────┬──────────────────────────────────────────────────────┘
                                    │ fetch / JSON / Bearer Token（/api/**，同源）
┌───────────────────────────────────▼──────────────────────────────────────────────────────┐
│                      Spring Boot 3 · Controller → Service → Mapper                        │
│                                                                                           │
│  AuthInterceptor ──► 游客白名单（只读浏览 / 预览生成 / 冰箱匹配 / 动态翻译）                 │
│                 ── SessionStore ──► Redis（auth:session:*，TTL 7 天）──► user_token 表兜底  │
│  CacheService ──► Redis（菜谱详情 / 工作台统计 / 生效提示词 / 周报 / 动态英译，失败降级）     │
│  TranslationService ──► 批量 LLM 英译菜名/简介 ──► Redis 30 天缓存（增量补翻）              │
│                                                                                           │
│  GenerationService（生成流水线编排）                                                        │
│   ① PromptBuilder（读缓存中的生效提示词模板）→ ② LlmClient（真实 / Mock；游客强制 Mock）     │
│   ③ RecipeJsonParser → ④ RecipeNormalizer → ⑤ RecipeValidator + DietaryRules              │
│   ⑥ 失败带错重试（默认 2 次）→ ⑦ 通过后事务写入 recipe / ingredient / step / generation_record │
└───────────────────────────────────┬──────────────────────────────────────────────────────┘
                                    │ MyBatis
                    MySQL 8（默认，业务数据持久化） / H2（仅测试与 h2 回退 profile）
```

Vue 工程位于 `frontend/`：`npm run build` 将产物输出到 `src/main/resources/static`，开发时 `npm run dev` 在 5173 端口运行并把 `/api` 代理到 8080。原原生 JS 前端保留在 `legacy-frontend/` 作为对照备份，不再随 jar 发布。

更详细的前后端职责、数据表、API、缓存键与失效策略、配置与模块清单、兼容冲突与最小调整范围见
[docs/架构说明-Vue3-Redis-MySQL.md](docs/架构说明-Vue3-Redis-MySQL.md)；需求、论文大纲与答辩脚本见
[docs/毕设说明.md](docs/毕设说明.md)。

更完整的需求分析、数据库说明、论文大纲与答辩演示脚本见
[docs/毕设说明.md](docs/毕设说明.md)。

## 五、快速开始

### 1. 环境要求

- **JDK 17**（必须；Spring Boot 3 不支持 JDK 8）
- **Maven 3.6.3+**（推荐 IDEA 自带 Maven 或 3.9.x；IDEA 2024.1 请使用 3.9.6，避免 3.9.10+ 的模型 API 不兼容）
- **MySQL 8.0**（业务数据持久化，默认连接 `127.0.0.1:3307`，由项目脚本启动独立实例；也可用 `APP_PROFILE=mysql` 连你自己的 3306）
- **Redis 7/8**（缓存与会话，默认 `127.0.0.1:6379`；未启动时应用仍可运行，自动降级为直接读 MySQL）
- **Node.js 18+**（仅重新构建 Vue 前端时需要；仓库/交付 jar 已包含构建好的静态资源）

> 本机同时装了 JDK 8 与 JDK 17 时，请确认 Maven 使用的是 JDK 17：
> IntelliJ IDEA → `File → Project Structure → Project SDK → 17`，并把 Maven Runner 的 JRE 也设为 17。
> 命令行可先执行 `set JAVA_HOME=D:\JDK\jdk-17.0.14`（按你的安装路径调整）。

### 2. 启动

```powershell
cd recipe-ai

# 1) 启动本机 MySQL(3307) 与 Redis(6379)；已启动会自动跳过
scripts\start-infra.cmd

# 2) 打包并启动（默认 profile=local → MySQL + Redis）
mvn clean package
java -jar target\recipe-ai.jar
```

也可以直接用 IDEA 运行 `RecipeAiApplication`（默认激活 `local` profile）。前端如需重新构建：

```powershell
cd frontend
npm install
npm run build      # 产物写入 src/main/resources/static，随后重新 package 即可打进 jar
```

打开 <http://localhost:8080>。首次启动会自动在 MySQL 建库建表、写入默认提示词、2 个演示账号与 39 道示例菜谱。
想重置全部演示数据，在 MySQL 中执行 `DROP DATABASE recipe_ai;` 后重启应用即可重新建库与播种。
没有 MySQL / Redis 时可用零依赖回退：`java -jar target\recipe-ai.jar --spring.profiles.active=h2`（H2 文件库，Redis 不可用会自动降级）。

> 从旧版本升级：直接重启即可。启动时 `schema.sql` 会自动创建 `recipe_revision`、`meal_plan`、`meal_plan_item`、`shopping_check`、`seed_recipe` 等新表，原有用户、菜谱、收藏、生成记录都会保留；旧库会依据 `seed_recipe` 种子台账自动补齐新增的 **18 道**示例菜谱，已有菜谱不重复写入；用户删除过的示例有台账记录，不会因为重启被重新加回来。

### 3. 演示账号

| 角色 | 用户名 | 密码 | 能做什么 |
| --- | --- | --- | --- |
| 普通用户 | `demo` | `demo123` | 生成菜谱、管理自己的菜谱与收藏、查看生成记录 |
| 管理员 | `admin` | `admin123` | 普通用户全部功能 + 写作设置 + 编辑/删除全部菜谱 |

也可以直接点击登录页的演示账号卡片自动填入。

### 4. 不配置 API Key 能做什么？

默认 `app.llm.mock=true`，使用内置的“离线模拟引擎”：
它按关键词、饮食限制、时长与热量上限从 39 道内置菜谱中挑选并缩放份量，
返回**与真实模型相同格式的 JSON**，然后走同一套解析、校验、重试、入库、记录流程。
工作台/生成记录会显示模型 `mock-chef-v1` 与“演示模式”标识。
它只是演示与测试替身，不等同于真实大模型推理。

## 六、接入真实大模型

任意兼容 OpenAI Chat Completions 协议的服务都可以接入。修改环境变量后重启应用：

| 环境变量 | 说明 | 默认值 |
| --- | --- | --- |
| `LLM_MOCK` | `true` 用离线模拟；`false` 调真实接口 | `true` |
| `LLM_API_KEY` | 模型服务 API Key | 空 |
| `LLM_BASE_URL` | 接口基础地址（可带 `/v1`；也支持完整 `/chat/completions` 地址） | `https://api.deepseek.com` |
| `LLM_MODEL` | 模型名称 | `deepseek-chat` |

PowerShell 示例（DeepSeek）：

```powershell
$env:LLM_MOCK = 'false'
$env:LLM_API_KEY = 'sk-你的密钥'
$env:LLM_BASE_URL = 'https://api.deepseek.com'
$env:LLM_MODEL = 'deepseek-chat'
java -jar target\recipe-ai.jar
```

通义千问兼容模式示例：

```powershell
$env:LLM_MOCK = 'false'
$env:LLM_API_KEY = 'sk-你的密钥'
$env:LLM_BASE_URL = 'https://dashscope.aliyuncs.com/compatible-mode/v1'
$env:LLM_MODEL = 'qwen-plus'
```

> 当 `LLM_MOCK=false` 但未配置 `LLM_API_KEY` 时，应用会记录一条 WARN 并自动回退到离线模拟模式，避免启动失败。
> 真实的 Temperature、Max Tokens 以管理员在“写作设置”中保存的模板为准（默认 0.70 / 2200）。
> 其他可调参数在 [application.yml](src/main/resources/application.yml) 的 `app.llm.*`：`max-attempts`（校验失败重试次数，默认 2）、
> `connect-timeout-seconds`、`request-timeout-seconds`、`json-mode`（是否发送 `response_format: json_object`）、`mock-delay-ms`。
> API Key 只从配置读取，不写入日志、数据库或前端。
> 为避免把真实 Key 提交到 Git，可以把本地密钥放在项目根目录的 `application-secret.yml`（已被 `.gitignore` 忽略，应用会通过 `spring.config.import: optional:file:./application-secret.yml` 自动加载）：
> ```yaml
> app:
>   llm:
>     mock: false
>     api-key: sk-你的密钥
> ```
> `application.yml` 中仅保留 `api-key: ${LLM_API_KEY:}` 占位符。若不慎泄露过 Key，请及时到模型服务商后台重置。

## 七、MySQL 8 与 Redis

### 1. 默认 local profile（本机项目实例，开箱即用）

`application.yml` 默认激活 `local`：

- MySQL：`127.0.0.1:3307`，用户 `root`，空密码，库 `recipe_ai`，HikariCP 连接池；
- Redis：`127.0.0.1:6379`，DB 0，key 前缀 `shiwu:`；
- 启动脚本 `scripts\start-infra.cmd` 会用 `D:\Mysql` 初始化/启动独立数据目录（不触碰你已有的 3306 实例），并启动 `D:\Redis` 下的 Redis。

### 2. 使用你自己的 MySQL / Redis

改用 `mysql` profile 并通过环境变量覆盖连接信息（`application-mysql.yml` 默认 3306/root/123456）：

```powershell
$env:APP_PROFILE = 'mysql'          # 或命令行 --spring.profiles.active=mysql
$env:MYSQL_HOST = 'localhost'
$env:MYSQL_PORT = '3306'
$env:MYSQL_DATABASE = 'recipe_ai'
$env:MYSQL_USERNAME = 'root'
$env:MYSQL_PASSWORD = '你的密码'
$env:REDIS_HOST = '127.0.0.1'
$env:REDIS_PORT = '6379'
$env:REDIS_PASSWORD = ''            # 没有密码留空
java -jar target\recipe-ai.jar
```

连接串带 `createDatabaseIfNotExist=true`，账号有权限时会自动建库；`spring.sql.init.mode=always` 会执行 `schema.sql`（全部 `CREATE TABLE IF NOT EXISTS`，MySQL 与 H2 通用）。受限账号可先手动执行：

```sql
CREATE DATABASE IF NOT EXISTS recipe_ai DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
-- 然后导入 src/main/resources/schema.sql
```

其他开关：`CACHE_ENABLED=false`（关闭 Redis 缓存，全部直读 MySQL）、`CACHE_PREFIX=shiwu:`、`APP_SEED_ENABLED=false`（不写入示例数据）。
Redis 未启动或连接失败时，`CacheService` 会记录一次告警并自动降级为直读 MySQL，登录与业务不受影响；`GET /api/health` 可查看 `database`、`cacheAvailable`、`cacheDegraded` 与命中/未命中计数。

### 3. 缓存键与失效策略（详见架构说明文档）

| Redis Key（前缀 `shiwu:`） | 内容 | TTL | 失效方式 |
| --- | --- | --- | --- |
| `auth:session:{tokenHash}` | 登录会话 `userId:expiresEpochMs` | 与 token 剩余有效期一致（≤7 天） | 退出登录 / token 过期删除；未命中回源 `user_token` 回填 |
| `recipe:detail:{id}:v{ver}:u{userId}` | 菜谱详情（含营养核算、过敏原） | 180 秒 | 编辑/删除/收藏/点赞/评论时 `INCR recipe:ver:{id}`，旧键自然过期 |
| `stats:overview:v{ver}:{userId}:{admin}` | 工作台统计聚合 | 60 秒 | 菜谱增删改、收藏、生成、注册时 `INCR stats:ver` |
| `prompt:active` | 生效提示词模板 | 600 秒 | 管理员保存/恢复默认时主动 `DEL` |

## 八、运行测试

```powershell
mvn test
```

测试使用独立的 H2 内存库（`application-test.yml`），不会影响文件库数据。当前共 **64** 个测试：

- `RecipeJsonParserTest`：纯 JSON、代码块/说明文字、自然语言数字、对象用量、顶层营养别名、非法输出；
- `DietaryRulesTest`：素食/纯素、无麸质、不吃辣、清真、无坚果、无海鲜、忌口词表；
- `RecipeValidatorTest`：约束校验、结构错误、归一化、全部内置示例菜谱结构自检；
- `MockRecipeComposerTest`：关键词匹配、按人数缩放、饮食限制与忌口、热量/时长上限、兜底做法；
- `OpenAiCompatibleClientTest`：本地 HTTP 桩验证 OpenAI 兼容请求格式、鉴权头、Token 与错误处理；
- `ApiIntegrationTest`：MockMvc 端到端覆盖未登录 401、注册登录退出、角色隔离、手动菜谱 CRUD、收藏、Markdown 导出、生成成功、素食适配、失败重试记录、统计、管理员提示词更新与恢复默认；
- `GenerationRetryIntegrationTest`：脚本模型第一次返回“份数错误 + 出现忌口花生”的菜谱，第二次返回合格菜谱，验证错误反馈被带入重试消息、第二次成功且记录尝试 2 次。
- `IngredientHelperTest`：食材别名（西红柿/番茄、马铃薯/土豆、牛腩/牛肉等）、购物分类、常备调料判断、单位归一；
- `NewFeaturesIntegrationTest`：菜谱改写（素食版、份量改成 3 人份、来源可追溯、原菜谱不变、空指令 400）、删除菜谱后改写来源双向清理、一周餐单（3 天 × 3 餐、素食和忌口过滤、购物清单聚合与勾选落库、越权 403、删除）、冰箱匹配（别名匹配、主料覆盖率排序、饮食限制过滤、空食材 400）。
- `EnhancementsIntegrationTest`：营养交叉核算（一致/偏差两种结论、示例菜谱字段齐全）、改写版本链（三代版本、根节点与当前版本标记）、饮食偏好档案（保存/读取/更新/未登录 401）、餐单单餐替换与每日宏量汇总、购物清单常备调料标记、相似菜谱推荐。
- `IngredientNutritionTableTest`：示例库全部食材都能在成分表中查到、常见单位换算（个/毫升/克/适量）、别名与非法数量处理。
- `SocialIntegrationTest`：点赞/取消点赞与详情同步计数、评论发布/列表/越权删除 403/作者删除、删除菜谱清理关联数据；关注/取消关注、粉丝数、关注动态、个人主页与 self 标记。
- `AllergenScannerTest`：中英文过敏原识别、植物奶不误判为乳制品、鱼香类菜名不误判为鱼类、空输入。
- `EvaluationAndEnglishSupportTest`：详情过敏原标签；英文提示词语言要求、英文饮食约束/忌口词表、`lang` 参数校验；评测接口权限（非管理员 403）、Mock 评测 10 条任务与最新报告读取、测试环境真实模型不可用返回 400。
- `MockRecipeLibraryTest`：示例库共 39 道、标题唯一、覆盖 16 个菜系/分类，并检查每道菜的标签、食材、步骤、热量与关键词齐全；
- `CacheServiceTest`：缓存关闭时不触达 Redis；Redis 连接异常时 `get/put/evict/increment` 全部安全降级并标记 `degraded`。
- `SeedBackfillTest`：模拟旧库（21 道、无台账）只补 18 道新示例，旧示例只登记不重复写入；新库一次写入 39 道；再次启动不重复，也不会恢复用户删除过的示例。

## 九、项目结构

```text
recipe/
├─ pom.xml                       # 新增 spring-boot-starter-data-redis
├─ README.md
├─ scripts/
│  └─ start-infra.cmd            # 启动本机 MySQL(3307) 与 Redis(6379)
├─ frontend/                     # Vue 3 + Vue Router 4 + Vite 6 前端工程
│  ├─ package.json / vite.config.js / index.html
│  ├─ public/css/                # app.css / refresh.css / premium.css / theme.css / layout.css
│  └─ src/
│     ├─ main.js / App.vue / router.js
│     ├─ components/             # AuthView、AppShell、RecipeCard、Pagination、CookOverlay、PrefToggles、Icon
│     ├─ views/                  # Dashboard、Generate、Recipes、Detail、Editor、Plans、PlanDetail、Pantry、History、Prompt、Eval、Community、Profile、NotFound
│     └─ lib/                    # api.js、ui.js、store.js、i18n.js、content-en.js、prefs.js
├─ legacy-frontend/              # 原原生 JS SPA 备份（不随 jar 发布）
├─ docs/
│  ├─ 毕设说明.md
│  ├─ 架构说明-Vue3-Redis-MySQL.md   # 职责 / 表 / API / 缓存 / 配置 / 兼容冲突
│  └─ screenshots/
└─ src/
   ├─ main/
   │  ├─ java/com/recipeai/
   │  │  ├─ RecipeAiApplication.java
   │  │  ├─ common/              # ApiResponse、PageResult、异常、密码/令牌工具、UserContext、AllergenScanner、营养表
   │  │  ├─ config/              # CacheProperties、AuthInterceptor、WebConfig、LLM 配置、DataInitializer
   │  │  ├─ controller/           # Auth / Recipe / Generation / Stats / AdminPrompt / Health / Revision / MealPlan / IngredientMatch / Social / Preference / Eval
   │  │  ├─ domain/ dto/ llm/ mapper/
   │  │  └─ service/              # 业务服务 + CacheService（Redis 缓存）+ SessionStore（会话）
   │  └─ resources/
   │     ├─ application.yml       # 公共配置（默认 profile=local、Redis、app.cache、LLM）
   │     ├─ application-local.yml # MySQL 3307 + Redis 6379（默认）
   │     ├─ application-mysql.yml # 标准 MySQL 3306（环境变量覆盖）
   │     ├─ application-h2.yml    # 零依赖 H2 回退
   │     ├─ schema.sql
   │     └─ static/               # Vite 构建产物（index.html + assets/ + css/）
   └─ test/
      ├─ java/com/recipeai/       # 单元测试与集成测试（64 个）
      └─ resources/application-test.yml   # H2 内存库 + app.cache.enabled=false
```

## 十、REST API 一览

除 `/api/health`、`/api/auth/login`、`/api/auth/register` 与**游客白名单**外，其余接口都需要
`Authorization: Bearer <token>`。游客白名单包含：`GET /api/recipes`、`/api/recipes/{id}`、`/api/recipes/{id}/similar`、`/api/recipes/{id}/comments`、`/api/community/feed`、`/api/users/{id}/profile`、`/api/i18n/content`，以及 `POST /api/generations`（仅预览不落库）和 `POST /api/recommendations/by-ingredients`。统一响应格式：`{ code, message, data, timestamp }`。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/health` | 健康检查、当前 LLM 提供方与模型 |
| POST | `/api/auth/register` / `login` | 注册（自动登录）/ 登录，返回 token 与用户信息 |
| POST | `/api/auth/logout`，GET `/api/auth/me` | 退出登录 / 当前用户 |
| GET | `/api/recipes` | 菜谱分页：`page,size,keyword,cuisine,difficulty,tag,favoriteOnly,mine,sort` |
| GET | `/api/recipes/{id}` | 菜谱详情（浏览数 +1） |
| POST / PUT / DELETE | `/api/recipes`、`/api/recipes/{id}` | 手动创建 / 更新 / 删除（仅作者或管理员） |
| POST | `/api/recipes/{id}/favorite` | 收藏 / 取消收藏（切换） |
| GET | `/api/recipes/{id}/export` | 导出 Markdown 文件 |
| POST | `/api/recipes/{id}/revise` | 菜谱改写：请求体 `{ "instruction": "做成素食版" }`，返回 `GenerationOutcome`（成功时 `recipeId` 指向新菜谱） |
| GET | `/api/recipes/{id}/origin` | 若该菜谱是改写得到的，返回原菜谱 id/标题、改写要求、时间；否则 data 为空 |
| POST | `/api/generations` | 智能生成菜谱，返回 `GenerationOutcome`（SUCCESS/FAILED、recipe、attempts、token 等） |
| GET | `/api/generations` | 当前用户生成记录分页 |
| GET | `/api/stats/overview` | 工作台统计（菜谱、收藏、生成、成功率、趋势、菜系分布、最近上新） |
| GET / POST | `/api/meal-plans` | 我的餐单列表 / 生成并保存一份餐单（请求体见下） |
| GET / DELETE | `/api/meal-plans/{id}` | 餐单详情（按天与餐次组织）/ 删除自己的餐单 |
| GET | `/api/meal-plans/{id}/shopping-list` | 汇总购物清单（分类、合并数量、勾选状态） |
| POST | `/api/meal-plans/{id}/shopping-list/check` | 勾选 / 取消勾选购物项：`{ "key": "番茄|个", "checked": true }` |
| POST | `/api/recommendations/by-ingredients` | 冰箱食材匹配：`{ "ingredients": ["番茄","鸡蛋"], "dietary": [], "avoid": [], "limit": 9 }` |
| GET / PUT | `/api/admin/prompt` | 管理员读取 / 更新提示词模板（版本自动 +1） |
| POST | `/api/admin/prompt/reset` | 恢复默认提示词（版本自动 +1） |
| GET | `/api/eval/history` | 评测历史（用于趋势折线图） |
| GET | `/api/admin/dashboard` | 管理员系统仪表盘（缓存命中、生成质量、本周统计、18 张表行数） |
| GET / POST | `/api/stats/weekly-report` | 本周饮食周报查询 / 生成（缓存 1 小时） |
| GET | `/api/i18n/content` | 动态内容英译映射（中文原文 → 英文，Redis 缓存，新菜谱增量补翻） |

请求/响应字段示例可直接在浏览器 DevTools 的 Network 面板查看，或从 `src/main/java/com/recipeai/dto/` 的 record 定义阅读。

### 生成请求体示例

```json
{
  "idea": "番茄牛腩",
  "ingredients": ["番茄", "牛腩"],
  "cuisine": "家常菜",
  "taste": "酸甜",
  "difficulty": "中等",
  "servings": 3,
  "maxCalories": 600,
  "maxMinutes": 120,
  "mealType": "晚餐",
  "dietary": [],
  "avoid": [],
  "extra": "少油"
}
```

### 一周餐单请求体示例

```json
{
  "name": "这一周的家常餐",
  "startDate": "2026-12-26",
  "days": 7,
  "servings": 2,
  "targetCalories": 1800,
  "cuisine": null,
  "dietary": ["素食"],
  "avoid": ["花生"]
}
```

## 十一、关键设计说明

### 1. “生成”不等于“可信”：解析 → 清洗 → 校验 → 重试

大模型输出存在代码块包裹、数字写成中文、漏字段、忽略忌口、份数不对等风险。系统采用多层防线：

1. **提示词硬约束**：系统模板明确角色、硬性规则、输出 JSON Schema、自检清单；
2. **解析容错**：`RecipeJsonParser` 剥离围栏/前后缀，兼容 `"约 10 分钟"`、`"1条"`、`"适量"`、`{value,unit}` 等表达；
3. **归一化**：`RecipeNormalizer` 清洗空白、统一“简单/中等/进阶”、限制标签与小贴士数量、宏量保留 1 位小数；
4. **确定性校验**：`RecipeValidator` 检查 title/summary/cuisine/difficulty、prep/cook、servings、食材与步骤数量、用量 >0、单位必有、热量与宏量范围、份数等于需求、难度符合请求、总时长不超上限、每份热量不超上限；`DietaryRules` 按词表扫描标题、简介、食材、备注、步骤；
5. **带错误反馈的修复重试**：`PromptBuilder.withRepair` 把上一次原始输出作为 assistant 消息、把具体错误作为 user 消息追加，模型“看到错在哪里”后再改；`attempts` 与最终错误写入生成记录；
6. **失败可审计**：重试用尽仍不合格时不会入库任何“半成品菜谱”，只新增一条 FAILED 生成记录（含错误信息、尝试次数、耗时、Token）。

饮食限制的确定性词表覆盖：素食（蛋奶素）→ 肉/禽/水产/蚝油/鱼露/虾皮/高汤等；纯素 → 再加蛋、奶、蜂蜜；
无乳制品 → 牛奶/酸奶/奶酪/黄油等；无蛋 → 鸡蛋/蛋清/蛋黄/蛋液等；无麸质 → 面粉/面条/面包/吐司/生抽/老抽/蚝油/大麦/小麦等；
清真 → 猪肉及其制品；不吃辣 → 辣椒/花椒/豆瓣酱/红油/麻辣/香辣等；无坚果 → 花生/坚果/核桃/腰果/芝麻等；
无海鲜 → 鱼、虾、蟹、贝、蚝油、虾皮、海参等。“鱼香肉丝”不会被“无海鲜”误判（词表使用“鲈鱼/鱼片/鱼露…”而不是单个“鱼”字）。
> 词表是工程上的保守近似，不能替代医学诊断；页面与文档已明确营养数据仅为估算、严重过敏请以实际配料为准。

### 2. 提示词是可配置的产品资产

- 模板存数据库表 `prompt_template`，默认模板在 `PromptDefaults` 中；
- 管理员在“写作设置”里可编辑系统提示词、用户模板、Temperature、Max Tokens、模板名；
- 保存 / 恢复默认都会使 `version + 1`，生成记录保存 `promptVersion`，可用于论文中对比不同提示词版本的成功率与平均耗时；
- 用户提示词模板支持 12 个变量：`{{idea}}`、`{{ingredients}}`、`{{cuisine}}`、`{{taste}}`、`{{difficulty}}`、`{{servings}}`、`{{mealType}}`、`{{maxCalories}}`、`{{maxMinutes}}`、`{{dietary}}`、`{{avoid}}`、`{{extra}}`。
- **提示词可以改，硬性校验不可绕过**：即使管理员把模板改坏，代码层的解析/校验仍会生效。

### 3. 离线演示引擎（Mock）

- `MockRecipeComposer`：39 个 `Blueprint` 关键词打分、按饮食限制/忌口/时长/热量过滤、按人数缩放用量；
- 若所有示例都不满足约束，使用允许食材生成兜底家常做法；仍不满足则按真实失败路径记录；
- `MockLlmClient` 把结果序列化为 JSON 返回，并估算 token 数；
- 优点：无网络、无费用也能演示成功、约束适配、失败重试、统计图表；同时让集成测试可以脱离真实大模型稳定运行。

### 4. 安全与权限

- 密码：PBKDF2-HMAC-SHA256，16 字节随机盐，120000 次迭代，存储格式 `pbkdf2$iterations$salt$hash`；
- 登录令牌：32 字节随机数，仅返回前端一次；数据库 `user_token` 只存 SHA-256 摘要与过期时间（默认 7 天）；
- 鉴权：`AuthInterceptor` 拦截 `/api/**`，只放行登录/注册/健康检查；未登录、过期、非法令牌返回统一 JSON 401；`/api/admin/**` 非 ADMIN 返回 403；
- 越权保护：修改/删除菜谱需要作者本人或管理员（403）；菜谱列表只返回 `PUBLISHED`；
- SQL 注入：所有参数用 `#{}` 绑定；唯一动态排序 `orderBy` 来自服务层写死的白名单映射；
- XSS：前端所有动态文本用 `esc()` 转义后再拼接模板。

### 5. 菜谱改写（多轮调整）

- 接口：`POST /api/recipes/{id}/revise`，请求体 `{ "instruction": "做成素食版" }`；`RevisionService` 会读取原菜谱完整 JSON 作为上下文，让模型输出一份完整的新菜谱；
- **原菜谱不修改**，新菜谱归当前用户，来源仍标记为智能生成；`recipe_revision` 表记录原菜谱、新菜谱、指令、状态、模型、尝试次数、耗时、Token 与错误信息；
- 从改写要求里识别硬性约束并参与 `RecipeValidator` 校验：`份量改成 3 人份`/`三人份`（份数）、`素食/纯素/不吃辣/无麸质/清真/无乳制品/无蛋/无坚果/无海鲜`（饮食限制）、`300 千卡以内` 或 `少油/少盐/减脂/低脂/低卡`（把每份热量上限收紧到原来的 85%）、`30 分钟内` 等；校验失败会按原有 `withRepair` 流程带着错误重试；
- `GET /api/recipes/{id}/origin` 返回来源信息，详情页显示“改写自「番茄牛腩」 + 改写要求”的横幅；
- 安全：仍需登录；只能基于已发布菜谱改写；生成的新菜谱归调用者所有。离线 mock 改写会根据约束选择最接近的示例菜谱（如“番茄牛腩 + 素食版 → 番茄炒蛋”），真实模型则按原菜谱修改。

### 6. 一周餐单与购物清单（本地算法，0 Token）

- `MealPlanService.createPlan`：读取全部已发布菜谱详情 → 用 `DietaryRules` 硬过滤饮食限制与忌口 → 每天按早餐/午餐/晚餐三个时段打分选菜：
  - 早餐优先带“早餐”标签或粥/三明治/酸奶杯/吐司类菜谱；非早餐时段对早餐类降权；
  - 热量接近该餐预算（默认早 25%、午 40%、晚 35%；无目标时用 350/650/600 kcal 作为参考）；
  - 同一天不重复菜谱 id 与同名菜；跨天使用次数越多、间隔越近，扣分越多；菜系偏好命中加分；
- 保存到 `meal_plan`（名称、开始日期、天数、人数、每日热量参考、菜系、饮食限制、忌口）与 `meal_plan_item`（天序号、日期、餐次、菜谱、人数）；`GET /api/meal-plans/{id}` 返回按天分组的餐单详情与每日热量合计；
- 购物清单 `getShoppingList`：对每个餐次用 `item.servings / recipe.servings` 放大食材用量 → 跳过水/热水等 → 规范化单位（克→g、毫升→ml 等）→ 同名同单位合并数量（BigDecimal 累加）→ 调用 `IngredientCategory` 分成 8 类 → 附带用到该食材的菜名（最多 4 个）→ 合并 `shopping_check` 里的勾选状态；
- `setShoppingChecked` 只允许餐单作者操作，且 key 必须是当前清单中存在的项；勾选状态持久保存在 `shopping_check`；
- 前端餐单页支持 1/3/7 天、人数、目标热量、菜系、饮食限制、忌口；详情页支持逐日查看、勾选已买、进度条、全部取消勾选、导出 Markdown 购物清单、打印餐单；`POST /api/meal-plans` 不调用任何 LLM 接口。

### 7. 冰箱食材匹配（本地算法，0 Token）

- `POST /api/recommendations/by-ingredients`，请求 `{ ingredients, dietary?, avoid?, limit? }`；
- 对每道菜取“主料” = 食材中既不是水也不是常备调味料（`IngredientCategory.isPantry` 覆盖盐/糖/油/酱/醋/料酒/淀粉/花椒/胡椒/辣椒等）的部分；
- 用 `IngredientMatcher` 归一别名（西红柿↔番茄、马铃薯↔土豆、牛腩/牛排/肥牛↔牛肉、鸡胸肉/鸡翅↔鸡肉、排骨/五花肉↔猪肉、虾仁/基围虾↔虾、蛋↔鸡蛋、生抽/老抽↔酱油、小葱↔葱、蒜/大蒜↔蒜、熟花生米↔花生等），并允许包含匹配（如“鲜香菇”匹配“香菇”）；
- 匹配率 = 被覆盖的主料数 / 主料总数 × 100，按匹配率降序、缺少数量升序、匹配数量降序、总用时升序排序；只返回至少命中 1 种主料的菜谱；
- 可叠加饮食限制与忌口过滤；返回已有食材、缺少食材、匹配百分比、热量、用时、标签等；前端用匹配卡片展示。整个过程不调用 LLM、不消耗 Token。

### 8. 示例菜谱扩容与旧库增量补种

- `MockRecipeLibrary` 的 `Blueprint` 从 21 道扩充到 **39 道**，新增 18 道菜、11 个菜系，既有原有家常菜/川菜/粤菜/轻食/西餐，也覆盖湘菜、鲁菜、苏菜、浙菜、闽菜、徽菜、东北菜、西北菜、云南菜、日韩料理、东南亚菜；每道菜都包含完整食材、步骤、小贴士与营养估算，并通过 `RecipeValidator` 的结构/范围校验；
- 生成页的菜系选择、菜谱库筛选、一周餐单的菜系偏好与手写菜谱 datalist 都同步扩充到 19 个选项（含“不限”等分组项）；新增菜系关键词（如“湘菜”“东北菜”“冬阴功”）在离线 mock 中也可命中；
- 旧库升级不重建数据：`DataInitializer` 读取 `recipeMapper.findPublishedTitles()` 与 `seedRecipeMapper.findSeedTitles()`，只对“台账中没有且菜谱库中也不存在”的内置蓝图调用 `createRecipe(..., "SEED", null)`；已有标题只补一条 `seed_recipe` 台账，不重复插入菜谱；
- `seed_recipe(seed_title, recipe_id, seeded_at)` 以 `seed_title` 唯一，记录哪些示例已处理；因此后续重启不会重复补种，也不会把用户主动删除的示例再加回来；
- `IngredientCategory` 同时补充了新菜系的食材分类词（如“海蛎”为水产、“笋干”为干货、“鱼露”为调味料、“面粉/糯米”为主食，“草菇/荸荠”为蔬菜水果），保证新菜谱在购物清单与冰箱匹配中的行为一致。

### 9. 游客模式与双层国际化

- **游客边界**：`AuthInterceptor` 按 HTTP 方法与 URI 精确放行只读接口和无鉴权体验接口；游客发起 `POST /api/generations` 时 `userId=null`，`GenerationService` 强制选用独立的 `MockLlmClient` bean 并通过 `RecipeService.previewFromGenerated` 构造不落库的预览 `RecipeDetail`，因此无鉴权入口**不消耗真实模型额度、不污染数据表与生成记录**；写操作（收藏、点赞、评论、手写保存）仍严格返回 401，前端以登录引导弹窗承接，访问个人页时取消导航、留在上一个合法页面。
- **双层国际化**：静态界面文案由 `i18n.js` 的响应式 `langRef` 与 DOM 词典 + 数字正则规则翻译（部分关键组件直接 `computed` 调用 `translateValue()` 确保切语言即时生效，CSS 伪元素 `content` 另以 `html[lang="en"]` 覆盖）；动态菜谱内容由 `TranslationService` 批量调用大模型英译并以 `i18n:recipes-en` 缓存于 Redis（30 天）+ 进程内存，前端 `ensureDynamicContent()` 拉取后注入词典，MutationObserver 自动替换页面文本，新菜谱仅增量补翻。

## 十二、已知限制与可扩展方向

- 营养数据（热量/蛋白质/脂肪/碳水）由大模型估算或离线示例估算，未接入《中国食物成分表》数据库；可扩展 `food_nutrition` 表 + 按食材用量加权重算。
- 离线 Mock 只覆盖 39 个示例蓝图与一个通用兜底，不能替代真实 LLM；演示时可用“番茄牛腩、宫保鸡丁、剁椒鱼头、地三鲜、泰式冬阴功汤、照烧鸡腿饭、过桥米线、新疆大盘鸡”等关键词，也可在菜系下拉里选择新菜系。示例库仍可继续扩充到更多菜系与更多菜品。
- 离线 Mock 的“菜谱改写”是按改写后约束重新挑一道示例菜（或按人数缩放同款），不像真实模型那样逐句保留原菜谱细节；演示“少油/素食/换份量”时效果稳定，其他自由改写建议配置真实模型。
- 一周餐单从已有菜谱库选菜，支持每天单餐「换一道」（保持饮食限制、忌口与热量预算），不自动按用户需求生成新菜；每日热量只是参考，候选菜谱有限时可能明显低于目标。
- 购物清单按“同名 + 同单位”合并，不做“个/克/勺”的跨单位换算；同名不同单位的食材会分两行展示，可后续增加单位换算表。
- 未接入文生图模型生成菜品图（当前用暖色封面 + emoji 视觉）；可作为后续加分项。
- 单管理员、单激活提示词模板；可扩展模板历史版本表、A/B 对比统计、多人协作与菜谱审核流。
- 未做向量检索 / RAG；可接入食谱知识库做检索增强，降低幻觉。
- 生成请求是同步请求；生产环境可改为任务队列 + SSE/WebSocket 推送进度。

---

如果这个项目对你的毕设论文有帮助，建议按 [docs/毕设说明.md](docs/毕设说明.md) 的大纲补充你所在学校要求的格式、参考文献与测试数据；截图可根据自己机器的界面重新截取。
