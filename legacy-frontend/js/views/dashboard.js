import { api } from '../api.js';
import {
  icon, esc, recipeCard, bindFavButtons, formatDate, greeting, todayText, emptyState,
} from '../ui.js';

const QUICK_IDEAS = ['番茄牛腩', '减脂晚餐', '10 分钟快手菜', '早餐三明治'];

function formatLatency(ms) {
  if (!ms) return '—';
  return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`;
}

export async function renderDashboard(view, ctx) {
  ctx.setTitle('工作台');
  view.innerHTML = `<div class="page-loading"><span class="spinner"></span><p>正在整理你的厨房…</p></div>`;
  const [data, history] = await Promise.all([
    api.overview(),
    api.listGenerations({ page: 1, size: 4 }).catch(() => ({ items: [], total: 0 })),
  ]);
  if (!ctx.isCurrent()) return;

  const user = ctx.state.user;
  const today = todayText();
  const maxTrend = Math.max(1, ...data.generationTrend.map((item) => item.total));
  const maxCuisine = Math.max(1, ...data.cuisineDistribution.map((item) => item.count));
  const weeklyTotal = data.generationTrend.reduce((sum, item) => sum + item.total, 0);

  const trendBars = data.generationTrend.map((item) => {
    const height = item.total === 0 ? 0 : Math.max(8, Math.round((item.total / maxTrend) * 100));
    const successRatio = item.total === 0 ? 0 : Math.round((item.success / item.total) * 100);
    const label = `${Number(item.date.slice(5, 7))}/${Number(item.date.slice(8, 10))}`;
    return `
      <div class="trend-col" title="${esc(item.date)}：生成 ${item.total} 次，成功 ${item.success} 次">
        <span class="trend-count">${item.total}</span>
        <div class="trend-bar-wrap">
          <div class="trend-bar" style="height:${height}%">
            <span class="trend-success" style="height:${successRatio}%"></span>
          </div>
        </div>
        <span class="trend-label">${label}</span>
      </div>`;
  }).join('');

  const cuisineRows = data.cuisineDistribution.length
    ? data.cuisineDistribution.map((item) => `
        <div class="cuisine-row">
          <span class="cuisine-name">${esc(item.name)}</span>
          <span class="cuisine-track"><span class="cuisine-fill" style="width:${Math.max(6, Math.round((item.count / maxCuisine) * 100))}%"></span></span>
          <span class="cuisine-count">${item.count}</span>
        </div>`).join('')
    : '<p class="muted">还没有菜谱分类数据。</p>';

  const recentCards = data.recentRecipes.length
    ? data.recentRecipes.map(recipeCard).join('')
    : emptyState('🍳', '还没有菜谱', '生成第一道菜，或者手动录入一份家传菜谱。',
      '<a class="btn btn-primary" href="#/generate">开始生成</a>');

  const historyRows = history.items.length
    ? history.items.map((record) => {
        const idea = (record.request && record.request.idea) || '未命名生成任务';
        const ok = record.status === 'SUCCESS';
        const link = record.recipeId
          ? `<a class="history-mini-link" href="#/recipes/${record.recipeId}">查看菜谱 ${icon('arrowRight', 13)}</a>`
          : '';
        return `
          <li class="history-mini">
            <span class="status-dot ${ok ? 'ok' : 'fail'}"></span>
            <div class="history-mini-main">
              <strong>${esc(idea)}</strong>
              <span>${formatDate(record.createdAt)} · ${record.provider === 'mock' ? '演示模式' : '在线模型'}</span>
            </div>
            ${link}
          </li>`;
      }).join('')
    : '<li class="history-mini-empty">还没有记录，去「写菜谱」写下第一道吧。</li>';

  const ideasHtml = QUICK_IDEAS.map((idea) =>
    `<a class="idea-chip" href="#/generate?idea=${encodeURIComponent(idea)}">${esc(idea)}</a>`).join('');

  view.innerHTML = `
    <div class="page dashboard-page">
      <header class="page-head">
        <div>
          <span class="eyebrow">${esc(today)}</span>
          <h1>${greeting()}，${esc(user.nickname)}</h1>
          <p class="page-sub">今天想吃什么？把想法告诉拾味，很快就有一份可以照着做的菜谱。</p>
        </div>
        <div class="page-actions">
          <a class="btn btn-ghost" href="#/plans">${icon('calendar', 16)} 一周餐单</a>
          <a class="btn btn-ghost" href="#/recipes/new">${icon('edit', 16)} 手写菜谱</a>
          <a class="btn btn-primary" href="#/generate">${icon('chefHat', 16)} 写一道新菜</a>
        </div>
      </header>

      <section class="hero-banner">
        <div class="hero-copy">
          <span class="eyebrow light">一日三餐 · 四季烟火</span>
          <h2>把灵感，<br>变成一桌好菜。</h2>
          <p>说说你想吃的菜、手边有哪些食材、有什么忌口。拾味会写下一份用料清楚、步骤完整的家常菜谱。</p>
          <div class="hero-actions">
            <a class="btn btn-light" href="#/generate">${icon('chefHat', 16)} 写一道想吃的菜</a>
            <div class="hero-ideas">${ideasHtml}</div>
          </div>
        </div>
        <div class="hero-art" aria-hidden="true">
          <span class="hero-ring ring-1"></span>
          <span class="hero-ring ring-2"></span>
          <span class="hero-ring ring-3"></span>
          <span class="hero-plate"><span class="hero-dish">🍲</span></span>
          <span class="hero-float float-1">🍅</span>
          <span class="hero-float float-2">🌿</span>
          <span class="hero-float float-3">🥢</span>
        </div>
      </section>

      <section class="stat-grid" aria-label="数据概览">
        <article class="stat-card stat-book">
          <span class="stat-icon">${icon('book', 22)}</span>
          <div class="stat-main"><span class="stat-label">菜谱总数</span><strong class="stat-value">${data.recipeTotal}</strong><span class="stat-note">道可探索的美味${data.userTotal ? ` · 共 ${data.userTotal} 位用户` : ''}</span></div>
          <span class="stat-ghost" aria-hidden="true">01</span>
        </article>
        <article class="stat-card stat-heart">
          <span class="stat-icon">${icon('heart', 22)}</span>
          <div class="stat-main"><span class="stat-label">我的收藏</span><strong class="stat-value">${data.favoriteTotal}</strong><span class="stat-note">份私藏的厨房灵感</span></div>
          <span class="stat-ghost" aria-hidden="true">02</span>
        </article>
        <article class="stat-card stat-spark">
          <span class="stat-icon">${icon('sparkles', 22)}</span>
          <div class="stat-main"><span class="stat-label">写菜谱次数</span><strong class="stat-value">${data.generationTotal}</strong><span class="stat-note">顺利写成 ${data.generationSuccess} 次 · 没写成 ${data.generationFailed} 次</span></div>
          <span class="stat-ghost" aria-hidden="true">03</span>
        </article>
        <article class="stat-card stat-shield">
          <span class="stat-icon">${icon('shield', 22)}</span>
          <div class="stat-main"><span class="stat-label">写成的比例</span><strong class="stat-value">${data.generationTotal ? data.successRate.toFixed(1) : '—'}${data.generationTotal ? '<small>%</small>' : ''}</strong><span class="stat-note">通过核对才算写成 · 平均 ${formatLatency(data.avgLatencyMs)}</span></div>
          <span class="stat-ghost" aria-hidden="true">04</span>
        </article>
      </section>

      <section class="dash-grid">
        <div class="panel recent-panel">
          <div class="panel-head">
            <div><span class="eyebrow">厨房近况</span><h2>最近上新</h2></div>
            <a class="text-link" href="#/recipes">浏览全部 ${icon('arrowRight', 14)}</a>
          </div>
          <div class="recipe-grid recipe-grid-2">${recentCards}</div>
        </div>
        <div class="dash-side">
          <div class="panel trend-panel">
            <div class="panel-head">
              <div><span class="eyebrow">这一周</span><h2>写菜谱的趋势</h2></div>
              <span class="soft-pill">本周 ${weeklyTotal} 次</span>
            </div>
            <div class="trend-chart" role="img" aria-label="近 7 天生成次数柱状图">${trendBars}</div>
            <div class="chart-legend"><span><i class="legend-dot total"></i>生成次数</span><span><i class="legend-dot success"></i>成功</span></div>
          </div>
          <div class="panel cuisine-panel">
            <div class="panel-head"><div><span class="eyebrow">家里的口味</span><h2>菜系风味</h2></div><a class="text-link" href="#/recipes">去逛逛 ${icon('arrowRight', 14)}</a></div>
            <div class="cuisine-list">${cuisineRows}</div>
          </div>
        </div>
      </section>

      <section class="panel history-panel">
        <div class="panel-head">
          <div><span class="eyebrow">最近记录</span><h2>最近的记录</h2></div>
          <a class="text-link" href="#/history">全部记录 ${icon('arrowRight', 14)}</a>
        </div>
        <ul class="history-mini-list">${historyRows}</ul>
      </section>
    </div>`;

  bindFavButtons(view);
}
