import { api } from '../api.js';
import { currentLang } from '../i18n.js';
import {
  icon, esc, toast, bindFavButtons, confirmDialog, downloadBlob, formatDate,
  sourceBadge, toneOf, artEmoji, difficultyClass,
} from '../ui.js';

function quantityText(value) {
  if (!Number.isFinite(value)) return '';
  const rounded = value >= 20 ? Math.round(value) : Math.round(value * 10) / 10;
  return String(rounded);
}

function ingredientText(amount, unit) {
  if (amount === null || amount === undefined || amount === '') return unit || '适量';
  return `${quantityText(Number(amount))} ${unit || ''}`.trim();
}

function macroBlock(detail) {
  const protein = Number(detail.proteinPerServing || 0);
  const fat = Number(detail.fatPerServing || 0);
  const carbs = Number(detail.carbsPerServing || 0);
  const pCal = protein * 4;
  const fCal = fat * 9;
  const cCal = carbs * 4;
  const total = pCal + fCal + cCal;
  const pPct = total > 0 ? Math.round((pCal / total) * 100) : 0;
  const fPct = total > 0 ? Math.round((fCal / total) * 100) : 0;
  const cEnd = Math.min(100, pPct + fPct);
  const gradient = total > 0
    ? `conic-gradient(#4f8f70 0% ${pPct}%, #e2a04a ${pPct}% ${cEnd}%, #d97254 ${cEnd}% 100%)`
    : 'var(--line)';
  return `
    <section class="panel nutrition-panel">
      <div class="panel-head">
        <div><span class="eyebrow">营养参考</span><h2>营养估算</h2></div>
        <span class="soft-pill">每份</span>
      </div>
      <div class="nutrition-body">
        <div class="macro-donut" style="background:${gradient}">
          <div class="macro-hole">
            <strong>${detail.caloriesPerServing ?? '—'}</strong>
            <span>kcal</span>
          </div>
        </div>
        <div class="macro-list">
          <div class="macro-row"><span class="macro-dot protein"></span><span>蛋白质</span><strong>${detail.proteinPerServing != null ? `${detail.proteinPerServing} g` : '—'}</strong></div>
          <div class="macro-row"><span class="macro-dot fat"></span><span>脂肪</span><strong>${detail.fatPerServing != null ? `${detail.fatPerServing} g` : '—'}</strong></div>
          <div class="macro-row"><span class="macro-dot carb"></span><span>碳水化合物</span><strong>${detail.carbsPerServing != null ? `${detail.carbsPerServing} g` : '—'}</strong></div>
        </div>
      </div>
      <p class="nutrition-note">${icon('info', 13)} 热量与宏量营养素为模型估算值，仅供日常饮食参考，不作为医疗或营养处方依据。</p>
      ${auditBlock(detail)}
    </section>`;
}

function auditBlock(detail) {
  const audit = detail.nutritionAudit;
  if (!audit || !audit.status) return '';
  const status = audit.status;
  const label = status === 'CONSISTENT' ? '数值自洽' : status === 'DEVIATION' ? '偏差待核' : '样本不足';
  const sub = status === 'CONSISTENT' ? '与本地食材成分表独立核算结果一致'
    : status === 'DEVIATION' ? '与独立核算偏差较大，建议核对用量'
      : '可折算用量的食材不足，未作偏差判断';
  return `
    <div class="audit-row audit-${status.toLowerCase()}">
      <span class="audit-badge">${icon('shield', 13)} ${label}</span>
      <div class="audit-copy">
        <strong>${sub}</strong>
        <p>${esc(audit.message || '')}</p>
      </div>
    </div>`;
}

function versionStrip(versions) {
  if (!versions || !Array.isArray(versions.versions) || versions.versions.length <= 1) return '';
  const items = versions.versions.map((item, index) => `
    <a class="version-chip ${item.current ? 'is-current' : ''}" href="#/recipes/${item.recipeId}" title="${esc(item.instruction || '最初的版本')}">
      <span>v${index + 1}</span>
      <strong>${esc(item.title)}</strong>
    </a>`).join('<span class="version-arrow" aria-hidden="true">→</span>');
  return `
    <div class="version-strip" aria-label="改写版本">
      <span class="version-strip-label">${icon('history', 15)} 版本链 · 共 ${versions.versions.length} 版</span>
      <div class="version-list">${items}</div>
    </div>`;
}

function similarHtml(list) {
  if (!Array.isArray(list) || !list.length) return '';
  return `
    <section class="similar-section" aria-label="相似菜谱推荐">
      <div class="section-head">
        <div>
          <span class="eyebrow">还可以试试</span>
          <h2>相似菜谱</h2>
        </div>
        <span class="soft-pill">本地推荐 · 不消耗 Token</span>
      </div>
      <div class="similar-grid">
        ${list.map((item) => `
          <a class="similar-card" href="#/recipes/${item.id}">
            <div class="similar-top">
              <span>${esc(item.cuisine || '家常菜')} · ${esc(item.difficulty || '中等')}</span>
              <em>${item.caloriesPerServing ?? '—'} kcal</em>
            </div>
            <h3>${esc(item.title)}</h3>
            <p>${esc(item.summary || '')}</p>
            <div class="similar-foot">
              <span>${icon('clock', 13)} ${item.totalMinutes} 分钟</span>
              ${item.sharedIngredients && item.sharedIngredients.length
                ? `<span class="similar-shared">同用 ${item.sharedIngredients.slice(0, 3).map(esc).join('、')}</span>` : ''}
            </div>
          </a>`).join('')}
      </div>
    </section>`;
}

function openCookingMode(detail) {
  const steps = detail.steps || [];
  const items = detail.ingredients || [];
  if (!steps.length || document.querySelector('.cook-overlay')) return;
  const L = (zh, en) => (currentLang() === 'en' ? en : zh);
  const remaining = {};
  steps.forEach((step, i) => {
    remaining[i] = step.durationMinutes ? step.durationMinutes * 60 : 0;
  });
  const checked = new Set();
  const state = { idx: 0, tick: null, running: false, finished: false };
  const fmt = (sec) => {
    const safe = Math.max(0, sec);
    return `${String(Math.floor(safe / 60)).padStart(2, '0')}:${String(safe % 60).padStart(2, '0')}`;
  };
  const overlay = document.createElement('div');
  overlay.className = 'cook-overlay';
  overlay.setAttribute('role', 'dialog');
  overlay.setAttribute('aria-modal', 'true');
  overlay.setAttribute('aria-label', '烹饪模式');
  document.body.appendChild(overlay);
  document.body.classList.add('cook-open');
  document.addEventListener('keydown', onKey);

  function onKey(event) {
    if (event.key === 'Escape') close();
  }
  function stopTimer() {
    if (state.tick) {
      clearInterval(state.tick);
      state.tick = null;
    }
    state.running = false;
  }
  function close() {
    stopTimer();
    overlay.remove();
    document.body.classList.remove('cook-open');
    document.removeEventListener('keydown', onKey);
  }

  function render() {
    if (state.finished) {
      overlay.innerHTML = `
        <div class="cook-shell cook-done">
          <div class="cook-done-mark">${icon('check', 36)}</div>
          <span class="eyebrow">${L('烹饪完成', 'Finished')}</span>
          <h2>${L('做好了，开饭吧！', 'All done — enjoy your meal!')}</h2>
          <p>${esc(detail.title)}</p>
          <button type="button" class="btn btn-primary btn-lg" id="cook-close-done">${L('关闭', 'Close')}</button>
        </div>`;
      overlay.querySelector('#cook-close-done').addEventListener('click', close);
      return;
    }
    const step = steps[state.idx];
    const rem = remaining[state.idx];
    const duration = step.durationMinutes ? step.durationMinutes * 60 : 0;
    const pct = Math.round(((state.idx + 1) / steps.length) * 100);
    const started = duration > 0 && rem > 0 && rem < duration;
    overlay.innerHTML = `
      <div class="cook-shell">
        <header class="cook-top">
          <button type="button" class="cook-close" id="cook-close">${icon('x', 16)} <span>退出</span></button>
          <div class="cook-progress">
            <span class="eyebrow">${L('烹饪模式', 'Cooking mode')}</span>
            <strong>${state.idx + 1} / ${steps.length}</strong>
          </div>
          <div class="cook-progress-track"><i style="width:${pct}%"></i></div>
        </header>
        <div class="cook-body">
          <aside class="cook-side">
            <span class="eyebrow">${L('备料清单', 'Prep list')}</span>
            <h2>${esc(detail.title)}</h2>
            <p class="cook-side-hint">${L('点击食材可勾选已备好', 'Tap ingredients as you prep them')}</p>
            <ul class="cook-ingredients">
              ${items.map((item, index) => `
                <li>
                  <button type="button" class="cook-ing ${checked.has(index) ? 'is-checked' : ''}" data-cook-ing="${index}">
                    <span class="cook-ing-tick">${icon('check', 12)}</span>
                    <span class="cook-ing-name">${esc(item.name)}</span>
                    <em>${esc(ingredientText(item.amount, item.unit))}</em>
                  </button>
                </li>`).join('')}
            </ul>
          </aside>
          <section class="cook-stage">
            <span class="cook-step-no">${L(`第 ${state.idx + 1} 步 / 共 ${steps.length} 步`, `Step ${state.idx + 1} of ${steps.length}`)}</span>
            <p class="cook-action">${esc(step.action)}</p>
            ${step.durationMinutes ? `
              <div class="cook-timer-box">
                <span class="cook-timer" id="cook-timer">${fmt(rem)}</span>
                <div class="cook-timer-actions">
                  <button type="button" class="btn btn-ghost" id="cook-timer-toggle">
                    ${state.running ? L('暂停', 'Pause') : (started ? L('继续计时', 'Resume') : L('开始计时', 'Start timer'))}
                  </button>
                  <button type="button" class="btn btn-ghost" id="cook-timer-reset">${L('重置', 'Reset')}</button>
                </div>
              </div>` : ''}
            <div class="cook-nav">
              <button type="button" class="btn btn-ghost btn-lg" id="cook-prev" ${state.idx === 0 ? 'disabled' : ''}>
                ${icon('arrowLeft', 16)} ${L('上一步', 'Previous')}
              </button>
              ${state.idx === steps.length - 1
                ? `<button type="button" class="btn btn-primary btn-lg" id="cook-finish">${icon('check', 17)} ${L('完成烹饪', 'Finish cooking')}</button>`
                : `<button type="button" class="btn btn-primary btn-lg" id="cook-next">${L('下一步', 'Next step')} ${icon('arrowRight', 17)}</button>`}
            </div>
          </section>
        </div>
      </div>`;

    overlay.querySelector('#cook-close').addEventListener('click', close);
    overlay.querySelectorAll('[data-cook-ing]').forEach((button) => {
      button.addEventListener('click', () => {
        const index = Number(button.dataset.cookIng);
        if (checked.has(index)) checked.delete(index); else checked.add(index);
        button.classList.toggle('is-checked', checked.has(index));
      });
    });
    const prev = overlay.querySelector('#cook-prev');
    if (prev) {
      prev.addEventListener('click', () => {
        if (state.idx <= 0) return;
        stopTimer();
        state.idx -= 1;
        render();
      });
    }
    const next = overlay.querySelector('#cook-next');
    if (next) {
      next.addEventListener('click', () => {
        if (state.idx >= steps.length - 1) return;
        stopTimer();
        state.idx += 1;
        render();
      });
    }
    const finish = overlay.querySelector('#cook-finish');
    if (finish) {
      finish.addEventListener('click', () => {
        stopTimer();
        state.finished = true;
        render();
      });
    }
    const toggle = overlay.querySelector('#cook-timer-toggle');
    if (toggle) {
      toggle.addEventListener('click', () => {
        if (state.running) {
          stopTimer();
          render();
          return;
        }
        if (remaining[state.idx] <= 0) remaining[state.idx] = duration;
        state.running = true;
        state.tick = setInterval(() => {
          remaining[state.idx] -= 1;
          const timerEl = overlay.querySelector('#cook-timer');
          if (timerEl) timerEl.textContent = fmt(remaining[state.idx]);
          if (remaining[state.idx] <= 0) {
            stopTimer();
            render();
            toast(L('时间到！', 'Time is up!'), 'success');
          }
        }, 1000);
        render();
      });
    }
    const reset = overlay.querySelector('#cook-timer-reset');
    if (reset) {
      reset.addEventListener('click', () => {
        stopTimer();
        remaining[state.idx] = duration;
        render();
      });
    }
  }

  render();
}

export async function renderDetail(view, ctx, idParam) {
  ctx.setTitle('菜谱详情');
  const id = Number(idParam);
  if (!Number.isFinite(id) || id <= 0) {
    view.innerHTML = `<div class="error-state"><div class="error-emoji">🍽️</div><h3>没有找到这道菜谱</h3><p>链接中的菜谱编号不正确。</p><a class="btn btn-primary" href="#/recipes">回到菜谱库</a></div>`;
    return;
  }
  view.innerHTML = `<div class="page-loading"><span class="spinner"></span><p>正在摆盘…</p></div>`;
  let detail;
  let origin = null;
  let versions = null;
  let similar = [];
  try {
    [detail, origin, versions, similar] = await Promise.all([
      api.getRecipe(id),
      api.getRecipeOrigin(id).catch(() => null),
      api.getRecipeVersions(id).catch(() => null),
      api.getSimilarRecipes(id, 4).catch(() => []),
    ]);
  } catch (error) {
    if (!ctx.isCurrent()) return;
    if (error.status === 404) {
      view.innerHTML = `<div class="page"><div class="error-state"><div class="error-emoji">🍽️</div><h3>这道菜谱不见了</h3><p>它可能已被作者删除，或者链接有误。</p><a class="btn btn-primary" href="#/recipes">回到菜谱库</a></div></div>`;
      ctx.setTitle('菜谱不存在');
      return;
    }
    throw error;
  }
  if (!ctx.isCurrent()) return;
  ctx.setTitle(detail.title);

  const tone = toneOf(detail);
  const emoji = artEmoji(detail);
  const tags = detail.tags || [];
  const allergens = detail.allergens || [];
  const ingredients = detail.ingredients || [];
  const steps = detail.steps || [];
  const tips = detail.tips || [];
  const baseServings = detail.servings || 1;

  view.innerHTML = `
    <div class="page detail-page">
      <div class="detail-topbar">
        <a class="back-link" href="#/recipes">${icon('arrowLeft', 16)} 返回菜谱库</a>
        <div class="detail-actions">
          ${steps.length ? `<button type="button" class="btn btn-primary" id="detail-cook">${icon('chefHat', 17)} 开始烹饪</button>` : ''}
          <button type="button" class="btn btn-soft-fav btn-soft-like ${detail.liked ? 'is-fav' : ''}" id="detail-like" aria-pressed="${detail.liked}" title="点赞或取消点赞">
            ${icon('thumbsUp', 17)} <span id="like-label">${detail.liked ? '已赞' : '点赞'}</span> <em id="like-count">${detail.likeCount ?? 0}</em>
          </button>
          <button type="button" class="btn btn-soft-fav ${detail.favorited ? 'is-fav' : ''}" id="detail-fav" data-fav-id="${detail.id}" aria-pressed="${detail.favorited}" title="收藏或取消收藏">
            ${icon('heart', 17)} <span id="fav-label">${detail.favorited ? '已收藏' : '收藏'}</span> <em id="fav-count">${detail.favoriteCount}</em>
          </button>
          ${detail.editable ? `<a class="btn btn-ghost" href="#/recipes/${detail.id}/edit">${icon('edit', 16)} 编辑</a>` : ''}
          <button type="button" class="btn btn-ghost" id="detail-export">${icon('download', 16)} 导出</button>
          <button type="button" class="btn btn-ghost" id="detail-print">${icon('printer', 16)} 打印</button>
          ${detail.editable ? `<button type="button" class="btn btn-ghost btn-danger-text" id="detail-delete">${icon('trash', 16)} 删除</button>` : ''}
        </div>
      </div>

      <section class="detail-hero tone-${tone}">
        <div class="detail-hero-copy">
          <div class="detail-hero-kicker">
            ${sourceBadge(detail.source)}
            <span class="hero-cuisine">${esc(detail.cuisine || '家常菜')}</span>
            <span class="hero-difficulty ${difficultyClass(detail.difficulty)}">${esc(detail.difficulty || '中等')}</span>
          </div>
          <h1>${esc(detail.title)}</h1>
          <p class="detail-summary">${esc(detail.summary || '这道菜还没有写简介。')}</p>
          <div class="detail-meta">
            <span class="meta-pill">${icon('clock', 15)} 约 ${detail.totalMinutes} 分钟</span>
            <span class="meta-pill">${icon('users', 15)} ${detail.servings} 人份</span>
            <span class="meta-pill">${icon('flame', 15)} ${detail.caloriesPerServing != null ? `${detail.caloriesPerServing} kcal / 份` : '热量待估算'}</span>
            <span class="meta-pill ghost">${icon('eye', 15)} ${detail.viewCount} 次浏览</span>
          </div>
          ${tags.length ? `<div class="detail-tag-row">${tags.map((tag) => `<span class="tag"># ${esc(tag)}</span>`).join('')}</div>` : ''}
          ${allergens.length ? `
            <div class="allergen-row" aria-label="过敏原提示">
              <span class="allergen-label">含：</span>
              ${allergens.map((item) => `<span class="allergen-chip" data-allergen="${esc(item.code)}">${esc(currentLang() === 'en' ? item.nameEn : item.name)}</span>`).join('')}
            </div>` : ''}
        </div>
        <div class="detail-art" aria-hidden="true">
          <span class="detail-emoji">${emoji}</span>
          <span class="detail-ring r1"></span>
          <span class="detail-ring r2"></span>
          <span class="detail-ring r3"></span>
        </div>
      </section>

      ${origin && origin.sourceRecipeId ? `
        <div class="origin-banner">
          <span class="origin-icon">${icon('notebook', 19)}</span>
          <div>
            <span>改写自 <a href="#/recipes/${origin.sourceRecipeId}">「${esc(origin.sourceTitle)}」</a></span>
            <p>“${esc(origin.instruction)}”</p>
          </div>
        </div>` : ''}
      ${versionStrip(versions)}

      <div class="detail-grid">
        <aside class="detail-side">
          <section class="panel ingredients-panel">
            <div class="panel-head">
              <div><span class="eyebrow">备料清单</span><h2>食材清单</h2></div>
              <div class="serving-scaler" title="换算当前展示的食材用量，不会修改已保存的菜谱">
                <button type="button" id="serv-minus" aria-label="减少一人份">${icon('minus', 14)}</button>
                <span><strong id="servings-value">${baseServings}</strong> 人份</span>
                <button type="button" id="serv-plus" aria-label="增加一人份">${icon('plus', 14)}</button>
              </div>
            </div>
            <ul class="ingredient-list" id="ingredient-list">
              ${ingredients.map((item) => `
                <li class="ingredient-item">
                  <label class="ingredient-check">
                    <input type="checkbox">
                    <span class="checkmark">${icon('check', 12)}</span>
                    <span class="ing-text">
                      <span class="ing-name">${esc(item.name)}</span>
                      <em class="ing-amount" data-base-amount="${item.amount != null ? esc(item.amount) : ''}" data-base-unit="${esc(item.unit || '')}">${esc(ingredientText(item.amount, item.unit))}</em>
                      ${item.note ? `<small>${esc(item.note)}</small>` : ''}
                    </span>
                  </label>
                </li>`).join('')}
            </ul>
            <p class="scale-hint" id="scale-hint">${icon('info', 13)} 用 +/- 调整份数，可换算食材用量（仅影响当前显示）。</p>
          </section>
          ${macroBlock(detail)}
        </aside>

        <div class="detail-main">
          <section class="panel steps-panel">
            <div class="panel-head">
              <div><span class="eyebrow">做法</span><h2>烹饪步骤</h2></div>
              <span class="soft-pill">${steps.length} 步 · 约 ${detail.totalMinutes} 分钟</span>
            </div>
            <ol class="step-list">
              ${steps.map((step) => `
                <li class="step-item">
                  <span class="step-num">${String(step.stepNo).padStart(2, '0')}</span>
                  <div class="step-body">
                    <p>${esc(step.action)}</p>
                    ${step.durationMinutes != null ? `<span class="step-time">${icon('clock', 13)} 约 ${step.durationMinutes} 分钟</span>` : ''}
                  </div>
                </li>`).join('')}
            </ol>
          </section>

          ${tips.length ? `
            <section class="panel detail-tips">
              <h2>${icon('lightbulb', 19)} 厨房小贴士</h2>
              <ul>
                ${tips.map((tip) => `<li>${esc(tip)}</li>`).join('')}
              </ul>
            </section>` : ''}

          <section class="detail-info-strip">
            <div class="detail-info-item"><span>创建者</span><strong><a class="author-link" href="#/users/${detail.ownerId}">${icon('chefHat', 13)} ${esc(detail.ownerName || '匿名厨友')}</a></strong></div>
            <div class="detail-info-item"><span>收录时间</span><strong>${formatDate(detail.createdAt, false)}</strong></div>
            <div class="detail-info-item"><span>菜谱来源</span><strong>${detail.source === 'AI' ? '智能生成' : detail.source === 'SEED' ? '家常示例菜谱' : '手写菜谱'}</strong></div>
            ${detail.aiModel ? `<div class="detail-info-item"><span>使用模型</span><strong>${esc(detail.aiModel)}</strong></div>` : ''}
            <div class="detail-info-item"><span>最近更新</span><strong>${formatDate(detail.updatedAt, false)}</strong></div>
          </section>

          <section class="panel revision-panel" id="revision-panel">
            <div class="revision-head">
              <div>
                <span class="eyebrow">想换个做法</span>
                <h2>让拾味改一改这道菜</h2>
                <p>说出想改的地方，会另存为一份新菜谱，原来的这道不会被改动。</p>
              </div>
              <span class="soft-pill">${icon('chefHat', 14)} 在原菜谱基础上改写</span>
            </div>
            <div class="revision-quick" id="revision-quick">
              ${['少油少盐一点', '做成素食版', `份量改成 ${baseServings === 2 ? 3 : 2} 人份`, '换成不辣的做法']
                .map((text) => `<button type="button" class="idea-pill" data-revise-text="${esc(text)}">${esc(text)}</button>`).join('')}
            </div>
            <form id="revision-form" class="revision-form" novalidate>
              <div class="revision-input-wrap">
                <input id="revision-instruction" class="input input-lg" type="text" maxlength="300"
                       placeholder="例如：少油一点、把牛肉换成鸡胸肉、做成素食版、份量改成 3 人份…"
                       autocomplete="off">
                <button type="submit" class="btn btn-primary" id="revision-submit">${icon('edit', 17)} <span>改写菜谱</span></button>
              </div>
              <p class="revision-hint">${icon('info', 14)} 改写后仍会核对份数、饮食限制与时长热量；不满意可以再改一次。</p>
              <div class="form-error" id="revision-error" hidden></div>
            </form>
          </section>

          <section class="panel comments-panel" id="comments-panel">
            <div class="panel-head">
              <div><span class="eyebrow">厨友交流</span><h2>评论</h2></div>
              <span class="soft-pill" id="comment-count-pill">${detail.commentCount ?? 0} 条</span>
            </div>
            <div id="comment-list" class="comment-list" aria-live="polite">
              <div class="comment-empty">正在加载评论…</div>
            </div>
            <form id="comment-form" class="comment-form" novalidate>
              <textarea id="comment-input" class="textarea" rows="2" maxlength="500" placeholder="说点什么…比如做出来的味道、想改的地方（最多 500 字）"></textarea>
              <div class="comment-form-foot">
                <span class="form-error" id="comment-error" hidden></span>
                <button type="submit" class="btn btn-primary" id="comment-submit">${icon('message', 16)} <span>发表评论</span></button>
              </div>
            </form>
          </section>
        </div>
      </div>
      ${similarHtml(similar)}
    </div>`;

  let currentServings = baseServings;

  const updateAmounts = () => {
    view.querySelectorAll('.ing-amount').forEach((el) => {
      const base = el.dataset.baseAmount;
      const unit = el.dataset.baseUnit || '';
      if (base === '') {
        el.textContent = unit || '适量';
      } else {
        el.textContent = ingredientText(Number(base) * (currentServings / baseServings), unit);
      }
    });
    view.querySelector('#servings-value').textContent = String(currentServings);
    const minus = view.querySelector('#serv-minus');
    const plus = view.querySelector('#serv-plus');
    minus.disabled = currentServings <= 1;
    plus.disabled = currentServings >= 20;
    const hint = view.querySelector('#scale-hint');
    if (currentServings !== baseServings) {
      hint.innerHTML = `${icon('info', 13)} 当前按 ${currentServings} 人份换算显示，原始菜谱为 ${baseServings} 人份。`;
    }
  };
  updateAmounts();
  view.querySelector('#serv-minus').addEventListener('click', () => {
    if (currentServings > 1) {
      currentServings -= 1;
      updateAmounts();
    }
  });
  view.querySelector('#serv-plus').addEventListener('click', () => {
    if (currentServings < 20) {
      currentServings += 1;
      updateAmounts();
    }
  });

  bindFavButtons(view, (result) => {
    const label = view.querySelector('#fav-label');
    const count = view.querySelector('#fav-count');
    if (label) label.textContent = result.favorited ? '已收藏' : '收藏';
    if (count) count.textContent = String(result.favoriteCount);
  });

  view.querySelector('#detail-export').addEventListener('click', async (event) => {
    const button = event.currentTarget;
    if (button.disabled) return;
    button.disabled = true;
    try {
      const { blob, filename } = await api.exportRecipe(detail.id);
      downloadBlob(blob, filename);
      toast('Markdown 菜谱已开始下载', 'success');
    } catch (error) {
      toast(error.message || '导出失败', 'error');
    } finally {
      button.disabled = false;
    }
  });

  view.querySelector('#detail-print').addEventListener('click', () => window.print());

  const deleteButton = view.querySelector('#detail-delete');
  if (deleteButton) {
    deleteButton.addEventListener('click', async () => {
      const ok = await confirmDialog({
        title: '删除这道菜谱？',
        message: `「${detail.title}」将被永久删除，相关的食材、步骤和收藏记录也会一并移除。`,
        confirmText: '确认删除',
        danger: true,
      });
      if (!ok) return;
      deleteButton.disabled = true;
      try {
        await api.deleteRecipe(detail.id);
        toast('菜谱已删除', 'success');
        ctx.navigate('#/recipes');
      } catch (error) {
        deleteButton.disabled = false;
        toast(error.message || '删除失败', 'error');
      }
    });
  }

  const revisionForm = view.querySelector('#revision-form');
  const revisionInput = view.querySelector('#revision-instruction');
  const revisionSubmit = view.querySelector('#revision-submit');
  const revisionError = view.querySelector('#revision-error');
  view.querySelector('#revision-quick').addEventListener('click', (event) => {
    const button = event.target.closest('[data-revise-text]');
    if (!button) return;
    revisionInput.value = button.dataset.reviseText;
    revisionError.hidden = true;
    revisionInput.focus();
  });
  revisionInput.addEventListener('input', () => {
    revisionError.hidden = true;
  });
  revisionForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (revisionSubmit.disabled) return;
    const instruction = revisionInput.value.trim();
    if (!instruction) {
      revisionError.hidden = false;
      revisionError.innerHTML = `${icon('alert', 15)} <span>请先说说想怎么改这道菜。</span>`;
      revisionInput.focus();
      return;
    }
    revisionError.hidden = true;
    revisionSubmit.disabled = true;
    revisionSubmit.innerHTML = `<span class="spinner spinner-light"></span> <span>正在改写菜谱…</span>`;
    try {
      const outcome = await api.reviseRecipe(detail.id, {
        instruction,
        lang: currentLang() === 'en' ? 'en' : 'zh',
      });
      if (!ctx.isCurrent()) return;
      if (outcome && outcome.status === 'SUCCESS' && outcome.recipeId) {
        toast('已经改好啦，正在打开新菜谱', 'success');
        ctx.navigate(`#/recipes/${outcome.recipeId}`);
      } else {
        revisionError.hidden = false;
        revisionError.innerHTML = `${icon('alert', 15)} <span>${esc((outcome && outcome.errorMessage) || '这次改写没有成功，可以换个说法再试一次。')}</span>`;
        toast('这次改写没有成功', 'error');
      }
    } catch (error) {
      if (error.status === 401) return;
      revisionError.hidden = false;
      revisionError.innerHTML = `${icon('alert', 15)} <span>${esc(error.message || '改写失败，请稍后再试')}</span>`;
      toast(error.message || '改写失败', 'error');
    } finally {
      if (ctx.isCurrent()) {
        revisionSubmit.disabled = false;
        revisionSubmit.innerHTML = `${icon('edit', 17)} <span>改写菜谱</span>`;
      }
    }
  });

  const cookButton = view.querySelector('#detail-cook');
  if (cookButton) {
    cookButton.addEventListener('click', () => openCookingMode(detail));
  }

  const likeButton = view.querySelector('#detail-like');
  likeButton.addEventListener('click', async () => {
    if (likeButton.disabled) return;
    likeButton.disabled = true;
    try {
      const result = await api.toggleLike(detail.id);
      if (!ctx.isCurrent()) return;
      detail.liked = result.liked;
      detail.likeCount = result.likeCount;
      likeButton.classList.toggle('is-fav', result.liked);
      likeButton.setAttribute('aria-pressed', String(result.liked));
      view.querySelector('#like-label').textContent = result.liked ? '已赞' : '点赞';
      view.querySelector('#like-count').textContent = String(result.likeCount);
      toast(result.liked ? '已点赞' : '已取消点赞', 'success');
    } catch (error) {
      if (ctx.isCurrent()) toast(error.message || '点赞失败，请稍后再试', 'error');
    } finally {
      likeButton.disabled = false;
    }
  });

  const commentList = view.querySelector('#comment-list');
  const commentForm = view.querySelector('#comment-form');
  const commentInput = view.querySelector('#comment-input');
  const commentError = view.querySelector('#comment-error');
  const commentSubmit = view.querySelector('#comment-submit');
  const commentCountPill = view.querySelector('#comment-count-pill');
  let commentCount = detail.commentCount ?? 0;

  function commentHtml(comment) {
    const initial = Array.from(comment.nickname || '厨')[0] || '厨';
    const isAuthor = comment.userId === detail.ownerId;
    return `
      <article class="comment-item" data-comment-id="${comment.id}">
        <span class="comment-avatar" aria-hidden="true">${esc(initial)}</span>
        <div class="comment-body">
          <div class="comment-head">
            <a class="comment-author" href="#/users/${comment.userId}">${esc(comment.nickname)}</a>
            ${isAuthor ? '<span class="comment-tag">作者</span>' : ''}
            ${comment.role === 'ADMIN' && !isAuthor ? '<span class="comment-tag">管理员</span>' : ''}
            <span class="comment-time">${comment.createdAt ? formatDate(comment.createdAt, true) : ''}</span>
            ${comment.canDelete ? `<button type="button" class="comment-delete" data-delete-comment="${comment.id}" title="删除评论">${icon('trash', 13)}</button>` : ''}
          </div>
          <p class="comment-content">${esc(comment.content)}</p>
        </div>
      </article>`;
  }

  async function loadComments() {
    try {
      const list = await api.listComments(detail.id);
      if (!ctx.isCurrent()) return;
      commentCount = list.length;
      commentCountPill.textContent = `${commentCount} 条`;
      commentList.innerHTML = list.length
        ? list.map(commentHtml).join('')
        : `<div class="comment-empty">还没有评论，来说说第一句话吧。</div>`;
    } catch (error) {
      if (!ctx.isCurrent()) return;
      commentList.innerHTML = `<div class="comment-empty">评论加载失败：${esc(error.message || '请刷新重试')}</div>`;
    }
  }
  loadComments();

  commentList.addEventListener('click', async (event) => {
    const btn = event.target.closest('[data-delete-comment]');
    if (!btn || btn.disabled) return;
    const ok = await confirmDialog({
      title: '删除这条评论？',
      message: '删除后无法恢复。',
      confirmText: '删除',
      danger: true,
    });
    if (!ok) return;
    btn.disabled = true;
    try {
      await api.deleteComment(Number(btn.dataset.deleteComment));
      if (!ctx.isCurrent()) return;
      const item = btn.closest('.comment-item');
      if (item) item.remove();
      commentCount = Math.max(0, commentCount - 1);
      commentCountPill.textContent = `${commentCount} 条`;
      if (!commentList.querySelector('.comment-item')) {
        commentList.innerHTML = `<div class="comment-empty">还没有评论，来说说第一句话吧。</div>`;
      }
      toast('评论已删除', 'success');
    } catch (error) {
      btn.disabled = false;
      toast(error.message || '删除失败', 'error');
    }
  });

  commentInput.addEventListener('input', () => {
    commentError.hidden = true;
  });

  commentForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (commentSubmit.disabled) return;
    const content = commentInput.value.trim();
    if (!content) {
      commentError.hidden = false;
      commentError.innerHTML = `${icon('alert', 15)} <span>请先写点评论内容。</span>`;
      commentInput.focus();
      return;
    }
    commentError.hidden = true;
    commentSubmit.disabled = true;
    const originalHtml = commentSubmit.innerHTML;
    commentSubmit.innerHTML = `<span class="spinner spinner-light"></span> <span>发布中…</span>`;
    try {
      const created = await api.addComment(detail.id, { content });
      if (!ctx.isCurrent()) return;
      const empty = commentList.querySelector('.comment-empty');
      if (empty) commentList.innerHTML = '';
      commentList.insertAdjacentHTML('afterbegin', commentHtml(created));
      commentInput.value = '';
      commentCount += 1;
      commentCountPill.textContent = `${commentCount} 条`;
      toast('评论已发布', 'success');
    } catch (error) {
      if (ctx.isCurrent()) {
        commentError.hidden = false;
        commentError.innerHTML = `${icon('alert', 15)} <span>${esc(error.message || '发布失败，请稍后再试')}</span>`;
      }
    } finally {
      if (ctx.isCurrent()) {
        commentSubmit.disabled = false;
        commentSubmit.innerHTML = originalHtml;
      }
    }
  });
}
