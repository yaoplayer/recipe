<script setup>
import { ref, reactive, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import Icon from '../components/Icon.vue';
import { api } from '../lib/api.js';
import { setTitle, toast, confirmDialog } from '../lib/ui.js';

const router = useRouter();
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

const form = reactive({
  name: '',
  startDate: localDateInput(new Date()),
  days: 7,
  servings: 2,
  targetCalories: '',
  cuisine: '不限',
  avoid: '',
  dietary: [],
});
const error = ref('');
const submitting = ref(false);
const plans = ref([]);
const plansLoading = ref(true);
const plansError = ref('');

async function loadPlans() {
  plansLoading.value = true;
  plansError.value = '';
  try {
    plans.value = await api.listMealPlans();
  } catch (e) {
    plansError.value = e.message || '餐单加载失败';
  } finally {
    plansLoading.value = false;
  }
}

async function removePlan(plan) {
  const ok = await confirmDialog({
    title: '删除这份餐单？',
    message: '餐单和已经勾选的购物清单记录会一并删除，菜谱库里的菜谱不会受影响。',
    confirmText: '确认删除',
    danger: true,
  });
  if (!ok) return;
  try {
    await api.deleteMealPlan(plan.id);
    toast('餐单已删除', 'success');
    await loadPlans();
  } catch (e) {
    toast(e.message || '删除失败', 'error');
  }
}

async function submit() {
  if (submitting.value) return;
  error.value = '';
  if (!form.startDate) {
    error.value = '请选择开始的日期。';
    return;
  }
  let targetCalories = null;
  const raw = String(form.targetCalories).trim();
  if (raw !== '') {
    targetCalories = Number(raw);
    if (!Number.isInteger(targetCalories) || targetCalories < 800 || targetCalories > 5000) {
      error.value = '每日热量参考需为 800 到 5000 之间的整数，也可以留空。';
      return;
    }
  }
  const avoid = form.avoid.split(/[,，、]/).map((item) => item.trim()).filter(Boolean);
  if (avoid.length > 12) {
    error.value = '忌口食材最多填写 12 项。';
    return;
  }
  submitting.value = true;
  try {
    const created = await api.createMealPlan({
      name: form.name.trim() || null,
      startDate: form.startDate,
      days: form.days,
      servings: form.servings,
      targetCalories,
      cuisine: form.cuisine === '不限' ? null : form.cuisine,
      dietary: form.dietary,
      avoid,
    });
    toast('餐单已经排好啦', 'success');
    router.push(`/plans/${created.id}`);
  } catch (e) {
    if (e.status !== 401) error.value = e.message || '餐单生成失败，请稍后再试';
  } finally {
    submitting.value = false;
  }
}

function changeServings(delta) {
  form.servings = Math.min(10, Math.max(1, form.servings + delta));
}

onMounted(() => {
  setTitle('一周餐单');
  loadPlans();
});
</script>

<template>
  <div class="page plans-page">
    <header class="page-head">
      <div>
        <span class="eyebrow">这一周，好好吃饭</span>
        <h1>一周餐单</h1>
        <p class="page-sub">按人数和口味，从菜谱库里排好一日三餐；需要买的食材会自动汇成一张购物清单。</p>
      </div>
      <div class="page-actions">
        <a class="btn btn-ghost" href="#/pantry"><Icon name="fridge" :size="17" /> 冰箱里有什么</a>
        <a class="btn btn-ghost" href="#/generate"><Icon name="chefHat" :size="17" /> 写一道新菜</a>
      </div>
    </header>

    <div class="plans-layout">
      <section class="panel plan-form-panel">
        <div class="panel-title-row">
          <div><span class="eyebrow">先定几个小目标</span><h2>安排新餐单</h2></div>
          <span class="soft-pill"><Icon name="calendar" :size="14" /> 从菜谱库智能编排</span>
        </div>
        <form novalidate @submit.prevent="submit">
          <div class="form-row form-row-2">
            <div class="field">
              <label class="field-label">餐单名称 <small>可不填</small></label>
              <input v-model="form.name" class="input" type="text" maxlength="60" placeholder="例如：下周的清淡餐">
            </div>
            <div class="field">
              <label class="field-label">从哪一天开始</label>
              <input v-model="form.startDate" class="input" type="date">
            </div>
          </div>

          <div class="form-row form-row-3">
            <div class="field">
              <span class="field-label">安排几天</span>
              <div class="segmented" role="group" aria-label="餐单天数">
                <button v-for="days in DAY_OPTIONS" :key="days" type="button" class="seg-btn"
                        :class="{ active: form.days === days }" @click="form.days = days">
                  {{ days === 1 ? '1 天' : `${days} 天` }}
                </button>
              </div>
            </div>
            <div class="field">
              <span class="field-label">用餐人数</span>
              <div class="stepper" aria-label="用餐人数">
                <button type="button" class="stepper-btn" aria-label="减少一人" @click="changeServings(-1)"><Icon name="minus" :size="16" /></button>
                <span class="stepper-value"><strong>{{ form.servings }}</strong> 人</span>
                <button type="button" class="stepper-btn" aria-label="增加一人" @click="changeServings(1)"><Icon name="plus" :size="16" /></button>
              </div>
            </div>
            <div class="field">
              <label class="field-label">每日热量参考 <small>可选</small></label>
              <div class="unit-input">
                <input v-model="form.targetCalories" class="input" type="number" min="800" max="5000" step="50"
                       inputmode="numeric" placeholder="例如 1800">
                <span>kcal</span>
              </div>
            </div>
          </div>

          <div class="form-row form-row-2">
            <div class="field">
              <label class="field-label">菜系偏好</label>
              <select v-model="form.cuisine" class="select">
                <option v-for="item in CUISINES" :key="item" :value="item">{{ item }}</option>
              </select>
            </div>
            <div class="field">
              <label class="field-label">忌口食材 <small>用逗号分隔，可选</small></label>
              <input v-model="form.avoid" class="input" type="text" maxlength="200" placeholder="例如：花生、香菜">
            </div>
          </div>

          <div class="field">
            <span class="field-label">饮食限制 <small>可多选，会严格过滤菜谱</small></span>
            <div class="option-grid">
              <label v-for="option in DIETARY_OPTIONS" :key="option" class="option-chip">
                <input v-model="form.dietary" type="checkbox" :value="option"><span>{{ option }}</span>
              </label>
            </div>
          </div>

          <p class="plan-note"><Icon name="info" :size="15" /> 餐单只从菜谱库里挑菜，不联网也能用。会尽量贴近热量参考、错开重复，并优先为早餐安排早餐类的菜谱。</p>
          <div v-if="error" class="form-error"><Icon name="alert" :size="15" /> <span>{{ error }}</span></div>
          <div class="gen-submit-row">
            <button type="submit" class="btn btn-primary btn-lg" :disabled="submitting">
              <template v-if="submitting"><span class="spinner spinner-light"></span> <span>正在安排一日三餐…</span></template>
              <template v-else><Icon name="calendar" :size="18" /> <span>生成餐单</span></template>
            </button>
            <span class="gen-disclaimer">生成后可以逐日查看，购物清单也会一起准备好。</span>
          </div>
        </form>
      </section>

      <aside class="plans-side">
        <section class="panel saved-plans-panel">
          <div class="panel-head">
            <div><span class="eyebrow">已经收好的安排</span><h2>我的餐单</h2></div>
            <span class="soft-pill">{{ plansLoading ? '…' : `${plans.length} 份` }}</span>
          </div>
          <div class="saved-plan-list">
            <template v-if="plansLoading">
              <div class="skeleton skeleton-line"></div><div class="skeleton skeleton-line"></div>
            </template>
            <div v-else-if="plansError" class="mini-empty"><p>{{ plansError }}</p></div>
            <div v-else-if="!plans.length" class="mini-empty">
              <span class="mini-empty-emoji" aria-hidden="true">🥣</span>
              <p>还没有餐单。<br>在左边定好天数，点一下“生成餐单”试试。</p>
            </div>
            <template v-else>
              <article v-for="plan in plans" :key="plan.id" class="saved-plan">
                <router-link class="saved-plan-main" :to="`/plans/${plan.id}`">
                  <span class="saved-plan-date">{{ dateRangeLabel(plan.startDate, plan.endDate) }}</span>
                  <h3>{{ plan.name }}</h3>
                  <div class="saved-plan-meta">
                    <span>{{ plan.days }} 天</span><i></i><span>{{ plan.servings }} 人份</span>
                    <template v-if="plan.targetCalories"><i></i><span>每日参考 {{ plan.targetCalories }} kcal</span></template>
                  </div>
                </router-link>
                <span class="saved-plan-arrow"><Icon name="chevronRight" :size="18" /></span>
                <button type="button" class="icon-btn plan-delete" title="删除这份餐单" :aria-label="`删除餐单 ${plan.name}`" @click.prevent.stop="removePlan(plan)">
                  <Icon name="trash" :size="17" />
                </button>
              </article>
            </template>
          </div>
        </section>
        <section class="panel plan-tip-card">
          <h3><Icon name="lightbulb" :size="17" /> 编排时的小心思</h3>
          <ul>
            <li>早餐优先选带“早餐”标签或粥、三明治、酸奶杯这类菜谱。</li>
            <li>每日热量参考会按早 25%、午 40%、晚 35% 分配到每一餐的选择里。</li>
            <li>同一道菜会尽量避免连续出现；饮食限制与忌口是硬过滤，不会被放宽。</li>
            <li>用餐人数只影响购物清单的食材用量，不影响每人热量。</li>
          </ul>
        </section>
      </aside>
    </div>
  </div>
</template>
