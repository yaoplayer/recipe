import { api } from '../api.js';
import { icon, esc, toast, confirmDialog, downloadBlob } from '../ui.js';

function parseDate(iso) {
  const parts = String(iso || '').slice(0, 10).split('-').map(Number);
  if (parts.length !== 3 || parts.some(Number.isNaN)) return null;
  return new Date(parts[0], parts[1] - 1, parts[2]);
}

function dateLabel(iso) {
  const date = parseDate(iso);
  if (!date) return iso || '';
  return `${date.getMonth() + 1}月${date.getDate()}日`;
}

function weekdayLabel(iso) {
  const date = parseDate(iso);
  if (!date) return '';
  return `周${['日', '一', '二', '三', '四', '五', '六'][date.getDay()]}`;
}

function rangeLabel(start, end) {
  if (!start || !end) return '';
  if (start === end) return dateLabel(start);
  return `${dateLabel(start)} — ${dateLabel(end)}`;
}

function amountLabel(item) {
  if (item.amount === null || item.amount === undefined || item.amount === '') {
    return item.unit || '适量';
  }
  const number = Number(item.amount);
  if (Number.isNaN(number)) return `${item.amount} ${item.unit || ''}`.trim();
  return `${Math.round(number * 100) / 100} ${item.unit || ''}`.trim();
}

function mealIcon(mealType) {
  if (mealType === '早餐') return '🍳';
  if (mealType === '午餐') return '🍚';
  return '🥣';
}

function dayHtml(day, targetCalories) {
  const percent = targetCalories && targetCalories > 0
    ? Math.round((day.totalCalories / targetCalories) * 100) : null;
  const meals = (day.meals || []).length
    ? day.meals.map((meal) => `
        <div class="plan-meal">
          <a class="plan-meal-main" href="#/recipes/${meal.recipeId}">
            <div class="plan-meal-top">
              <span class="plan-meal-type">${mealIcon(meal.mealType)} ${esc(meal.mealType)}</span>
              <span class="plan-meal-kcal">${meal.caloriesPerServing ?? '—'} kcal</span>
            </div>
            <h3>${esc(meal.recipeTitle)}</h3>
            <div class="plan-meal-meta">
              <span>${icon('clock', 13)} ${meal.totalMinutes} 分钟</span>
              <span>${esc(meal.cuisine || '家常菜')} · ${esc(meal.difficulty || '')}</span>
            </div>
            <span class="plan-meal-arrow">${icon('arrowRight', 15)}</span>
          </a>
          <button type="button" class="meal-swap" data-swap-day="${day.dayNo}" data-swap-type="${esc(meal.mealType)}"
                  title="保持饮食限制与忌口不变，换一道别的菜">${icon('refresh', 12)} 换一道</button>
        </div>`).join('')
    : `<p class="plan-day-empty">这一天的菜谱暂时找不到了，可以删除餐单后重新安排。</p>`;
  return `
    <article class="plan-day">
      <header class="plan-day-head">
        <div class="plan-day-title">
          <span class="plan-day-no">第 ${day.dayNo} 天</span>
          <h2>${esc(dateLabel(day.date))} <small>${esc(weekdayLabel(day.date))}</small></h2>
        </div>
        <div class="plan-day-cal">
          <strong>${day.totalCalories}</strong>
          <span>kcal / 人</span>
          ${percent !== null ? `<em>参考目标 ${percent}%</em>` : ''}
        </div>
      </header>
      <div class="plan-day-macros" aria-label="当日营养估算">
        <span><i class="macro-dot protein"></i>蛋白质 ${day.totalProtein ?? 0} g</span>
        <span><i class="macro-dot fat"></i>脂肪 ${day.totalFat ?? 0} g</span>
        <span><i class="macro-dot carb"></i>碳水 ${day.totalCarbs ?? 0} g</span>
        <em>按每道菜标注值累加 / 人</em>
      </div>
      <div class="plan-meals">${meals}</div>
    </article>`;
}

export async function renderPlanDetail(view, ctx, idParam) {
  ctx.setTitle('餐单详情');
  const id = Number(idParam);
  if (!Number.isFinite(id) || id <= 0) {
    view.innerHTML = `<div class="page"><div class="error-state"><div class="error-emoji">🥣</div><h3>没有找到这份餐单</h3><p>链接中的餐单编号不正确。</p><a class="btn btn-primary" href="#/plans">回到餐单列表</a></div></div>`;
    return;
  }
  view.innerHTML = `<div class="page-loading"><span class="spinner"></span><p>正在摆好这一周的餐桌…</p></div>`;
  let plan;
  let shopping;
  try {
    [plan, shopping] = await Promise.all([api.getMealPlan(id), api.getShoppingList(id)]);
  } catch (error) {
    if (!ctx.isCurrent()) return;
    if (error.status === 404 || error.status === 403) {
      view.innerHTML = `<div class="page"><div class="error-state"><div class="error-emoji">🥣</div><h3>这份餐单找不到了</h3><p>${esc(error.message || '它可能已经被删除，或者不属于当前账号。')}</p><a class="btn btn-primary" href="#/plans">回到餐单列表</a></div></div>`;
      ctx.setTitle('餐单不存在');
      return;
    }
    throw error;
  }
  if (!ctx.isCurrent()) return;
  ctx.setTitle(plan.name);

  const filters = [];
  (plan.dietary || []).forEach((item) => filters.push(`饮食限制 · ${item}`));
  (plan.avoid || []).forEach((item) => filters.push(`忌口 · ${item}`));
  if (plan.cuisine) filters.push(`偏好 · ${plan.cuisine}`);

  view.innerHTML = `
    <div class="page plan-detail-page">
      <div class="detail-topbar plan-topbar">
        <a class="back-link" href="#/plans">${icon('arrowLeft', 16)} 返回餐单列表</a>
        <div class="detail-actions">
          <button type="button" class="btn btn-ghost" id="plan-print">${icon('printer', 16)} 打印餐单</button>
          <button type="button" class="btn btn-ghost btn-danger-text" id="plan-delete">${icon('trash', 16)} 删除餐单</button>
        </div>
      </div>

      <header class="plan-hero">
        <div>
          <span class="eyebrow">${esc(rangeLabel(plan.startDate, plan.endDate))}</span>
          <h1>${esc(plan.name)}</h1>
          <p class="page-sub">${plan.days} 天 · 每天 ${plan.servings} 人份${plan.targetCalories ? ` · 每日热量参考 ${plan.targetCalories} kcal` : ''}</p>
          ${filters.length ? `<div class="plan-filter-tags">${filters.map((filter) => `<span class="tag">${esc(filter)}</span>`).join('')}</div>` : ''}
        </div>
        <div class="plan-hero-stamp" aria-hidden="true">
          <span>${icon('calendar', 22)}</span>
          <strong>${plan.days}</strong>
          <small>天的餐单</small>
        </div>
      </header>

      <div class="plan-detail-layout">
        <section class="plan-days" aria-label="每日餐单">
          ${plan.planDays.map((day) => dayHtml(day, plan.targetCalories)).join('')}
        </section>

        <aside class="shopping-panel panel" aria-label="购物清单">
          <div class="shopping-head">
            <div>
              <span class="eyebrow">要买的东西都在这里</span>
              <h2>${icon('basket', 22)} 购物清单</h2>
            </div>
            <span class="soft-pill">按 ${shopping.servings} 人份汇总</span>
          </div>
          <div class="shopping-progress-row">
            <span id="shopping-progress-text">已买 ${shopping.checkedItems} / ${shopping.totalItems}</span>
            <div class="shopping-progress-track"><span id="shopping-progress-fill" style="width:${shopping.totalItems ? Math.round(shopping.checkedItems / shopping.totalItems * 100) : 0}%"></span></div>
          </div>
          <div class="shopping-tools">
            <button type="button" class="btn btn-ghost btn-sm" id="export-shopping">${icon('download', 15)} 导出购物清单</button>
            <button type="button" class="btn btn-ghost btn-sm" id="uncheck-all">全部取消勾选</button>
          </div>
          <div id="shopping-categories" class="shopping-categories"></div>
          <p class="shopping-note">${icon('info', 13)} 同一种食材、同一个单位会合并数量；盐、油、糖、酱油等常备调料折叠在清单底部，不计入采购进度。勾选即表示“已有 / 已买”。</p>
        </aside>
      </div>

      <div class="plan-footnote">${icon('leaf', 14)} 餐单只使用菜谱库里已有的菜，不联网也能用。对某一顿不满意，可以点菜卡下方的「换一道」单独重排；想吃新菜时，可以先去「写菜谱」再回来重新安排。</div>
    </div>`;

  function shopItemHtml(item) {
    return `
      <li class="shopping-item ${item.checked ? 'is-checked' : ''}">
        <label>
          <input type="checkbox" data-shop-key="${esc(item.key)}" ${item.checked ? 'checked' : ''}>
          <span class="shop-check">${icon('check', 12)}</span>
          <span class="shop-main">
            <strong>${esc(item.name)}</strong>
            <small>${item.recipes.length ? `用于 ${item.recipes.map(esc).join('、')}` : ''}</small>
          </span>
          <em class="shop-amount">${esc(amountLabel(item))}</em>
        </label>
      </li>`;
  }

  function renderShopping() {
    const container = view.querySelector('#shopping-categories');
    const allItems = shopping.categories.flatMap((category) => category.items);
    const buyCategories = shopping.categories
      .map((category) => ({ ...category, items: category.items.filter((item) => !item.staple) }))
      .filter((category) => category.items.length);
    const stapleItems = allItems.filter((item) => item.staple);
    if (!buyCategories.length && !stapleItems.length) {
      container.innerHTML = `<div class="shopping-empty">这份餐单暂时没有需要购买的食材。</div>`;
    } else {
      const buyHtml = buyCategories.map((category) => `
        <section class="shopping-category">
          <h3><span>${esc(category.name)}</span><em>${category.items.length}</em></h3>
          <ul>${category.items.map(shopItemHtml).join('')}</ul>
        </section>`).join('');
      const stapleHtml = stapleItems.length ? `
        <details class="shop-staples">
          <summary>
            <span>常备调料</span>
            <em>${stapleItems.length} 项 · 家里有的话不用专门买</em>
          </summary>
          <ul>${stapleItems.map(shopItemHtml).join('')}</ul>
        </details>` : '';
      container.innerHTML = buyHtml + stapleHtml;
    }
    const buyItems = buyCategories.flatMap((category) => category.items);
    const buyChecked = buyItems.filter((item) => item.checked).length;
    shopping.checkedItems = allItems.filter((item) => item.checked).length;
    view.querySelector('#shopping-progress-text').textContent = stapleItems.length
      ? `已备 ${buyChecked} / ${buyItems.length} 项 · 另有 ${stapleItems.length} 项常备调料`
      : `已备 ${buyChecked} / ${buyItems.length} 项`;
    const percent = buyItems.length ? Math.round((buyChecked / buyItems.length) * 100) : 0;
    view.querySelector('#shopping-progress-fill').style.width = `${percent}%`;
  }

  function findItem(key) {
    for (const category of shopping.categories) {
      const item = category.items.find((entry) => entry.key === key);
      if (item) return item;
    }
    return null;
  }

  renderShopping();

  const planDaysEl = view.querySelector('.plan-days');
  planDaysEl.addEventListener('click', async (event) => {
    const button = event.target.closest('[data-swap-day]');
    if (!button || button.disabled) return;
    const dayNo = Number(button.dataset.swapDay);
    const mealType = button.dataset.swapType;
    button.disabled = true;
    const original = button.innerHTML;
    button.innerHTML = `<span class="spinner spinner-xs"></span> 正在换…`;
    try {
      const updated = await api.replaceMeal(plan.id, { dayNo, mealType });
      if (!ctx.isCurrent()) return;
      plan = updated;
      planDaysEl.innerHTML = plan.planDays.map((day) => dayHtml(day, plan.targetCalories)).join('');
      toast(`第 ${dayNo} 天${mealType}已换一道`, 'success');
    } catch (error) {
      if (!ctx.isCurrent()) return;
      button.disabled = false;
      button.innerHTML = original;
      toast(error.message || '换一道失败，请稍后再试', 'error');
    }
  });

  view.querySelector('#shopping-categories').addEventListener('change', async (event) => {
    const checkbox = event.target.closest('input[data-shop-key]');
    if (!checkbox) return;
    const item = findItem(checkbox.dataset.shopKey);
    if (!item) return;
    const next = checkbox.checked;
    const previous = item.checked;
    item.checked = next;
    renderShopping();
    checkbox.disabled = true;
    try {
      await api.checkShoppingItem(plan.id, item.key, next);
    } catch (error) {
      item.checked = previous;
      if (!ctx.isCurrent()) return;
      renderShopping();
      toast(error.message || '保存勾选状态失败', 'error');
    }
  });

  view.querySelector('#uncheck-all').addEventListener('click', async (event) => {
    const buttons = Array.from(view.querySelectorAll('input[data-shop-key]:checked'));
    if (!buttons.length) {
      toast('购物清单已经全部是未勾选状态', 'info');
      return;
    }
    const button = event.currentTarget;
    button.disabled = true;
    try {
      for (const checkbox of buttons) {
        const item = findItem(checkbox.dataset.shopKey);
        if (!item) continue;
        await api.checkShoppingItem(plan.id, item.key, false);
        item.checked = false;
      }
      if (!ctx.isCurrent()) return;
      renderShopping();
      toast('已取消全部勾选', 'success');
    } catch (error) {
      if (!ctx.isCurrent()) return;
      renderShopping();
      toast(error.message || '操作失败，请刷新后重试', 'error');
    } finally {
      if (ctx.isCurrent()) button.disabled = false;
    }
  });

  view.querySelector('#export-shopping').addEventListener('click', () => {
    const lines = [`# ${plan.name} · 购物清单`, '',
      `共 ${shopping.totalItems} 项 · 按 ${shopping.servings} 人份 · ${plan.days} 天餐单`, ''];
    for (const category of shopping.categories) {
      lines.push(`## ${category.name}`, '');
      for (const item of category.items) {
        lines.push(`- [${item.checked ? 'x' : ' '}] ${item.name} ${amountLabel(item)}${item.recipes.length ? `（用于：${item.recipes.join('、')}）` : ''}`);
      }
      lines.push('');
    }
    lines.push('---', '由拾味 · 一周餐单自动汇总。');
    const blob = new Blob([lines.join('\n')], { type: 'text/markdown;charset=utf-8' });
    downloadBlob(blob, `购物清单-${plan.name.replace(/[\\/:*?"<>|]/g, '_')}.md`);
    toast('购物清单已开始下载', 'success');
  });

  view.querySelector('#plan-print').addEventListener('click', () => window.print());
  view.querySelector('#plan-delete').addEventListener('click', async (event) => {
    const button = event.currentTarget;
    if (button.disabled) return;
    const ok = await confirmDialog({
      title: '删除这份餐单？',
      message: `「${plan.name}」以及它的购物清单勾选记录会被一并删除，菜谱库不会受影响。`,
      confirmText: '确认删除',
      danger: true,
    });
    if (!ok) return;
    button.disabled = true;
    try {
      await api.deleteMealPlan(plan.id);
      if (!ctx.isCurrent()) return;
      toast('餐单已删除', 'success');
      ctx.navigate('#/plans');
    } catch (error) {
      button.disabled = false;
      toast(error.message || '删除失败', 'error');
    }
  });
}
