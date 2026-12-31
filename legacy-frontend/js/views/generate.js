import { api } from '../api.js';
import { currentLang } from '../i18n.js';
import { icon, esc, recipeCard, toast } from '../ui.js';
import { artEmoji, toneOf, sourceBadge } from '../ui.js';

const QUICK_IDEAS = ['番茄炒蛋', '宫保鸡丁', '地三鲜', '泰式冬阴功汤', '减脂晚餐', '早餐三明治'];
const CUISINES = ['不限', '家常菜', '川菜', '粤菜', '湘菜', '鲁菜', '苏菜', '浙菜', '闽菜', '徽菜', '东北菜', '西北菜', '云南菜', '日韩料理', '东南亚菜', '西餐', '轻食', '早餐', '其他'];
const TASTES = ['不限', '清淡', '酸甜', '香辣', '咸鲜', '麻辣', '甜香'];
const DIFFICULTIES = ['不限', '简单', '中等', '进阶'];
const MEAL_TYPES = ['不限', '早餐', '午餐', '晚餐', '加餐'];
const DIETARY_OPTIONS = ['素食', '纯素', '无乳制品', '无蛋', '无麸质', '清真', '不吃辣', '无坚果', '无海鲜'];
const PIPELINE = [
  ['写下想法', '把想吃的菜、人数、忌口与热量目标整理清楚'],
  ['认真写菜谱', '按家常做法写出食材、步骤、小贴士与营养估算'],
  ['整理成菜谱', '把用量、单位和顺序整理清楚，方便照着下厨'],
  ['核对要求', '检查忌口、饮食限制、份数、时长与热量上限'],
  ['收进菜谱本', '把菜谱和食材步骤保存好，也记下这次写菜谱的经过'],
];

function defaultDraft() {
  return {
    idea: '', ingredients: [], cuisine: '不限', taste: '不限', difficulty: '不限', servings: 2,
    maxCalories: '', maxMinutes: '', mealType: '不限', dietary: [], avoid: [], extra: '',
  };
}

let draft = defaultDraft();
let draftOwner = null;
let loading = false;
let lastOutcome = null;

function selectHtml(id, options, value) {
  return options.map((option) =>
    `<option value="${esc(option)}" ${option === value ? 'selected' : ''}>${esc(option)}</option>`).join('');
}

function chipInputHtml(field, chips) {
  return `
    <div class="tag-input">
      <div class="tag-chips" id="${field}-chips">
        ${chips.map((value, index) => `
          <span class="input-chip">${esc(value)}
            <button type="button" data-chip-field="${field}" data-chip-index="${index}" aria-label="移除 ${esc(value)}">${icon('x', 11)}</button>
          </span>`).join('')}
      </div>
      <input id="${field}-input" class="tag-input-field" type="text" placeholder="输入后按回车添加，也可以用逗号分隔" autocomplete="off">
    </div>`;
}

const PREFILL_KEY = 'shiwu_generate_prefill';

function applyPreference(target, pref) {
  if (!pref || typeof pref !== 'object') return false;
  const pick = (value, options, fallback) => (value && options.includes(value) ? value : fallback);
  target.cuisine = pick(pref.cuisine, CUISINES, target.cuisine);
  target.taste = pick(pref.taste, TASTES, target.taste);
  target.mealType = pick(pref.mealType, MEAL_TYPES, target.mealType);
  target.difficulty = pick(pref.difficulty, DIFFICULTIES, target.difficulty);
  if (Number.isInteger(pref.servings) && pref.servings >= 1 && pref.servings <= 12) {
    target.servings = pref.servings;
  }
  target.maxCalories = pref.maxCalories != null ? String(pref.maxCalories) : '';
  target.maxMinutes = pref.maxMinutes != null ? String(pref.maxMinutes) : '';
  target.dietary = Array.isArray(pref.dietary)
    ? pref.dietary.filter((item) => DIETARY_OPTIONS.includes(item)) : [];
  target.avoid = Array.isArray(pref.avoid) ? pref.avoid.slice(0, 12) : [];
  if (pref.extra) target.extra = String(pref.extra).slice(0, 300);
  return true;
}

export async function renderGenerate(view, ctx, query) {
  ctx.setTitle('写菜谱');
  const user = ctx.state.user;
  let prefNotice = '';
  if (draftOwner !== user.id) {
    draft = defaultDraft();
    draftOwner = user.id;
    try {
      const saved = await api.getPreferences();
      if (!ctx.isCurrent()) return;
      if (saved && saved.updatedAt && applyPreference(draft, saved)) {
        prefNotice = '已带入上次的偏好，可继续修改';
      }
    } catch (error) {
      // 读取偏好失败不影响正常写菜谱
    }
  }
  try {
    const raw = sessionStorage.getItem(PREFILL_KEY);
    if (raw) {
      sessionStorage.removeItem(PREFILL_KEY);
      const prefill = JSON.parse(raw);
      if (prefill && typeof prefill === 'object') {
        if (Array.isArray(prefill.ingredients)) {
          draft.ingredients = [...new Set([...draft.ingredients,
            ...prefill.ingredients.filter((item) => typeof item === 'string' && item.trim()).map((item) => item.trim())])].slice(0, 12);
        }
        if (Array.isArray(prefill.dietary)) {
          prefill.dietary.forEach((item) => {
            if (DIETARY_OPTIONS.includes(item) && !draft.dietary.includes(item)) draft.dietary.push(item);
          });
        }
        if (Array.isArray(prefill.avoid)) {
          draft.avoid = [...new Set([...draft.avoid,
            ...prefill.avoid.filter((item) => typeof item === 'string' && item.trim()).map((item) => item.trim())])].slice(0, 12);
        }
        prefNotice = '已带入冰箱里的食材，可继续补充';
      }
    }
  } catch (error) {
    // 忽略损坏的预填数据
  }
  loading = false;
  lastOutcome = null;
  if (query && query.idea) {
    draft.idea = String(query.idea).slice(0, 100);
  }

  view.innerHTML = `
    <div class="page generate-page">
      <header class="page-head">
        <div>
          <span class="eyebrow">厨房灵感</span>
          <h1>写一份新菜谱</h1>
          <p class="page-sub">把想法、食材和忌口告诉拾味，它会认真写成一份可以照着做的菜谱。</p>
        </div>
        <div class="page-actions">
          <a class="btn btn-ghost" href="#/history">${icon('history', 16)} 生成记录</a>
        </div>
      </header>

      <div class="gen-grid">
        <section class="panel gen-form-panel">
          <div class="panel-title-row">
            <div><span class="eyebrow">先说说想吃什么</span><h2>今天想吃什么？</h2></div>
            ${prefNotice
              ? `<span class="soft-pill pref-notice">${icon('history', 13)} ${esc(prefNotice)}</span>`
              : `<span class="soft-pill">${icon('sparkles', 13)} 必填：菜品想法</span>`}
          </div>
          <form id="gen-form" class="gen-form" novalidate>
            <div class="field">
              <label class="field-label" for="idea-input">菜品想法 <em>*</em></label>
              <div class="idea-input-wrap">
                <span class="idea-icon">${icon('chefHat', 20)}</span>
                <input id="idea-input" class="input input-lg" type="text" maxlength="100"
                       placeholder="例如：番茄牛腩、适合孩子的晚餐、减脂午餐…"
                       value="${esc(draft.idea)}" autocomplete="off" required>
              </div>
              <div class="idea-suggestions">
                <span class="suggest-label">试试：</span>
                ${QUICK_IDEAS.map((idea) => `<button type="button" class="idea-pill" data-idea="${esc(idea)}">${esc(idea)}</button>`).join('')}
              </div>
            </div>

            <div class="form-row form-row-3">
              <div class="field">
                <label class="field-label" for="cuisine-select">菜系偏好</label>
                <select id="cuisine-select" class="select">${selectHtml('cuisine', CUISINES, draft.cuisine)}</select>
              </div>
              <div class="field">
                <label class="field-label" for="taste-select">口味偏好</label>
                <select id="taste-select" class="select">${selectHtml('taste', TASTES, draft.taste)}</select>
              </div>
              <div class="field">
                <label class="field-label" for="meal-select">餐次</label>
                <select id="meal-select" class="select">${selectHtml('meal', MEAL_TYPES, draft.mealType)}</select>
              </div>
            </div>

            <div class="field">
              <span class="field-label">难度要求</span>
              <div class="segmented" id="difficulty-seg" role="group" aria-label="难度要求">
                ${DIFFICULTIES.map((level) => `<button type="button" class="seg-btn ${draft.difficulty === level ? 'active' : ''}" data-difficulty="${level}">${level}</button>`).join('')}
              </div>
            </div>

            <div class="form-row form-row-3">
              <div class="field">
                <span class="field-label">用餐人数</span>
                <div class="stepper" aria-label="用餐人数">
                  <button type="button" class="stepper-btn" data-servings="-1" aria-label="减少一人份">${icon('minus', 16)}</button>
                  <span class="stepper-value"><strong id="serv-count">${draft.servings}</strong> 人份</span>
                  <button type="button" class="stepper-btn" data-servings="1" aria-label="增加一人份">${icon('plus', 16)}</button>
                </div>
              </div>
              <div class="field">
                <label class="field-label" for="max-calories">每份热量上限 <small>可选</small></label>
                <div class="unit-input"><input id="max-calories" class="input" type="number" min="50" max="3000" step="10" inputmode="numeric" placeholder="不限" value="${esc(draft.maxCalories)}"><span>kcal</span></div>
              </div>
              <div class="field">
                <label class="field-label" for="max-minutes">总时长上限 <small>可选</small></label>
                <div class="unit-input"><input id="max-minutes" class="input" type="number" min="5" max="720" step="5" inputmode="numeric" placeholder="不限" value="${esc(draft.maxMinutes)}"><span>分钟</span></div>
              </div>
            </div>

            <div class="field">
              <label class="field-label" for="ingredients-input">手边现有的食材 <small>可选，按回车添加</small></label>
              ${chipInputHtml('ingredients', draft.ingredients)}
              <p class="field-hint">填写后拾味会尽量围绕这些食材来写。</p>
            </div>

            <div class="field">
              <span class="field-label">饮食限制 <small>可多选</small></span>
              <div class="option-grid" id="dietary-options">
                ${DIETARY_OPTIONS.map((option) => `
                  <label class="option-chip">
                    <input type="checkbox" value="${esc(option)}" ${draft.dietary.includes(option) ? 'checked' : ''}>
                    <span>${esc(option)}</span>
                  </label>`).join('')}
              </div>
              <p class="field-hint">「素食」按蛋奶素处理；选择后会由规则引擎扫描菜名、食材与步骤，确保没有冲突。</p>
            </div>

            <div class="field">
              <label class="field-label" for="avoid-input">忌口 / 过敏食材 <small>可选，按回车添加</small></label>
              ${chipInputHtml('avoid', draft.avoid)}
              <p class="field-hint">例如：花生、香菜、海鲜。系统会检查生成结果中是否出现这些食材，出现则自动重试或判定失败。</p>
            </div>

            <div class="field">
              <label class="field-label" for="extra-input">补充要求 <small>可选</small></label>
              <textarea id="extra-input" class="textarea" rows="2" maxlength="300"
                        placeholder="例如：少油少盐、只有一口炒锅、想要下饭一点…">${esc(draft.extra)}</textarea>
            </div>

            <div class="form-error" id="gen-error" hidden></div>

            <div class="gen-submit-row">
              <button type="submit" class="btn btn-primary btn-lg" id="gen-submit">
                ${icon('sparkles', 18)} <span>开始智能生成</span>
              </button>
              <span class="gen-disclaimer">${icon('info', 14)} 营养数据为估算值，仅供参考；严重过敏请以实际配料为准。</span>
            </div>
          </form>
        </section>

        <aside class="gen-aside">
          <section class="panel pipeline-panel">
            <div class="panel-title-row">
              <div><span class="eyebrow">菜谱是怎么写出来的</span><h2>从想法到菜谱</h2></div>
              <span class="engine-pill ${ctx.state.health && ctx.state.health.mock ? 'mock' : 'live'}">
                <i></i>${ctx.state.health && ctx.state.health.mock ? '演示模式' : '在线写作'}
              </span>
            </div>
            <ol class="pipeline" id="pipeline">
              ${PIPELINE.map((item, index) => `
                <li class="pipeline-step" data-step="${index + 1}">
                  <span class="step-index">${String(index + 1).padStart(2, '0')}</span>
                  <div class="step-copy"><strong>${esc(item[0])}</strong><span>${esc(item[1])}</span></div>
                  <span class="step-mark">${icon('check', 13)}</span>
                </li>`).join('')}
            </ol>
            <div class="pipeline-foot">
              ${icon('shield', 15)}
              <p>草稿只是“候选菜谱”。只有通过格式解析与全部硬性规则校验，才会收进菜谱库；不合格时会带着原因重新写一遍。</p>
            </div>
          </section>

          <section class="panel tips-panel">
            <h3>${icon('lightbulb', 17)} 让结果更好的小技巧</h3>
            <ul>
              <li>想法越具体越好，比如“两人份的川菜小炒，不辣”。</li>
              <li>有忌口一定要写，规则引擎会替你检查，但安全信息仍需自行核对。</li>
              <li>设置时长和热量上限时留一点余量，过紧的限制可能导致候选菜谱被拒绝。</li>
            </ul>
          </section>
        </aside>
      </div>

      <div id="gen-result" class="gen-result-wrap" aria-live="polite"></div>
    </div>`;

  const $ = (selector) => view.querySelector(selector);
  const form = $('#gen-form');
  const ideaInput = $('#idea-input');
  const errorBox = $('#gen-error');
  const submitBtn = $('#gen-submit');
  const resultEl = $('#gen-result');
  const pipelineEl = $('#pipeline');
  const stepEls = Array.from(pipelineEl.querySelectorAll('.pipeline-step'));
  let timers = [];

  const clearTimers = () => {
    timers.forEach((timer) => clearTimeout(timer));
    timers = [];
  };
  const setStep = (index, state) => {
    const el = stepEls[index - 1];
    if (!el) return;
    el.classList.remove('active', 'done', 'failed');
    if (state) el.classList.add(state);
  };
  const resetPipeline = () => {
    clearTimers();
    stepEls.forEach((el) => el.classList.remove('active', 'done', 'failed'));
  };

  const renderChips = (field) => {
    const container = $(`#${field}-chips`);
    if (!container) return;
    container.innerHTML = draft[field].map((value, index) => `
      <span class="input-chip">${esc(value)}
        <button type="button" data-chip-field="${field}" data-chip-index="${index}" aria-label="移除 ${esc(value)}">${icon('x', 11)}</button>
      </span>`).join('');
  };

  const bindTagInput = (field) => {
    const input = $(`#${field}-input`);
    const container = $(`#${field}-chips`);
    const addValues = (raw) => {
      raw.split(/[,，、\n]/).map((item) => item.trim()).filter(Boolean).forEach((value) => {
        if (value.length > 30 || draft[field].length >= 12 || draft[field].includes(value)) return;
        draft[field].push(value);
      });
      renderChips(field);
    };
    input.addEventListener('keydown', (event) => {
      if (event.key === 'Enter' || event.key === ',' || event.key === '，' || event.key === '、') {
        event.preventDefault();
        addValues(input.value);
        input.value = '';
      } else if (event.key === 'Backspace' && input.value === '' && draft[field].length > 0) {
        draft[field].pop();
        renderChips(field);
      }
    });
    input.addEventListener('blur', () => {
      if (input.value.trim()) {
        addValues(input.value);
        input.value = '';
      }
    });
    container.addEventListener('click', (event) => {
      const button = event.target.closest('[data-chip-index]');
      if (!button) return;
      draft[field].splice(Number(button.dataset.chipIndex), 1);
      renderChips(field);
      input.focus();
    });
  };
  bindTagInput('ingredients');
  bindTagInput('avoid');

  // 快捷想法
  view.querySelectorAll('[data-idea]').forEach((button) => {
    button.addEventListener('click', () => {
      draft.idea = button.dataset.idea;
      ideaInput.value = button.dataset.idea;
      view.querySelectorAll('[data-idea]').forEach((item) => item.classList.toggle('active', item === button));
      ideaInput.focus();
    });
  });

  // 难度分段选择
  const difficultySeg = $('#difficulty-seg');
  difficultySeg.addEventListener('click', (event) => {
    const button = event.target.closest('[data-difficulty]');
    if (!button) return;
    draft.difficulty = button.dataset.difficulty;
    difficultySeg.querySelectorAll('.seg-btn').forEach((item) => item.classList.toggle('active', item === button));
  });

  // 用餐人数步进器
  view.querySelectorAll('[data-servings]').forEach((button) => {
    button.addEventListener('click', () => {
      const delta = Number(button.dataset.servings);
      draft.servings = Math.min(12, Math.max(1, draft.servings + delta));
      $('#serv-count').textContent = String(draft.servings);
    });
  });

  // 饮食限制多选
  $('#dietary-options').addEventListener('change', () => {
    draft.dietary = Array.from(view.querySelectorAll('#dietary-options input:checked')).map((input) => input.value);
  });

  const showError = (message) => {
    errorBox.hidden = false;
    errorBox.innerHTML = `${icon('alert', 15)} <span>${esc(message)}</span>`;
    errorBox.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  };
  const hideError = () => {
    errorBox.hidden = true;
    errorBox.textContent = '';
  };
  const setBusy = (busy) => {
    loading = busy;
    submitBtn.disabled = busy;
    form.classList.toggle('is-busy', busy);
    if (busy) {
      submitBtn.innerHTML = `<span class="spinner spinner-light"></span><span>拾味正在写菜谱…</span>`;
    } else {
      submitBtn.innerHTML = `${icon('sparkles', 18)} <span>开始智能生成</span>`;
    }
  };

  const parseBoundedInt = (raw, min, max, label) => {
    if (raw === undefined || raw === null || String(raw).trim() === '') return null;
    const value = Number(raw);
    if (!Number.isFinite(value) || !Number.isInteger(value) || value < min || value > max) {
      throw new Error(`${label}需为 ${min} 到 ${max} 之间的整数`);
    }
    return value;
  };

  const renderOutcome = (outcome) => {
    if (outcome.status === 'SUCCESS' && outcome.recipe) {
      const recipe = outcome.recipe;
      const tone = toneOf(recipe);
      resultEl.innerHTML = `
        <section class="gen-result panel result-success">
          <div class="result-head">
            <span class="result-kicker">${icon('check', 15)} 写好啦，已经收进菜谱库</span>
            <div class="result-metrics">
              <span>${icon('chefHat', 13)} ${outcome.provider === 'mock' ? '演示模式' : '在线写作'}</span>
              <span>${icon('refresh', 13)} 共写了 ${outcome.attempts} 遍</span>
              <span>${icon('clock', 13)} 用时 ${(outcome.latencyMs / 1000).toFixed(1)} 秒</span>
            </div>
          </div>
          <div class="result-main">
            <div class="result-art tone-${tone}" aria-hidden="true">
              <span class="art-emoji">${artEmoji(recipe)}</span>
              <span class="art-ring ring-a"></span>
              <span class="art-ring ring-b"></span>
            </div>
            <div class="result-copy">
              <div class="result-title-row">
                <h2>${esc(recipe.title)}</h2>
                ${sourceBadge(recipe.source)}
              </div>
              <p>${esc(recipe.summary || '')}</p>
              <div class="result-meta">
                <span>${icon('utensils', 14)} ${esc(recipe.cuisine || '家常菜')}</span>
                <span>${icon('flame', 14)} ${recipe.caloriesPerServing || '—'} kcal / 份</span>
                <span>${icon('clock', 14)} 约 ${recipe.totalMinutes} 分钟</span>
                <span>${icon('users', 14)} ${recipe.servings} 人份</span>
              </div>
              <div class="result-tags">${(recipe.tags || []).map((tag) => `<span class="tag"># ${esc(tag)}</span>`).join('')}</div>
            </div>
            <div class="result-actions">
              <a class="btn btn-primary" href="#/recipes/${recipe.id}">查看完整菜谱 ${icon('arrowRight', 16)}</a>
              <button type="button" class="btn btn-ghost" id="gen-again">${icon('refresh', 15)} 再写一道</button>
            </div>
          </div>
          <div class="result-strip">
            <div><span>食材</span><strong>${recipe.ingredients.length} 种</strong></div>
            <div><span>步骤</span><strong>${recipe.steps.length} 步</strong></div>
            <div><span>难度</span><strong>${esc(recipe.difficulty)}</strong></div>
            <p>${icon('shield', 14)} 已通过忌口、饮食限制、份数、时长与热量规则校验</p>
          </div>
        </section>`;
      const again = $('#gen-again');
      if (again) {
        again.addEventListener('click', () => {
          resultEl.innerHTML = '';
          resetPipeline();
          ideaInput.focus();
          view.querySelector('.gen-form-panel').scrollIntoView({ behavior: 'smooth', block: 'start' });
        });
      }
      toast('菜谱已生成并保存到菜谱库', 'success');
    } else {
      resultEl.innerHTML = `
        <section class="gen-result panel result-failed">
          <div class="result-fail-icon">${icon('alert', 26)}</div>
          <div class="result-fail-copy">
            <span class="eyebrow">这次没写成</span>
            <h2>这次没能写出一份合格的菜谱</h2>
            <p>${esc(outcome.errorMessage || '生成结果未通过校验。')}</p>
            <p class="muted">系统共尝试 ${outcome.attempts} 次，失败记录已保存。可以适当放宽时长或热量限制、减少忌口条目，或者把想法写得更具体一些，然后再次尝试。</p>
          </div>
          <a class="btn btn-ghost" href="#/history">查看生成记录</a>
        </section>`;
      toast('生成失败，原因已记录', 'error');
    }
    resultEl.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  };

  const finishPipeline = async (success) => {
    clearTimers();
    stepEls.forEach((el) => el.classList.remove('active', 'failed'));
    if (success) {
      stepEls.forEach((el) => el.classList.add('done'));
    } else {
      stepEls[0].classList.add('done');
      stepEls[1].classList.add('done');
      stepEls[2].classList.add('failed');
    }
  };

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (loading) return;
    hideError();
    draft.idea = ideaInput.value.trim();
    draft.cuisine = $('#cuisine-select').value;
    draft.taste = $('#taste-select').value;
    draft.mealType = $('#meal-select').value;
    draft.maxCalories = $('#max-calories').value.trim();
    draft.maxMinutes = $('#max-minutes').value.trim();
    draft.extra = $('#extra-input').value.trim();
    draft.dietary = Array.from(view.querySelectorAll('#dietary-options input:checked')).map((input) => input.value);

    if (!draft.idea) {
      showError('请先告诉拾味你想做什么菜。');
      ideaInput.focus();
      return;
    }
    let payload;
    try {
      payload = {
        idea: draft.idea,
        ingredients: draft.ingredients,
        cuisine: draft.cuisine === '不限' ? null : draft.cuisine,
        taste: draft.taste === '不限' ? null : draft.taste,
        difficulty: draft.difficulty === '不限' ? null : draft.difficulty,
        servings: draft.servings,
        maxCalories: parseBoundedInt(draft.maxCalories, 50, 3000, '每份热量上限'),
        maxMinutes: parseBoundedInt(draft.maxMinutes, 5, 720, '总时长上限'),
        mealType: draft.mealType === '不限' ? null : draft.mealType,
        dietary: draft.dietary,
        avoid: draft.avoid,
        extra: draft.extra || null,
        lang: currentLang() === 'en' ? 'en' : 'zh',
      };
    } catch (error) {
      showError(error.message);
      return;
    }

    setBusy(true);
    resultEl.innerHTML = '';
    resetPipeline();
    setStep(1, 'done');
    setStep(2, 'active');
    timers.push(setTimeout(() => {
      if (!ctx.isCurrent()) return;
      if (stepEls[1].classList.contains('active')) {
        setStep(2, 'active');
      }
    }, 350));

    try {
      const outcome = await api.generate(payload);
      if (!ctx.isCurrent()) return;
      loading = false;
      lastOutcome = outcome;
      if (outcome.status === 'SUCCESS') {
        // 自动记住这次使用的偏好，下次进入写菜谱时自动带入
        api.savePreferences({
          cuisine: payload.cuisine,
          taste: payload.taste,
          difficulty: payload.difficulty,
          mealType: payload.mealType,
          servings: payload.servings,
          maxCalories: payload.maxCalories,
          maxMinutes: payload.maxMinutes,
          dietary: payload.dietary,
          avoid: payload.avoid,
          extra: payload.extra,
        }).catch(() => {});
      }
      await finishPipeline(outcome.status === 'SUCCESS');
      renderOutcome(outcome);
    } catch (error) {
      if (!ctx.isCurrent()) return;
      if (error.status === 401) return;
      await finishPipeline(false);
      showError(error.message || '生成请求失败，请稍后重试');
      toast('生成请求没有成功发出', 'error');
    } finally {
      if (ctx.isCurrent()) setBusy(false);
    }
  });

  if (draft.idea) {
    const matched = view.querySelector(`[data-idea="${CSS.escape(draft.idea)}"]`);
    if (matched) matched.classList.add('active');
  }
}
