import { api } from '../api.js';
import { icon, esc, recipeCard, bindFavButtons, pagination, emptyState } from '../ui.js';

const CUISINES = ['不限', '家常菜', '川菜', '粤菜', '湘菜', '鲁菜', '苏菜', '浙菜', '闽菜', '徽菜', '东北菜', '西北菜', '云南菜', '日韩料理', '东南亚菜', '西餐', '轻食', '早餐', '其他'];
const DIFFICULTIES = ['不限', '简单', '中等', '进阶'];
const SORTS = [
  ['latest', '最新收录'], ['popular', '最受欢迎'], ['calories', '热量从低到高'], ['time', '用时从短到长'],
];
const TAG_OPTIONS = ['快手菜', '高蛋白', '低卡', '素食', '早餐', '下饭菜', '清淡', '汤羹'];
const PAGE_SIZE = 9;

function selectOptions(list, current) {
  return list.map((item) => `<option value="${esc(item)}" ${item === current ? 'selected' : ''}>${esc(item)}</option>`).join('');
}

function skeletonCards(count = 6) {
  return `<div class="recipe-grid">${Array.from({ length: count }).map(() => `
    <div class="skeleton-card">
      <div class="skeleton skeleton-art"></div>
      <div class="skeleton-body">
        <div class="skeleton skeleton-line short"></div>
        <div class="skeleton skeleton-line title"></div>
        <div class="skeleton skeleton-line"></div>
        <div class="skeleton skeleton-line"></div>
      </div>
    </div>`).join('')}</div>`;
}

export async function renderRecipes(view, ctx, query, options) {
  const favorites = Boolean(options.favorites);
  ctx.setTitle(favorites ? '我的收藏' : '菜谱库');

  const state = {
    page: Math.max(1, parseInt(query.page, 10) || 1),
    keyword: query.keyword || '',
    cuisine: CUISINES.includes(query.cuisine) ? query.cuisine : '不限',
    difficulty: DIFFICULTIES.includes(query.difficulty) ? query.difficulty : '不限',
    tag: query.tag || '',
    mine: query.mine === 'true',
    sort: SORTS.some(([value]) => value === query.sort) ? query.sort : 'latest',
  };

  view.innerHTML = `
    <div class="page recipes-page">
      <header class="page-head">
        <div>
          <span class="eyebrow">${favorites ? '珍藏的味道' : '我的菜谱本'}</span>
          <h1>${favorites ? '我的收藏' : '菜谱库'}</h1>
          <p class="page-sub">${favorites ? '把喜欢的味道留在这里，随时回来翻一翻。' : '家常示例、写出来的新菜与手写菜谱都在这里。慢慢翻，找到今天的那一道。'}</p>
        </div>
        <div class="page-actions">
          <a class="btn btn-ghost" href="#/recipes/new">${icon('edit', 16)} 手写菜谱</a>
          <a class="btn btn-primary" href="#/generate">${icon('chefHat', 16)} 写一道新菜</a>
        </div>
      </header>

      <section class="panel filter-panel">
        <div class="filter-main">
          <form class="search-box" id="search-form" role="search">
            <span class="search-icon">${icon('search', 18)}</span>
            <input id="search-input" type="search" placeholder="搜索菜名、简介或标签…" value="${esc(state.keyword)}" autocomplete="off" aria-label="搜索菜谱">
            <button type="button" class="search-clear" id="search-clear" aria-label="清空搜索" ${state.keyword ? '' : 'hidden'}>${icon('x', 15)}</button>
          </form>
          <select id="filter-cuisine" class="select select-sm" aria-label="按菜系筛选">${selectOptions(CUISINES, state.cuisine)}</select>
          <select id="filter-difficulty" class="select select-sm" aria-label="按难度筛选">${selectOptions(DIFFICULTIES, state.difficulty)}</select>
          <select id="filter-sort" class="select select-sm" aria-label="排序方式">
            ${SORTS.map(([value, label]) => `<option value="${value}" ${value === state.sort ? 'selected' : ''}>${label}</option>`).join('')}
          </select>
        </div>
        <div class="filter-bottom">
          <div class="tag-filters">
            <span class="filter-label">快捷标签</span>
            ${TAG_OPTIONS.map((tag) => `<button type="button" class="tag-filter ${state.tag === tag ? 'active' : ''}" data-tag="${tag}"># ${tag}</button>`).join('')}
          </div>
          <div class="filter-side">
            ${favorites ? '' : `
              <label class="switch">
                <input type="checkbox" id="mine-toggle" ${state.mine ? 'checked' : ''}>
                <span class="switch-track"></span><span>只看我的</span>
              </label>`}
            <button type="button" class="text-link" id="clear-filters">${icon('refresh', 14)} 清空筛选</button>
          </div>
        </div>
      </section>

      <div class="result-meta-row">
        <span id="recipes-count">正在加载…</span>
        <span id="recipes-hint" class="muted"></span>
      </div>
      <div id="recipes-results">${skeletonCards()}</div>
    </div>`;

  const $ = (selector) => view.querySelector(selector);
  const results = $('#recipes-results');
  const countEl = $('#recipes-count');
  const hintEl = $('#recipes-hint');
  const searchInput = $('#search-input');
  const searchClear = $('#search-clear');
  let fetchSeq = 0;
  let searchTimer = null;

  function syncUrl() {
    const params = new URLSearchParams();
    if (state.page > 1) params.set('page', state.page);
    if (state.keyword) params.set('keyword', state.keyword);
    if (state.cuisine !== '不限') params.set('cuisine', state.cuisine);
    if (state.difficulty !== '不限') params.set('difficulty', state.difficulty);
    if (state.tag) params.set('tag', state.tag);
    if (!favorites && state.mine) params.set('mine', 'true');
    if (state.sort !== 'latest') params.set('sort', state.sort);
    const qs = params.toString();
    history.replaceState(null, '', `${favorites ? '#/favorites' : '#/recipes'}${qs ? `?${qs}` : ''}`);
  }

  function updateHint() {
    const pieces = [];
    if (state.keyword) pieces.push(`关键词「${state.keyword}」`);
    if (state.cuisine !== '不限') pieces.push(`菜系：${state.cuisine}`);
    if (state.difficulty !== '不限') pieces.push(`难度：${state.difficulty}`);
    if (state.tag) pieces.push(`标签：${state.tag}`);
    if (state.mine && !favorites) pieces.push('只看我的');
    hintEl.textContent = pieces.join(' · ');
  }

  function hasActiveFilter() {
    return Boolean(state.keyword) || state.cuisine !== '不限' || state.difficulty !== '不限'
      || Boolean(state.tag) || state.mine;
  }

  function resetFilters() {
    state.page = 1;
    state.keyword = '';
    state.cuisine = '不限';
    state.difficulty = '不限';
    state.tag = '';
    state.mine = false;
    state.sort = 'latest';
    searchInput.value = '';
    searchClear.hidden = true;
    $('#filter-cuisine').value = '不限';
    $('#filter-difficulty').value = '不限';
    $('#filter-sort').value = 'latest';
    const mineToggle = $('#mine-toggle');
    if (mineToggle) mineToggle.checked = false;
    view.querySelectorAll('.tag-filter').forEach((button) => button.classList.remove('active'));
    updateHint();
    syncUrl();
    fetchList();
  }

  async function fetchList() {
    const seq = ++fetchSeq;
    results.innerHTML = skeletonCards();
    countEl.textContent = '正在加载…';
    updateHint();
    syncUrl();
    try {
      const data = await api.listRecipes({
        page: state.page,
        size: PAGE_SIZE,
        keyword: state.keyword || undefined,
        cuisine: state.cuisine === '不限' ? undefined : state.cuisine,
        difficulty: state.difficulty === '不限' ? undefined : state.difficulty,
        tag: state.tag || undefined,
        favoriteOnly: favorites || undefined,
        mine: !favorites && state.mine ? true : undefined,
        sort: state.sort,
      });
      if (seq !== fetchSeq || !ctx.isCurrent()) return;
      countEl.innerHTML = `<strong>共 ${data.total} 道菜谱${favorites ? '（在你收藏中）' : ''}</strong>`;
      if (data.total === 0) {
        results.innerHTML = renderEmpty();
        bindEmptyActions();
        return;
      }
      results.innerHTML = `
        <div class="recipe-grid">${data.items.map(recipeCard).join('')}</div>
        ${pagination(data)}`;
    } catch (error) {
      if (seq !== fetchSeq || !ctx.isCurrent()) return;
      countEl.textContent = '加载失败';
      results.innerHTML = `
        <div class="error-state">
          <div class="error-emoji">🍳</div>
          <h3>菜谱加载失败</h3>
          <p>${esc(error.message || '请稍后再试')}</p>
          <button type="button" class="btn btn-primary" id="retry-list">${icon('refresh', 15)} 重新加载</button>
        </div>`;
      const retry = $('#retry-list');
      if (retry) retry.addEventListener('click', fetchList);
    }
  }

  function renderEmpty() {
    if (favorites && !hasActiveFilter()) {
      return emptyState('💛', '还没有收藏的菜谱', '在菜谱库中点亮爱心，喜欢的味道就会出现在这里。',
        '<a class="btn btn-primary" href="#/recipes">去逛逛菜谱库</a>');
    }
    if (favorites) {
      return emptyState('🔎', '收藏里没有符合条件的菜谱', '试试换一个关键词，或者清空筛选条件。',
        '<button type="button" class="btn btn-primary" data-empty-clear>清空筛选</button>');
    }
    if (hasActiveFilter()) {
      return emptyState('🔎', '没有找到符合条件的菜谱', '换个关键词，或者放宽筛选条件试试。',
        `<button type="button" class="btn btn-primary" data-empty-clear>清空筛选</button>
         <a class="btn btn-ghost" href="#/generate">写一道新菜</a>`);
    }
    return emptyState('🍽️', '菜谱库还是空的', '从一道菜开始，搭建属于你的数字厨房。',
      `<a class="btn btn-primary" href="#/generate">${icon('sparkles', 15)} 智能生成</a>
       <a class="btn btn-ghost" href="#/recipes/new">手写菜谱</a>`);
  }

  function bindEmptyActions() {
    results.querySelectorAll('[data-empty-clear]').forEach((button) => button.addEventListener('click', resetFilters));
  }

  bindFavButtons(results, (result) => {
    if (favorites && !result.favorited) {
      fetchList();
    }
  });

  results.addEventListener('click', (event) => {
    const button = event.target.closest('[data-page]');
    if (!button || button.disabled) return;
    state.page = Number(button.dataset.page);
    syncUrl();
    fetchList();
    const panel = view.querySelector('.filter-panel');
    if (panel) panel.scrollIntoView({ behavior: 'smooth', block: 'start' });
  });

  $('#search-form').addEventListener('submit', (event) => {
    event.preventDefault();
    clearTimeout(searchTimer);
    state.keyword = searchInput.value.trim();
    state.page = 1;
    searchClear.hidden = !state.keyword;
    fetchList();
  });
  searchInput.addEventListener('input', () => {
    searchClear.hidden = !searchInput.value;
    clearTimeout(searchTimer);
    searchTimer = setTimeout(() => {
      const value = searchInput.value.trim();
      if (value === state.keyword) return;
      state.keyword = value;
      state.page = 1;
      fetchList();
    }, 450);
  });
  searchClear.addEventListener('click', () => {
    searchInput.value = '';
    searchClear.hidden = true;
    clearTimeout(searchTimer);
    state.keyword = '';
    state.page = 1;
    fetchList();
    searchInput.focus();
  });
  $('#filter-cuisine').addEventListener('change', (event) => {
    state.cuisine = event.target.value;
    state.page = 1;
    fetchList();
  });
  $('#filter-difficulty').addEventListener('change', (event) => {
    state.difficulty = event.target.value;
    state.page = 1;
    fetchList();
  });
  $('#filter-sort').addEventListener('change', (event) => {
    state.sort = event.target.value;
    state.page = 1;
    fetchList();
  });
  view.querySelector('.tag-filters').addEventListener('click', (event) => {
    const button = event.target.closest('[data-tag]');
    if (!button) return;
    const tag = button.dataset.tag;
    state.tag = state.tag === tag ? '' : tag;
    state.page = 1;
    view.querySelectorAll('.tag-filter').forEach((item) => item.classList.toggle('active', item.dataset.tag === state.tag));
    fetchList();
  });
  const mineToggle = $('#mine-toggle');
  if (mineToggle) {
    mineToggle.addEventListener('change', () => {
      state.mine = mineToggle.checked;
      state.page = 1;
      fetchList();
    });
  }
  $('#clear-filters').addEventListener('click', resetFilters);

  updateHint();
  await fetchList();
}
