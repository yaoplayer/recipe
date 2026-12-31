import { api } from '../api.js';
import { icon, esc, pagination, formatDate } from '../ui.js';

const PAGE_SIZE = 8;

function latencyText(ms) {
  if (ms === null || ms === undefined) return '—';
  return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`;
}

function constraintChips(request) {
  if (!request) return '';
  const chips = [];
  if (request.cuisine) chips.push(request.cuisine);
  if (request.taste) chips.push(`口味 ${request.taste}`);
  if (request.difficulty) chips.push(`难度 ${request.difficulty}`);
  if (request.servings) chips.push(`${request.servings} 人份`);
  if (request.maxCalories) chips.push(`≤ ${request.maxCalories} kcal/份`);
  if (request.maxMinutes) chips.push(`≤ ${request.maxMinutes} 分钟`);
  if (request.mealType) chips.push(request.mealType);
  (request.dietary || []).forEach((item) => chips.push(`饮食限制 ${item}`));
  (request.avoid || []).forEach((item) => chips.push(`忌口 ${item}`));
  (request.ingredients || []).forEach((item) => chips.push(`食材 ${item}`));
  if (request.extra) chips.push(`补充：${request.extra}`);
  return chips.length
    ? `<div class="history-constraints">${chips.map((chip) => `<span class="constraint-chip">${esc(chip)}</span>`).join('')}</div>`
    : '';
}

function recordHtml(record) {
  const ok = record.status === 'SUCCESS';
  const request = record.request || {};
  const idea = request.idea || '未命名生成任务';
  const provider = record.provider === 'mock' ? '演示模式' : (record.provider || '在线模型');
  let resultBlock;
  if (ok) {
    resultBlock = record.recipeId
      ? `<a class="history-recipe-link" href="#/recipes/${record.recipeId}">${icon('book', 16)} <span>${esc(record.recipeTitle || '查看生成的菜谱')}</span> ${icon('arrowRight', 15)}</a>`
      : `<span class="history-deleted">${icon('trash', 14)} 生成的菜谱已被删除</span>`;
  } else {
    resultBlock = `<div class="history-error">${icon('alert', 16)} <span>${esc(record.errorMessage || '生成失败，原因未知')}</span></div>`;
  }
  return `
    <article class="history-card ${ok ? 'success' : 'failed'}">
      <div class="history-rail">
        <span class="history-status-dot">${icon(ok ? 'check' : 'alert', 15)}</span>
        <span class="history-id">No.${record.id}</span>
      </div>
      <div class="history-main">
        <div class="history-headline">
          <div>
            <span class="status-badge ${ok ? 'ok' : 'fail'}">${ok ? '写好了' : '这次没写成'}</span>
            <h3>${esc(idea)}</h3>
          </div>
          <time>${formatDate(record.createdAt)}</time>
        </div>
        ${constraintChips(record.request)}
        <div class="history-metrics">
          <span>${icon('cpu', 13)} ${esc(record.model || provider)}</span>
          <span>${icon('refresh', 13)} 尝试 ${record.attempts} 次</span>
          <span>${icon('clock', 13)} ${latencyText(record.latencyMs)}</span>
          <span>${icon('sparkles', 13)} ${record.promptTokens != null ? `${record.promptTokens} / ${record.completionTokens != null ? record.completionTokens : 0} tokens` : 'tokens 未统计'}</span>
          ${record.promptVersion ? `<span>${icon('sliders', 13)} 模板 v${record.promptVersion}</span>` : ''}
        </div>
        ${resultBlock}
      </div>
    </article>`;
}

export async function renderHistory(view, ctx, query) {
  ctx.setTitle('写菜谱记录');
  const state = { page: Math.max(1, parseInt(query.page, 10) || 1) };

  view.innerHTML = `
    <div class="page history-page">
      <header class="page-head">
        <div>
          <span class="eyebrow">写菜谱的足迹</span>
          <h1>写菜谱记录</h1>
          <p class="page-sub">每一次写菜谱都有记录：用了什么模式、试了几次、花了多久、结果如何，都能在这里回看。</p>
        </div>
        <div class="page-actions">
          <a class="btn btn-primary" href="#/generate">${icon('chefHat', 16)} 再写一道</a>
        </div>
      </header>
      <div class="result-meta-row"><span id="history-count">正在加载…</span><span class="muted">仅展示你自己的生成记录</span></div>
      <div id="history-results"></div>
    </div>`;

  const results = view.querySelector('#history-results');
  const countEl = view.querySelector('#history-count');
  let fetchSeq = 0;

  const fetchHistory = async () => {
    const seq = ++fetchSeq;
    results.innerHTML = `<div class="history-skeleton">${Array.from({ length: 3 }).map(() => '<div class="skeleton skeleton-history"></div>').join('')}</div>`;
    countEl.textContent = '正在加载…';
    history.replaceState(null, '', `#/history${state.page > 1 ? `?page=${state.page}` : ''}`);
    try {
      const data = await api.listGenerations({ page: state.page, size: PAGE_SIZE });
      if (seq !== fetchSeq || !ctx.isCurrent()) return;
      countEl.innerHTML = `<strong>共 ${data.total} 条生成记录</strong>`;
      if (data.total === 0) {
        results.innerHTML = `
          <div class="empty-state">
            <div class="empty-emoji" aria-hidden="true">📝</div>
            <h3>还没有生成记录</h3>
            <p>完成第一次写菜谱后，这里会留下尝试次数、耗时和校验结果的完整记录。</p>
            <div class="empty-actions"><a class="btn btn-primary" href="#/generate">${icon('chefHat', 15)} 去写第一道菜</a></div>
          </div>`;
        return;
      }
      results.innerHTML = `
        <div class="history-list">${data.items.map(recordHtml).join('')}</div>
        ${pagination(data)}`;
    } catch (error) {
      if (seq !== fetchSeq || !ctx.isCurrent()) return;
      countEl.textContent = '加载失败';
      results.innerHTML = `
        <div class="error-state">
          <div class="error-emoji">🕰️</div>
          <h3>生成记录加载失败</h3>
          <p>${esc(error.message || '请稍后重试')}</p>
          <button type="button" class="btn btn-primary" id="history-retry">${icon('refresh', 15)} 重新加载</button>
        </div>`;
      const retry = results.querySelector('#history-retry');
      if (retry) retry.addEventListener('click', fetchHistory);
    }
  };

  results.addEventListener('click', (event) => {
    const button = event.target.closest('[data-page]');
    if (!button || button.disabled) return;
    state.page = Number(button.dataset.page);
    fetchHistory();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  });

  await fetchHistory();
}
