import { api } from './api.js';
import { currentLang, translateValue } from './i18n.js';

export const ICONS = {
  home: '<path d="M3 10.5 12 3l9 7.5"/><path d="M5 9.5V21h14V9.5"/><path d="M9 21v-6h6v6"/>',
  sparkles: '<path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9L12 3Z"/><path d="M19 15v4"/><path d="M17 17h4"/><path d="M5 3v4"/><path d="M3 5h4"/>',
  book: '<path d="M2 4h6a4 4 0 0 1 4 4v13a3 3 0 0 0-3-3H2Z"/><path d="M22 4h-6a4 4 0 0 0-4 4v13a3 3 0 0 1 3-3h7Z"/>',
  heart: '<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8l1.1 1.1L12 21.3l7.8-7.8 1.1-1.1a5.5 5.5 0 0 0-.1-7.8Z"/>',
  history: '<path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5"/><path d="M12 7v5l3 2"/>',
  sliders: '<path d="M4 21v-7"/><path d="M4 10V3"/><path d="M12 21v-9"/><path d="M12 8V3"/><path d="M20 21v-5"/><path d="M20 12V3"/><path d="M1 14h6"/><path d="M9 8h6"/><path d="M17 16h6"/>',
  logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><path d="m16 17 5-5-5-5"/><path d="M21 12H9"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m21 21-4.3-4.3"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  users: '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
  flame: '<path d="M12 22c4 0 7-2.7 7-7 0-3-1.5-5.2-4.5-7.5-.5 2-1.7 3.2-3.5 3.8C11 8 9.5 5 7 3c0 3-2 5.5-2 10 0 5.5 3 9 7 9Z"/><path d="M12 18c1.7 0 3-1.2 3-3 0-1.4-.8-2.4-2-3.5-.3 1-.9 1.6-1.7 2-.2.5-.3 1-.3 1.5 0 1.8 1.1 3 1 3Z"/>',
  plus: '<path d="M12 5v14"/><path d="M5 12h14"/>',
  minus: '<path d="M5 12h14"/>',
  arrowRight: '<path d="M5 12h14"/><path d="m13 6 6 6-6 6"/>',
  arrowLeft: '<path d="M19 12H5"/><path d="m11 18-6-6 6-6"/>',
  arrowUpRight: '<path d="M7 17 17 7"/><path d="M7 7h10v10"/>',
  check: '<path d="m5 12 4.5 4.5L19 6"/>',
  x: '<path d="m6 6 12 12"/><path d="M18 6 6 18"/>',
  edit: '<path d="M12 20h9"/><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z"/>',
  trash: '<path d="M3 6h18"/><path d="M8 6V4h8v2"/><path d="M19 6l-1 14H6L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/>',
  download: '<path d="M12 3v12"/><path d="m7 10 5 5 5-5"/><path d="M5 21h14"/>',
  printer: '<path d="M6 9V2h12v7"/><path d="M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2"/><rect x="6" y="14" width="12" height="8" rx="1"/>',
  chevronLeft: '<path d="m15 18-6-6 6-6"/>',
  chevronRight: '<path d="m9 18 6-6-6-6"/>',
  chevronDown: '<path d="m6 9 6 6 6-6"/>',
  alert: '<path d="M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0Z"/><path d="M12 9v4"/><path d="M12 17h.01"/>',
  refresh: '<path d="M21 12a9 9 0 1 1-2.6-6.4L21 8"/><path d="M21 3v5h-5"/>',
  menu: '<path d="M3 6h18"/><path d="M3 12h18"/><path d="M3 18h18"/>',
  leaf: '<path d="M11 20A7 7 0 0 1 9.8 6.1C15.5 5 17 4.5 19 2c1 2 2 4.2 2 8 0 5.5-4.8 10-10 10Z"/><path d="M2 21c0-3 1.9-6.5 5-9"/>',
  shield: '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10Z"/><path d="m9 12 2 2 4-4"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5"/><path d="M12 8h.01"/>',
  lightbulb: '<path d="M9 18h6"/><path d="M10 22h4"/><path d="M12 2a7 7 0 0 0-4 12.7c.6.4 1 1.1 1 1.8V17h6v-.5c0-.7.4-1.4 1-1.8A7 7 0 0 0 12 2Z"/>',
  volume: '<path d="M11 5L6 9H2v6h4l5 4V5Z"/><path d="M15.5 8.5a5 5 0 0 1 0 7"/><path d="M18.5 5.5a9.5 9.5 0 0 1 0 13"/>',
  chefHat: '<path d="M6 13.9A4 4 0 0 1 8 6.4a4.5 4.5 0 0 1 8 0A4 4 0 0 1 18 13.9V21H6Z"/><path d="M6 17h12"/>',
  cpu: '<rect x="6" y="6" width="12" height="12" rx="2"/><rect x="10" y="10" width="4" height="4"/><path d="M9 2v4"/><path d="M15 2v4"/><path d="M9 18v4"/><path d="M15 18v4"/><path d="M2 9h4"/><path d="M2 15h4"/><path d="M18 9h4"/><path d="M18 15h4"/>',
  filter: '<path d="M3 5h18l-7 8v6l-4 2v-8Z"/>',
  save: '<path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2Z"/><path d="M17 21v-8H7v8"/><path d="M7 3v5h8"/>',
  eye: '<path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/>',
  utensils: '<path d="M3 2v7c0 1.1.9 2 2 2s2-.9 2-2V2"/><path d="M7 2v20"/><path d="M21 15V2a5 5 0 0 0-5 5v6c0 1.1.9 2 2 2h3Z"/><path d="M19 15v7"/>',
  calendar: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4"/><path d="M8 3v4"/><path d="M3 11h18"/><path d="M8 15h2"/><path d="M14 15h2"/>',
  fridge: '<rect x="6" y="2" width="12" height="20" rx="2"/><path d="M6 10h12"/><path d="M9 6v2"/><path d="M9 14v3"/>',
  basket: '<path d="M3 10h18l-2 10H5L3 10Z"/><path d="m8 10 4-7 4 7"/><path d="M9 14v3"/><path d="M15 14v3"/>',
  notebook: '<path d="M5 3h12a2 2 0 0 1 2 2v16H7a2 2 0 0 1-2-2V3Z"/><path d="M5 7h14"/><path d="M9 11h6"/><path d="M9 15h4"/>',
  thumbsUp: '<path d="M7 10v11H3V10h4Z"/><path d="M7 10l4-7a2 2 0 0 1 2 2v4h5.5a2 2 0 0 1 2 2.4l-1.3 6.4a2 2 0 0 1-2 1.6H7"/>',
  message: '<path d="M21 12a8 8 0 0 1-8 8H4l2.3-3.4A8 8 0 1 1 21 12Z"/>',
  camera: '<path d="M4 7h3l1.5-2h7L17 7h3a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1Z"/><circle cx="12" cy="13" r="3.5"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2"/><path d="M12 20v2"/><path d="M4.9 4.9l1.4 1.4"/><path d="M17.7 17.7l1.4 1.4"/><path d="M2 12h2"/><path d="M20 12h2"/><path d="M4.9 19.1l1.4-1.4"/><path d="M17.7 6.3l1.4-1.4"/>',
  moon: '<path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8Z"/>',
  globe: '<circle cx="12" cy="12" r="9"/><path d="M3 12h18"/><path d="M12 3a15 15 0 0 1 0 18"/><path d="M12 3a15 15 0 0 0 0 18"/>',
  activity: '<path d="M3 12h4l3-8 4 16 3-8h4"/>',
};

export function icon(name, size = 18) {
  const body = ICONS[name] || ICONS.info;
  return `<svg class="icon" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${body}</svg>`;
}

export function esc(value) {
  if (value === null || value === undefined) return '';
  return String(value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function toast(message, type = 'success') {
  const root = document.getElementById('toast-root');
  if (!root) return;
  const icons = { success: 'check', error: 'alert', info: 'info' };
  // 英文模式下创建时即翻译，不依赖 observer 时序
  const text = currentLang() === 'en' ? translateValue(message) : message;
  const el = document.createElement('div');
  el.className = `toast toast-${type}`;
  el.innerHTML = `<span class="toast-icon">${icon(icons[type] || 'info', 16)}</span><span>${esc(text)}</span>`;
  root.appendChild(el);
  requestAnimationFrame(() => el.classList.add('show'));
  setTimeout(() => {
    el.classList.remove('show');
    setTimeout(() => el.remove(), 220);
  }, 3200);
}

export function formatDate(iso, withTime = true) {
  if (!iso) return '—';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return String(iso);
  const pad = (n) => String(n).padStart(2, '0');
  const year = date.getFullYear() !== new Date().getFullYear() ? `${date.getFullYear()}年` : '';
  const base = `${year}${date.getMonth() + 1}月${date.getDate()}日`;
  return withTime ? `${base} ${pad(date.getHours())}:${pad(date.getMinutes())}` : base;
}

export function greeting() {
  const hour = new Date().getHours();
  if (hour < 5) return '夜深了';
  if (hour < 11) return '早上好';
  if (hour < 13) return '中午好';
  if (hour < 18) return '下午好';
  return '晚上好';
}

export function todayText() {
  const date = new Date();
  const week = ['日', '一', '二', '三', '四', '五', '六'][date.getDay()];
  return `${date.getMonth() + 1} 月 ${date.getDate()} 日 · 星期${week}`;
}

function hashText(text) {
  let hash = 0;
  for (let i = 0; i < text.length; i += 1) {
    hash = (hash * 31 + text.charCodeAt(i)) >>> 0;
  }
  return hash;
}

export function toneOf(recipe) {
  return hashText(`${recipe.id || ''}-${recipe.title || ''}`) % 6;
}

export function artEmoji(recipe) {
  const text = `${recipe.title || ''} ${(recipe.tags || []).join(' ')}`;
  if (/鱼香肉丝/.test(text)) return '🥢';
  if (/汤|羹/.test(text)) return '🍲';
  if (/三明治|吐司/.test(text)) return '🥪';
  if (/酸奶|水果杯|草莓/.test(text)) return '🍓';
  if (/粥/.test(text)) return '🥣';
  if (/面/.test(text)) return '🍜';
  if (/蛋炒饭|炒饭/.test(text)) return '🍚';
  if (/番茄|西红柿/.test(text)) return '🍅';
  if (/虾/.test(text)) return '🍤';
  if (/鱼|鲈/.test(text)) return '🐟';
  if (/豆腐|麻婆/.test(text)) return '🍲';
  if (/西兰花|西蓝花/.test(text)) return '🥦';
  if (/青菜|油菜|上海青|香菇/.test(text)) return '🥬';
  if (/黄瓜/.test(text)) return '🥒';
  if (/土豆/.test(text)) return '🥔';
  if (/南瓜/.test(text)) return '🎃';
  if (/玉米/.test(text)) return '🌽';
  if (/茄子/.test(text)) return '🍆';
  if (/鸡翅|鸡腿|鸡/.test(text)) return '🍗';
  if (/牛|羊|猪|排骨|红烧肉|肉/.test(text)) return '🥩';
  if (/蛋/.test(text)) return '🍳';
  return '🍽️';
}

export function sourceBadge(source) {
  if (source === 'AI') {
    return `<span class="source-badge source-ai">${icon('chefHat', 12)} 智能生成</span>`;
  }
  if (source === 'SEED') {
    return `<span class="source-badge source-seed">${icon('leaf', 12)} 家常示例</span>`;
  }
  return `<span class="source-badge source-manual">${icon('edit', 12)} 手写菜谱</span>`;
}

export function recipeCard(recipe) {
  const tone = toneOf(recipe);
  const fav = Boolean(recipe.favorited);
  const tags = (recipe.tags || []).slice(0, 3);
  return `
    <article class="recipe-card" data-tone="${tone}">
      <a class="recipe-card-link" href="#/recipes/${recipe.id}" aria-label="查看菜谱：${esc(recipe.title)}">
        <div class="card-art tone-${tone}">
          <span class="art-emoji" aria-hidden="true">${artEmoji(recipe)}</span>
          <span class="art-cuisine">${esc(recipe.cuisine || '家常')}</span>
          <span class="art-ring ring-a"></span>
          <span class="art-ring ring-b"></span>
        </div>
        <div class="card-body">
          <div class="card-topline">
            ${sourceBadge(recipe.source)}
            <span class="card-time">${icon('clock', 13)} ${recipe.totalMinutes} 分钟</span>
          </div>
          <h3 class="card-title">${esc(recipe.title)}</h3>
          <p class="card-summary">${esc(recipe.summary || '这道菜还没有写简介。')}</p>
          <div class="card-meta">
            <span>${icon('users', 14)} ${recipe.servings} 人份</span>
            <span>${icon('flame', 14)} ${recipe.caloriesPerServing ? `${recipe.caloriesPerServing} kcal` : '热量待估算'}</span>
            <span>${icon('thumbsUp', 14)} ${recipe.likeCount ?? 0}</span>
            <span>${icon('message', 14)} ${recipe.commentCount ?? 0}</span>
          </div>
          <div class="card-author-row">${icon('chefHat', 13)} <span>${esc(recipe.ownerName || '匿名厨友')}</span></div>
          <div class="card-tags">
            ${tags.map((tag) => `<span class="tag"># ${esc(tag)}</span>`).join('')}
          </div>
        </div>
      </a>
      <button type="button" class="fav-btn ${fav ? 'is-fav' : ''}" data-fav-id="${recipe.id}"
              aria-pressed="${fav}" aria-label="${fav ? '取消收藏' : '收藏菜谱'}"
              title="${fav ? '取消收藏' : '收藏菜谱'}">${icon('heart', 18)}</button>
    </article>`;
}

export function bindFavButtons(root, onChanged) {
  if (!root) return;
  root.addEventListener('click', async (event) => {
    const button = event.target.closest('[data-fav-id]');
    if (!button || !root.contains(button)) return;
    event.preventDefault();
    event.stopPropagation();
    if (button.disabled) return;
    button.disabled = true;
    try {
      const result = await api.toggleFavorite(Number(button.dataset.favId));
      button.classList.toggle('is-fav', result.favorited);
      button.setAttribute('aria-pressed', String(result.favorited));
      const label = result.favorited ? '取消收藏' : '收藏菜谱';
      button.setAttribute('aria-label', label);
      button.title = label;
      button.classList.remove('pop');
      void button.offsetWidth;
      button.classList.add('pop');
      toast(result.favorited ? '已加入收藏' : '已取消收藏', 'success');
      if (typeof onChanged === 'function') onChanged(result, button);
    } catch (error) {
      toast(error.message || '收藏操作失败', 'error');
    } finally {
      button.disabled = false;
    }
  });
}

export function pagination(pageData) {
  if (!pageData || pageData.pages <= 1) return '';
  const page = pageData.page;
  const pages = pageData.pages;
  return `
    <nav class="pagination" aria-label="分页">
      <button class="page-btn" type="button" data-page="${page - 1}" ${page <= 1 ? 'disabled' : ''}>
        ${icon('chevronLeft', 16)} 上一页
      </button>
      <span class="page-info">第 ${page} / ${pages} 页 · 共 ${pageData.total} 条</span>
      <button class="page-btn" type="button" data-page="${page + 1}" ${page >= pages ? 'disabled' : ''}>
        下一页 ${icon('chevronRight', 16)}
      </button>
    </nav>`;
}

export function emptyState(emoji, title, description, actionHtml = '') {
  return `
    <div class="empty-state">
      <div class="empty-emoji" aria-hidden="true">${emoji}</div>
      <h3>${esc(title)}</h3>
      <p>${esc(description)}</p>
      ${actionHtml ? `<div class="empty-actions">${actionHtml}</div>` : ''}
    </div>`;
}

export function confirmDialog({ title, message, confirmText = '确认', cancelText = '取消', danger = true }) {
  return new Promise((resolve) => {
    const wrap = document.createElement('div');
    wrap.className = 'modal-backdrop';
    wrap.innerHTML = `
      <div class="modal" role="dialog" aria-modal="true" aria-label="${esc(title)}">
        <div class="modal-icon ${danger ? 'danger' : ''}">${icon(danger ? 'alert' : 'info', 24)}</div>
        <h3>${esc(title)}</h3>
        <p>${esc(message)}</p>
        <div class="modal-actions">
          <button type="button" class="btn btn-ghost" data-modal-cancel>${esc(cancelText)}</button>
          <button type="button" class="btn ${danger ? 'btn-danger' : 'btn-primary'}" data-modal-ok>${esc(confirmText)}</button>
        </div>
      </div>`;
    document.getElementById('modal-root').appendChild(wrap);
    requestAnimationFrame(() => wrap.classList.add('show'));

    const close = (value) => {
      wrap.classList.remove('show');
      document.removeEventListener('keydown', onKey);
      setTimeout(() => wrap.remove(), 180);
      resolve(value);
    };
    const onKey = (event) => {
      if (event.key === 'Escape') close(false);
    };
    document.addEventListener('keydown', onKey);
    wrap.addEventListener('click', (event) => {
      if (event.target === wrap) close(false);
    });
    wrap.querySelector('[data-modal-cancel]').addEventListener('click', () => close(false));
    wrap.querySelector('[data-modal-ok]').addEventListener('click', () => close(true));
    wrap.querySelector('[data-modal-ok]').focus();
  });
}

export function downloadBlob(blob, filename) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function plainAmount(value) {
  if (value === null || value === undefined || value === '') return '';
  const number = Number(value);
  if (Number.isNaN(number)) return String(value);
  return String(Math.round(number * 100) / 100);
}

export function difficultyClass(value) {
  if (value === '简单') return 'easy';
  if (value === '进阶') return 'hard';
  return 'medium';
}

export function setTitle(title) {
  document.title = title ? `${title} · 拾味` : '拾味';
}

export function formatLatency(ms) {
  if (!ms && ms !== 0) return '—';
  return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`;
}

/* ===== 连续下厨打卡（Duolingo 式 streak）：按本地日期记录下厨的天数 ===== */
const COOK_DAYS_KEY = 'shiwu_cook_days';

function cookDayKey(date = new Date()) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

/** 记一次“今天下厨了”（生成成功 / 完成烹饪时调用）。 */
export function markCookDay() {
  try {
    const raw = localStorage.getItem(COOK_DAYS_KEY);
    const list = raw ? JSON.parse(raw) : [];
    const set = new Set(Array.isArray(list) ? list : []);
    set.add(cookDayKey());
    localStorage.setItem(COOK_DAYS_KEY, JSON.stringify([...set].sort().slice(-400)));
  } catch (e) { /* ignore */ }
}

/** 返回 { streak, todayDone }：截至今天（或昨天为止）的连续下厨天数。 */
export function cookStreak() {
  try {
    const raw = localStorage.getItem(COOK_DAYS_KEY);
    const list = raw ? JSON.parse(raw) : [];
    const set = new Set(Array.isArray(list) ? list : []);
    const today = new Date();
    const todayKey = cookDayKey(today);
    const todayDone = set.has(todayKey);
    let cursor = new Date(today.getFullYear(), today.getMonth(), today.getDate());
    if (!todayDone) cursor.setDate(cursor.getDate() - 1); // 今天还没做，从昨天开始往前数
    let streak = 0;
    while (set.has(cookDayKey(cursor))) {
      streak += 1;
      cursor.setDate(cursor.getDate() - 1);
    }
    return { streak, todayDone };
  } catch (e) {
    return { streak: 0, todayDone: false };
  }
}
