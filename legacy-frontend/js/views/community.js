import { api } from '../api.js';
import { icon, esc, recipeCard, bindFavButtons } from '../ui.js';

export async function renderCommunity(view, ctx, query) {
  ctx.setTitle('社区');
  const following = Boolean(query && query.tab === 'following');

  view.innerHTML = `
    <div class="page community-page">
      <header class="page-head">
        <div>
          <span class="eyebrow">厨友之间</span>
          <h1>${following ? '我关注的人' : '社区'}</h1>
          <p class="page-sub">看看厨友们最近写了什么菜，点个赞、留句话，或者点进作者主页关注 TA。</p>
        </div>
        <div class="page-actions">
          <a class="btn btn-ghost" href="#/generate">${icon('chefHat', 16)} 写一道新菜</a>
        </div>
      </header>

      <div class="community-tabs segmented" role="tablist" aria-label="社区动态筛选">
        <a class="seg-btn ${following ? '' : 'active'}" href="#/community">全部动态</a>
        <a class="seg-btn ${following ? 'active' : ''}" href="#/community?tab=following">关注动态</a>
      </div>

      <div id="community-feed" class="community-feed" aria-live="polite">
        <div class="page-loading"><span class="spinner"></span><p>正在翻看大家的菜谱…</p></div>
      </div>
    </div>`;

  const feedEl = view.querySelector('#community-feed');
  let page = 1;
  const size = 12;
  let total = 0;
  let loaded = 0;
  let loading = false;

  bindFavButtons(feedEl, () => {});

  async function load(reset) {
    if (loading) return;
    loading = true;
    if (reset) {
      page = 1;
      loaded = 0;
    }
    try {
      const data = await api.getCommunityFeed({ page, size, following });
      if (!ctx.isCurrent()) return;
      total = data.total || 0;
      const items = data.items || [];
      if (reset) {
        feedEl.innerHTML = '';
        if (!total) {
          feedEl.innerHTML = `
            <div class="empty-state community-empty panel">
              <div class="empty-emoji" aria-hidden="true">${following ? '🍵' : '🍽️'}</div>
              <h3>${following ? '关注的人还没有发布菜谱' : '社区还没有菜谱'}</h3>
              <p>${following ? '去菜谱库逛逛，点进作者主页关注几位喜欢的厨友吧。' : '写出第一道菜谱，和大家分享吧。'}</p>
              <div class="empty-actions">
                <a class="btn btn-primary" href="#/recipes">${icon('book', 15)} 去菜谱库</a>
                ${following ? '' : `<a class="btn btn-ghost" href="#/generate">${icon('chefHat', 15)} 写菜谱</a>`}
              </div>
            </div>`;
          return;
        }
        const grid = document.createElement('div');
        grid.className = 'recipe-grid';
        feedEl.appendChild(grid);
      }
      const grid = feedEl.querySelector('.recipe-grid');
      const fragment = document.createDocumentFragment();
      items.forEach((item) => {
        const holder = document.createElement('div');
        holder.innerHTML = recipeCard(item);
        fragment.appendChild(holder.firstElementChild);
      });
      grid.appendChild(fragment);
      loaded += items.length;

      const oldMore = feedEl.querySelector('.community-more');
      if (oldMore) oldMore.remove();
      if (loaded < total) {
        const more = document.createElement('div');
        more.className = 'community-more';
        more.innerHTML = `<button type="button" class="btn btn-ghost btn-lg" id="community-more-btn">加载更多</button>`;
        more.querySelector('button').addEventListener('click', () => {
          page += 1;
          load(false);
        });
        feedEl.appendChild(more);
      }
    } catch (error) {
      if (!ctx.isCurrent()) return;
      if (reset) {
        feedEl.innerHTML = `
          <div class="empty-state panel">
            <div class="empty-emoji" aria-hidden="true">🍂</div>
            <h3>社区动态暂时没有加载出来</h3>
            <p>${esc(error.message || '请稍后再试')}</p>
            <div class="empty-actions"><button type="button" class="btn btn-primary" id="community-retry">重新加载</button></div>
          </div>`;
        const retry = feedEl.querySelector('#community-retry');
        if (retry) retry.addEventListener('click', () => load(true));
      }
    } finally {
      loading = false;
    }
  }

  await load(true);
}
