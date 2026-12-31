/* 菜谱自动配图：内置「食材关键词 → Unsplash 免费图」映射（无需 API Key）。
   图片按 Unsplash 直链加载，加载失败或离线时由调用方回退到 emoji 圆环。 */
const W = 'auto=format&fit=crop&w=900&q=72';

const CATEGORIES = [
  { keys: ['牛', '牛腩', '牛排', '肥牛', '牛肉'], ids: ['1544025162-d76694265947', '1555939594-58d7cb561ad1'] },
  { keys: ['猪', '红烧肉', '五花肉', '排骨', '叉烧', '腊肉'], ids: ['1555939594-58d7cb561ad1', '1544025162-d76694265947'] },
  { keys: ['鸡', '鸡翅', '鸡腿', '白切', '宫保', '鸡胸'], ids: ['1504674900247-0877df9cc836', '1555939594-58d7cb561ad1'] },
  { keys: ['鱼', '虾', '海鲜', '蟹', '鲈', '基围', '三文鱼'], ids: ['1467003909585-2f8a72700288'] },
  { keys: ['面', '面条', '拉面', '汤面', '意面', '拌面', '粉', '米线'], ids: ['1585032226651-759b368d7246', '1569718212165-3a8278d5f624', '1476224203421-9ac39bcb3327'] },
  { keys: ['饺', '包子', '点心', '馄饨', '烧麦'], ids: ['1563245372-f21724e3856d'] },
  { keys: ['米饭', '盖浇', '煲', '饭', '咖喱', '炒饭'], ids: ['1526318896980-cf78c088247c', '1512058564366-18510be2db19'] },
  { keys: ['汤', '羹', '炖', '煮', '粥'], ids: ['1476224203421-9ac39bcb3327', '1569718212165-3a8278d5f624'] },
  { keys: ['素', '蔬菜', '沙拉', '豆腐', '青菜', '西兰花', '土豆', '茄子', '萝卜', '凉拌'], ids: ['1512621776951-a57141f2eefd', '1546069901-ba9599a7e63c'] },
  { keys: ['蛋', '番茄', '西红柿'], ids: ['1490645935967-10de6ba17061', '1540189549336-e6e99c3679fe'] },
  { keys: ['披萨', '西餐', '意式', '汉堡'], ids: ['1565299624946-b28f40a0ae38'] },
  { keys: ['早餐', '三明治', '吐司', '松饼', '汉堡'], ids: ['1567620905732-2d1ec7ab7445'] },
  { keys: ['串', '烧烤', '烤', '羊肉', '新疆'], ids: ['1555939594-58d7cb561ad1'] },
  { keys: ['甜品', '糖水', '糕', '蛋糕', '布丁'], ids: ['1540189549336-e6e99c3679fe'] },
];

const FALLBACK = ['1504674900247-0877df9cc836', '1540189549336-e6e99c3679fe', '1414235077428-338989a2e8c0', '1490645935967-10de6ba17061'];

function pickFrom(ids, seedText) {
  let seed = 0;
  const text = seedText || '';
  for (let i = 0; i < text.length; i++) seed = (seed * 31 + text.charCodeAt(i)) >>> 0;
  return ids[seed % ids.length];
}

/** 依据菜名与食材列表返回一张图片 URL；无法匹配时给默认美食图。 */
export function foodImageUrl(title, ingredientNames) {
  const text = `${title || ''} ${(ingredientNames || []).join(' ')}`;
  if (!text.trim()) return url(FALLBACK, text);
  for (const cat of CATEGORIES) {
    if (cat.keys.some((k) => text.includes(k))) return url(cat.ids, text);
  }
  return url(FALLBACK, text);
}

function url(ids, seedText) {
  return `https://images.unsplash.com/photo-${pickFrom(ids, seedText)}?${W}`;
}
