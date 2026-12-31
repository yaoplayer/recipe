<script setup>
import { ref, reactive, computed, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Icon from '../components/Icon.vue';
import { api } from '../lib/api.js';
import { store, requireLogin } from '../lib/store.js';
import { setTitle, toast } from '../lib/ui.js';

const route = useRoute();
const router = useRouter();
const editing = computed(() => Boolean(route.params.id));
const loading = ref(true);
const saving = ref(false);
const forbidden = ref(false);
const error = ref('');

const form = reactive({
  title: '', summary: '', cuisine: '', difficulty: '中等', prepMinutes: '', cookMinutes: '',
  servings: '2', caloriesPerServing: '', proteinPerServing: '', fatPerServing: '', carbsPerServing: '',
  tags: '', tips: '',
});
const ingredients = ref([{ name: '', amount: '', unit: '', note: '' }, { name: '', amount: '', unit: '', note: '' }]);
const steps = ref([{ action: '', durationMinutes: '' }, { action: '', durationMinutes: '' }]);

const CUISINES = ['家常菜', '川菜', '粤菜', '湘菜', '鲁菜', '苏菜', '浙菜', '闽菜', '徽菜', '东北菜', '西北菜', '云南菜', '日韩料理', '东南亚菜', '西餐', '轻食', '早餐', '其他'];
const DIFFICULTIES = ['简单', '中等', '进阶'];
const backHref = computed(() => (route.params.id ? `#/recipes/${route.params.id}` : '#/recipes'));

function text(value) {
  return value === null || value === undefined ? '' : String(value);
}

function addIngredient() {
  ingredients.value.push({ name: '', amount: '', unit: '', note: '' });
}

function addStep() {
  steps.value.push({ action: '', durationMinutes: '' });
}

function removeAt(list, index) {
  list.splice(index, 1);
}

function numberOrNull(raw, label, options = {}) {
  const value = String(raw ?? '').trim();
  if (value === '') return null;
  const number = Number(value);
  if (!Number.isFinite(number)) throw new Error(`${label}必须是数字`);
  if (options.integer && !Number.isInteger(number)) throw new Error(`${label}必须是整数`);
  if (options.min !== undefined && number < options.min) throw new Error(`${label}不能小于 ${options.min}`);
  if (options.max !== undefined && number > options.max) throw new Error(`${label}不能大于 ${options.max}`);
  return number;
}

async function save() {
  if (saving.value) return;
  // 游客可以完整体验写菜谱，只是保存时引导登录
  if (store.guest && !store.user) {
    requireLogin('你的菜谱写得很好了！登录后就能保存进菜谱本，还能分享到社区。', '保存需要登录');
    return;
  }
  error.value = '';
  try {
    const title = form.title.trim();
    if (!title) {
      error.value = '请填写菜谱标题。';
      return;
    }
    const ingredientPayload = [];
    ingredients.value.forEach((row, index) => {
      const name = row.name.trim();
      const amountRaw = String(row.amount ?? '').trim();
      const unit = row.unit.trim();
      const note = row.note.trim();
      if (!name && !amountRaw && !unit && !note) return;
      if (!name) throw new Error(`第 ${index + 1} 项食材缺少名称`);
      let amount = null;
      if (amountRaw !== '') {
        amount = Number(amountRaw);
        if (!Number.isFinite(amount) || amount <= 0) throw new Error(`食材「${name}」的用量必须大于 0`);
      }
      ingredientPayload.push({ name, amount, unit: unit || null, note: note || null });
    });
    if (!ingredientPayload.length) {
      error.value = '至少需要一项食材。';
      return;
    }
    const stepPayload = [];
    steps.value.forEach((row, index) => {
      const action = row.action.trim();
      const durationRaw = String(row.durationMinutes ?? '').trim();
      if (!action) {
        if (durationRaw !== '') throw new Error(`第 ${index + 1} 步缺少操作内容`);
        return;
      }
      let durationMinutes = null;
      if (durationRaw !== '') {
        durationMinutes = Number(durationRaw);
        if (!Number.isFinite(durationMinutes) || !Number.isInteger(durationMinutes)
            || durationMinutes < 0 || durationMinutes > 1440) {
          throw new Error(`第 ${index + 1} 步的时长应为 0 到 1440 分钟的整数`);
        }
      }
      stepPayload.push({ action, durationMinutes });
    });
    if (!stepPayload.length) {
      error.value = '至少需要填写一个步骤。';
      return;
    }
    const payload = {
      title,
      summary: form.summary.trim() || null,
      cuisine: form.cuisine.trim() || null,
      difficulty: form.difficulty,
      prepMinutes: numberOrNull(form.prepMinutes, '准备时间', { integer: true, min: 0, max: 1440 }),
      cookMinutes: numberOrNull(form.cookMinutes, '烹饪时间', { integer: true, min: 0, max: 1440 }),
      servings: numberOrNull(form.servings, '份量', { integer: true, min: 1, max: 20 }),
      caloriesPerServing: numberOrNull(form.caloriesPerServing, '每份热量', { integer: true, min: 0, max: 5000 }),
      proteinPerServing: numberOrNull(form.proteinPerServing, '蛋白质', { min: 0, max: 1000 }),
      fatPerServing: numberOrNull(form.fatPerServing, '脂肪', { min: 0, max: 1000 }),
      carbsPerServing: numberOrNull(form.carbsPerServing, '碳水', { min: 0, max: 1000 }),
      tags: form.tags.split(/[,，]/).map((tag) => tag.trim()).filter(Boolean),
      tips: form.tips.split(/\r?\n/).map((tip) => tip.trim()).filter(Boolean),
      ingredients: ingredientPayload,
      steps: stepPayload,
    };
    saving.value = true;
    const saved = editing.value
      ? await api.updateRecipe(route.params.id, payload)
      : await api.createRecipe(payload);
    toast(editing.value ? '菜谱已更新' : '菜谱已保存到菜谱库', 'success');
    router.push(`/recipes/${saved.id}`);
  } catch (e) {
    if (e.status !== 401) error.value = e.message || '保存失败，请稍后重试';
  } finally {
    saving.value = false;
  }
}

onMounted(async () => {
  setTitle(editing.value ? '编辑菜谱' : '手动录入');
  if (editing.value) {
    try {
      const detail = await api.getRecipe(route.params.id);
      if (!detail.editable) {
        forbidden.value = true;
        return;
      }
      Object.assign(form, {
        title: text(detail.title),
        summary: text(detail.summary),
        cuisine: text(detail.cuisine),
        difficulty: detail.difficulty || '中等',
        prepMinutes: text(detail.prepMinutes),
        cookMinutes: text(detail.cookMinutes),
        servings: text(detail.servings),
        caloriesPerServing: text(detail.caloriesPerServing),
        proteinPerServing: text(detail.proteinPerServing),
        fatPerServing: text(detail.fatPerServing),
        carbsPerServing: text(detail.carbsPerServing),
        tags: (detail.tags || []).join(', '),
        tips: (detail.tips || []).join('\n'),
      });
      ingredients.value = (detail.ingredients || []).map((item) => ({
        name: text(item.name), amount: text(item.amount), unit: text(item.unit), note: text(item.note),
      }));
      steps.value = (detail.steps || []).map((item) => ({
        action: text(item.action), durationMinutes: text(item.durationMinutes),
      }));
    } catch (e) {
      error.value = e.message || '菜谱加载失败';
    }
  }
  loading.value = false;
});
</script>

<template>
  <div class="page editor-page">
    <div v-if="loading" class="page-loading"><span class="spinner"></span><p>正在准备编辑器…</p></div>
    <div v-else-if="forbidden" class="error-state">
      <div class="error-emoji">🔒</div>
      <h3>这道菜谱暂时不能编辑</h3>
      <p>只有菜谱的作者或管理员可以修改它。你仍然可以查看完整做法，或生成一份属于自己的菜谱。</p>
      <a class="btn btn-primary" :href="`#/recipes/${route.params.id}`">查看菜谱</a>
    </div>
    <template v-else>
      <div class="detail-topbar">
        <a class="back-link" :href="backHref"><Icon name="arrowLeft" :size="16" /> {{ editing ? '返回菜谱详情' : '返回菜谱库' }}</a>
      </div>
      <header class="page-head">
        <div>
          <span class="eyebrow">{{ editing ? '修改菜谱' : '手写菜谱' }}</span>
          <h1>{{ editing ? '修改菜谱' : '手写一份菜谱' }}</h1>
          <p class="page-sub">{{ editing ? '修改食材与步骤后保存，更新会立即生效。' : '把你的拿手菜写下来。手写菜谱和写出来的菜谱放在同一个菜谱本里，方便统一查找和管理。' }}</p>
        </div>
      </header>

      <div v-if="store.guest && !store.user" class="panel guest-hint">
        <Icon name="users" :size="16" />
        <span><strong>游客体验</strong> · 可以完整地写一份菜谱试试手；点「保存」时会邀请你登录，菜谱会好好等你。</span>
      </div>

      <form class="editor-layout" novalidate @submit.prevent="save">
        <div class="editor-main">
          <section class="panel editor-panel">
            <div class="panel-title-row"><div><span class="eyebrow">基本资料</span><h2>基本信息</h2></div></div>
            <div class="field">
              <label class="field-label" for="f-title">菜谱标题 <em>*</em></label>
              <input id="f-title" v-model="form.title" class="input input-lg" type="text" maxlength="80" placeholder="给这道菜起个名字">
            </div>
            <div class="field">
              <label class="field-label" for="f-summary">一句话简介 <small>选填，不超过 500 字</small></label>
              <textarea id="f-summary" v-model="form.summary" class="textarea" rows="2" maxlength="500" placeholder="用一两句话介绍这道菜的风味与亮点。"></textarea>
            </div>
            <div class="form-row form-row-4">
              <div class="field">
                <label class="field-label" for="f-cuisine">菜系</label>
                <input id="f-cuisine" v-model="form.cuisine" class="input" type="text" maxlength="30" list="cuisine-list" placeholder="家常菜">
                <datalist id="cuisine-list"><option v-for="c in CUISINES" :key="c" :value="c"></option></datalist>
              </div>
              <div class="field">
                <label class="field-label" for="f-difficulty">难度</label>
                <select id="f-difficulty" v-model="form.difficulty" class="select">
                  <option v-for="level in DIFFICULTIES" :key="level" :value="level">{{ level }}</option>
                </select>
              </div>
              <div class="field">
                <label class="field-label" for="f-prep">准备时间 <small>分钟</small></label>
                <input id="f-prep" v-model="form.prepMinutes" class="input" type="number" min="0" max="1440" step="1" placeholder="10">
              </div>
              <div class="field">
                <label class="field-label" for="f-cook">烹饪时间 <small>分钟</small></label>
                <input id="f-cook" v-model="form.cookMinutes" class="input" type="number" min="0" max="1440" step="1" placeholder="20">
              </div>
            </div>
            <div class="form-row form-row-4">
              <div class="field">
                <label class="field-label" for="f-servings">份量 <small>人份</small></label>
                <input id="f-servings" v-model="form.servings" class="input" type="number" min="1" max="20" step="1" placeholder="2">
              </div>
              <div class="field">
                <label class="field-label" for="f-calories">每份热量 <small>kcal</small></label>
                <input id="f-calories" v-model="form.caloriesPerServing" class="input" type="number" min="0" max="5000" step="1" placeholder="选填">
              </div>
              <div class="field">
                <label class="field-label" for="f-protein">蛋白质 <small>g / 份</small></label>
                <input id="f-protein" v-model="form.proteinPerServing" class="input" type="number" min="0" max="1000" step="0.1" placeholder="选填">
              </div>
              <div class="field">
                <label class="field-label" for="f-carbs">碳水 <small>g / 份</small></label>
                <input id="f-carbs" v-model="form.carbsPerServing" class="input" type="number" min="0" max="1000" step="0.1" placeholder="选填">
              </div>
            </div>
            <div class="form-row form-row-2">
              <div class="field">
                <label class="field-label" for="f-fat">脂肪 <small>g / 份</small></label>
                <input id="f-fat" v-model="form.fatPerServing" class="input" type="number" min="0" max="1000" step="0.1" placeholder="选填">
              </div>
              <div class="field">
                <label class="field-label" for="f-tags">标签 <small>用逗号分隔，最多 10 个</small></label>
                <input id="f-tags" v-model="form.tags" class="input" type="text" placeholder="快手菜, 下饭菜, 蛋奶素">
              </div>
            </div>
          </section>

          <section class="panel editor-panel">
            <div class="section-head">
              <div><span class="eyebrow">食材</span><h2>食材清单</h2><p>用量可以填数字或留空表示“适量”。</p></div>
              <button type="button" class="btn btn-ghost btn-sm" @click="addIngredient"><Icon name="plus" :size="15" /> 添加食材</button>
            </div>
            <div class="editor-rows">
              <div v-for="(row, index) in ingredients" :key="`ing-${index}`" class="editor-row ingredient-row">
                <input v-model="row.name" class="input row-name" type="text" maxlength="60" placeholder="食材名称，如 番茄" aria-label="食材名称">
                <input v-model="row.amount" class="input row-amount" type="number" step="0.1" min="0" placeholder="用量" aria-label="用量">
                <input v-model="row.unit" class="input row-unit" type="text" maxlength="20" placeholder="单位" aria-label="单位">
                <input v-model="row.note" class="input row-note" type="text" maxlength="120" placeholder="备注，如 切块" aria-label="备注">
                <button type="button" class="icon-btn row-remove" aria-label="删除这项食材" title="删除这项食材" @click="removeAt(ingredients, index)"><Icon name="trash" :size="16" /></button>
              </div>
            </div>
          </section>

          <section class="panel editor-panel">
            <div class="section-head">
              <div><span class="eyebrow">步骤</span><h2>烹饪步骤</h2><p>按实际操作顺序填写，每一步写清楚火力、动作和时间。</p></div>
              <button type="button" class="btn btn-ghost btn-sm" @click="addStep"><Icon name="plus" :size="15" /> 添加步骤</button>
            </div>
            <div class="editor-rows">
              <div v-for="(row, index) in steps" :key="`step-${index}`" class="editor-row step-row">
                <span class="step-row-index">{{ index + 1 }}</span>
                <textarea v-model="row.action" class="textarea row-action" rows="2" maxlength="500" placeholder="写清楚这一步做什么，比如：番茄切块，鸡蛋打散。"></textarea>
                <div class="step-duration">
                  <input v-model="row.durationMinutes" class="input row-duration" type="number" min="0" max="1440" placeholder="时长" aria-label="步骤时长（分钟）">
                  <span>分钟</span>
                </div>
                <button type="button" class="icon-btn row-remove" aria-label="删除这一步" title="删除这一步" @click="removeAt(steps, index)"><Icon name="trash" :size="16" /></button>
              </div>
            </div>
          </section>

          <section class="panel editor-panel">
            <div class="panel-title-row"><div><span class="eyebrow">小贴士</span><h2>小贴士</h2></div></div>
            <div class="field">
              <label class="field-label" for="f-tips">每行一条小贴士 <small>选填，最多 10 条</small></label>
              <textarea id="f-tips" v-model="form.tips" class="textarea" rows="4" placeholder="例如：番茄选熟透的，更容易炒出沙。"></textarea>
            </div>
          </section>
        </div>

        <aside class="editor-aside">
          <section class="panel editor-side-card">
            <h3><Icon name="info" :size="17" /> 保存前检查</h3>
            <ul>
              <li>菜谱标题和至少一项食材是必填的。</li>
              <li>用量为空时，请把单位写为“适量”。</li>
              <li>至少填写一个步骤，步骤顺序就是实际下锅顺序。</li>
              <li>保存后菜谱会立即出现在菜谱库中，可以随时回来编辑或删除。</li>
            </ul>
            <div v-if="error" class="form-error"><Icon name="alert" :size="15" /> <span>{{ error }}</span></div>
            <div class="editor-submit">
              <button type="submit" class="btn btn-primary btn-lg" :disabled="saving">
                <template v-if="saving"><span class="spinner spinner-light"></span> 正在保存…</template>
                <template v-else><Icon name="save" :size="17" /> {{ editing ? '保存修改' : '保存菜谱' }}</template>
              </button>
              <a class="btn btn-ghost" :href="backHref">取消</a>
            </div>
          </section>
        </aside>
      </form>
    </template>
  </div>
</template>
