/* 拾味 · 中英文界面切换（轻量级 DOM 词典翻译，不依赖构建工具）
   策略：以中文原文为 key，切换语言时遍历文本节点与占位属性做整句替换；
   未收录的动态内容（菜名、菜谱正文、用户输入等）回退为原文，保证任何页面都不会因缺词而空白。 */

import { ref } from 'vue';
import { CONTENT_EN } from './content-en.js';

const STORAGE_KEY = 'shiwu_lang';

function readLang() {
  try {
    return localStorage.getItem(STORAGE_KEY) === 'en' ? 'en' : 'zh';
  } catch (e) {
    return 'zh';
  }
}

let lang = readLang();
export const langRef = ref(lang);
/* 动态词典版本号：反向词典（ZH）异步注入后自增，驱动依赖它的组件重新计算 */
export const dictVersion = ref(0);

export function currentLang() {
  return lang;
}

/* 反向词典：英文原文 → 中文译文（英文模式下生成的菜谱，切回中文界面时用）。
   由 /api/i18n/content?lang=zh 动态注入。 */
const ZH = {};

const EN = {
  /* 品牌与导航 */
  '拾味': 'Shiwei',
  '家常菜谱与餐单': 'Home Recipes & Meal Plans',
  '家常菜谱 · 一周餐单': 'Recipes · Weekly Plans',
  '工作台': 'Dashboard',
  '写菜谱': 'Write',
  '菜谱库': 'Recipes',
  '一周餐单': 'Weekly Plan',
  '冰箱推荐': 'Pantry',
  '我的收藏': 'Favorites',
  '写菜谱记录': 'History',
  '写作设置': 'Prompt Studio',
  '社区': 'Community',
  '厨友主页': 'Foodie Profile',
  '好好吃饭，认真生活。': 'Eat well, live well.',
  '一日三餐 · 四季烟火': 'Three meals a day, four seasons of warmth',
  '不时不食，顺季而烹。': 'Eat with the seasons, cook with care.',
  '应季而食 · 本味为上': 'Seasonal first · True flavor above all',
  '一箪一食，皆有来处。': 'Every simple meal has its story.',
  '手作有温度 · 家常亦讲究': 'Handmade warmth · Home cooking, done right',
  '灶上有汤，心中有数。': 'Soup on the stove, calm in the heart.',
  '慢火细炖 · 从容过日子': 'Slow simmer · Take life at ease',
  '人间烟火，最抚人心。': 'Everyday warmth soothes the soul.',
  '围炉而坐 · 灯火可亲': 'Gather round · Home lights are kindest',
  '点一下，换一句联语': 'Click for another saying',
  '在页面空白处点一下，会掉落食材彩蛋；移动鼠标，装饰也会跟着动': 'Click empty space to drop a food surprise; move your mouse to play with the decor',
  '内置家常菜谱 · 无需联网': 'Built-in recipes · Works offline',
  '在线模型': 'Online model',
  '在线写作': 'Live model',
  '状态未知': 'Status unknown',
  '演示模式': 'Demo mode',
  '请检查后端服务': 'Check backend service',
  '普通用户': 'User',
  '系统管理员': 'Administrator',
  '退出登录': 'Sign out',
  '管理员': 'Admin',
  '厨友': 'Foodie',
  '拾味厨友': 'Shiwei foodie',
  /* 通用 */
  '返回': 'Back',
  '返回社区': 'Back to Community',
  '返回菜谱库': 'Back to Recipes',
  '返回餐单列表': 'Back to Plans',
  '加载更多': 'Load more',
  '重新加载': 'Reload',
  '取消': 'Cancel',
  '确认': 'Confirm',
  '保存': 'Save',
  '删除': 'Delete',
  '编辑': 'Edit',
  '导出': 'Export',
  '打印': 'Print',
  '评论': 'Comments',
  '点赞': 'Like',
  '已赞': 'Liked',
  '收藏': 'Save',
  '已收藏': 'Saved',
  '关注': 'Follow',
  '已关注': 'Following',
  '粉丝': 'Followers',
  '道菜谱': 'recipes',
  '发布的菜谱': 'Published recipes',
  '全部动态': 'Latest',
  '关注动态': 'Following',
  '我关注的人': 'People I Follow',
  '厨友之间': 'Among foodies',
  '作者': 'Author',
  '加入于': 'Joined',
  '暂无评论': 'No comments yet',
  '还没有评论，来说说第一句话吧。': 'No comments yet. Be the first to say something.',
  '正在加载评论…': 'Loading comments…',
  '发表评论': 'Post comment',
  '发布中…': 'Posting…',
  '请先写点评论内容。': 'Please write something first.',
  '评论已发布': 'Comment posted',
  '评论已删除': 'Comment deleted',
  '删除这条评论？': 'Delete this comment?',
  '删除后无法恢复。': 'This cannot be undone.',
  '删除评论': 'Delete comment',
  '说点什么…比如做出来的味道、想改的地方（最多 500 字）': 'Say something… how it tasted, what you would change (max 500 chars)',
  '社区还没有菜谱': 'No recipes in the community yet',
  '关注的人还没有发布菜谱': 'People you follow have not posted yet',
  '关注的人还没有发布菜谱。': 'People you follow have not posted yet.',
  '写出第一道菜谱，和大家分享吧。': 'Write the first recipe and share it.',
  '去菜谱库逛逛，点进作者主页关注几位喜欢的厨友吧。': 'Browse recipes and follow authors you like.',
  '去菜谱库': 'Browse Recipes',
  '去菜谱库看看': 'Browse recipes',
  '看看厨友们最近写了什么菜，点个赞、留句话，或者点进作者主页关注 TA。': 'See what foodies are cooking lately — like a dish, leave a comment, or follow an author.',
  '管理我的菜谱': 'Manage my recipes',
  '还没有发布菜谱': 'No recipes yet',
  '等 TA 写出第一道菜谱吧。': 'Wait for their first recipe.',
  '没有找到这位厨友': 'Foodie not found',
  '回到社区': 'Back to Community',
  '已关注这位厨友': 'Followed',
  '已取消关注': 'Unfollowed',
  '正在翻看大家的菜谱…': 'Looking through the community…',
  '社区动态筛选': 'Community feed filter',
  '社区动态暂时没有加载出来': 'Could not load the community feed',
  '正在拜访这位厨友的主页…': 'Visiting this foodie’s profile…',
  '这位厨友不在': 'This foodie is not here',
  '该用户可能不存在或已注销。': 'This user may not exist or has closed the account.',
  '找不到厨友': 'Foodie not found',
  '链接中的用户编号不正确。': 'The user ID in the link is invalid.',
  'TA 的菜谱': 'Their recipes',
  /* 登录注册 */
  '把灵感，': 'Turn an idea',
  '变成一桌好菜。': 'into a table of good food.',
  '欢迎回来': 'Welcome back',
  '登录后继续你的厨房灵感。': 'Sign in to continue cooking.',
  '登录': 'Sign in',
  '注册': 'Sign up',
  '用户名': 'Username',
  '密码': 'Password',
  '昵称': 'Nickname',
  '请输入 3-20 位字母、数字或下划线': '3–20 letters, digits or underscores',
  '3-20 位字母、数字或下划线': '3–20 letters, digits or underscores',
  '想让大家怎么称呼你': 'What should we call you?',
  '请输入密码': 'Enter password',
  '请输入用户名': 'Enter username',
  '请输入昵称': 'Enter nickname',
  '忘记密码？': 'Forgot password?',
  '演示账号': 'Demo accounts',
  '点击填入演示账号': 'Click to fill a demo account',
  '演示账号，点击即可填入': 'Demo accounts — click to fill',
  '家用请先注册新账号': 'Register a new account for personal use',
  '告诉拾味你想吃什么、家里有什么、不吃什么。它会认真写下一份用料清楚、步骤完整的家常菜谱，还会替你核对忌口、份量、时长与热量目标。': 'Tell Shiwei what you feel like eating, what you have at home and what you avoid. It writes a clear, complete home recipe and checks allergies, servings, time and calories for you.',
  '说想法，出菜谱': 'An idea in, a recipe out',
  '从一句“想吃番茄牛腩”开始，得到食材、步骤、小贴士齐全的完整做法。': 'Start with “I feel like tomato beef brisket” and get ingredients, steps and tips.',
  '忌口与饮食限制，记在心上': 'Allergies and diets, remembered',
  '素食、不吃辣、花生过敏……都会认真核对；不合适就带着原因重新想一份。': 'Vegetarian, no spicy, peanut allergy… all checked; if it fails, it retries with the reason.',
  '菜谱、餐单、购物清单，一处打理': 'Recipes, meal plans and shopping lists in one place',
  '排好一周三餐，顺手汇总要买的食材；也能收藏、改写、手动编辑、导出和打印。': 'Plan a week of meals and get the shopping list; save, revise, edit, export and print.',
  '家常味道，细细记下': 'Home flavors, carefully kept',
  '还没有账号？': 'No account yet?',
  '立即注册': 'Sign up now',
  '返回登录': 'Back to sign in',
  '创建账号并登录': 'Create account & sign in',
  '创建你的账号': 'Create your account',
  '注册后会自动登录，开始记录属于你的味道。': 'You will be signed in automatically to start your own recipe book.',
  '默认演示模式：不联网、不填密钥，也能从头到尾试一遍': 'Demo mode by default: try the whole flow with no network or API key',
  '切换主题': 'Toggle theme',
  '切换语言': 'Switch language',
  '切换到夜间模式 / Dark mode': 'Switch to dark mode',
  '切换语言 / Switch language': 'Switch language',
  '登录或注册': 'Sign in or sign up',
  '请稍候…': 'Please wait…',
  '演示账号已填入，点击登录即可进入': 'Demo account filled in — just sign in',
  '请输入用户名。': 'Enter your username.',
  '请输入密码。': 'Enter your password.',
  '用户名需为 3-20 位字母、数字或下划线。': 'Username must be 3–20 letters, digits or underscores.',
  '密码长度至少为 6 位。': 'Password must be at least 6 characters.',
  '请填写一个昵称。': 'Enter a nickname.',
  '注册成功，已自动登录': 'Account created — signed in',
  '操作失败，请稍后重试': 'Something went wrong. Please try again.',
  '操作失败，请稍后再试': 'Something went wrong. Please try again.',
  '已退出登录': 'Signed out',
  '登录状态已失效，请重新登录。': 'Your session has expired. Please sign in again.',
  '无法连接服务器，请确认后端服务已启动，然后刷新页面。': 'Cannot reach the server. Make sure the backend is running, then refresh.',
  '无法连接服务器，请确认后端服务已启动': 'Cannot reach the server. Make sure the backend is running.',
  '请求失败（HTTP 401）': 'Request failed (HTTP 401)',
  '服务器返回了无法识别的数据': 'Unexpected response from the server',
  '页面加载出了点问题': 'Something went wrong',
  '请稍后再试': 'Please try again later',
  '请稍后重试': 'Please try again',
  '回到工作台': 'Back to Dashboard',
  '这里没有菜谱，只有迷路的小厨师': 'Nothing here but a lost little chef',
  '页面地址可能写错了，回到工作台重新出发吧。': 'The address may be wrong. Head back to the dashboard.',
  '出错了': 'Error',
  '正在准备…': 'Preparing…',
  /* 工作台 */
  '番茄牛腩': 'Tomato beef brisket',
  '减脂晚餐': 'Low-cal dinner',
  '10 分钟快手菜': '10-minute quick dish',
  '早餐三明治': 'Breakfast sandwich',
  '番茄炒蛋': 'Tomato scrambled eggs',
  '宫保鸡丁': 'Kung Pao chicken',
  '地三鲜': 'Di San Xian',
  '泰式冬阴功汤': 'Thai Tom Yum soup',
  '一日三餐，四季烟火': 'Three meals a day, four seasons of warmth',
  '今天想吃什么？把想法告诉拾味，很快就有一份可以照着做的菜谱。': 'What are you craving today? Tell Shiwei and you will soon have a recipe to follow.',
  '厨房近况': 'Kitchen overview',
  '写菜谱的趋势': 'Generation trend',
  '浏览全部': 'View all',
  '本周': 'This week',
  '本周 0 次': '0 this week',
  '周': 'Week',
  '把灵感，变成一桌好菜。': 'Turn an idea into a table of good food.',
  '说说你想吃的菜、手边有哪些食材、有什么忌口。拾味会写下一份用料清楚、步骤完整的家常菜谱。': 'Tell Shiwei what you feel like eating, what you have on hand and any dietary restrictions. It will write a clear, complete home recipe.',
  '写一道想吃的菜': 'Write a new dish',
  '菜谱总数': 'Recipes',
  '我的收藏数': 'Favorites',
  '写菜谱次数': 'Generated',
  '写成的比例': 'Success rate',
  '最近上新': 'Recently added',
  '最近写菜谱': 'Recent generations',
  '菜系分布': 'Cuisine mix',
  '道可探索的美味': 'dishes to explore',
  '份私藏的厨房灵感': 'saved kitchen ideas',
  '顺利写成': 'succeeded',
  '生成次数': 'Generations',
  '提前准备': 'Prep',
  '没写成': 'failed',
  '通过核对才算写成': 'Validated drafts only',
  '这一周': 'This week',
  '家里的口味': 'Your taste',
  '菜系风味': 'Cuisine mix',
  '去逛逛': 'Browse',
  '最近记录': 'Recent',
  '最近的记录': 'Recent activity',
  '全部记录': 'All history',
  '还没有记录，去「写菜谱」写下第一道吧。': 'No records yet — write your first recipe.',
  '还没有菜谱': 'No recipes yet',
  '生成第一道菜，或者手动录入一份家传菜谱。': 'Generate your first dish, or write down a family recipe.',
  '开始生成': 'Start generating',
  '还没有菜谱分类数据。': 'No cuisine data yet.',
  '未命名生成任务': 'Untitled generation',
  '正在整理你的厨房…': 'Tidying up your kitchen…',
  '数据概览': 'Overview',
  '拾味首页': 'Shiwei home',
  '主导航': 'Main navigation',
  '打开导航': 'Open navigation',
  '近 7 天生成次数柱状图': 'Generation count over the last 7 days',
  /* 写菜谱 */
  '厨房灵感': 'Kitchen inspiration',
  '试试：': 'Try:',
  '写一份新菜谱': 'Write a new recipe',
  '把想法、食材和忌口告诉拾味，它会认真写成一份可以照着做的菜谱。': 'Tell Shiwei your idea, ingredients and restrictions — it will write a recipe you can actually cook.',
  '生成记录': 'History',
  '先说说想吃什么': 'Start with a craving',
  '今天想吃什么？': 'What do you feel like eating?',
  '必填：菜品想法': 'Required: your idea',
  '菜品想法': 'Dish idea',
  '菜系偏好': 'Cuisine',
  '口味偏好': 'Taste',
  '餐次': 'Meal',
  '难度要求': 'Difficulty',
  '用餐人数': 'Servings',
  '每份热量上限': 'Max calories / serving',
  '总时长上限': 'Max total time',
  '手边现有的食材': 'Ingredients on hand',
  '饮食限制': 'Dietary needs',
  '忌口 / 过敏食材': 'Allergies / avoid',
  '补充要求': 'Extra notes',
  '开始智能生成': 'Generate recipe',
  '拾味正在写菜谱…': 'Shiwei is writing…',
  '再写一道': 'Write another',
  '查看完整菜谱': 'View full recipe',
  '难度': 'Difficulty',
  '份数': 'Servings',
  '用这些食材让 AI 创作': 'Let AI create with these',
  '生成失败，原因已记录': 'Generation failed; reason saved',
  '菜谱已生成并保存到菜谱库': 'Recipe generated and saved',
  '不限': 'Any',
  '可选': 'Optional',
  '分钟': 'min',
  '可多选': 'Multiple choices',
  '可选，按回车添加': 'Optional — press Enter to add',
  '填写后拾味会尽量围绕这些食材来写。': 'Shiwei will try to build the recipe around these.',
  '「素食」按蛋奶素处理；选择后会由规则引擎扫描菜名、食材与步骤，确保没有冲突。': '“Vegetarian” means lacto-ovo; the rule engine scans the title, ingredients and steps to make sure nothing conflicts.',
  '例如：花生、香菜、海鲜。系统会检查生成结果中是否出现这些食材，出现则自动重试或判定失败。': 'E.g. peanut, cilantro, seafood. Results are checked for these; if found, the model retries or the draft is rejected.',
  '营养数据为估算值，仅供参考；严重过敏请以实际配料为准。': 'Nutrition values are estimates only. For severe allergies, always check the actual ingredients.',
  '例如：番茄牛腩、适合孩子的晚餐、减脂午餐…': 'E.g. tomato beef brisket, kid-friendly dinner, light lunch…',
  '输入后按回车添加，也可以用逗号分隔': 'Press Enter or separate with commas',
  '例如：少油少盐、只有一口炒锅、想要下饭一点…': 'E.g. less oil and salt, only a frying pan, extra rice-friendly…',
  '减少一人份': 'Decrease servings',
  '增加一人份': 'Increase servings',
  '菜谱是怎么写出来的': 'How a recipe is written',
  '从想法到菜谱': 'From idea to recipe',
  '写下想法': 'Share your idea',
  '把想吃的菜、人数、忌口与热量目标整理清楚': 'Clarify the dish, servings, restrictions and calorie goal',
  '认真写菜谱': 'Write the recipe',
  '按家常做法写出食材、步骤、小贴士与营养估算': 'Draft ingredients, steps, tips and nutrition',
  '整理成菜谱': 'Shape the draft',
  '把用量、单位和顺序整理清楚，方便照着下厨': 'Normalize amounts, units and order for cooking',
  '核对要求': 'Check constraints',
  '检查忌口、饮食限制、份数、时长与热量上限': 'Verify allergies, diet, servings, time and calories',
  '收进菜谱本': 'Save to your book',
  '把菜谱和食材步骤保存好，也记下这次写菜谱的经过': 'Store the recipe and log the generation run',
  '草稿只是“候选菜谱”。只有通过格式解析与全部硬性规则校验，才会收进菜谱库；不合格时会带着原因重新写一遍。': 'A draft is only a candidate. It enters your library after format parsing and every hard rule passes; otherwise it is rewritten with the reasons.',
  '让结果更好的小技巧': 'Tips for better results',
  '想法越具体越好，比如“两人份的川菜小炒，不辣”。': 'Be specific, e.g. “Sichuan stir-fry for two, not spicy”.',
  '有忌口一定要写，规则引擎会替你检查，但安全信息仍需自行核对。': 'Always list dietary restrictions; the rules check them, but verify safety yourself.',
  '设置时长和热量上限时留一点余量，过紧的限制可能导致候选菜谱被拒绝。': 'Leave some headroom on time and calorie limits; tight limits may get drafts rejected.',
  '请先告诉拾味你想做什么菜。': 'Tell Shiwei what you feel like cooking first.',
  '生成请求失败，请稍后重试': 'Generation request failed. Please try again.',
  '生成请求没有成功发出': 'Could not send the request',
  '写好啦，已经收进菜谱库': 'Done — saved to your recipes',
  '这次没写成': 'Not this time',
  '这次没能写出一份合格的菜谱': 'No valid recipe this time',
  '生成结果未通过校验。': 'The result did not pass validation.',
  '查看生成记录': 'View history',
  '食材': 'Ingredients',
  '步骤': 'Steps',
  '已通过忌口、饮食限制、份数、时长与热量规则校验': 'Validated for allergies, diet, servings, time and calories',
  /* 菜谱库 */
  '搜索菜谱、食材或标签…': 'Search recipes, ingredients or tags…',
  '搜索菜名、简介或标签…': 'Search by name, summary or tag…',
  '搜索菜谱': 'Search recipes',
  '清空搜索': 'Clear search',
  '菜系': 'Cuisine',
  '全部菜系': 'All cuisines',
  '按菜系筛选': 'Filter by cuisine',
  '难度筛选': 'Difficulty',
  '全部难度': 'All levels',
  '按难度筛选': 'Filter by difficulty',
  '排序': 'Sort',
  '排序方式': 'Sort by',
  '最新发布': 'Newest',
  '最受欢迎': 'Most popular',
  '最近更新': 'Recently updated',
  '最新收录': 'Newest',
  '热量从低到高': 'Calories: low to high',
  '用时从短到长': 'Time: short to long',
  '快捷标签': 'Quick tags',
  '清空筛选': 'Clear filters',
  '只看我的': 'Mine only',
  '仅看收藏': 'Saved only',
  '共': 'Total',
  '上一页': 'Previous',
  '下一页': 'Next',
  '分页': 'Pagination',
  '没有找到相关菜谱': 'No matching recipes',
  '换个关键词或筛选条件试试。': 'Try another keyword or filter.',
  '珍藏的味道': 'Saved flavors',
  '我的菜谱本': 'My recipe book',
  '把喜欢的味道留在这里，随时回来翻一翻。': 'Keep the flavors you love here and come back anytime.',
  '家常示例、写出来的新菜与手写菜谱都在这里。慢慢翻，找到今天的那一道。': 'Sample dishes, generated recipes and handwritten ones all live here. Browse slowly and find today’s dish.',
  '还没有收藏的菜谱': 'No saved recipes yet',
  '在菜谱库中点亮爱心，喜欢的味道就会出现在这里。': 'Tap the heart on any recipe and it will show up here.',
  '去逛逛菜谱库': 'Browse recipes',
  '收藏里没有符合条件的菜谱': 'No saved recipes match',
  '试试换一个关键词，或者清空筛选条件。': 'Try another keyword or clear the filters.',
  '没有找到符合条件的菜谱': 'No matching recipes',
  '换个关键词，或者放宽筛选条件试试。': 'Try another keyword or loosen the filters.',
  '菜谱库还是空的': 'Your recipe book is empty',
  '从一道菜开始，搭建属于你的数字厨房。': 'Start with one dish and build your digital kitchen.',
  '正在加载…': 'Loading…',
  '加载失败': 'Failed to load',
  '菜谱加载失败': 'Could not load recipes',
  '快捷菜': 'Quick',
  /* 菜谱详情 */
  '菜谱详情': 'Recipe',
  '约': 'About',
  '人份': 'servings',
  '热量待估算': 'Calories TBD',
  '次浏览': 'views',
  '智能生成': 'AI generated',
  '家常示例': 'Sample',
  '家常示例菜谱': 'Sample recipe',
  '手写菜谱': 'Handwritten',
  '选择份数': 'Servings',
  '食材清单': 'Ingredients',
  '备料清单': 'Prep list',
  '烹饪步骤': 'Steps',
  '厨房小贴士': 'Tips',
  '营养估算': 'Nutrition',
  '营养参考': 'Nutrition ref',
  '每份': 'per serving',
  '蛋白质': 'Protein',
  '脂肪': 'Fat',
  '碳水化合物': 'Carbs',
  '碳水': 'Carbs',
  '热量与宏量营养素为模型估算值，仅供日常饮食参考，不作为医疗或营养处方依据。': 'Calories and macros are estimates for general reference only, not medical advice.',
  '数值自洽': 'Consistent',
  '偏差待核': 'Check deviation',
  '样本不足': 'Insufficient data',
  '与本地食材成分表独立核算结果一致': 'Matches the independent estimate from the local food table',
  '与独立核算偏差较大，建议核对用量': 'Large gap vs. the independent estimate — check amounts',
  '可折算用量的食材不足，未作偏差判断': 'Too few measurable ingredients to judge',
  '做法': 'Method',
  '想换个做法': 'Try a variation',
  '让拾味改一改这道菜': 'Ask Shiwei to revise this dish',
  '说出想改的地方，会另存为一份新菜谱，原来的这道不会被改动。': 'Describe the change; a new recipe is saved and this one stays untouched.',
  '在原菜谱基础上改写': 'Revise from the original',
  '改写菜谱': 'Revise recipe',
  '改写中…': 'Revising…',
  '版本链': 'Version chain',
  '还可以试试': 'You may also like',
  '相似菜谱': 'Similar recipes',
  '相似菜谱推荐': 'Similar recipes',
  '创建者': 'Author',
  '收录时间': 'Added',
  '菜谱来源': 'Source',
  '使用模型': 'Model',
  '最近更新': 'Updated',
  '已通过忌口、饮食限制、份数、时长与热量校验': 'Validated for allergies, diet, servings, time and calories',
  '收藏菜谱': 'Save recipe',
  '取消收藏': 'Remove from favorites',
  '已加入收藏': 'Saved to favorites',
  '已取消收藏': 'Removed from favorites',
  '收藏操作失败': 'Could not update favorites',
  '切换到日间模式 / Light mode': 'Switch to light mode',
  '请刷新重试': 'Please refresh and try again',
  '换一道失败，请稍后再试': 'Swap failed. Please try again.',
  '保存勾选状态失败': 'Could not save the checked state',
  '购物清单已经全部是未勾选状态': 'All shopping items are already unchecked',
  '已取消全部勾选': 'All items unchecked',
  '操作失败，请刷新后重试': 'Something went wrong. Please refresh and try again.',
  '购物清单已开始下载': 'Shopping list download started',
  '点赞或取消点赞': 'Like or unlike',
  '收藏或取消收藏': 'Save or remove from favorites',
  '换算当前展示的食材用量，不会修改已保存的菜谱': 'Scale the displayed amounts only; the saved recipe is unchanged',
  '用 +/- 调整份数，可换算食材用量（仅影响当前显示）。': 'Use +/− to scale servings and ingredient amounts (display only).',
  '最初的版本': 'First version',
  '改写自': 'Adapted from',
  '改写版本': 'Revision versions',
  '同用': 'Also uses',
  '没有找到这道菜谱': 'Recipe not found',
  '链接中的菜谱编号不正确。': 'The recipe ID in the link is invalid.',
  '正在摆盘…': 'Plating…',
  '这道菜谱不见了': 'This recipe is gone',
  '它可能已被作者删除，或者链接有误。': 'The author may have deleted it, or the link is wrong.',
  '菜谱不存在': 'Recipe not found',
  '这道菜还没有写简介。': 'No summary yet.',
  '匿名厨友': 'Anonymous foodie',
  '适量': 'to taste',
  '厨友交流': 'Foodie talk',
  '少油少盐一点': 'Less oil and salt',
  '做成素食版': 'Make it vegetarian',
  '换成不辣的做法': 'Make it not spicy',
  '例如：少油一点、把牛肉换成鸡胸肉、做成素食版、份量改成 3 人份…': 'E.g. less oil, swap beef for chicken breast, make it vegetarian, change to 3 servings…',
  '例如：少油少盐、只有一口炒锅、想要下饭一点…': 'E.g. less oil and salt, only a frying pan, extra rice-friendly…',
  '改写后仍会核对份数、饮食限制与时长热量；不满意可以再改一次。': 'Servings, diet, time and calories are still checked after revising; not happy? Revise again.',
  '请先说说想怎么改这道菜。': 'Tell Shiwei how you want to change this dish.',
  '正在改写菜谱…': 'Revising recipe…',
  '已经改好啦，正在打开新菜谱': 'Revised — opening the new recipe',
  '这次改写没有成功，可以换个说法再试一次。': 'The revision did not succeed. Try wording it differently.',
  '这次改写没有成功': 'The revision did not succeed',
  '改写失败，请稍后再试': 'Revision failed. Please try again.',
  '改写失败': 'Revision failed',
  '已点赞': 'Liked',
  '已取消点赞': 'Like removed',
  '点赞失败，请稍后再试': 'Could not like. Please try again.',
  '评论加载失败：': 'Could not load comments: ',
  '发布失败，请稍后再试': 'Posting failed. Please try again.',
  'Markdown 菜谱已开始下载': 'Markdown recipe download started',
  '导出失败': 'Export failed',
  '删除这道菜谱？': 'Delete this recipe?',
  '确认删除': 'Delete',
  '菜谱已删除': 'Recipe deleted',
  '删除失败': 'Delete failed',
  /* 编辑器 */
  '手写一份菜谱': 'Write a recipe by hand',
  '把你的拿手菜写下来。手写菜谱和写出来的菜谱放在同一个菜谱本里，方便统一查找和管理。': 'Write down your signature dish. Handwritten recipes sit in the same book as generated ones.',
  '修改菜谱': 'Edit recipe',
  '编辑菜谱': 'Edit recipe',
  '手动录入': 'Manual entry',
  '修改食材与步骤后保存，更新会立即生效。': 'Edit ingredients and steps, then save — changes take effect immediately.',
  '基本资料': 'Basics',
  '基本信息': 'Basic info',
  '菜谱标题': 'Recipe title',
  '一句话简介': 'One-line summary',
  '选填，不超过 500 字': 'Optional, up to 500 characters',
  '准备时间': 'Prep time',
  '烹饪时间': 'Cook time',
  '份量': 'Servings',
  '每份热量': 'Calories per serving',
  'g / 份': 'g / serving',
  '标签': 'Tags',
  '用逗号分隔，最多 10 个': 'Comma separated, up to 10',
  '用量可以填数字或留空表示“适量”。': 'Enter a number, or leave blank for “to taste”.',
  '按实际操作顺序填写，每一步写清楚火力、动作和时间。': 'Write steps in cooking order, with heat, action and time.',
  '添加步骤': 'Add step',
  '小贴士': 'Tips',
  '每行一条小贴士': 'One tip per line',
  '选填，最多 10 条': 'Optional, up to 10',
  '保存前检查': 'Before saving',
  '菜谱标题和至少一项食材是必填的。': 'A title and at least one ingredient are required.',
  '用量为空时，请把单位写为“适量”。': 'If the amount is blank, set the unit to “to taste”.',
  '至少填写一个步骤，步骤顺序就是实际下锅顺序。': 'Add at least one step; the order is the cooking order.',
  '保存后菜谱会立即出现在菜谱库中，可以随时回来编辑或删除。': 'The recipe appears in your library right after saving and can be edited or deleted anytime.',
  '保存菜谱': 'Save recipe',
  '保存修改': 'Save changes',
  '返回菜谱详情': 'Back to recipe',
  '正在准备编辑器…': 'Preparing editor…',
  '这道菜谱暂时不能编辑': 'This recipe cannot be edited',
  '只有菜谱的作者或管理员可以修改它。你仍然可以查看完整做法，或生成一份属于自己的菜谱。': 'Only the author or an admin can edit it. You can still view the recipe or generate your own.',
  '查看菜谱': 'View recipe',
  '给这道菜起个名字': 'Name this dish',
  '用一两句话介绍这道菜的风味与亮点。': 'Describe the flavor and highlights in a sentence or two.',
  '家常菜': 'Home-style',
  '选填': 'Optional',
  '快手菜, 下饭菜, 蛋奶素': 'Quick, rice-friendly, lacto-ovo',
  '食材名称，如 番茄': 'Ingredient, e.g. tomato',
  '食材名称': 'Ingredient name',
  '用量': 'Amount',
  '单位': 'Unit',
  '备注': 'Note',
  '备注，如 切块': 'Note, e.g. cubed',
  '删除这项食材': 'Remove this ingredient',
  '写清楚这一步做什么，比如：番茄切块，鸡蛋打散。': 'Describe this step, e.g. cube the tomatoes, beat the eggs.',
  '时长': 'Duration',
  '步骤时长（分钟）': 'Step duration (minutes)',
  '删除这一步': 'Remove this step',
  '例如：番茄选熟透的，更容易炒出沙。': 'E.g. use ripe tomatoes for a richer sauce.',
  '正在保存…': 'Saving…',
  '菜谱已更新': 'Recipe updated',
  '菜谱已保存到菜谱库': 'Recipe saved to your library',
  '保存失败，请稍后重试': 'Save failed. Please try again.',
  '请检查表单内容': 'Please check the form',
  '请填写菜谱标题。': 'Enter a recipe title.',
  '至少需要一项食材。': 'Add at least one ingredient.',
  '至少需要填写一个步骤。': 'Add at least one step.',
  /* 一周餐单 */
  '这一周，好好吃饭': 'Eat well this week',
  '按人数和口味，从菜谱库里排好一日三餐；需要买的食材会自动汇成一张购物清单。': 'Arrange three meals a day from your recipes by servings and taste; needed ingredients become a shopping list.',
  '冰箱里有什么': 'What is in the fridge',
  '先定几个小目标': 'Set a few goals',
  '安排新餐单': 'New meal plan',
  '从菜谱库智能编排': 'Auto-arranged from your recipes',
  '餐单名称': 'Plan name',
  '可不填': 'Optional',
  '从哪一天开始': 'Start date',
  '安排几天': 'Days',
  '每日热量参考': 'Daily calorie target',
  '安排一周的三餐': 'Plan your week of meals',
  '开始日期': 'Start date',
  '天数': 'Days',
  '生成餐单': 'Create plan',
  '餐单列表': 'Plans',
  '餐单详情': 'Plan',
  '回到餐单列表': 'Back to plans',
  '打印餐单': 'Print plan',
  '删除餐单': 'Delete plan',
  '天的餐单': 'day plan',
  'kcal / 人': 'kcal / person',
  '参考目标': 'Target',
  '按每道菜标注值累加 / 人': 'Sum of labeled values / person',
  '换一道': 'Swap',
  '正在换…': 'Swapping…',
  '早餐': 'Breakfast',
  '午餐': 'Lunch',
  '晚餐': 'Dinner',
  '加餐': 'Snack',
  '购物清单': 'Shopping list',
  '要买的东西都在这里': 'Everything to buy',
  '常备调料': 'Pantry staples',
  '家里有的话不用专门买': 'no need to buy if you have them',
  '全部取消勾选': 'Uncheck all',
  '导出购物清单': 'Export list',
  '同一种食材、同一个单位会合并数量；盐、油、糖、酱油等常备调料折叠在清单底部，不计入采购进度。勾选即表示“已有 / 已买”。': 'Same ingredient and unit are merged; staples like salt, oil, sugar and soy sauce are folded at the bottom and excluded from progress. Tick means you have it.',
  '这份餐单暂时没有需要购买的食材。': 'Nothing to buy for this plan.',
  '这一周，好好吃饭': 'Eat well this week',
  '例如：下周的清淡餐': 'E.g. light meals next week',
  '例如 1800': 'e.g. 1800',
  '例如：花生、香菜': 'e.g. peanut, cilantro',
  '忌口食材': 'Ingredients to avoid',
  '用逗号分隔，可选': 'Comma separated, optional',
  '可多选，会严格过滤菜谱': 'Multiple choices; strictly filtered',
  '餐单只从菜谱库里挑菜，不联网也能用。会尽量贴近热量参考、错开重复，并优先为早餐安排早餐类的菜谱。': 'Plans only use recipes in your library and work offline. They aim for the calorie target, avoid repeats and prefer breakfast dishes for breakfast.',
  '生成后可以逐日查看，购物清单也会一起准备好。': 'Review day by day after creating; the shopping list is prepared too.',
  '已经收好的安排': 'Saved plans',
  '我的餐单': 'My plans',
  '编排时的小心思': 'How the planner thinks',
  '早餐优先选带“早餐”标签或粥、三明治、酸奶杯这类菜谱。': 'Breakfast favors dishes tagged breakfast or porridge, sandwiches and yogurt cups.',
  '每日热量参考会按早 25%、午 40%、晚 35% 分配到每一餐的选择里。': 'The daily calorie target is split 25% breakfast, 40% lunch, 35% dinner.',
  '同一道菜会尽量避免连续出现；饮食限制与忌口是硬过滤，不会被放宽。': 'Dishes avoid repeating back-to-back; diet and allergy filters are hard rules.',
  '用餐人数只影响购物清单的食材用量，不影响每人热量。': 'Servings only scale shopping amounts, not calories per person.',
  '还没有餐单。': 'No plans yet.',
  '在左边定好天数，点一下“生成餐单”试试。': 'Set the days on the left and hit “Create plan”.',
  '删除这份餐单？': 'Delete this plan?',
  '餐单和已经勾选的购物清单记录会一并删除，菜谱库里的菜谱不会受影响。': 'The plan and its checked shopping records will be removed; recipes are unaffected.',
  '餐单已删除': 'Plan deleted',
  '请选择开始的日期。': 'Choose a start date.',
  '每日热量参考需为 800 到 5000 之间的整数，也可以留空。': 'Daily calorie target must be an integer from 800 to 5000, or left blank.',
  '忌口食材最多填写 12 项。': 'Up to 12 ingredients to avoid.',
  '餐单加载失败': 'Could not load plans',
  '正在安排一日三餐…': 'Arranging the week…',
  '餐单已经排好啦': 'Your meal plan is ready',
  '餐单生成失败，请稍后再试': 'Could not create the plan. Please try again.',
  '删除这份餐单': 'Delete this plan',
  '餐单天数': 'Plan days',
  '减少一人': 'Decrease servings',
  '增加一人': 'Increase servings',
  '餐单详情': 'Plan',
  '没有找到这份餐单': 'Plan not found',
  '链接中的餐单编号不正确。': 'The plan ID in the link is invalid.',
  '这份餐单找不到了': 'This plan is gone',
  '它可能已经被删除，或者不属于当前账号。': 'It may have been deleted or belongs to another account.',
  '餐单不存在': 'Plan not found',
  '正在摆好这一周的餐桌…': 'Setting the table for the week…',
  '这一天的菜谱暂时找不到了，可以删除餐单后重新安排。': 'Recipes for this day are missing; delete the plan and create a new one.',
  '保持饮食限制与忌口不变，换一道别的菜': 'Swap for another dish while keeping diet and restrictions',
  '当日营养估算': 'Daily nutrition estimate',
  '每日餐单': 'Daily plan',
  '蔬菜水果': 'Vegetables & fruit',
  '肉蛋': 'Meat & eggs',
  '乳制品': 'Dairy',
  '主食': 'Staples',
  '调味料': 'Seasonings',
  '正在翻菜谱库…': 'Searching your recipes…',
  '餐单只使用菜谱库里已有的菜，不联网也能用。对某一顿不满意，可以点菜卡下方的「换一道」单独重排；想吃新菜时，可以先去「写菜谱」再回来重新安排。': 'Plans only use recipes in your library and work offline. Tap “Swap” under a meal to change just that one; to add new dishes, write one first and come back.',
  /* 冰箱推荐 */
  '冰箱里有什么？': 'What is in your fridge?',
  '打开冰箱看看': 'Open the fridge',
  '先把食材放进来': 'Add your ingredients first',
  '打开冰箱，随手搭配': 'Mix and match what you have',
  '把现有的食材放进来，拾味会按“能做的程度”给菜谱排一排，还会告诉你差哪几样。': 'Add what you have and Shiwei will rank recipes you can almost make, plus what is missing.',
  '现有食材': 'On-hand ingredients',
  '添加食材': 'Add ingredient',
  '按回车、逗号或失焦添加': 'Enter, comma or blur to add',
  '看看能做什么': 'Find dishes',
  '常备：': 'Common:',
  '匹配是怎么算的': 'How matching works',
  '只看每道菜的主料，常备调味料不算“缺”。': 'Counts only main ingredients; pantry staples never count as missing.',
  '“西红柿 = 番茄”“马铃薯 = 土豆”，常见别名会认成同一种。': 'Common aliases, such as tomato / potato, are treated as the same ingredient.',
  '按主料覆盖率排序：能做的排前面，同样匹配时缺得越少越靠前。': 'Sorted by main-ingredient coverage: usable dishes first, fewer missing items ahead.',
  '点开菜谱就能看完整做法；想换口味，还能在详情里让拾味改写。': 'Open a recipe for the full method; revise it in the detail page if you want a twist.',
  '正在比对食材，翻一翻菜谱库…': 'Matching ingredients against the library…',
  '安排一周餐单': 'Plan the week',
  '写一道新菜': 'Write a new dish',
  '可选，会过滤掉不符合的菜谱': 'Optional; filters out recipes that do not fit',
  '只推荐菜谱库里已有的菜谱。盐、油、糖等常备调味料和清水不计入缺少食材。': 'Only recipes already in your library. Staples like salt, oil and sugar and water do not count as missing.',
  '比如 番茄、鸡蛋、土豆…': 'e.g. tomato, egg, potato…',
  '正在翻菜谱库…': 'Searching your recipes…',
  '用': 'With',
  '种食材，找到': 'ingredients, found',
  '道可以做的菜': 'dishes you can cook',
  '食材匹配': 'Match',
  '现有食材就能做': 'Ready with what you have',
  '已有：': 'Have: ',
  '还差：': 'Missing: ',
  '看看能做些什么': 'What you can cook',
  '暂时没有匹配的菜谱': 'No matching recipes yet',
  '可以换几种食材，或者去掉一些饮食限制；也可以直接去写一道新菜。': 'Try different ingredients or relax a diet filter; you can also write a new dish.',
  '正在比对食材，翻一翻菜谱库…': 'Matching ingredients against the library…',
  '正在加载…': 'Loading…',
  '匹配失败，请稍后再试': 'Matching failed. Please try again.',
  '没有找到匹配的菜谱，试试别的食材': 'No matching recipes — try other ingredients',
  '请先添加至少一种现有食材，比如番茄、鸡蛋、土豆。': 'Add at least one ingredient first, e.g. tomato, egg, potato.',
  '先放几样食材，再让拾味用它们创作一道新菜。': 'Add a few ingredients first, then let Shiwei create a new dish.',
  /* 历史 / 提示 / 通用 */
  '写菜谱记录': 'Generation history',
  '写菜谱的足迹': 'Your cooking trail',
  '每一次写菜谱都有记录：用了什么模式、试了几次、花了多久、结果如何，都能在这里回看。': 'Every generation is logged: mode, attempts, latency and outcome.',
  '仅展示你自己的生成记录': 'Only your own generations',
  '还没有生成记录': 'No generations yet',
  '完成第一次写菜谱后，这里会留下尝试次数、耗时和校验结果的完整记录。': 'After your first generation, attempts, latency and validation results appear here.',
  '去写第一道菜': 'Write your first dish',
  '生成记录加载失败': 'Could not load history',
  '状态': 'Status',
  '成功': 'Success',
  '失败': 'Failed',
  '写好了': 'Done',
  '查看生成的菜谱': 'View generated recipe',
  '生成的菜谱已被删除': 'The generated recipe was deleted',
  '生成失败，原因未知': 'Generation failed; reason unknown',
  'tokens 未统计': 'tokens n/a',
  '保存偏好': 'Save preferences',
  '已带入上次的偏好，可继续修改': 'Last preferences loaded — feel free to adjust',
  '已带入冰箱里的食材，可继续补充': 'Fridge ingredients loaded — add more if you like',
  '夜间': 'Night',
  '日间': 'Day',
  'EN': 'EN',
  '中文': '中文',
  /* Prompt Studio */
  '仅管理员可以访问': 'Admins only',
  '提示词模板属于系统级配置。普通用户仍然可以正常生成、收藏和管理自己的菜谱。': 'Prompt templates are system-wide settings. Regular users can still generate and manage their own recipes.',
  '正在读取当前提示词模板…': 'Loading the active prompt template…',
  '提示词模板加载失败': 'Could not load prompt templates',
  '后台设置 · 管理员': 'Admin settings',
  '这里保存着写菜谱时给模型的说明文字。改了以后保存，下一次写菜谱就会按新的说明来。': 'These are the instructions given to the model when writing recipes. Save changes and the next generation uses them.',
  '模板名称': 'Template name',
  '最近保存': 'Last saved',
  '系统提示词': 'System prompt',
  '角色设定 + 硬性规则 + JSON Schema': 'Role + hard rules + JSON schema',
  '用户提示词模板': 'User prompt template',
  '使用 {{变量名}} 注入本次请求的约束': 'Use {{variables}} to inject this request’s constraints',
  '保存并发布新版本': 'Save and publish version',
  '恢复默认模板': 'Restore default',
  '可用变量': 'Available variables',
  '在“用户提示词模板”中使用双花括号占位，如 {{idea}}；生成时会被替换为本次请求的真实内容。': 'Use double-brace placeholders in the user template, e.g. {{idea}}; they are replaced with this request’s values.',
  '菜品想法 / 目标': 'Dish idea / goal',
  '现有食材，顿号分隔': 'On-hand ingredients, comma separated',
  '用餐人数，必须与生成结果一致': 'Servings; must match the result',
  '准备 + 烹饪的总时长上限': 'Max total prep + cook time',
  '饮食限制，顿号分隔': 'Dietary needs, comma separated',
  '忌口 / 过敏食材，顿号分隔': 'Allergies / avoid, comma separated',
  '代码层的硬性兜底': 'Hard checks in code',
  '提示词可以优化表达，但安全与约束不只依赖模型自觉。无论模板怎么改，下面这些规则都会在解析后由 Java 代码再次校验：': 'Prompts guide the model, but safety and constraints do not rely on the model alone. Whatever the template says, Java validates these after parsing:',
  '返回内容必须是合法 JSON，且字段完整、数量合理': 'Output must be valid JSON with complete fields and sensible counts',
  '忌口食材不能出现在菜名、简介、食材、备注或步骤中': 'Avoided ingredients must not appear in title, summary, ingredients, notes or steps',
  '素食、纯素、无麸质、清真、不吃辣等饮食限制按禁忌词表检查': 'Vegetarian, vegan, gluten-free, halal, no-spicy and other diets are checked against keyword lists',
  '份数、难度、时长上限、每份热量上限必须与需求一致': 'Servings, difficulty, time and calorie limits must match the request',
  '校验不通过时，把错误原因带回给模型自动重试；仍失败则记录为 FAILED': 'On validation failure the reasons go back to the model for a retry; still failing is logged as FAILED',
  '版本说明': 'Versioning',
  '每次保存或恢复默认都会让版本号自动 +1；生成记录中会保存当时使用的 promptVersion，便于对比不同提示词的效果与成功率。': 'Every save or reset bumps the version by 1; generation records store the promptVersion used so you can compare results.',
  '模板名称不能为空。': 'Template name cannot be empty.',
  '系统提示词不能为空。': 'System prompt cannot be empty.',
  '用户提示词模板不能为空。': 'User prompt template cannot be empty.',
  'Temperature 应在 0 到 1.5 之间。': 'Temperature should be between 0 and 1.5.',
  'Max Tokens 应为 200 到 8000 之间的整数。': 'Max Tokens should be an integer from 200 to 8000.',
  '恢复默认提示词模板？': 'Restore the default prompt template?',
  '当前的自定义提示词将被内置的默认模板覆盖，版本号会自动 +1。已保存的其他数据不受影响。': 'Your custom prompts will be replaced by the built-in default and the version increments by 1. Other data is unaffected.',
  '恢复默认': 'Restore default',
  '恢复默认模板失败': 'Could not restore the default template',
  /* 常见食材（展示用，非强制） */
  '番茄': 'Tomato',
  '西红柿': 'Tomato',
  '鸡蛋': 'Egg',
  '土豆': 'Potato',
  '鸡胸肉': 'Chicken breast',
  '西兰花': 'Broccoli',
  '豆腐': 'Tofu',
  '牛肉': 'Beef',
  '虾仁': 'Peeled shrimp',
  '青椒': 'Green pepper',
  '香菇': 'Shiitake',
  '生菜': 'Lettuce',
  '姜': 'Ginger',
  '葱': 'Scallion',
  '胡萝卜': 'Carrot',
  '香蕉': 'Banana',
  '草莓': 'Strawberry',
  '豆皮': 'Tofu skin',
  '豆芽': 'Bean sprouts',
  '韭菜': 'Chives',
  '小葱': 'Scallion',
  '洋葱': 'Onion',
  '大蒜': 'Garlic',
  '火腿片': 'Ham slices',
  '五花肉': 'Pork belly',
  '去骨鸡腿': 'Boneless chicken thigh',
  '猪里脊肉': 'Pork loin',
  '鹌鹑蛋': 'Quail eggs',
  '鸡汤': 'Chicken stock',
  '三黄鸡': 'Free-range chicken',
  '无糖酸奶': 'Plain yogurt',
  '全麦吐司': 'Whole-wheat toast',
  '米饭': 'Steamed rice',
  '即食燕麦片': 'Instant oats',
  '米线': 'Rice noodles',
  '面粉': 'Flour',
  '宽面条': 'Wide noodles',
  '沙拉酱': 'Salad dressing',
  '蜂蜜': 'Honey',
  '白芝麻': 'White sesame',
  '熟白芝麻': 'Toasted sesame',
  '郫县豆瓣酱': 'Pixian chili bean paste',
  '番茄酱': 'Ketchup',
  '盐': 'Salt',
  '黑胡椒碎': 'Cracked black pepper',
  '冰糖': 'Rock sugar',
  '生抽': 'Light soy sauce',
  '老抽': 'Dark soy sauce',
  '料酒': 'Cooking wine',
  '八角': 'Star anise',
  '白胡椒粉': 'White pepper',
  '香油': 'Sesame oil',
  '土豆淀粉': 'Potato starch',
  '白醋': 'White vinegar',
  '干辣椒': 'Dried chili',
  '花椒': 'Sichuan pepper',
  '白糖': 'Sugar',
  '淀粉': 'Starch',
  '大虾': 'Prawns',
  '草菇': 'Straw mushrooms',
  '香茅': 'Lemongrass',
  '南姜': 'Galangal',
  '柠檬叶': 'Kaffir lime leaves',
  '小米辣': 'Bird’s eye chili',
  '鱼露': 'Fish sauce',
  '柠檬': 'Lemon',
  '椰浆': 'Coconut milk',
  '冬阴功酱': 'Tom Yum paste',
  '香菜': 'Cilantro',
  '食用油': 'Cooking oil',
  '清水': 'Water',
  '白砂糖': 'Sugar',
  /* 常见菜系 / 口味 / 难度 / 标签 / 饮食限制 */
  '家常': 'Home-style',
  '川菜': 'Sichuan',
  '粤菜': 'Cantonese',
  '湘菜': 'Hunan',
  '鲁菜': 'Shandong',
  '苏菜': 'Jiangsu',
  '浙菜': 'Zhejiang',
  '闽菜': 'Fujian',
  '徽菜': 'Anhui',
  '东北菜': 'Northeastern',
  '西北菜': 'Northwestern',
  '云南菜': 'Yunnan',
  '日韩料理': 'Japanese & Korean',
  '东南亚菜': 'Southeast Asian',
  '西餐': 'Western',
  '轻食': 'Light meals',
  '其他': 'Other',
  '清淡': 'Light',
  '酸甜': 'Sweet & sour',
  '香辣': 'Spicy & fragrant',
  '咸鲜': 'Savory',
  '麻辣': 'Numbing spicy',
  '甜香': 'Sweet',
  '简单': 'Easy',
  '中等': 'Medium',
  '进阶': 'Advanced',
  '快手菜': 'Quick',
  '高蛋白': 'High protein',
  '低卡': 'Low calorie',
  '下饭菜': 'Rice-friendly',
  '汤羹': 'Soup',
  '蛋奶素': 'Lacto-ovo',
  '素食': 'Vegetarian',
  '纯素': 'Vegan',
  '无乳制品': 'Dairy-free',
  '无蛋': 'Egg-free',
  '无麸质': 'Gluten-free',
  '清真': 'Halal',
  '不吃辣': 'No spicy',
  '无坚果': 'Nut-free',
  '无海鲜': 'Seafood-free',
  /* 单位 */
  '只': 'pcs',
  '根': 'stalks',
  '片': 'slices',
  '个': 'pcs',
  '颗': 'pcs',
  '瓣': 'cloves',
  '块': 'pieces',
  '段': 'segments',
  '勺': 'tbsp',
  '棵': 'heads',
  '条': 'strips',
  '张': 'sheets',
  '枚': 'pcs',
  '盒': 'boxes',
  '袋': 'bags',
  '瓶': 'bottles',
  '杯': 'cups',
  '碗': 'bowls',
  '把': 'handfuls',
  '汤匙': 'tbsp',
  '茶匙': 'tsp',
  '人': 'people',
  '模型评测': 'Model evaluation',
  '模型评测 · 管理员': 'Model evaluation · Admin',
  'Mock 与真实模型对比': 'Mock vs. Real Model',
  '用固定的 10 条典型需求（含素食、忌口、热量/时长上限、纯素早餐等）分别跑 Mock 与真实模型，走同一套解析、校验、带错重试流水线，比较通过率、重试次数、耗时与 Token 消耗。评测只读取，不会写入菜谱库。': 'Run the same 10 typical requests (vegetarian, allergies, calorie/time limits, vegan breakfast, etc.) through Mock and the real model with the same parse → validate → repair pipeline, then compare pass rate, retries, latency and token usage. Evaluation is read-only and never writes to your recipes.',
  'Mock 评测': 'Run Mock evaluation',
  '真实模型评测': 'Run real model',
  '真实模型评测会产生 Token 费用，请按需点击；建议答辩前跑一次并保留结果。评测结果保存在数据库，刷新页面仍可查看。': 'Real-model evaluation spends tokens, so run it on demand. Run it once before your defense and keep the result; reports are stored in the database and survive refreshes.',
  '离线 Mock': 'Offline Mock',
  '真实模型': 'Real model',
  '内置示例库 · 零 Token': 'Built-in library · 0 tokens',
  '未启用（需 LLM_MOCK=false 且配置 LLM_API_KEY）': 'Not enabled (needs LLM_MOCK=false and LLM_API_KEY)',
  '当前环境未启用真实模型（需 LLM_MOCK=false 并配置 LLM_API_KEY）': 'The real model is not enabled (needs LLM_MOCK=false and LLM_API_KEY)',
  '当前环境未启用真实模型，无法评测。': 'The real model is not enabled in this environment, so it cannot be evaluated.',
  '还没有评测记录，点上方按钮开始跑一轮。': 'No evaluation yet — click a button above to run one.',
  '还没有评测记录': 'No evaluation yet',
  '先点一次“Mock 评测”（几乎瞬时完成、不耗 Token），再视情况跑真实模型对比。': 'Run “Run Mock evaluation” first (instant and free), then run the real model for comparison.',
  '真实调用': 'Live call',
  '离线演示': 'Offline demo',
  '独立核算偏差 > 30%': 'Independent estimate off by > 30%',
  '通过率': 'Pass rate',
  '一次通过率': 'First-pass rate',
  '最终通过': 'Passed',
  '平均尝试': 'Avg attempts',
  '平均耗时': 'Avg latency',
  'Token 消耗': 'Tokens used',
  '营养待核': 'Nutrition check',
  '道一次写成': 'passed on first try',
  '带错重试后通过数': 'passed after repair retries',
  '含首次调用': 'including first call',
  '单条需求端到端': 'per request end-to-end',
  '输入': 'Input',
  '输出': 'Output',
  '最近评测': 'Last run',
  '当前配置的真实模型': 'Configured real model',
  '正在读取评测记录…': 'Loading evaluation reports…',
  '正在调用真实模型逐条评测，可能需要几十秒到几分钟，请稍候…': 'Running the real model on each task — this can take tens of seconds to a few minutes…',
  '正在运行 Mock 评测…': 'Running Mock evaluation…',
  '真实模型评测完成': 'Real-model evaluation finished',
  'Mock 评测完成': 'Mock evaluation finished',
  '评测失败，请稍后再试': 'Evaluation failed. Please try again.',
  '评测记录加载失败': 'Could not load evaluation reports',
  '逐题对照': 'Task-by-task',
  '同一批需求的表现': 'Same requests, side by side',
  '固定 10 条任务': '10 fixed tasks',
  '需求': 'Request',
  'Mock 表现': 'Mock result',
  '真实模型表现': 'Real model result',
  '一次通过': 'First pass',
  '未通过': 'Failed',
  '重试后通过': 'Passed after retry',
  '烹饪模式': 'Cooking mode',
  '开始烹饪': 'Start cooking',
  '点击食材可勾选已备好': 'Tap ingredients as you prep them',
  '退出': 'Exit',
  '暂停': 'Pause',
  '继续计时': 'Resume',
  '开始计时': 'Start timer',
  '重置': 'Reset',
  '上一步': 'Previous',
  '下一步': 'Next step',
  '完成烹饪': 'Finish cooking',
  '烹饪完成': 'Finished',
  '做好了，开饭吧！': 'All done — enjoy your meal!',
  '关闭': 'Close',
  '时间到！': 'Time is up!',
  '含：': 'Contains: ',
  '过敏原提示': 'Allergen notice',
  '过敏原': 'Allergens',
  '含麸质': 'Gluten',
  '含蛋': 'Egg',
  '含乳制品': 'Dairy',
  '含甲壳类': 'Crustaceans',
  '含鱼类': 'Fish',
  '含花生': 'Peanut',
  '含大豆': 'Soy',
  '含坚果': 'Tree nuts',
  '素食版麻婆豆腐': 'Vegetarian Mapo Tofu',
  '减脂晚餐：香煎鸡胸肉配时蔬': 'Low-cal dinner: pan-seared chicken breast with vegetables',
  '鱼香肉丝（不辣）': 'Fish-fragrant pork shreds (not spicy)',
  '燕麦水果早餐杯': 'Oat & fruit breakfast cup',
  '高蛋白快手菜：西兰花炒虾仁': 'High-protein quick dish: shrimp with broccoli',
  '香辣川菜小炒': 'Spicy Sichuan stir-fry',
  /* ===== 游客登录引导弹窗（2027-01-01） ===== */
  '这一步需要登录': 'One more step: log in',
  '个人页面需要登录': 'Personal pages need a login',
  '点赞需要登录': 'Log in to like',
  '收藏需要登录': 'Log in to favorite',
  '评论需要登录': 'Log in to comment',
  '关注需要登录': 'Log in to follow',
  '保存需要登录': 'Log in to save',
  '登录后就能把喜欢的菜谱收进你的厨房。': 'Log in and keep every recipe you love in your own kitchen.',
  '这一页是你的个人空间（收藏、餐单、生成记录等），登录后就能使用。': 'This page is your personal space (favorites, meal plans, history). Log in to use it.',
  '登录后就能给喜欢的菜谱点赞，鼓励一下写菜谱的人。': 'Log in to like the recipes you love and cheer on their authors.',
  '登录后就能把这道菜收进你的收藏，随时翻出来做。': 'Log in to keep this dish in your favorites, ready for the next cook.',
  '登录后就能和大家聊聊这道菜的做法与心得。': 'Log in to talk about how you would cook this dish.',
  '登录后就能关注喜欢的厨友，第一时间看到新菜谱。': 'Log in to follow cooks you like and see new recipes first.',
  '你的菜谱写得很好了！登录后就能保存进菜谱本，还能分享到社区。': 'Your recipe looks great! Log in to save it into your book and share it.',
  '登录后还可以收藏菜谱、点赞、写评论，把你的味道记下来。': 'Log in to favorite, like and comment — keep your taste on record.',
  '去登录 / 注册': 'Log in / Sign up',
  '先逛逛': 'Keep browsing',
  /* ===== 今日推荐轮播 ===== */
  '今日推荐': "Today's picks",
  '今晚吃点什么好？': 'What shall we cook tonight?',
  '家常滋味，慢慢挑。': 'Home-style flavors, take your time.',
  '热乎的，都值得认真对待。': 'Every warm dish deserves care.',
  '下饭的灵感，一次四道。': 'Four rice-friendly ideas at a time.',
  '换换口味，厨房不重样。': 'Shake it up — never the same kitchen.',
  '换一换': 'Shuffle',
  '换一批推荐': 'Shuffle picks',
  '上一组': 'Previous group',
  '下一组': 'Next group',
  '换一批推荐，慢慢挑～': 'Fresh picks loaded — enjoy!',
  '点太快啦，推荐正在换～': 'Too fast — the picks are already changing.',
  '菜谱库还在筹备中，先去写一道吧 🍳': 'Library being prepared — write one first 🍳',
  /* ===== 冷知识 32 条 ===== */
  '番茄熟吃更营养。': 'Tomatoes are healthier cooked.',
  '牛奶最解辣。': 'Milk beats spice best.',
  '冷饭升糖更慢。': 'Cold rice raises blood sugar more slowly.',
  '姜能去鱼腥。': 'Ginger tames fishy smells.',
  '发芽土豆别吃。': 'Never eat sprouted potatoes.',
  '冰糖上色更亮。': 'Rock sugar gives a brighter glaze.',
  '煮蛋冰水好剥壳。': 'Ice water makes boiled eggs easy to peel.',
  '洋葱冷藏不辣眼。': 'Chilled onions will not sting your eyes.',
  '腌肉先盐后煎更嫩。': 'Salt first, then sear — tender meat.',
  '撇浮沫汤更清。': 'Skim the foam for a clearer broth.',
  '蜂蜜不易变质。': 'Honey hardly ever spoils.',
  '香蕉是浆果。': 'Bananas are berries.',
  '煮饺子点三次凉水。': 'Add cold water three times boiling dumplings.',
  '焯青菜加点盐更绿。': 'A pinch of salt keeps greens green.',
  '茄子泡盐水不发黑。': 'Salt water keeps eggplant from browning.',
  '炒蛋加勺水更滑嫩。': 'A spoon of water makes eggs silkier.',
  '蒸鱼水开再上锅。': 'Steam fish only after the water boils.',
  '虾仁淀粉抓洗更透。': 'Starch-washed shrimp turn translucent.',
  '绿叶菜大火快炒。': 'Leafy greens love a hot, quick stir-fry.',
  '猕猴桃维C比橙子高。': 'Kiwis beat oranges in vitamin C.',
  '鸡蛋大头朝上存放。': 'Store eggs big-end up.',
  '冻豆腐蜂窝吸汤汁。': 'Frozen tofu soaks up broth like a sponge.',
  '糯米冷了会回生。': 'Sticky rice turns hard as it cools.',
  '炖肉后放盐肉不柴。': 'Salt stewed meat late to keep it tender.',
  '煮玉米加点盐更甜。': 'A little salt makes sweet corn sweeter.',
  '鲜香菇晒晒维D翻倍。': 'Sun-dried shiitake doubles vitamin D.',
  '花生冷油冷锅小火炒。': 'Fry peanuts from cold oil on low heat.',
  '葱姜蒜冷油才出香。': 'Aromatics release flavor in cold oil.',
  '土豆挨着苹果不易发芽。': 'Potatoes sprout less next to apples.',
  '剩菜要趁热放冰箱。': 'Refrigerate leftovers while still hot.',
  '豆腐焯水去豆腥。': 'Blanch tofu to remove the bean smell.',
  '草莓盐水泡十分钟。': 'Soak strawberries in salt water for ten minutes.',
  /* ===== 游客提示与状态 ===== */
  '游客体验': 'Guest mode',
  '游客体验 · 现在就能让拾味写菜谱：生成的菜谱会直接展示在这里（预览，不消耗保存位）。注册登录后，菜谱会自动收进菜谱本并留下生成记录。': 'Guest mode · Let Shiwei write it right away: the dish shows up here as a preview (nothing saved). After logging in, recipes go into your book with a full record.',
  '游客体验 · 可以完整地写一份菜谱试试手；点「保存」时会邀请你登录，菜谱会好好等你。': 'Guest mode · Write the whole recipe freely; hitting Save will invite you to log in, and your dish will be waiting.',
  '游客': 'Guest',
  '未登录 · 仅可浏览': 'Not logged in · Browse only',
  '菜谱库等您来逛': 'Browse the recipe library',
  '抽一道': 'Pick one',
  '换一道': 'Pick another',
  '翻一翻…': 'Shuffling…',
  '今天吃什么？': 'What to eat today?',
  '让拾味替你拿个主意': 'Let Shiwei decide for you',
  '随机抽一道菜': 'Pick a random dish',
  '去登录': 'Log in',
  '点太快啦，让小猫一条条说完～': 'Too fast — the cat will finish one by one.',
  '排队的冷知识有点多，等我慢慢说完～': 'Lots queued up — let me finish slowly.',
  '简单': 'Easy',
  '中等': 'Medium',
  '进阶': 'Advanced',
  '家常': 'Home-style',
  /* ===== 时令签 12 月 ===== */
  '立冬补冬，补嘴空。': 'Winter tonics fill the empty mouth.',
  '一月 · 仲冬': 'January · Mid-winter',
  '春吃芽，夏吃瓜。': 'Sprouts in spring, melons in summer.',
  '二月 · 早春': 'February · Early spring',
  '清明螺，赛肥鹅。': 'Qingming snails rival fat goose.',
  '三月 · 暮春': 'March · Late spring',
  '五月苋，金不换。': 'May amaranth, worth its weight in gold.',
  '四月 · 初夏': 'April · Early summer',
  '夏吃瓜，药不抓。': 'Melons in summer, no need for medicine.',
  '五月 · 仲夏': 'May · Midsummer',
  '小暑黄鳝赛人参。': 'Minor-heat eel rivals ginseng.',
  '六月 · 盛夏': 'June · High summer',
  '头伏饺子二伏面。': 'Dumplings first, noodles second — dog days.',
  '七月 · 伏天': 'July · Dog days',
  '秋风起，蟹脚痒。': 'Autumn winds rise, crabs grow restless.',
  '八月 · 初秋': 'August · Early autumn',
  '九月团脐十月尖。': 'Round-crab September, pointed October.',
  '九月 · 秋分': 'September · Equinox',
  '霜降吃柿子，不会流鼻涕。': 'Frost-day persimmons keep sniffles away.',
  '十月 · 霜降': 'October · Frost',
  '冬吃萝卜夏吃姜，不劳医生开药方。': 'Radish in winter, ginger in summer — skip the doctor.',
  '十一月 · 立冬': 'November · Winter begins',
  '冬进补，春打虎。': 'Feast in winter, strong as a tiger in spring.',
  '十二月 · 仲冬进补': 'December · Mid-winter feasting',
  /* ===== 登录页游客按钮与题签 ===== */
  '先不登录，随便逛逛菜谱': 'Just browsing — no login needed',
  '点一下，换一句联语': 'Tap for another motto',
  /* ===== 评测页趋势图与系统仪表盘 ===== */
  '质量趋势': 'Quality trend',
  '评测趋势': 'Eval trend',
  '通过率 %': 'Pass rate %',
  '首轮通过率 %': 'First-pass rate %',
  '平均耗时 ms': 'Avg latency ms',
  '总 Token': 'Total tokens',
  '评测趋势折线图': 'Eval trend chart',
  '再多跑几次评测（演示模式不消耗 Token），这里会画出通过率、耗时与 Token 的趋势折线。': 'Run a few more evals (demo mode costs no tokens) and the pass-rate, latency and token trends will appear here.',
  '系统仪表盘': 'System dashboard',
  '架构与数据': 'Architecture & data',
  '缓存命中': 'Cache hits',
  '生成总数': 'Generations',
  '平均耗时': 'Avg latency',
  '实时': 'Live',
  '加载中': 'Loading',
  '降级模式': 'Degraded',
  '已选条件': 'Active filters',
  '清除全部': 'Clear all',
  '移出筛选': 'Remove filter',
  '今日打卡': 'Check in today',
  '今日已打卡': 'Checked in today',
  '今日打卡成功，连续下厨又多一天！': 'Checked in! One more day of home cooking.',
  '孩子爱吃的蒸菜': 'Kid-friendly steamed dish',
  '屏幕常亮': 'Screen stays on',
  '屏幕保持常亮，不会自动熄屏': 'Screen stays awake — it will not auto-lock',
  '准备食材': 'Prep ingredients',
  '已全部备好': 'All prepped',
  '换了一批推荐，慢慢挑～': 'Fresh picks loaded — enjoy!',
  '周报生成失败': 'Weekly report generation failed',
  '家常美味': 'Home-style goodness',
  '时间到，这一步完成啦。': 'Time is up — this step is done.',
  '语音开': 'Speech on',
  '语音关': 'Speech off',
  '由拾味 · 一周餐单自动汇总。': 'Automatically compiled by Shiwei Weekly Plan.',
  'Redis 在线': 'Redis online',
  /* ===== 菜谱标签（tags） ===== */
  '一锅出': 'One-pot meal',
  '一锅料理': 'One-pot dish',
  '便当': 'Bento',
  '儿童友好': 'Kid-friendly',
  '免开火': 'No-stove',
  '养胃': 'Gentle on the stomach',
  '凉菜': 'Cold dish',
  '减脂餐': 'Slimming',
  '发酵风味': 'Fermented flavor',
  '宴客': 'Dinner party',
  '宴客菜': 'Party dish',
  '宴客来': 'Party-ready',
  '小吃': 'Snack',
  '暖身': 'Warming',
  '汤': 'Soup',
  '汤品': 'Soup dish',
  '汤鲜': 'Fresh broth',
  '海鲜': 'Seafood',
  '清鲜': 'Fresh & light',
  '炖菜': 'Stew',
  '烤箱菜': 'Oven-baked',
  '煎制': 'Pan-fried',
  '盖饭': 'Rice bowl',
  '硬菜': 'Showstopper',
  '素菜': 'Vegetable dish',
  '豆制品': 'Soy & tofu',
  '经典': 'Classic',
  '经典川菜': 'Classic Sichuan',
  '蒸菜': 'Steamed',
  '酸辣': 'Hot & sour',
  '面食': 'Noodles & dough',
  '鲜嫩': 'Tender & fresh',
  '泰式': 'Thai',
  '日式': 'Japanese',
  '韩式': 'Korean',
  '新疆菜': 'Xinjiang',
  '杭帮菜': 'Hangzhou',
  '淮扬菜': 'Huaiyang',
  '这道菜不见了': 'This recipe is gone',
  '已生成': 'Generated',
  '未统计': 'Not tracked',
  '第': 'Page ',
  '可以适当放宽时长或热量限制、减少忌口条目，或者把想法写得更具体一些，然后再次尝试。': 'Loosen the time or calorie limits, trim the avoid-list, or describe the idea more specifically — then try again.',
  '正在打开你的数字厨房…': 'Opening your digital kitchen…',
  '菜谱库还是空的，先去写一道吧': 'The library is empty — write one first',
  '抽一下失败了，稍后再试': 'Pick failed — try again in a moment',
  '点这里看看这道菜': 'Take a look at this dish',
  '小猫捂住了眼睛': 'The cat covered its eyes',
  '拾味小猫': 'Shiwei the cat',
  '喵！我不看密码': 'Meow! I am not looking at your password',
  '点我一下试试': 'Tap me and see',
  '关闭语音播报': 'Turn off speech',
  '开启语音播报': 'Turn on speech',
  '周报已生成': 'Weekly report generated',
  '回到菜谱库': 'Back to recipes',
  '正在读取缓存与数据库统计…': 'Loading cache and database stats…',
  '真实模型评测会产生 Token 费用，请按需点击。评测结果保存在数据库，刷新页面仍可查看。': 'Real-model evals consume tokens — click as needed. Results are stored in the database and survive refreshes.',
  '模型评测属于管理员功能。普通用户仍然可以正常生成、收藏和管理自己的菜谱。': 'Model evals are admin-only. Regular users can still generate, favorite and manage recipes.',
  '清空选择': 'Clear selection',
  '移出对比': 'Remove from compare',
  '选入对比': 'Add to compare',
  '模型多样性': 'Model diversity',
  '生成结果对比': 'Generation comparison',
  '关闭对比': 'Close comparison',
  '结果': 'Result',
  '尝试次数': 'Attempts',
  '耗时': 'Latency',
  '模型': 'Model',
  '模板': 'Template',
  '同一想法多次生成，尝试次数与耗时体现了规则校验与反馈重试的代价；菜名与搭配的差异来自模型的多样性。': 'Same idea, several runs: attempts and latency reflect validation and retry cost; the variety of names and pairings shows model diversity.',
  '最多对比 3 条记录': 'Compare up to 3 records',
  '页面不存在': 'Page not found',
  '使用': 'Uses',
  '注入本次请求的约束': 'inject the constraints of this request',
  '在“用户提示词模板”中使用双花括号占位，如': 'Use double-brace placeholders in the prompt template, e.g.',
  '。生成时会被替换为本次请求的真实内容。': '. They are replaced with the real content of each request at generation time.',
  '每次保存或恢复默认都会让版本号自动 +1；生成记录中会保存当时使用的': 'Every save or restore bumps the version by one; the generation record keeps the',
  '，便于对比不同提示词的效果与成功率。': ' used at the time, so you can compare prompt effectiveness and success rates.',
};

Object.assign(EN, CONTENT_EN);

const CUISINE_DIFFICULTY = /^([\u4e00-\u9fff]+)\s*·\s*(简单|中等|进阶)$/;

const RULES = [
  [/^已备 (\d+) \/ (\d+)$/, (m) => `${m[1]}/${m[2]} prepped`],
  [/^继续烹饪 · 第 (\d+) 步$/, (m) => `Resume cooking · Step ${m[1]}`],
  [/^已回到上次的第 (\d+) 步$/, (m) => `Picked up where you left off · Step ${m[1]}`],
  [/^已等待 (\d+) 秒$/, (m) => `Waiting ${m[1]}s`],
  [/^连续下厨 (\d+) 天$/, (m) => `Cooking streak: ${m[1]} ${m[1] === '1' ? 'day' : 'days'}`],

  [/^对比选中（(\d+)\/3）$/, (m) => `Selected ${m[1]}/3`],
  [/^# (.+)$/, (m) => `# ${translateCore(m[1])}`],
  [/^(\d+) 人份$/, (m) => `${m[1]} servings`],
  [/^(\d+) 分钟$/, (m) => `${m[1]} min`],
  [/^(\d+) kcal \/ 份$/, (m) => `${m[1]} kcal/serving`],
  [/^(\d+) 次浏览$/, (m) => `${m[1]} views`],
  [/^(\d+) 天$/, (m) => `${m[1]} days`],
  [/^(\d+) 份$/, (m) => `${m[1]} plans`],
  [/^(\d+) 道菜谱$/, (m) => `${m[1]} recipes`],
  [/^共 (\d+) 道菜谱$/, (m) => `${m[1]} recipes total`],
  [/^共 (\d+) 道菜谱（在你收藏中）$/, (m) => `${m[1]} recipes (in your favorites)`],
  [/^\/ (\d+) 页 · 共 (\d+) 条$/, (m) => `of ${m[1]} pages · ${m[2]} total`],
  [/^(\d+) 字符$/, (m) => `${m[1]} chars`],
  [/^版本链 · 共 (\d+) 版$/, (m) => `Version chain · ${m[1]} versions`],
  [/^当前按 (\d+) 人份换算显示，原始菜谱为 (\d+) 人份。$/, (m) => `Shown for ${m[1]} servings; the original serves ${m[2]}.`],
  [/^在菜谱库的 (\d+) 道菜里按主料覆盖率排序；点开卡片可以查看完整做法。$/, (m) => `Ranked by coverage across ${m[1]} recipes; open a card for full steps.`],
  [/^还差 (\d+) 种主料就能做$/, (m) => `${m[1]} more main ingredients to go`],
  [/^第 (\d+) 天$/, (m) => `Day ${m[1]}`],
  [/^按 (\d+) 人份汇总$/, (m) => `Totaled for ${m[1]} servings`],
  [/^已备 (\d+) \/ (\d+) 项 · 另有 (\d+) 项常备调料$/, (m) => `${m[1]}/${m[2]} checked · ${m[3]} staples at home`],
  [/^已备 (\d+) \/ (\d+) 项$/, (m) => `${m[1]}/${m[2]} checked`],
  [/^(\d+) 项 · 家里有的话不用专门买$/, (m) => `${m[1]} items — skip if you have them`],
  [/^(\d+) 天 · 每天 (\d+) 人份 · 每日热量参考 (\d+) kcal$/, (m) => `${m[1]} days · ${m[2]} servings/day · ~${m[3]} kcal/day`],
  [/^(\d+) 天 · 每天 (\d+) 人份$/, (m) => `${m[1]} days · ${m[2]} servings/day`],
  [/^共写了 (\d+) 遍$/, (m) => `${m[1]} attempts`],
  [/^用时 ([\d.]+) 秒$/, (m) => `${m[1]} s`],
  [/^系统共尝试 (\d+) 次。$/, (m) => `Tried ${m[1]} times.`],
  [/^尝试 (\d+) 次$/, (m) => `${m[1]} attempts`],
  [/^共 (\d+) 条生成记录$/, (m) => `${m[1]} generation records`],
  [/^本周 (\d+) 次$/, (m) => `${m[1]} this week`],
  [/^顺利写成 (\d+) 次 · 没写成 (\d+) 次$/, (m) => `${m[1]} written · ${m[2]} failed`],
  [/^道可探索的美味( · 共 (\d+) 位用户)?$/, (m) => 'explorable recipes' + (m[2] ? ` · ${m[2]} cooks` : '')],
  [/^(\d+) 次评测$/, (m) => `${m[1]} eval runs`],
  [/^(\d+) 命中 \/ (\d+) 未命中 · Redis 在线$/, (m) => `${m[1]} hits / ${m[2]} misses · Redis online`],
  [/^平均尝试 ([\d.]+) 次 · 累计 Token (\d+)$/, (m) => `avg ${m[1]} attempts · ${m[2]} tokens total`],
  [/^次生成 · 新增菜谱 (\d+) 道$/, (m) => `${m[1]} new recipes this week`],
  [/^成功 (\d+) · 失败 (\d+)$/, (m) => `${m[1]} ok · ${m[2]} failed`],
  [/^重试 (\d+) 次后通过$/, (m) => `Passed after ${m[1]} ${m[1] === '1' ? 'retry' : 'retries'}`],
  [/^(\d+) \/ (\d+) 道一次写成$/, (m) => `${m[1]} / ${m[2]} passed on first try`],
  [/^输入 (\d+) · 输出 (\d+)$/, (m) => `Input ${m[1]} · Output ${m[2]}`],
  [/^最近评测 (.+) · (.+)$/, (m) => `Last run ${translateCore(m[1])} · ${m[2]}`],
  [/^(\d+) 次 · (.+)$/, (m) => `${m[1]} ${m[1] === '1' ? 'attempt' : 'attempts'} · ${translateCore(m[2])}`],
  [/^第 (\d+) 步 \/ 共 (\d+) 步$/, (m) => `Step ${m[1]} of ${m[2]}`],
  /* 文本中常见的“数字 + 单位” */
  [/^(\d+(?:\.\d+)?)\s*(只|根|片|个|颗|瓣|块|段|勺|棵|条|张|枚|盒|袋|瓶|杯|碗|把|汤匙|茶匙)$/, (m) => `${m[1]} ${EN[m[2]] || m[2]}`],
  [/^(\d+)\s*条$/, (m) => `${m[1]} comments`],
  [/^(\d+)\s*项$/, (m) => `${m[1]} items`],
  [/^(\d+)\s*种$/, (m) => `${m[1]} items`],
  [/^(\d+)\s*步$/, (m) => `${m[1]} steps`],
  [/^(\d+)\s*份$/, (m) => `${m[1]} plans`],
  [/^(\d+)\s*道$/, (m) => `${m[1]}`],
  [/^(\d+)\s*道菜谱$/, (m) => `${m[1]} recipes`],
  [/^(\d+)\s*人份$/, (m) => `${m[1]} servings`],
  [/^约\s*(\d+)\s*分钟$/, (m) => `About ${m[1]} min`],
  [/^(\d+)\s*分钟$/, (m) => `${m[1]} min`],
  [/^(\d+)\s*次浏览$/, (m) => `${m[1]} views`],
  [/^(\d+)\s*kcal\s*\/\s*份$/, (m) => `${m[1]} kcal / serving`],
  [/^(.+?)\s*kcal\s*\/\s*份$/, (m) => `${m[1]} kcal / serving`],
  [/^欢迎回来，(.+)$/, (m) => `Welcome back, ${m[1]}`],
  [/^版本链 · 共 (\d+) 版$/, (m) => `Version chain · ${m[1]} ${m[1] === '1' ? 'version' : 'versions'}`],
  [/^当前按 ([\d.]+) 人份换算显示，原始菜谱为 ([\d.]+) 人份。$/, (m) => `Showing amounts scaled to ${m[1]} servings (original recipe: ${m[2]} servings).`],
  [/^「(.+)」将被永久删除，相关的食材、步骤和收藏记录也会一并移除。$/, (m) => `“${m[1]}” will be permanently deleted along with its ingredients, steps and saves.`],
  [/^评论加载失败：(.+)$/, (m) => `Could not load comments: ${translateCore(m[1])}`],
  [/^在菜谱库的 (\d+) 道菜里按主料覆盖率排序；点开卡片可以查看完整做法。$/, (m) => `Ranked by main-ingredient coverage across ${m[1]} recipes; open a card for the full method.`],
  [/^「(.+)」以及它的购物清单勾选记录会被一并删除，菜谱库不会受影响。$/, (m) => `“${m[1]}” and its checked shopping records will be deleted; your recipes are unaffected.`],
  [/^(\d{4})年$/, (m) => m[1]],
  [/^#\s*(.+)$/, (m) => {
    const t = translateCore(m[1]);
    return t !== m[1] ? `# ${t}` : null;
  }],
  [/^(\d+)\s*kcal$/, (m) => `${m[1]} kcal`],
  [/^第\s*(\d+)\s*天$/, (m) => `Day ${m[1]}`],
  [/^第\s*(\d+)\s*页$/, (m) => `Page ${m[1]}`],
  [/^v(\d+)$/, (m) => `v${m[1]}`],
  [/^第 (\d+) \/ (\d+) 页 · 共 (\d+) 条$/, (m) => `Page ${m[1]} / ${m[2]} · ${m[3]} total`],
  [/^共 (\d+) 道菜谱(?:（在你收藏中）)?$/, (m) => `Total ${m[1]} recipes`],
  [/^共 (\d+) 条生成记录$/, (m) => `${m[1]} generations`],
  [/^共 (\d+) 项$/, (m) => `${m[1]} items`],
  [/^(\d+) 种食材$/, (m) => `${m[1]} ingredients`],
  [/^(\d+) \/ (\d+) 种主料$/, (m) => `${m[1]} / ${m[2]} main ingredients`],
  [/^还差 (\d+) 样$/, (m) => `${m[1]} missing`],
  [/^(\d+) 天$/, (m) => `${m[1]} ${m[1] === '1' ? 'day' : 'days'}`],
  [/^(\d+) 天 · 每天 (\d+) 人份 · 每日热量参考 (\d+) kcal$/, (m) => `${m[1]} days · ${m[2]} servings/day · ${m[3]} kcal/day target`],
  [/^(\d+) 天 · 每天 (\d+) 人份(.*)$/, (m) => `${m[1]} days · ${m[2]} servings/day${m[3] || ''}`],
  [/^每日参考 (\d+) kcal$/, (m) => `${m[1]} kcal/day target`],
  [/^参考目标 (\d+)%$/, (m) => `Target ${m[1]}%`],
  [/^蛋白质 (\d+) g$/, (m) => `Protein ${m[1]} g`],
  [/^脂肪 (\d+) g$/, (m) => `Fat ${m[1]} g`],
  [/^碳水 (\d+) g$/, (m) => `Carbs ${m[1]} g`],
  [/^按 (\d+) 人份汇总$/, (m) => `For ${m[1]} servings`],
  [/^已买 (\d+) \/ (\d+)$/, (m) => `Bought ${m[1]} / ${m[2]}`],
  [/^已备\s*(\d+)\s*\/\s*(\d+)\s*项(?: · 另有\s*(\d+)\s*项常备调料)?$/, (m) => m[3]
    ? `Ready ${m[1]} / ${m[2]} · +${m[3]} staples`
    : `Ready ${m[1]} / ${m[2]}`],
  [/^(\d+) 项 · 家里有的话不用专门买$/, (m) => `${m[1]} items · skip if you have them`],
  [/^用于 (.+)$/, (m) => `Used in ${translateList(m[1])}`],
  [/^同用 (.+)$/, (m) => `Also uses ${translateList(m[1])}`],
  [/^顺利写成 (\d+) 次 · 没写成 (\d+) 次$/, (m) => `${m[1]} succeeded · ${m[2]} failed`],
  [/^(\d+)\s*步\s*·\s*约\s*(\d+)\s*分钟$/, (m) => `${m[1]} steps · about ${m[2]} min`],
  [/^([^\u4e00-\u9fff]+?)\s+(早餐|午餐|晚餐|加餐)$/, (m) => `${m[1]} ${EN[m[2]]}`],
  [/^加入于 (.+)$/, (m) => `Joined ${translateCore(m[1])}`],
  [/^当前版本 v(\d+)$/, (m) => `Current version v${m[1]}`],
  [/^(\d+) 字符$/, (m) => `${m[1]} characters`],
  [/^(\d+) 项食材缺少名称$/, (m) => `Ingredient #${m[1]} is missing a name`],
  [/^食材「(.+)」的用量必须大于 0$/, (m) => `Amount for “${m[1]}” must be greater than 0`],
  [/^第 (\d+) 步缺少操作内容$/, (m) => `Step ${m[1]} is missing instructions`],
  [/^第 (\d+) 步的时长应为 0 到 1440 分钟的整数$/, (m) => `Step ${m[1]} duration must be an integer from 0 to 1440 minutes`],
  [/^尝试 (\d+) 次$/, (m) => `${m[1]} attempts`],
  [/^模板 v(\d+)$/, (m) => `Template v${m[1]}`],
  [/^口味 (.+)$/, (m) => `Taste: ${translateCore(m[1])}`],
  [/^难度 (.+)$/, (m) => `Difficulty: ${translateCore(m[1])}`],
  [/^饮食限制 (.+)$/, (m) => `Diet: ${translateCore(m[1])}`],
  [/^饮食限制 · (.+)$/, (m) => `Diet · ${translateCore(m[1])}`],
  [/^忌口 · (.+)$/, (m) => `Avoid · ${translateCore(m[1])}`],
  [/^偏好 · (.+)$/, (m) => `Prefer · ${translateCore(m[1])}`],
  [/^忌口 (.+)$/, (m) => `Avoid: ${translateCore(m[1])}`],
  [/^食材 (.+)$/, (m) => `Ingredient: ${translateCore(m[1])}`],
  [/^补充：(.+)$/, (m) => `Extra: ${m[1]}`],
  [/^≤ (\d+) kcal\/份$/, (m) => `≤ ${m[1]} kcal / serving`],
  [/^≤ (\d+) 分钟$/, (m) => `≤ ${m[1]} min`],
  [/^查看菜谱：(.+)$/, (m) => `View recipe: ${translateCore(m[1])}`],
  [/^「(.+?)」$/, (m) => {
    const t = translateCore(m[1]);
    return t !== m[1] ? `“${t}”` : null;
  }],
  [/^移除 (.+)$/, (m) => `Remove ${m[1]}`],
  [/^删除餐单 (.+)$/, (m) => `Delete plan ${m[1]}`],
  [/^份量改成 (\d+) 人份$/, (m) => `Change to ${m[1]} servings`],
  [/^共写了 (\d+) 遍$/, (m) => `${m[1]} attempts`],
  [/^用时 (\d+(?:\.\d+)?) 秒$/, (m) => `${m[1]} s`],
  [/^系统共尝试 (\d+) 次，失败记录已保存。可以适当放宽时长或热量限制、减少忌口条目，或者把想法写得更具体一些，然后再次尝试。$/, (m) => `Tried ${m[1]} times; the failure was saved. Relax time or calorie limits, remove some restrictions, or make the idea more specific, then try again.`],
  [/^共写了 /, (m) => m[0]],
  [/^第 (\d+) 天(.+?)已换一道$/, (m) => `Day ${m[1]} ${translateCore(m[2])} swapped`],
  [/^关键词「(.+)」$/, (m) => `Keyword “${m[1]}”`],
  [/^菜系：(.+)$/, (m) => `Cuisine: ${translateCore(m[1])}`],
  [/^难度：(.+)$/, (m) => `Difficulty: ${translateCore(m[1])}`],
  [/^标签：(.+)$/, (m) => `Tag: ${translateCore(m[1])}`],
  [/^口味偏好$/, () => 'Taste'],
  [/^通过核对才算写成 · 平均 (.+)$/, (m) => `Validated drafts only · avg ${m[1]}`],
  [/^道可探索的美味(?: · 共 (\d+) 位用户)?$/, (m) => m[1] ? `dishes to explore · ${m[1]} foodies` : 'dishes to explore'],
  [/^(\d{4})-(\d{1,2})-(\d{1,2})：生成 (\d+) 次，成功 (\d+) 次$/, (m) => `${m[1]}-${m[2].padStart(2, '0')}-${m[3].padStart(2, '0')}: ${m[4]} generations, ${m[5]} succeeded`],
  [/^(\d{4})年(\d{1,2})月(\d{1,2})日\s+(\d{2}):(\d{2})$/, (m) => `${m[2]}/${m[3]}/${m[1]} ${m[4]}:${m[5]}`],
  [/^(\d{1,2})月(\d{1,2})日\s+(\d{2}):(\d{2})$/, (m) => `${m[1]}/${m[2]} ${m[3]}:${m[4]}`],
  [/^(\d{4})年(\d{1,2})月(\d{1,2})日$/, (m) => `${m[2]}/${m[3]}/${m[1]}`],
  [/^(\d{1,2})月(\d{1,2})日\s—\s(\d{1,2})月(\d{1,2})日$/, (m) => `${m[1]}/${m[2]} – ${m[3]}/${m[4]}`],
  [/^(\d{1,2})月(\d{1,2})日$/, (m) => `${m[1]}/${m[2]}`],
  [/^(\d{1,2})\s*月\s*(\d{1,2})\s*日$/, (m) => `${m[1]}/${m[2]}`],
  [/^(\d+)\s*月\s*(\d+)\s*日$/, (m) => `${Number(m[1])}/${Number(m[2])}`],
  [/^(\d+)\s*月\s*(\d+)\s*日\s*·\s*星期([日一二三四五六])$/, (m) => {
    const week = { '日': 'Sun', '一': 'Mon', '二': 'Tue', '三': 'Wed', '四': 'Thu', '五': 'Fri', '六': 'Sat' };
    return `${Number(m[1])}/${Number(m[2])} · ${week[m[3]]}`;
  }],
  [/^每周([日一二三四五六])$/, (m) => {
    const week = { '日': 'Sun', '一': 'Mon', '二': 'Tue', '三': 'Wed', '四': 'Thu', '五': 'Fri', '六': 'Sat' };
    return week[m[1]];
  }],
  [/^周([日一二三四五六])$/, (m) => {
    const week = { '日': 'Sun', '一': 'Mon', '二': 'Tue', '三': 'Wed', '四': 'Thu', '五': 'Fri', '六': 'Sat' };
    return week[m[1]];
  }],
  [/^【(.+?)】/, () => null],
  [/^(.+?)需为 (\d+) 到 (\d+) 之间的整数$/, (m) => `${translateCore(m[1])} must be an integer between ${m[2]} and ${m[3]}`],
  [/^(.+)必须是数字$/, (m) => `${translateCore(m[1])} must be a number`],
  [/^(.+)必须是整数$/, (m) => `${translateCore(m[1])} must be an integer`],
  [/^(.+)不能小于 0$/, (m) => `${translateCore(m[1])} cannot be less than 0`],
  [/^(.+)不能小于 (\d+)$/, (m) => `${translateCore(m[1])} cannot be less than ${m[2]}`],
  [/^(.+)不能大于 (\d+)$/, (m) => `${translateCore(m[1])} cannot be greater than ${m[2]}`],
  [/^每份热量上限需为 (\d+) 到 (\d+) 之间的整数$/, (m) => `Max calories per serving must be an integer between ${m[1]} and ${m[2]}`],
  [/^总时长上限需为 (\d+) 到 (\d+) 之间的整数$/, (m) => `Max total time must be an integer between ${m[1]} and ${m[2]}`],
  [/^提示词已保存为 v(\d+)，新生成立即生效$/, (m) => `Prompt saved as v${m[1]}; new generations use it immediately`],
  [/^已恢复默认模板（v(\d+)）$/, (m) => `Default template restored (v${m[1]})`],
  [/^这次改写没有成功$/, () => 'The revision did not succeed'],
  [/^没有找到匹配的菜谱，试试别的食材$/, () => 'No matching recipes — try other ingredients'],
  [/^独立核算约 (\d+) kcal\/份，与标注值偏差 (\d+)%，在合理范围内（已覆盖 (\d+)% 的食材用量）。$/, (m) => `Independent estimate ≈ ${m[1]} kcal/serving, ${m[2]}% from the labeled value — within tolerance (covers ${m[3]}% of ingredient amounts).`],
  [/^独立核算约 (\d+) kcal\/份，与标注值偏差 (\d+)%，建议核对食材用量或营养估算（核算按配料全部用量计入，未扣除煎炸余油）。$/, (m) => `Independent estimate ≈ ${m[1]} kcal/serving, ${m[2]}% from the labeled value — please check amounts or nutrition estimates (all oil counted, frying residue not deducted).`],
  [/^仅 (\d+)% 的食材可折算用量，独立核算参考约 (\d+) kcal\/份，样本不足未作偏差判断。$/, (m) => `Only ${m[1]}% of ingredients could be converted; independent estimate ≈ ${m[2]} kcal/serving — too little data to judge.`],
  [/^菜谱未标注热量，按食材独立核算约 (\d+) kcal\/份。$/, (m) => `No calories labeled; independent estimate ≈ ${m[1]} kcal/serving.`],
  [/^没有食材用量信息，暂无法独立核算。$/, () => 'No ingredient amounts available for an independent estimate.'],
  [/^食材用量多为“适量”或无法换算，暂无法独立核算，请以实际用量为准。$/, () => 'Most amounts are “to taste” or not convertible; unable to estimate independently — rely on actual amounts.'],
  [/^早上好|中午好|下午好|晚上好|夜深了$/, (m) => {
    const map = { '早上好': 'Good morning', '中午好': 'Good afternoon', '下午好': 'Good afternoon', '晚上好': 'Good evening', '夜深了': 'Still up' };
    return map[m[0]];
  }],
  [/^(早上好|中午好|下午好|晚上好|夜深了)，(.+)$/, (m) => {
    const map = { '早上好': 'Good morning', '中午好': 'Good afternoon', '下午好': 'Good afternoon', '晚上好': 'Good evening', '夜深了': 'Still up' };
    return `${map[m[1]]}, ${m[2]}`;
  }],
  [/^(.+?) · (.+)$/, (m) => {
    const left = translateCore(m[1]);
    const right = translateCore(m[2]);
    if (left === m[1] && right === m[2]) return null;
    return `${left} · ${right}`;
  }],
  [/^(.*? · )?([\u4e00-\u9fff]+)$/, (m) => {
    const tail = EN[m[2]];
    return tail ? `${m[1] || ''}${tail}` : null;
  }],
];

function translateList(text) {
  return text.split(/[、,，]/).map((item) => translateCore(item.trim())).join(', ');
}

function translateCore(text) {
  const key = text.trim();
  if (!key) return text;
  const dict = EN[key];
  if (dict) {
    return text.replace(key, dict);
  }
  const cd = CUISINE_DIFFICULTY.exec(key);
  if (cd) {
    const c = EN[cd[1]] || cd[1];
    const d = EN[cd[2]] || cd[2];
    return text.replace(key, `${c} · ${d}`);
  }
  for (const [pattern, replacer] of RULES) {
    const match = pattern.exec(key);
    if (match) {
      const out = replacer(match);
      if (out !== null && out !== undefined) {
        return text.replace(key, out);
      }
    }
  }
  return text;
}

export function translateValue(value) {
  if (typeof value !== 'string' || !value.trim()) return value;
  // 读取响应式 langRef，使组件内 computed 调用能随语言切换即时重算
  const activeLang = langRef.value;
  void dictVersion.value;
  if (activeLang !== 'en') {
    // 中文界面：英文模式下生成的菜谱（英文标题/简介/食材/步骤/标签）查反向词典译回中文
    const trimmed = value.trim();
    const zhExact = ZH[trimmed];
    if (zhExact) return value.replace(trimmed, zhExact);
    // 「# 标签」形态：英文生成的标签（如 # spicy）译回中文
    if (trimmed.startsWith('# ')) {
      const inner = ZH[trimmed.slice(2).trim()];
      if (inner) return value.replace(trimmed, `# ${inner}`);
    }
    return value;
  }
  const exact = EN[value.trim()];
  if (exact) return value.replace(value.trim(), exact);
  const titleMatch = /^(.*?)\s·\s拾味$/.exec(value.trim());
  if (titleMatch) {
    return `${translateCore(titleMatch[1])} · Shiwei`;
  }
  if (value === '拾味') return 'Shiwei';
  return translateCore(value);
}

const textOriginals = new WeakMap();
const textLastSet = new WeakMap();
const attrOriginals = new WeakMap();
const attrLastSet = new WeakMap();

function processText(node) {
  const cur = node.nodeValue;
  if (!cur || !cur.trim()) return;
  let orig = textOriginals.get(node);
  if (orig === undefined || (textLastSet.get(node) !== cur && cur !== orig)) {
    orig = cur;
    textOriginals.set(node, orig);
  }
  // en：查中→英词典；zh：查英→中反向词典（英文模式下生成的菜谱），查不到原样返回
  const next = translateValue(orig);
  if (next !== cur) {
    textLastSet.set(node, next);
    node.nodeValue = next;
  }
}

const ATTRS = ['placeholder', 'title', 'aria-label'];

function processAttr(el, attr) {
  const cur = el.getAttribute(attr);
  if (!cur || !cur.trim()) return;
  let map = attrOriginals.get(el);
  if (!map) {
    map = {};
    attrOriginals.set(el, map);
  }
  let last = attrLastSet.get(el);
  if (!last) {
    last = {};
    attrLastSet.set(el, last);
  }
  let orig = map[attr];
  if (orig === undefined || (last[attr] !== cur && cur !== orig)) {
    orig = cur;
    map[attr] = orig;
  }
  const next = lang === 'en' ? translateValue(orig) : orig;
  if (next !== cur) {
    last[attr] = next;
    el.setAttribute(attr, next);
  }
}

function processNode(node) {
  if (!node) return;
  if (node.nodeType === Node.TEXT_NODE) {
    processText(node);
    return;
  }
  if (node.nodeType !== Node.ELEMENT_NODE) return;
  ATTRS.forEach((attr) => {
    if (node.hasAttribute(attr)) processAttr(node, attr);
  });
  const walker = document.createTreeWalker(node, NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT);
  let current = walker.nextNode();
  while (current) {
    if (current.nodeType === Node.TEXT_NODE) {
      processText(current);
    } else {
      ATTRS.forEach((attr) => {
        if (current.hasAttribute(attr)) processAttr(current, attr);
      });
    }
    current = walker.nextNode();
  }
}

export function applyLanguage(root) {
  processNode(root || document.documentElement);
  document.documentElement.lang = lang === 'en' ? 'en' : 'zh-CN';
}

export function setLanguage(next) {
  lang = next === 'en' ? 'en' : 'zh';
  langRef.value = lang;
  try {
    localStorage.setItem(STORAGE_KEY, lang);
  } catch (e) { /* ignore */ }
  ensureDynamicContent();
  applyLanguage(document.documentElement);
}

/* ===== 动态内容翻译：后端把库内中文菜名/简介批量英译并缓存，
   拉取后注入 EN 词典，observer 会自动替换页面上的对应文本。 ===== */
let dynamicLoaded = false;
let dynamicPromise = null;

export function ensureDynamicContent() {
  if (dynamicLoaded) return Promise.resolve();
  if (dynamicPromise) return dynamicPromise;
  const apply = () => {
    try { applyLanguage(document.documentElement); } catch (e) { /* ignore */ }
  };
  // 两路独立注入：谁先返回谁先生效，避免大响应拖慢另一路
  const enTask = fetch('/api/i18n/content')
    .then((r) => r.json())
    .then((payload) => {
      const map = (payload && payload.data) || {};
      if (Object.keys(map).length) {
        Object.assign(EN, map);
        Object.assign(CONTENT_EN, map);
        dictVersion.value += 1;
        apply();
      }
    })
    .catch(() => {});
  const zhTask = fetch('/api/i18n/content?lang=zh')
    .then((r) => r.json())
    .then((payload) => {
      const map = (payload && payload.data) || {};
      if (Object.keys(map).length) {
        Object.assign(ZH, map);
        dictVersion.value += 1;
        apply();
      }
    })
    .catch(() => {});
  dynamicPromise = Promise.all([enTask, zhTask])
    .finally(() => {
      dynamicLoaded = true;
      dynamicPromise = null;
      // 兜底：异步数据渲染晚于词典注入时，稍后再重扫一次
      setTimeout(apply, 900);
    });
  return dynamicPromise;
}

export function toggleLanguage() {
  setLanguage(lang === 'en' ? 'zh' : 'en');
}

let scheduled = false;
const pendingRoots = new Set();

function flush() {
  scheduled = false;
  const roots = Array.from(pendingRoots);
  pendingRoots.clear();
  roots.forEach((root) => {
    try {
      processNode(root);
    } catch (e) { /* ignore */ }
  });
}

export function initI18n() {
  applyLanguage(document.documentElement);
  ensureDynamicContent();
  if (typeof MutationObserver === 'undefined') return;
  const observer = new MutationObserver((mutations) => {
    for (const mutation of mutations) {
      if (mutation.type === 'childList') {
        mutation.addedNodes.forEach((node) => pendingRoots.add(node));
      } else if (mutation.type === 'characterData') {
        pendingRoots.add(mutation.target);
      } else if (mutation.type === 'attributes') {
        pendingRoots.add(mutation.target);
      }
    }
    if (!scheduled && pendingRoots.size) {
      scheduled = true;
      // 不用 requestAnimationFrame：后台标签/无头浏览器会暂停 rAF 导致翻译停滞
      setTimeout(flush, 0);
    }
  });
  observer.observe(document.documentElement, {
    subtree: true,
    childList: true,
    characterData: true,
    attributes: true,
    attributeFilter: ATTRS,
  });
}
