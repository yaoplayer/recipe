<script setup>
import { ref, reactive, computed, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Icon from '../components/Icon.vue';
import { api } from '../lib/api.js';
import { currentLang } from '../lib/i18n.js';
import { store } from '../lib/store.js';
import { setTitle, toast, artEmoji, toneOf, markCookDay } from '../lib/ui.js';

const QUICK_IDEAS = ['番茄炒蛋', '宫保鸡丁', '地三鲜', '泰式冬阴功汤', '减脂晚餐', '早餐三明治', '10 分钟快手菜', '孩子爱吃的蒸菜'];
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
const PREFILL_KEY = 'shiwu_generate_prefill';

function defaultDraft() {
  return {
    idea: '', ingredients: [], cuisine: '不限', taste: '不限', difficulty: '不限', servings: 2,
    maxCalories: '', maxMinutes: '', mealType: '不限', dietary: [], avoid: [], extra: '',
  };
}

// 模块级草稿：在同一登录会话里切换页面再回来时保留用户已填内容
const draft = reactive(defaultDraft());
let draftOwner = null;
let prefLoaded = false;

const route = useRoute();
const router = useRouter();
const busy = ref(false);
const error = ref('');
const prefNotice = ref('');
const outcome = ref(null);
const stepStates = ref(Array(5).fill(''));
const ingredientInput = ref('');
const avoidInput = ref('');
const ideaInput = ref(null);
const resultEl = ref(null);

const activeIdea = computed(() => draft.idea);
const engineMock = computed(() => store.health && store.health.mock);

function applyPreference(pref) {
  if (!pref || typeof pref !== 'object') return false;
  const pick = (value, options, fallback) => (value && options.includes(value) ? value : fallback);
  draft.cuisine = pick(pref.cuisine, CUISINES, draft.cuisine);
  draft.taste = pick(pref.taste, TASTES, draft.taste);
  draft.mealType = pick(pref.mealType, MEAL_TYPES, draft.mealType);
  draft.difficulty = pick(pref.difficulty, DIFFICULTIES, draft.difficulty);
  if (Number.isInteger(pref.servings) && pref.servings >= 1 && pref.servings <= 12) draft.servings = pref.servings;
  draft.maxCalories = pref.maxCalories != null ? String(pref.maxCalories) : '';
  draft.maxMinutes = pref.maxMinutes != null ? String(pref.maxMinutes) : '';
  draft.dietary = Array.isArray(pref.dietary) ? pref.dietary.filter((item) => DIETARY_OPTIONS.includes(item)) : [];
  draft.avoid = Array.isArray(pref.avoid) ? pref.avoid.slice(0, 12) : [];
  if (pref.extra) draft.extra = String(pref.extra).slice(0, 300);
  return true;
}

function addChips(field, raw) {
  raw.split(/[,，、\n]/).map((item) => item.trim()).filter(Boolean).forEach((value) => {
    if (value.length > 30 || draft[field].length >= 12 || draft[field].includes(value)) return;
    draft[field].push(value);
  });
}

function onChipKeydown(field, event, inputRef) {
  const value = inputRef.value;
  if (event.key === 'Enter' || event.key === ',' || event.key === '，' || event.key === '、') {
    event.preventDefault();
    addChips(field, value);
    inputRef.value = '';
  } else if (event.key === 'Backspace' && value === '' && draft[field].length) {
    draft[field].pop();
  }
}

function onChipBlur(field, inputRef) {
  if (inputRef.value.trim()) {
    addChips(field, inputRef.value);
    inputRef.value = '';
  }
}

function changeServings(delta) {
  draft.servings = Math.min(12, Math.max(1, draft.servings + delta));
}

function parseBoundedInt(raw, min, max, label) {
  if (raw === undefined || raw === null || String(raw).trim() === '') return null;
  const value = Number(raw);
  if (!Number.isFinite(value) || !Number.isInteger(value) || value < min || value > max) {
    throw new Error(`${label}需为 ${min} 到 ${max} 之间的整数`);
  }
  return value;
}

function setStep(index, state) {
  const next = [...stepStates.value];
  next[index - 1] = state;
  stepStates.value = next;
}

function resetPipeline() {
  stepStates.value = Array(5).fill('');
}

/* ===== 生成中的分阶段进度（参考 Perplexity / ChatGPT）：随等待时间依次推进 ===== */
const elapsed = ref(0);
let elapsedTimer = null;
let stageTimers = [];
const STAGE_DELAYS = [2400, 2400, 3400, 4200]; // 每一阶段停留时长（ms）
const currentStage = computed(() => {
  const i = stepStates.value.findIndex((s) => s === 'active');
  return (PIPELINE[i < 0 ? 1 : i] || PIPELINE[0])[0];
});
function startProgress() {
  stopProgress();
  elapsed.value = 0;
  elapsedTimer = setInterval(() => { elapsed.value += 1; }, 1000);
  let acc = 0;
  stageTimers = STAGE_DELAYS.map((d, i) => {
    acc += d;
    return setTimeout(() => {
      if (!busy.value) return;
      const next = Array(5).fill('');
      for (let k = 0; k <= i; k++) next[k] = 'done';
      next[i + 1] = 'active';
      stepStates.value = next;
    }, acc);
  });
}
function stopProgress() {
  if (elapsedTimer) { clearInterval(elapsedTimer); elapsedTimer = null; }
  stageTimers.forEach(clearTimeout);
  stageTimers = [];
}

async function submit() {
  if (busy.value) return;
  error.value = '';
  draft.idea = String(draft.idea || '').trim();
  draft.maxCalories = String(draft.maxCalories || '').trim();
  draft.maxMinutes = String(draft.maxMinutes || '').trim();
  draft.extra = String(draft.extra || '').trim();
  if (!draft.idea) {
    error.value = '请先告诉拾味你想做什么菜。';
    ideaInput.value?.focus();
    return;
  }
  let payload;
  try {
    payload = {
      idea: draft.idea,
      ingredients: [...draft.ingredients],
      cuisine: draft.cuisine === '不限' ? null : draft.cuisine,
      taste: draft.taste === '不限' ? null : draft.taste,
      difficulty: draft.difficulty === '不限' ? null : draft.difficulty,
      servings: draft.servings,
      maxCalories: parseBoundedInt(draft.maxCalories, 50, 3000, '每份热量上限'),
      maxMinutes: parseBoundedInt(draft.maxMinutes, 5, 720, '总时长上限'),
      mealType: draft.mealType === '不限' ? null : draft.mealType,
      dietary: [...draft.dietary],
      avoid: [...draft.avoid],
      extra: draft.extra || null,
      lang: currentLang() === 'en' ? 'en' : 'zh',
    };
  } catch (e) {
    error.value = e.message;
    return;
  }
  busy.value = true;
  outcome.value = null;
  resetPipeline();
  setStep(1, 'done');
  setStep(2, 'active');
  startProgress();
  try {
    const result = await api.generate(payload);
    if (result.status === 'SUCCESS') {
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
      stopProgress();
      stepStates.value = Array(5).fill('done');
      markCookDay();
      toast('菜谱已生成并保存到菜谱库', 'success');
    } else {
      stopProgress();
      stepStates.value = ['done', 'done', 'failed', '', ''];
      toast('生成失败，原因已记录', 'error');
    }
    outcome.value = result;
    setTimeout(() => resultEl.value?.scrollIntoView({ behavior: 'smooth', block: 'nearest' }), 60);
  } catch (e) {
    if (e.status === 401) return;
    stopProgress();
    stepStates.value = ['done', 'done', 'failed', '', ''];
    error.value = e.message || '生成请求失败，请稍后重试';
    toast('生成请求没有成功发出', 'error');
  } finally {
    stopProgress();
    busy.value = false;
  }
}

function resetOutcome() {
  outcome.value = null;
  resetPipeline();
  ideaInput.value?.focus();
  document.querySelector('.gen-form-panel')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
}

onMounted(async () => {
  setTitle('写菜谱');
  const user = store.user;
  if (user && draftOwner !== user.id) {
    Object.assign(draft, defaultDraft());
    draftOwner = user.id;
    prefLoaded = false;
  }
  prefNotice.value = '';
  if (!prefLoaded && user) {
    prefLoaded = true;
    try {
      const saved = await api.getPreferences();
      if (saved && saved.updatedAt && applyPreference(saved)) {
        prefNotice.value = '已带入上次的偏好，可继续修改';
      }
    } catch (e) { /* 读取偏好失败不影响写菜谱 */ }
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
        prefNotice.value = '已带入冰箱里的食材，可继续补充';
      }
    }
  } catch (e) { /* 忽略损坏的预填数据 */ }
  if (route.query.idea) {
    draft.idea = String(route.query.idea).slice(0, 100);
    router.replace('/generate');
  }
});
</script>

<template>
  <div class="page generate-page">
    <header class="page-head">
      <div>
        <span class="eyebrow">厨房灵感</span>
        <h1>写一份新菜谱</h1>
        <p class="page-sub">把想法、食材和忌口告诉拾味，它会认真写成一份可以照着做的菜谱。</p>
      </div>
      <div class="page-actions">
        <a v-if="store.user" class="btn btn-ghost" href="#/history"><Icon name="history" :size="16" /> 生成记录</a>
      </div>
    </header>

    <div v-if="!store.user" class="panel guest-hint">
      <Icon name="users" :size="16" />
      <span>游客体验 · 现在就能让拾味写菜谱：生成的菜谱会直接展示在这里（预览，不消耗保存位）。注册登录后，菜谱会自动收进菜谱本并留下生成记录。</span>
    </div>

    <div class="gen-grid">
      <section class="panel gen-form-panel">
        <div class="panel-title-row">
          <div><span class="eyebrow">先说说想吃什么</span><h2>今天想吃什么？</h2></div>
          <span v-if="prefNotice" class="soft-pill pref-notice"><Icon name="history" :size="13" /> {{ prefNotice }}</span>
          <span v-else class="soft-pill"><Icon name="sparkles" :size="13" /> 必填：菜品想法</span>
        </div>
        <form class="gen-form" :class="{ 'is-busy': busy }" novalidate @submit.prevent="submit">
          <div class="field">
            <label class="field-label" for="idea-input">菜品想法 <em>*</em></label>
            <div class="idea-input-wrap">
              <span class="idea-icon"><Icon name="chefHat" :size="20" /></span>
              <input id="idea-input" ref="ideaInput" v-model="draft.idea" class="input input-lg" type="text" maxlength="100"
                     placeholder="例如：番茄牛腩、适合孩子的晚餐、减脂午餐…" autocomplete="off" required>
            </div>
            <div class="idea-suggestions">
              <span class="suggest-label">试试：</span>
              <button v-for="idea in QUICK_IDEAS" :key="idea" type="button" class="idea-pill"
                      :class="{ active: activeIdea === idea }" @click="draft.idea = idea">{{ idea }}</button>
            </div>
          </div>

          <div class="form-row form-row-3">
            <div class="field">
              <label class="field-label" for="cuisine-select">菜系偏好</label>
              <select id="cuisine-select" v-model="draft.cuisine" class="select">
                <option v-for="item in CUISINES" :key="item" :value="item">{{ item }}</option>
              </select>
            </div>
            <div class="field">
              <label class="field-label" for="taste-select">口味偏好</label>
              <select id="taste-select" v-model="draft.taste" class="select">
                <option v-for="item in TASTES" :key="item" :value="item">{{ item }}</option>
              </select>
            </div>
            <div class="field">
              <label class="field-label" for="meal-select">餐次</label>
              <select id="meal-select" v-model="draft.mealType" class="select">
                <option v-for="item in MEAL_TYPES" :key="item" :value="item">{{ item }}</option>
              </select>
            </div>
          </div>

          <div class="field">
            <span class="field-label">难度要求</span>
            <div class="segmented" role="group" aria-label="难度要求">
              <button v-for="level in DIFFICULTIES" :key="level" type="button" class="seg-btn"
                      :class="{ active: draft.difficulty === level }" @click="draft.difficulty = level">{{ level }}</button>
            </div>
          </div>

          <div class="form-row form-row-3">
            <div class="field">
              <span class="field-label">用餐人数</span>
              <div class="stepper" aria-label="用餐人数">
                <button type="button" class="stepper-btn" aria-label="减少一人份" @click="changeServings(-1)"><Icon name="minus" :size="16" /></button>
                <span class="stepper-value"><strong>{{ draft.servings }}</strong> 人份</span>
                <button type="button" class="stepper-btn" aria-label="增加一人份" @click="changeServings(1)"><Icon name="plus" :size="16" /></button>
              </div>
            </div>
            <div class="field">
              <label class="field-label" for="max-calories">每份热量上限 <small>可选</small></label>
              <div class="unit-input">
                <input id="max-calories" v-model="draft.maxCalories" class="input" type="number" min="50" max="3000" step="10" inputmode="numeric" placeholder="不限">
                <span>kcal</span>
              </div>
            </div>
            <div class="field">
              <label class="field-label" for="max-minutes">总时长上限 <small>可选</small></label>
              <div class="unit-input">
                <input id="max-minutes" v-model="draft.maxMinutes" class="input" type="number" min="5" max="720" step="5" inputmode="numeric" placeholder="不限">
                <span>分钟</span>
              </div>
            </div>
          </div>

          <div class="field">
            <label class="field-label">手边现有的食材 <small>可选，按回车添加</small></label>
            <div class="tag-input">
              <div class="tag-chips">
                <span v-for="(value, index) in draft.ingredients" :key="value" class="input-chip">
                  {{ value }}
                  <button type="button" :aria-label="`移除 ${value}`" @click="draft.ingredients.splice(index, 1)"><Icon name="x" :size="11" /></button>
                </span>
              </div>
              <input v-model="ingredientInput" class="tag-input-field" type="text" placeholder="输入后按回车添加，也可以用逗号分隔" autocomplete="off"
                     @keydown="onChipKeydown('ingredients', $event, ingredientInput)" @blur="onChipBlur('ingredients', ingredientInput)">
            </div>
            <p class="field-hint">填写后拾味会尽量围绕这些食材来写。</p>
          </div>

          <div class="field">
            <span class="field-label">饮食限制 <small>可多选</small></span>
            <div class="option-grid">
              <label v-for="option in DIETARY_OPTIONS" :key="option" class="option-chip">
                <input v-model="draft.dietary" type="checkbox" :value="option"><span>{{ option }}</span>
              </label>
            </div>
            <p class="field-hint">「素食」按蛋奶素处理；选择后会由规则引擎扫描菜名、食材与步骤，确保没有冲突。</p>
          </div>

          <div class="field">
            <label class="field-label">忌口 / 过敏食材 <small>可选，按回车添加</small></label>
            <div class="tag-input">
              <div class="tag-chips">
                <span v-for="(value, index) in draft.avoid" :key="value" class="input-chip">
                  {{ value }}
                  <button type="button" :aria-label="`移除 ${value}`" @click="draft.avoid.splice(index, 1)"><Icon name="x" :size="11" /></button>
                </span>
              </div>
              <input v-model="avoidInput" class="tag-input-field" type="text" placeholder="输入后按回车添加，也可以用逗号分隔" autocomplete="off"
                     @keydown="onChipKeydown('avoid', $event, avoidInput)" @blur="onChipBlur('avoid', avoidInput)">
            </div>
            <p class="field-hint">例如：花生、香菜、海鲜。系统会检查生成结果中是否出现这些食材，出现则自动重试或判定失败。</p>
          </div>

          <div class="field">
            <label class="field-label" for="extra-input">补充要求 <small>可选</small></label>
            <textarea id="extra-input" v-model="draft.extra" class="textarea" rows="2" maxlength="300"
                      placeholder="例如：少油少盐、只有一口炒锅、想要下饭一点…"></textarea>
          </div>

          <div v-if="error" class="form-error"><Icon name="alert" :size="15" /> <span>{{ error }}</span></div>

          <div class="gen-submit-row">
            <button type="submit" class="btn btn-primary btn-lg" :disabled="busy">
              <template v-if="busy"><span class="spinner spinner-light"></span><span>拾味正在写菜谱…</span></template>
              <template v-else><Icon name="sparkles" :size="18" /> <span>开始智能生成</span></template>
            </button>
            <span class="gen-disclaimer"><Icon name="info" :size="14" /> 营养数据为估算值，仅供参考；严重过敏请以实际配料为准。</span>
          </div>
          <div v-if="busy" class="gen-progress" role="status" aria-live="polite">
            <div class="gen-progress-track"><span class="gen-progress-bar"></span></div>
            <p class="gen-progress-text">
              <span class="gen-progress-stage">{{ currentStage }}</span>
              <span class="gen-progress-eta">已等待 {{ elapsed }} 秒</span>
            </p>
          </div>
        </form>
      </section>

      <aside class="gen-aside">
        <section class="panel pipeline-panel">
          <div class="panel-title-row">
            <div><span class="eyebrow">菜谱是怎么写出来的</span><h2>从想法到菜谱</h2></div>
            <span class="engine-pill" :class="engineMock ? 'mock' : 'live'"><i></i>{{ engineMock ? '演示模式' : '在线写作' }}</span>
          </div>
          <ol class="pipeline">
            <li v-for="(item, index) in PIPELINE" :key="item[0]" class="pipeline-step" :class="stepStates[index]">
              <span class="step-index">{{ String(index + 1).padStart(2, '0') }}</span>
              <div class="step-copy"><strong>{{ item[0] }}</strong><span>{{ item[1] }}</span></div>
              <span class="step-mark"><Icon name="check" :size="13" /></span>
            </li>
          </ol>
          <div class="pipeline-foot">
            <Icon name="shield" :size="15" />
            <p>草稿只是“候选菜谱”。只有通过格式解析与全部硬性规则校验，才会收进菜谱库；不合格时会带着原因重新写一遍。</p>
          </div>
        </section>

        <section class="panel tips-panel">
          <h3><Icon name="lightbulb" :size="17" /> 让结果更好的小技巧</h3>
          <ul>
            <li>想法越具体越好，比如“两人份的川菜小炒，不辣”。</li>
            <li>有忌口一定要写，规则引擎会替你检查，但安全信息仍需自行核对。</li>
            <li>设置时长和热量上限时留一点余量，过紧的限制可能导致候选菜谱被拒绝。</li>
          </ul>
        </section>
      </aside>
    </div>

    <div ref="resultEl" class="gen-result-wrap" aria-live="polite">
      <section v-if="outcome && outcome.status === 'SUCCESS' && outcome.recipe" class="gen-result panel result-success">
        <div class="result-head">
          <span class="result-kicker"><Icon name="check" :size="15" /> 写好啦，已经收进菜谱库</span>
          <div class="result-metrics">
            <span><Icon name="chefHat" :size="13" /> {{ outcome.provider === 'mock' ? '演示模式' : '在线写作' }}</span>
            <span><Icon name="refresh" :size="13" /> 共写了 {{ outcome.attempts }} 遍</span>
            <span><Icon name="clock" :size="13" /> 用时 {{ (outcome.latencyMs / 1000).toFixed(1) }} 秒</span>
          </div>
        </div>
        <div class="result-main">
          <div class="result-art" :class="`tone-${toneOf(outcome.recipe)}`" aria-hidden="true">
            <span class="art-emoji">{{ artEmoji(outcome.recipe) }}</span>
            <span class="art-ring ring-a"></span>
            <span class="art-ring ring-b"></span>
          </div>
          <div class="result-copy">
            <div class="result-title-row">
              <h2>{{ outcome.recipe.title }}</h2>
              <span class="source-badge source-ai"><Icon name="chefHat" :size="12" /> 智能生成</span>
            </div>
            <p>{{ outcome.recipe.summary || '' }}</p>
            <div class="result-meta">
              <span><Icon name="utensils" :size="14" /> {{ outcome.recipe.cuisine || '家常菜' }}</span>
              <span><Icon name="flame" :size="14" /> {{ outcome.recipe.caloriesPerServing || '—' }} kcal / 份</span>
              <span><Icon name="clock" :size="14" /> 约 {{ outcome.recipe.totalMinutes }} 分钟</span>
              <span><Icon name="users" :size="14" /> {{ outcome.recipe.servings }} 人份</span>
            </div>
            <div class="result-tags">
              <span v-for="tag in outcome.recipe.tags || []" :key="tag" class="tag"># {{ tag }}</span>
            </div>
          </div>
          <div class="result-actions">
            <a v-if="outcome.recipe.id" class="btn btn-primary" :href="`#/recipes/${outcome.recipe.id}`">查看完整菜谱 <Icon name="arrowRight" :size="16" /></a>
            <a v-else class="btn btn-primary" href="#/recipes">菜谱库等您来逛 <Icon name="arrowRight" :size="16" /></a>
            <button type="button" class="btn btn-ghost" @click="resetOutcome"><Icon name="refresh" :size="15" /> 再写一道</button>
          </div>
        </div>
        <div class="result-strip">
          <div><span>食材</span><strong>{{ outcome.recipe.ingredients.length }} 种</strong></div>
          <div><span>步骤</span><strong>{{ outcome.recipe.steps.length }} 步</strong></div>
          <div><span>难度</span><strong>{{ outcome.recipe.difficulty }}</strong></div>
          <p><Icon name="shield" :size="14" /> 已通过忌口、饮食限制、份数、时长与热量规则校验</p>
        </div>
      </section>
      <section v-else-if="outcome" class="gen-result panel result-failed">
        <div class="result-fail-icon"><Icon name="alert" :size="26" /></div>
        <div class="result-fail-copy">
          <span class="eyebrow">这次没写成</span>
          <h2>这次没能写出一份合格的菜谱</h2>
          <p>{{ outcome.errorMessage || '生成结果未通过校验。' }}</p>
          <p class="muted"><span>系统共尝试 {{ outcome.attempts }} 次。</span>可以适当放宽时长或热量限制、减少忌口条目，或者把想法写得更具体一些，然后再次尝试。</p>
        </div>
        <a class="btn btn-ghost" href="#/history">查看生成记录</a>
      </section>
    </div>
  </div>
</template>
