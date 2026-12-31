<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Icon from '../components/Icon.vue';
import { api } from '../lib/api.js';
import { setTitle, toast, confirmDialog, downloadBlob } from '../lib/ui.js';

const route = useRoute();
const router = useRouter();
const loading = ref(true);
const error = ref('');
const errorStatus = ref(0);
const plan = ref(null);
const shopping = ref(null);
const swapping = ref('');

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
  if (item.amount === null || item.amount === undefined || item.amount === '') return item.unit || '适量';
  const number = Number(item.amount);
  if (Number.isNaN(number)) return `${item.amount} ${item.unit || ''}`.trim();
  return `${Math.round(number * 100) / 100} ${item.unit || ''}`.trim();
}
function mealIcon(mealType) {
  if (mealType === '早餐') return '🍳';
  if (mealType === '午餐') return '🍚';
  return '🥣';
}

const filters = computed(() => {
  if (!plan.value) return [];
  const list = [];
  (plan.value.dietary || []).forEach((item) => list.push(`饮食限制 · ${item}`));
  (plan.value.avoid || []).forEach((item) => list.push(`忌口 · ${item}`));
  if (plan.value.cuisine) list.push(`偏好 · ${plan.value.cuisine}`);
  return list;
});

const allItems = computed(() => (shopping.value?.categories || []).flatMap((category) => category.items));
const buyCategories = computed(() => (shopping.value?.categories || [])
  .map((category) => ({ ...category, items: category.items.filter((item) => !item.staple) }))
  .filter((category) => category.items.length));
const stapleItems = computed(() => allItems.value.filter((item) => item.staple));
const buyItems = computed(() => buyCategories.value.flatMap((category) => category.items));
const buyChecked = computed(() => buyItems.value.filter((item) => item.checked).length);
const buyPercent = computed(() => (buyItems.value.length ? Math.round(buyChecked.value / buyItems.value.length * 100) : 0));

function dayPercent(day) {
  const target = plan.value?.targetCalories;
  return target && target > 0 ? Math.round((day.totalCalories / target) * 100) : null;
}

async function replaceMeal(day, meal) {
  const key = `${day.dayNo}-${meal.mealType}`;
  if (swapping.value) return;
  swapping.value = key;
  try {
    plan.value = await api.replaceMeal(plan.value.id, { dayNo: day.dayNo, mealType: meal.mealType });
    toast(`第 ${day.dayNo} 天${meal.mealType}已换一道`, 'success');
  } catch (e) {
    toast(e.message || '换一道失败，请稍后再试', 'error');
  } finally {
    swapping.value = '';
  }
}

async function onCheck(item) {
  const previous = !item.checked;
  try {
    await api.checkShoppingItem(plan.value.id, item.key, item.checked);
  } catch (e) {
    item.checked = previous;
    toast(e.message || '保存勾选状态失败', 'error');
  }
}

async function uncheckAll() {
  const checked = allItems.value.filter((item) => item.checked);
  if (!checked.length) {
    toast('购物清单已经全部是未勾选状态', 'info');
    return;
  }
  try {
    for (const item of checked) {
      await api.checkShoppingItem(plan.value.id, item.key, false);
      item.checked = false;
    }
    toast('已取消全部勾选', 'success');
  } catch (e) {
    toast(e.message || '操作失败，请刷新后重试', 'error');
  }
}

function exportShopping() {
  const lines = [`# ${plan.value.name} · 购物清单`, '',
    `共 ${shopping.value.totalItems} 项 · 按 ${shopping.value.servings} 人份 · ${plan.value.days} 天餐单`, ''];
  for (const category of shopping.value.categories) {
    lines.push(`## ${category.name}`, '');
    for (const item of category.items) {
      lines.push(`- [${item.checked ? 'x' : ' '}] ${item.name} ${amountLabel(item)}${item.recipes.length ? `（用于：${item.recipes.join('、')}）` : ''}`);
    }
    lines.push('');
  }
  lines.push('---', '由拾味 · 一周餐单自动汇总。');
  const blob = new Blob([lines.join('\n')], { type: 'text/markdown;charset=utf-8' });
  downloadBlob(blob, `购物清单-${plan.value.name.replace(/[\\/:*?"<>|]/g, '_')}.md`);
  toast('购物清单已开始下载', 'success');
}

function printPage() {
  window.print();
}

async function removePlan() {
  const ok = await confirmDialog({
    title: '删除这份餐单？',
    message: `「${plan.value.name}」以及它的购物清单勾选记录会被一并删除，菜谱库不会受影响。`,
    confirmText: '确认删除',
    danger: true,
  });
  if (!ok) return;
  try {
    await api.deleteMealPlan(plan.value.id);
    toast('餐单已删除', 'success');
    router.push('/plans');
  } catch (e) {
    toast(e.message || '删除失败', 'error');
  }
}

onMounted(async () => {
  setTitle('餐单详情');
  const id = Number(route.params.id);
  if (!Number.isFinite(id) || id <= 0) {
    error.value = '链接中的餐单编号不正确。';
    errorStatus.value = 400;
    loading.value = false;
    return;
  }
  try {
    const [planData, shoppingData] = await Promise.all([api.getMealPlan(id), api.getShoppingList(id)]);
    plan.value = planData;
    shopping.value = shoppingData;
    setTitle(planData.name);
  } catch (e) {
    error.value = e.message || '它可能已经被删除，或者不属于当前账号。';
    errorStatus.value = e.status || 0;
    if (e.status === 404 || e.status === 403) setTitle('餐单不存在');
  } finally {
    loading.value = false;
  }
});
</script>

<template>
  <div class="page plan-detail-page">
    <div v-if="loading" class="page-loading"><span class="spinner"></span><p>正在摆好这一周的餐桌…</p></div>
    <template v-else-if="error">
      <div class="detail-topbar plan-topbar"><a class="back-link" href="#/plans"><Icon name="arrowLeft" :size="16" /> 返回餐单列表</a></div>
      <div class="error-state">
        <div class="error-emoji">🥣</div>
        <h3>{{ errorStatus === 404 || errorStatus === 403 ? '这份餐单找不到了' : '没有找到这份餐单' }}</h3>
        <p>{{ error }}</p>
        <a class="btn btn-primary" href="#/plans">回到餐单列表</a>
      </div>
    </template>
    <template v-else-if="plan && shopping">
      <div class="detail-topbar plan-topbar">
        <a class="back-link" href="#/plans"><Icon name="arrowLeft" :size="16" /> 返回餐单列表</a>
        <div class="detail-actions">
          <button type="button" class="btn btn-ghost" @click="printPage"><Icon name="printer" :size="16" /> 打印餐单</button>
          <button type="button" class="btn btn-ghost btn-danger-text" @click="removePlan"><Icon name="trash" :size="16" /> 删除餐单</button>
        </div>
      </div>

      <header class="plan-hero">
        <div>
          <span class="eyebrow">{{ rangeLabel(plan.startDate, plan.endDate) }}</span>
          <h1>{{ plan.name }}</h1>
          <p class="page-sub">{{ plan.days }} 天 · 每天 {{ plan.servings }} 人份{{ plan.targetCalories ? ` · 每日热量参考 ${plan.targetCalories} kcal` : '' }}</p>
          <div v-if="filters.length" class="plan-filter-tags">
            <span v-for="filter in filters" :key="filter" class="tag">{{ filter }}</span>
          </div>
        </div>
        <div class="plan-hero-stamp" aria-hidden="true">
          <span><Icon name="calendar" :size="22" /></span>
          <strong>{{ plan.days }}</strong>
          <small>天的餐单</small>
        </div>
      </header>

      <div class="plan-detail-layout">
        <section class="plan-days" aria-label="每日餐单">
          <article v-for="day in plan.planDays" :key="day.dayNo" class="plan-day">
            <header class="plan-day-head">
              <div class="plan-day-title">
                <span class="plan-day-no">第 {{ day.dayNo }} 天</span>
                <h2>{{ dateLabel(day.date) }} <small>{{ weekdayLabel(day.date) }}</small></h2>
              </div>
              <div class="plan-day-cal">
                <strong>{{ day.totalCalories }}</strong>
                <span>kcal / 人</span>
                <em v-if="dayPercent(day) !== null">参考目标 {{ dayPercent(day) }}%</em>
              </div>
            </header>
            <div class="plan-day-macros" aria-label="当日营养估算">
              <span><i class="macro-dot protein"></i>蛋白质 {{ day.totalProtein ?? 0 }} g</span>
              <span><i class="macro-dot fat"></i>脂肪 {{ day.totalFat ?? 0 }} g</span>
              <span><i class="macro-dot carb"></i>碳水 {{ day.totalCarbs ?? 0 }} g</span>
              <em>按每道菜标注值累加 / 人</em>
            </div>
            <div class="plan-meals">
              <template v-if="day.meals && day.meals.length">
                <div v-for="meal in day.meals" :key="meal.mealType" class="plan-meal">
                  <a class="plan-meal-main" :href="`#/recipes/${meal.recipeId}`">
                    <div class="plan-meal-top">
                      <span class="plan-meal-type">{{ mealIcon(meal.mealType) }} {{ meal.mealType }}</span>
                      <span class="plan-meal-kcal">{{ meal.caloriesPerServing ?? '—' }} kcal</span>
                    </div>
                    <h3>{{ meal.recipeTitle }}</h3>
                    <div class="plan-meal-meta">
                      <span><Icon name="clock" :size="13" /> {{ meal.totalMinutes }} 分钟</span>
                      <span>{{ meal.cuisine || '家常菜' }} · {{ meal.difficulty || '' }}</span>
                    </div>
                    <span class="plan-meal-arrow"><Icon name="arrowRight" :size="15" /></span>
                  </a>
                  <button type="button" class="meal-swap" :disabled="Boolean(swapping)" title="保持饮食限制与忌口不变，换一道别的菜"
                          @click="replaceMeal(day, meal)">
                    <template v-if="swapping === `${day.dayNo}-${meal.mealType}`"><span class="spinner spinner-xs"></span> 正在换…</template>
                    <template v-else><Icon name="refresh" :size="12" /> 换一道</template>
                  </button>
                </div>
              </template>
              <p v-else class="plan-day-empty">这一天的菜谱暂时找不到了，可以删除餐单后重新安排。</p>
            </div>
          </article>
        </section>

        <aside class="shopping-panel panel" aria-label="购物清单">
          <div class="shopping-head">
            <div>
              <span class="eyebrow">要买的东西都在这里</span>
              <h2><Icon name="basket" :size="22" /> 购物清单</h2>
            </div>
            <span class="soft-pill">按 {{ shopping.servings }} 人份汇总</span>
          </div>
          <div class="shopping-progress-row">
            <span v-if="stapleItems.length">已备 {{ buyChecked }} / {{ buyItems.length }} 项 · 另有 {{ stapleItems.length }} 项常备调料</span>
            <span v-else>已备 {{ buyChecked }} / {{ buyItems.length }} 项</span>
            <div class="shopping-progress-track"><span :style="{ width: `${buyPercent}%` }"></span></div>
          </div>
          <div class="shopping-tools">
            <button type="button" class="btn btn-ghost btn-sm" @click="exportShopping"><Icon name="download" :size="15" /> 导出购物清单</button>
            <button type="button" class="btn btn-ghost btn-sm" @click="uncheckAll">全部取消勾选</button>
          </div>
          <div class="shopping-categories">
            <div v-if="!buyCategories.length && !stapleItems.length" class="shopping-empty">这份餐单暂时没有需要购买的食材。</div>
            <template v-else>
              <section v-for="category in buyCategories" :key="category.name" class="shopping-category">
                <h3><span>{{ category.name }}</span><em>{{ category.items.length }}</em></h3>
                <ul>
                  <li v-for="item in category.items" :key="item.key" class="shopping-item" :class="{ 'is-checked': item.checked }">
                    <label>
                      <input v-model="item.checked" type="checkbox" @change="onCheck(item)">
                      <span class="shop-check"><Icon name="check" :size="12" /></span>
                      <span class="shop-main">
                        <strong>{{ item.name }}</strong>
                        <small v-if="item.recipes.length">用于 {{ item.recipes.join('、') }}</small>
                      </span>
                      <em class="shop-amount">{{ amountLabel(item) }}</em>
                    </label>
                  </li>
                </ul>
              </section>
              <details v-if="stapleItems.length" class="shop-staples">
                <summary>
                  <span>常备调料</span>
                  <em>{{ stapleItems.length }} 项 · 家里有的话不用专门买</em>
                </summary>
                <ul>
                  <li v-for="item in stapleItems" :key="item.key" class="shopping-item" :class="{ 'is-checked': item.checked }">
                    <label>
                      <input v-model="item.checked" type="checkbox" @change="onCheck(item)">
                      <span class="shop-check"><Icon name="check" :size="12" /></span>
                      <span class="shop-main">
                        <strong>{{ item.name }}</strong>
                        <small v-if="item.recipes.length">用于 {{ item.recipes.join('、') }}</small>
                      </span>
                      <em class="shop-amount">{{ amountLabel(item) }}</em>
                    </label>
                  </li>
                </ul>
              </details>
            </template>
          </div>
          <p class="shopping-note"><Icon name="info" :size="13" /> 同一种食材、同一个单位会合并数量；盐、油、糖、酱油等常备调料折叠在清单底部，不计入采购进度。勾选即表示“已有 / 已买”。</p>
        </aside>
      </div>

      <div class="plan-footnote"><Icon name="leaf" :size="14" /> 餐单只使用菜谱库里已有的菜，不联网也能用。对某一顿不满意，可以点菜卡下方的「换一道」单独重排；想吃新菜时，可以先去「写菜谱」再回来重新安排。</div>
    </template>
  </div>
</template>
