import { api } from '../api.js';
import { icon, esc, toast, artEmoji, toneOf } from '../ui.js';

const QUICK_ITEMS = ['番茄', '鸡蛋', '土豆', '鸡胸肉', '西兰花', '豆腐', '牛肉', '虾仁', '青椒', '香菇'];
const DIETARY_OPTIONS = ['素食', '纯素', '无乳制品', '无蛋', '无麸质', '清真', '不吃辣', '无坚果', '无海鲜'];

function matchCardHtml(match) {
  const tone = toneOf({ id: match.recipeId, title: match.title });
  const emoji = artEmoji({ title: match.title, tags: match.tags });
  const allReady = match.missingIngredients.length === 0;
  return `
    <article class="match-card">
      <a class="match-card-link" href="#/recipes/${match.recipeId}">
        <div class="match-top tone-${tone}">
          <span class="match-emoji" aria-hidden="true">${emoji}</span>
          <div class="match-score">
            <strong>${match.matchPercent}<small>%</small></strong>
            <span>食材匹配</span>
          </div>
        </div>
        <div class="match-body">
          <div class="match-title-row">
            <h3>${esc(match.title)}</h3>
            <span class="match-ready ${allReady ? 'is-ready' : ''}">${allReady ? '现有食材就能做' : `还差 ${match.missingIngredients.length} 样`}</span>
          </div>
          <p class="match-summary">${esc(match.summary || '')}</p>
          <div class="match-line have">
            ${icon('check', 14)}
            <span>已有：${match.matchedIngredients.map(esc).join('、')}</span>
          </div>
          ${match.missingIngredients.length ? `
            <div class="match-line miss">
              ${icon('basket', 14)}
              <span>还差：${match.missingIngredients.map((item) => `<em>${esc(item)}</em>`).join('')}</span>
            </div>` : ''}
          <div class="match-meta">
            <span>${match.caloriesPerServing ?? '—'} kcal / 份</span>
            <span>${match.totalMinutes} 分钟</span>
            <span>${match.matchedCount} / ${match.totalMainIngredients} 种主料</span>
          </div>
        </div>
      </a>
    </article>`;
}

export async function renderPantry(view, ctx) {
  ctx.setTitle('冰箱推荐');
  const ingredients = [];

  view.innerHTML = `
    <div class="page pantry-page">
      <header class="page-head">
        <div>
          <span class="eyebrow">打开冰箱看看</span>
          <h1>冰箱里有什么？</h1>
          <p class="page-sub">把现有的食材放进来，拾味会按“能做的程度”给菜谱排一排，还会告诉你差哪几样。</p>
        </div>
        <div class="page-actions">
          <a class="btn btn-ghost" href="#/plans">${icon('calendar', 17)} 安排一周餐单</a>
          <a class="btn btn-primary" href="#/generate">${icon('chefHat', 17)} 写一道新菜</a>
        </div>
      </header>

      <div class="pantry-layout">
        <section class="panel pantry-form-panel">
          <div class="panel-title-row">
            <div><span class="eyebrow">先把食材放进来</span><h2>现有食材</h2></div>
            <span class="soft-pill">打开冰箱，随手搭配</span>
          </div>
          <form id="pantry-form" novalidate>
            <div class="field">
              <label class="field-label" for="pantry-input">添加食材 <small>按回车、逗号或失焦添加</small></label>
              <div class="tag-input" id="pantry-tag-box">
                <div class="tag-chips" id="pantry-chips"></div>
                <input id="pantry-input" class="tag-input-field" type="text" maxlength="30" placeholder="比如 番茄、鸡蛋、土豆…" autocomplete="off">
              </div>
              <div class="idea-suggestions">
                <span class="suggest-label">常备：</span>
                ${QUICK_ITEMS.map((item) => `<button type="button" class="idea-pill" data-pantry-quick="${esc(item)}">${esc(item)}</button>`).join('')}
              </div>
            </div>

            <div class="field">
              <span class="field-label">饮食限制 <small>可选，会过滤掉不符合的菜谱</small></span>
              <div class="option-grid" id="pantry-dietary">
                ${DIETARY_OPTIONS.map((option) => `
                  <label class="option-chip">
                    <input type="checkbox" value="${esc(option)}">
                    <span>${esc(option)}</span>
                  </label>`).join('')}
              </div>
            </div>

            <div class="field">
              <label class="field-label" for="pantry-avoid">忌口食材 <small>用逗号分隔，可选</small></label>
              <input id="pantry-avoid" class="input" type="text" maxlength="200" placeholder="例如：花生、香菜">
            </div>

            <div class="form-error" id="pantry-error" hidden></div>
            <div class="gen-submit-row">
              <button type="submit" class="btn btn-primary btn-lg" id="pantry-submit">${icon('search', 18)} <span>看看能做什么</span></button>
              <button type="button" class="btn btn-ghost btn-lg" id="pantry-ai">${icon('chefHat', 18)} <span>用这些食材让 AI 创作</span></button>
              <span class="gen-disclaimer">只推荐菜谱库里已有的菜谱。盐、油、糖等常备调味料和清水不计入缺少食材。</span>
            </div>
          </form>
        </section>

        <aside class="panel pantry-tip-card">
          <h3>${icon('lightbulb', 17)} 匹配是怎么算的</h3>
          <ol class="pantry-steps">
            <li><span>01</span><p>只看每道菜的主料，常备调味料不算“缺”。</p></li>
            <li><span>02</span><p>“西红柿 = 番茄”“马铃薯 = 土豆”，常见别名会认成同一种。</p></li>
            <li><span>03</span><p>按主料覆盖率排序：能做的排前面，同样匹配时缺得越少越靠前。</p></li>
            <li><span>04</span><p>点开菜谱就能看完整做法；想换口味，还能在详情里让拾味改写。</p></li>
          </ol>
        </aside>
      </div>

      <div id="pantry-results" class="pantry-results-wrap" aria-live="polite"></div>
    </div>`;

  const $ = (selector) => view.querySelector(selector);
  const chipsEl = $('#pantry-chips');
  const input = $('#pantry-input');
  const errorBox = $('#pantry-error');
  const resultsEl = $('#pantry-results');
  const submitButton = $('#pantry-submit');

  const renderChips = () => {
    chipsEl.innerHTML = ingredients.map((value, index) => `
      <span class="input-chip">${esc(value)}
        <button type="button" data-pantry-remove="${index}" aria-label="移除 ${esc(value)}">${icon('x', 11)}</button>
      </span>`).join('');
  };
  const addValues = (raw) => {
    raw.split(/[,，、\n]/).map((item) => item.trim()).filter(Boolean).forEach((value) => {
      if (value.length > 30 || ingredients.length >= 20 || ingredients.includes(value)) return;
      ingredients.push(value);
    });
    renderChips();
  };
  const showError = (message) => {
    errorBox.hidden = false;
    errorBox.innerHTML = `${icon('alert', 15)} <span>${esc(message)}</span>`;
    errorBox.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  };
  const hideError = () => {
    errorBox.hidden = true;
    errorBox.textContent = '';
  };

  input.addEventListener('keydown', (event) => {
    if (event.key === 'Enter' || event.key === ',' || event.key === '，' || event.key === '、') {
      event.preventDefault();
      addValues(input.value);
      input.value = '';
    } else if (event.key === 'Backspace' && input.value === '' && ingredients.length) {
      ingredients.pop();
      renderChips();
    }
  });
  input.addEventListener('blur', () => {
    if (input.value.trim()) {
      addValues(input.value);
      input.value = '';
    }
  });
  chipsEl.addEventListener('click', (event) => {
    const button = event.target.closest('[data-pantry-remove]');
    if (!button) return;
    ingredients.splice(Number(button.dataset.pantryRemove), 1);
    renderChips();
    input.focus();
  });
  view.querySelectorAll('[data-pantry-quick]').forEach((button) => {
    button.addEventListener('click', () => {
      const value = button.dataset.pantryQuick;
      if (!ingredients.includes(value) && ingredients.length < 20) {
        ingredients.push(value);
        renderChips();
      }
      input.focus();
    });
  });

  const renderResults = (response) => {
    if (!response.matches.length) {
      resultsEl.innerHTML = `
        <div class="empty-state pantry-empty">
          <div class="empty-emoji" aria-hidden="true">🥕</div>
          <h3>暂时没有匹配的菜谱</h3>
          <p>可以换几种食材，或者去掉一些饮食限制；也可以直接去写一道新菜。</p>
          <div class="empty-actions">
            <a class="btn btn-primary" href="#/generate">${icon('chefHat', 15)} 写一道新菜</a>
            <a class="btn btn-ghost" href="#/recipes">去菜谱库看看</a>
          </div>
        </div>`;
      return;
    }
    resultsEl.innerHTML = `
      <div class="pantry-result-head">
        <div>
          <span class="eyebrow">看看能做些什么</span>
          <h2>用 <em>${response.inputIngredients.length}</em> 种食材，找到 <em>${response.matches.length}</em> 道可以做的菜</h2>
          <p>在菜谱库的 ${response.scannedRecipes} 道菜里按主料覆盖率排序；点开卡片可以查看完整做法。</p>
        </div>
      </div>
      <div class="match-grid">${response.matches.map(matchCardHtml).join('')}</div>`;
  };

  view.querySelector('#pantry-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    if (submitButton.disabled) return;
    hideError();
    if (!ingredients.length) {
      showError('请先添加至少一种现有食材，比如番茄、鸡蛋、土豆。');
      input.focus();
      return;
    }
    const avoid = $('#pantry-avoid').value.split(/[,，、]/).map((item) => item.trim()).filter(Boolean);
    if (avoid.length > 12) {
      showError('忌口食材最多填写 12 项。');
      return;
    }
    const dietary = Array.from(view.querySelectorAll('#pantry-dietary input:checked')).map((item) => item.value);
    submitButton.disabled = true;
    submitButton.innerHTML = `<span class="spinner spinner-light"></span> <span>正在翻菜谱库…</span>`;
    resultsEl.innerHTML = `<div class="pantry-loading panel"><span class="spinner"></span><p>正在比对食材，翻一翻菜谱库…</p></div>`;
    try {
      const response = await api.matchByIngredients({ ingredients, dietary, avoid, limit: 9 });
      if (!ctx.isCurrent()) return;
      renderResults(response);
      if (!response.matches.length) toast('没有找到匹配的菜谱，试试别的食材', 'info');
      resultsEl.scrollIntoView({ behavior: 'smooth', block: 'start' });
    } catch (error) {
      if (error.status === 401) return;
      resultsEl.innerHTML = '';
      showError(error.message || '匹配失败，请稍后再试');
    } finally {
      if (ctx.isCurrent()) {
        submitButton.disabled = false;
        submitButton.innerHTML = `${icon('search', 18)} <span>看看能做什么</span>`;
      }
    }
  });

  view.querySelector('#pantry-ai').addEventListener('click', () => {
    hideError();
    if (!ingredients.length) {
      showError('先放几样食材，再让拾味用它们创作一道新菜。');
      input.focus();
      return;
    }
    const avoid = $('#pantry-avoid').value.split(/[,，、]/).map((item) => item.trim()).filter(Boolean).slice(0, 12);
    const dietary = Array.from(view.querySelectorAll('#pantry-dietary input:checked')).map((item) => item.value);
    try {
      sessionStorage.setItem('shiwu_generate_prefill', JSON.stringify({
        ingredients: ingredients.slice(0, 12),
        dietary,
        avoid,
      }));
    } catch (e) {
      // sessionStorage 不可用时忽略，仍可直接进入写菜谱页
    }
    ctx.navigate('#/generate');
  });

  renderChips();
}
