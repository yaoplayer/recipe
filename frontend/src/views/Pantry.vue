<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import Icon from '../components/Icon.vue';
import { api } from '../lib/api.js';
import { setTitle, toast, artEmoji, toneOf } from '../lib/ui.js';

const router = useRouter();
const QUICK_ITEMS = ['番茄', '鸡蛋', '土豆', '鸡胸肉', '西兰花', '豆腐', '牛肉', '虾仁', '青椒', '香菇'];
const DIETARY_OPTIONS = ['素食', '纯素', '无乳制品', '无蛋', '无麸质', '清真', '不吃辣', '无坚果', '无海鲜'];

const ingredients = ref([]);
const inputValue = ref('');
const avoid = ref('');
const dietary = ref([]);
const error = ref('');
const loading = ref(false);
const result = ref(null);

const chipCount = computed(() => ingredients.value.length);

function addValues(raw) {
  raw.split(/[,，、\n]/).map((item) => item.trim()).filter(Boolean).forEach((value) => {
    if (value.length > 30 || ingredients.value.length >= 20 || ingredients.value.includes(value)) return;
    ingredients.value.push(value);
  });
}

function onKeydown(event) {
  if (event.key === 'Enter' || event.key === ',' || event.key === '，' || event.key === '、') {
    event.preventDefault();
    addValues(inputValue.value);
    inputValue.value = '';
  } else if (event.key === 'Backspace' && inputValue.value === '' && ingredients.value.length) {
    ingredients.value.pop();
  }
}

function onBlur() {
  if (inputValue.value.trim()) {
    addValues(inputValue.value);
    inputValue.value = '';
  }
}

function addQuick(value) {
  if (!ingredients.value.includes(value) && ingredients.value.length < 20) {
    ingredients.value.push(value);
  }
}

function parseAvoid() {
  return avoid.value.split(/[,，、]/).map((item) => item.trim()).filter(Boolean);
}

async function submit() {
  error.value = '';
  if (!ingredients.value.length) {
    error.value = '请先添加至少一种现有食材，比如番茄、鸡蛋、土豆。';
    return;
  }
  const avoidList = parseAvoid();
  if (avoidList.length > 12) {
    error.value = '忌口食材最多填写 12 项。';
    return;
  }
  loading.value = true;
  result.value = null;
  try {
    result.value = await api.matchByIngredients({
      ingredients: ingredients.value,
      dietary: dietary.value,
      avoid: avoidList,
      limit: 9,
    });
    if (!result.value.matches.length) toast('没有找到匹配的菜谱，试试别的食材', 'info');
  } catch (e) {
    if (e.status === 401) return;
    error.value = e.message || '匹配失败，请稍后再试';
  } finally {
    loading.value = false;
  }
}

function letAiCreate() {
  error.value = '';
  if (!ingredients.value.length) {
    error.value = '先放几样食材，再让拾味用它们创作一道新菜。';
    return;
  }
  try {
    sessionStorage.setItem('shiwu_generate_prefill', JSON.stringify({
      ingredients: ingredients.value.slice(0, 12),
      dietary: dietary.value,
      avoid: parseAvoid().slice(0, 12),
    }));
  } catch (e) { /* ignore */ }
  router.push('/generate');
}

function matchSummary(match) {
  return {
    tone: toneOf({ id: match.recipeId, title: match.title }),
    emoji: artEmoji({ title: match.title, tags: match.tags }),
  };
}

onMounted(() => setTitle('冰箱推荐'));
</script>

<template>
  <div class="page pantry-page">
    <header class="page-head">
      <div>
        <span class="eyebrow">打开冰箱看看</span>
        <h1>冰箱里有什么？</h1>
        <p class="page-sub">把现有的食材放进来，拾味会按“能做的程度”给菜谱排一排，还会告诉你差哪几样。</p>
      </div>
      <div class="page-actions">
        <a class="btn btn-ghost" href="#/plans"><Icon name="calendar" :size="17" /> 安排一周餐单</a>
        <a class="btn btn-primary" href="#/generate"><Icon name="chefHat" :size="17" /> 写一道新菜</a>
      </div>
    </header>

    <div class="pantry-layout">
      <section class="panel pantry-form-panel">
        <div class="panel-title-row">
          <div><span class="eyebrow">先把食材放进来</span><h2>现有食材</h2></div>
          <span class="soft-pill">打开冰箱，随手搭配</span>
        </div>
        <form novalidate @submit.prevent="submit">
          <div class="field">
            <label class="field-label">添加食材 <small>按回车、逗号或失焦添加</small></label>
            <div class="tag-input">
              <div class="tag-chips">
                <span v-for="(value, index) in ingredients" :key="value" class="input-chip">
                  {{ value }}
                  <button type="button" :aria-label="`移除 ${value}`" @click="ingredients.splice(index, 1)"><Icon name="x" :size="11" /></button>
                </span>
              </div>
              <input v-model="inputValue" class="tag-input-field" type="text" maxlength="30"
                     placeholder="比如 番茄、鸡蛋、土豆…" autocomplete="off" @keydown="onKeydown" @blur="onBlur">
            </div>
            <div class="idea-suggestions">
              <span class="suggest-label">常备：</span>
              <button v-for="item in QUICK_ITEMS" :key="item" type="button" class="idea-pill" @click="addQuick(item)">{{ item }}</button>
            </div>
          </div>

          <div class="field">
            <span class="field-label">饮食限制 <small>可选，会过滤掉不符合的菜谱</small></span>
            <div class="option-grid">
              <label v-for="option in DIETARY_OPTIONS" :key="option" class="option-chip">
                <input v-model="dietary" type="checkbox" :value="option"><span>{{ option }}</span>
              </label>
            </div>
          </div>

          <div class="field">
            <label class="field-label">忌口食材 <small>用逗号分隔，可选</small></label>
            <input v-model="avoid" class="input" type="text" maxlength="200" placeholder="例如：花生、香菜">
          </div>

          <div v-if="error" class="form-error"><Icon name="alert" :size="15" /> <span>{{ error }}</span></div>
          <div class="gen-submit-row">
            <button type="submit" class="btn btn-primary btn-lg" :disabled="loading">
              <template v-if="loading"><span class="spinner spinner-light"></span> <span>正在翻菜谱库…</span></template>
              <template v-else><Icon name="search" :size="18" /> <span>看看能做什么</span></template>
            </button>
            <button type="button" class="btn btn-ghost btn-lg" @click="letAiCreate"><Icon name="chefHat" :size="18" /> <span>用这些食材让 AI 创作</span></button>
            <span class="gen-disclaimer">只推荐菜谱库里已有的菜谱。盐、油、糖等常备调味料和清水不计入缺少食材。</span>
          </div>
        </form>
      </section>

      <aside class="panel pantry-tip-card">
        <h3><Icon name="lightbulb" :size="17" /> 匹配是怎么算的</h3>
        <ol class="pantry-steps">
          <li><span>01</span><p>只看每道菜的主料，常备调味料不算“缺”。</p></li>
          <li><span>02</span><p>“西红柿 = 番茄”“马铃薯 = 土豆”，常见别名会认成同一种。</p></li>
          <li><span>03</span><p>按主料覆盖率排序：能做的排前面，同样匹配时缺得越少越靠前。</p></li>
          <li><span>04</span><p>点开菜谱就能看完整做法；想换口味，还能在详情里让拾味改写。</p></li>
        </ol>
      </aside>
    </div>

    <div class="pantry-results-wrap" aria-live="polite">
      <div v-if="loading" class="pantry-loading panel"><span class="spinner"></span><p>正在比对食材，翻一翻菜谱库…</p></div>
      <template v-else-if="result">
        <div v-if="!result.matches.length" class="empty-state pantry-empty">
          <div class="empty-emoji" aria-hidden="true">🥕</div>
          <h3>暂时没有匹配的菜谱</h3>
          <p>可以换几种食材，或者去掉一些饮食限制；也可以直接去写一道新菜。</p>
          <div class="empty-actions">
            <a class="btn btn-primary" href="#/generate"><Icon name="chefHat" :size="15" /> 写一道新菜</a>
            <a class="btn btn-ghost" href="#/recipes">去菜谱库看看</a>
          </div>
        </div>
        <template v-else>
          <div class="pantry-result-head">
            <div>
              <span class="eyebrow">看看能做些什么</span>
              <h2>用 <em>{{ result.inputIngredients.length }}</em> 种食材，找到 <em>{{ result.matches.length }}</em> 道可以做的菜</h2>
              <p>在菜谱库的 {{ result.scannedRecipes }} 道菜里按主料覆盖率排序；点开卡片可以查看完整做法。</p>
            </div>
          </div>
          <div class="match-grid">
            <article v-for="match in result.matches" :key="match.recipeId" class="match-card">
              <a class="match-card-link" :href="`#/recipes/${match.recipeId}`">
                <div class="match-top" :class="`tone-${matchSummary(match).tone}`">
                  <span class="match-emoji" aria-hidden="true">{{ matchSummary(match).emoji }}</span>
                  <div class="match-score">
                    <strong>{{ match.matchPercent }}<small>%</small></strong>
                    <span>食材匹配</span>
                  </div>
                </div>
                <div class="match-body">
                  <div class="match-title-row">
                    <h3>{{ match.title }}</h3>
                    <span class="match-ready" :class="{ 'is-ready': match.missingIngredients.length === 0 }">
                      {{ match.missingIngredients.length === 0 ? '现有食材就能做' : `还差 ${match.missingIngredients.length} 样` }}
                    </span>
                  </div>
                  <p class="match-summary">{{ match.summary || '' }}</p>
                  <div class="match-line have">
                    <Icon name="check" :size="14" />
                    <span>已有：{{ match.matchedIngredients.join('、') }}</span>
                  </div>
                  <div v-if="match.missingIngredients.length" class="match-line miss">
                    <Icon name="basket" :size="14" />
                    <span>还差：<em v-for="item in match.missingIngredients" :key="item">{{ item }}</em></span>
                  </div>
                  <div class="match-meta">
                    <span>{{ match.caloriesPerServing ?? '—' }} kcal / 份</span>
                    <span>{{ match.totalMinutes }} 分钟</span>
                    <span>{{ match.matchedCount }} / {{ match.totalMainIngredients }} 种主料</span>
                  </div>
                </div>
              </a>
            </article>
          </div>
        </template>
      </template>
    </div>
  </div>
</template>
