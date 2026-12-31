import { api } from '../api.js';
import { icon, esc, toast, confirmDialog } from '../ui.js';

const CUISINES = ['不限', '家常菜', '川菜', '粤菜', '湘菜', '鲁菜', '苏菜', '浙菜', '闽菜', '徽菜', '东北菜', '西北菜', '云南菜', '日韩料理', '东南亚菜', '西餐', '轻食', '早餐', '其他'];
const DIETARY_OPTIONS = ['素食', '纯素', '无乳制品', '无蛋', '无麸质', '清真', '不吃辣', '无坚果', '无海鲜'];
const DAY_OPTIONS = [1, 3, 7];

function pad(value) {
  return String(value).padStart(2, '0');
}

function localDateInput(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

function dateLabel(iso) {
  if (!iso) return '';
  const parts = String(iso).slice(0, 10).split('-').map(Number);
  if (parts.length !== 3 || parts.some(Number.isNaN)) return iso;
  return `${parts[1]}月${parts[2]}日`;
}

function dateRangeLabel(start, end) {
  if (!start || !end) return '';
  if (start === end) return dateLabel(start);
  return `${dateLabel(start)} — ${dateLabel(end)}`;
}

function savedPlanHtml(plan) {
  return `
    <article class="saved-plan">
      <a class="saved-plan-main" href="#/plans/${plan.id}">
        <span class="saved-plan-date">${esc(dateRangeLabel(plan.startDate, plan.endDate))}</span>
        <h3>${esc(plan.name)}</h3>
        <div class="saved-plan-meta">
          <span>${plan.days} 天</span><i></i><span>${plan.servings} 人份</span>
          ${plan.targetCalories ? `<i></i><span>每日参考 ${plan.targetCalories} kcal</span>` : ''}
        </div>
      </a>
      <span class="saved-plan-arrow">${icon('chevronRight', 18)}</span>
      <button type="button" class="icon-btn plan-delete" data-plan-delete="${plan.id}" title="删除这份餐单" aria-label="删除餐单 ${esc(plan.name)}">${icon('trash', 17)}</button>
    </article>`;
}

export async function renderPlans(view, ctx) {
  ctx.setTitle('一周餐单');
  const today = localDateInput(new Date());
  const state = { days: 7, servings: 2 };

  view.innerHTML = `
    <div class="page plans-page">
      <header class="page-head">
        <div>
          <span class="eyebrow">这一周，好好吃饭</span>
          <h1>一周餐单</h1>
          <p class="page-sub">按人数和口味，从菜谱库里排好一日三餐；需要买的食材会自动汇成一张购物清单。</p>
        </div>
        <div class="page-actions">
          <a class="btn btn-ghost" href="#/pantry">${icon('fridge', 17)} 冰箱里有什么</a>
          <a class="btn btn-ghost" href="#/generate">${icon('chefHat', 17)} 写一道新菜</a>
        </div>
      </header>

      <div class="plans-layout">
        <section class="panel plan-form-panel">
          <div class="panel-title-row">
            <div><span class="eyebrow">先定几个小目标</span><h2>安排新餐单</h2></div>
            <span class="soft-pill">${icon('calendar', 14)} 从菜谱库智能编排</span>
          </div>
          <form id="plan-form" novalidate>
            <div class="form-row form-row-2">
              <div class="field">
                <label class="field-label" for="plan-name">餐单名称 <small>可不填</small></label>
                <input id="plan-name" class="input" type="text" maxlength="60" placeholder="例如：下周的清淡餐">
              </div>
              <div class="field">
                <label class="field-label" for="plan-start">从哪一天开始</label>
                <input id="plan-start" class="input" type="date" value="${today}">
              </div>
            </div>

            <div class="form-row form-row-3">
              <div class="field">
                <span class="field-label">安排几天</span>
                <div class="segmented" id="plan-days" role="group" aria-label="餐单天数">
                  ${DAY_OPTIONS.map((days) => `<button type="button" class="seg-btn ${days === state.days ? 'active' : ''}" data-plan-days="${days}">${days === 1 ? '1 天' : `${days} 天`}</button>`).join('')}
                </div>
              </div>
              <div class="field">
                <span class="field-label">用餐人数</span>
                <div class="stepper" aria-label="用餐人数">
                  <button type="button" class="stepper-btn" data-plan-servings="-1" aria-label="减少一人">${icon('minus', 16)}</button>
                  <span class="stepper-value"><strong id="plan-serv-count">${state.servings}</strong> 人</span>
                  <button type="button" class="stepper-btn" data-plan-servings="1" aria-label="增加一人">${icon('plus', 16)}</button>
                </div>
              </div>
              <div class="field">
                <label class="field-label" for="plan-calories">每日热量参考 <small>可选</small></label>
                <div class="unit-input">
                  <input id="plan-calories" class="input" type="number" min="800" max="5000" step="50" inputmode="numeric" placeholder="例如 1800">
                  <span>kcal</span>
                </div>
              </div>
            </div>

            <div class="form-row form-row-2">
              <div class="field">
                <label class="field-label" for="plan-cuisine">菜系偏好</label>
                <select id="plan-cuisine" class="select">
                  ${CUISINES.map((item) => `<option value="${esc(item)}">${esc(item)}</option>`).join('')}
                </select>
              </div>
              <div class="field">
                <label class="field-label" for="plan-avoid">忌口食材 <small>用逗号分隔，可选</small></label>
                <input id="plan-avoid" class="input" type="text" maxlength="200" placeholder="例如：花生、香菜">
              </div>
            </div>

            <div class="field">
              <span class="field-label">饮食限制 <small>可多选，会严格过滤菜谱</small></span>
              <div class="option-grid" id="plan-dietary">
                ${DIETARY_OPTIONS.map((option) => `
                  <label class="option-chip">
                    <input type="checkbox" value="${esc(option)}">
                    <span>${esc(option)}</span>
                  </label>`).join('')}
              </div>
            </div>

            <p class="plan-note">${icon('info', 15)} 餐单只从菜谱库里挑菜，不联网也能用。会尽量贴近热量参考、错开重复，并优先为早餐安排早餐类的菜谱。</p>
            <div class="form-error" id="plan-error" hidden></div>
            <div class="gen-submit-row">
              <button type="submit" class="btn btn-primary btn-lg" id="plan-submit">${icon('calendar', 18)} <span>生成餐单</span></button>
              <span class="gen-disclaimer">生成后可以逐日查看，购物清单也会一起准备好。</span>
            </div>
          </form>
        </section>

        <aside class="plans-side">
          <section class="panel saved-plans-panel">
            <div class="panel-head">
              <div><span class="eyebrow">已经收好的安排</span><h2>我的餐单</h2></div>
              <span class="soft-pill" id="plans-count">…</span>
            </div>
            <div id="saved-plans" class="saved-plan-list">
              <div class="skeleton skeleton-line"></div><div class="skeleton skeleton-line"></div>
            </div>
          </section>
          <section class="panel plan-tip-card">
            <h3>${icon('lightbulb', 17)} 编排时的小心思</h3>
            <ul>
              <li>早餐优先选带“早餐”标签或粥、三明治、酸奶杯这类菜谱。</li>
              <li>每日热量参考会按早 25%、午 40%、晚 35% 分配到每一餐的选择里。</li>
              <li>同一道菜会尽量避免连续出现；饮食限制与忌口是硬过滤，不会被放宽。</li>
              <li>用餐人数只影响购物清单的食材用量，不影响每人热量。</li>
            </ul>
          </section>
        </aside>
      </div>
    </div>`;

  const $ = (selector) => view.querySelector(selector);
  const form = $('#plan-form');
  const errorBox = $('#plan-error');
  const submitButton = $('#plan-submit');
  const savedPlansEl = $('#saved-plans');
  const countEl = $('#plans-count');

  const showError = (message) => {
    errorBox.hidden = false;
    errorBox.innerHTML = `${icon('alert', 15)} <span>${esc(message)}</span>`;
    errorBox.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  };
  const hideError = () => {
    errorBox.hidden = true;
    errorBox.textContent = '';
  };

  $('#plan-days').addEventListener('click', (event) => {
    const button = event.target.closest('[data-plan-days]');
    if (!button) return;
    state.days = Number(button.dataset.planDays);
    view.querySelectorAll('[data-plan-days]').forEach((item) => item.classList.toggle('active', item === button));
  });
  view.querySelectorAll('[data-plan-servings]').forEach((button) => {
    button.addEventListener('click', () => {
      state.servings = Math.min(10, Math.max(1, state.servings + Number(button.dataset.planServings)));
      $('#plan-serv-count').textContent = String(state.servings);
    });
  });

  const loadPlans = async () => {
    try {
      const plans = await api.listMealPlans();
      if (!ctx.isCurrent()) return;
      countEl.textContent = `${plans.length} 份`;
      if (!plans.length) {
        savedPlansEl.innerHTML = `
          <div class="mini-empty">
            <span class="mini-empty-emoji" aria-hidden="true">🥣</span>
            <p>还没有餐单。<br>在左边定好天数，点一下“生成餐单”试试。</p>
          </div>`;
        return;
      }
      savedPlansEl.innerHTML = plans.map(savedPlanHtml).join('');
    } catch (error) {
      if (!ctx.isCurrent()) return;
      countEl.textContent = '加载失败';
      savedPlansEl.innerHTML = `<div class="mini-empty"><p>${esc(error.message || '餐单加载失败')}</p></div>`;
    }
  };

  savedPlansEl.addEventListener('click', async (event) => {
    const button = event.target.closest('[data-plan-delete]');
    if (!button) return;
    event.preventDefault();
    event.stopPropagation();
    const planId = Number(button.dataset.planDelete);
    const ok = await confirmDialog({
      title: '删除这份餐单？',
      message: '餐单和已经勾选的购物清单记录会一并删除，菜谱库里的菜谱不会受影响。',
      confirmText: '确认删除',
      danger: true,
    });
    if (!ok) return;
    button.disabled = true;
    try {
      await api.deleteMealPlan(planId);
      if (!ctx.isCurrent()) return;
      toast('餐单已删除', 'success');
      await loadPlans();
    } catch (error) {
      button.disabled = false;
      toast(error.message || '删除失败', 'error');
    }
  });

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (submitButton.disabled) return;
    hideError();
    const startDate = $('#plan-start').value;
    if (!startDate) {
      showError('请选择开始的日期。');
      return;
    }
    const targetRaw = $('#plan-calories').value.trim();
    let targetCalories = null;
    if (targetRaw !== '') {
      targetCalories = Number(targetRaw);
      if (!Number.isInteger(targetCalories) || targetCalories < 800 || targetCalories > 5000) {
        showError('每日热量参考需为 800 到 5000 之间的整数，也可以留空。');
        return;
      }
    }
    const avoid = $('#plan-avoid').value.split(/[,，、]/).map((item) => item.trim()).filter(Boolean);
    if (avoid.length > 12) {
      showError('忌口食材最多填写 12 项。');
      return;
    }
    const dietary = Array.from(view.querySelectorAll('#plan-dietary input:checked')).map((input) => input.value);
    const cuisine = $('#plan-cuisine').value;
    const payload = {
      name: $('#plan-name').value.trim() || null,
      startDate,
      days: state.days,
      servings: state.servings,
      targetCalories,
      cuisine: cuisine === '不限' ? null : cuisine,
      dietary,
      avoid,
    };

    submitButton.disabled = true;
    submitButton.innerHTML = `<span class="spinner spinner-light"></span> <span>正在安排一日三餐…</span>`;
    try {
      const created = await api.createMealPlan(payload);
      if (!ctx.isCurrent()) return;
      toast('餐单已经排好啦', 'success');
      ctx.navigate(`#/plans/${created.id}`);
    } catch (error) {
      if (error.status === 401) return;
      submitButton.disabled = false;
      submitButton.innerHTML = `${icon('calendar', 18)} <span>生成餐单</span>`;
      showError(error.message || '餐单生成失败，请稍后再试');
    }
  });

  await loadPlans();
}
