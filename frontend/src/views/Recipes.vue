<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue';
import { useRoute } from 'vue-router';
import Icon from '../components/Icon.vue';
import RecipeCard from '../components/RecipeCard.vue';
import EmptyCat from '../components/EmptyCat.vue';
import Pagination from '../components/Pagination.vue';
import { api } from '../lib/api.js';
import { setTitle } from '../lib/ui.js';

const route = useRoute();
const favorites = computed(() => route.meta.favorites === true);

const CUISINES = ['不限', '家常菜', '川菜', '粤菜', '湘菜', '鲁菜', '苏菜', '浙菜', '闽菜', '徽菜', '东北菜', '西北菜', '云南菜', '日韩料理', '东南亚菜', '西餐', '轻食', '早餐', '其他'];
const DIFFICULTIES = ['不限', '简单', '中等', '进阶'];
const SORTS = [
  ['latest', '最新收录'], ['popular', '最受欢迎'], ['calories', '热量从低到高'], ['time', '用时从短到长'],
];
const TAG_OPTIONS = ['快手菜', '高蛋白', '低卡', '素食', '早餐', '下饭菜', '清淡', '汤羹'];
const PAGE_SIZE = 9;

const state = reactive({
  page: Math.max(1, parseInt(route.query.page, 10) || 1),
  keyword: route.query.keyword || '',
  cuisine: CUISINES.includes(route.query.cuisine) ? route.query.cuisine : '不限',
  difficulty: DIFFICULTIES.includes(route.query.difficulty) ? route.query.difficulty : '不限',
  tag: route.query.tag || '',
  mine: route.query.mine === 'true',
  sort: SORTS.some(([value]) => value === route.query.sort) ? route.query.sort : 'latest',
});

const loading = ref(true);
const error = ref('');
const data = ref(null);
let fetchSeq = 0;
let searchTimer = null;

const hasActiveFilter = computed(() => Boolean(state.keyword) || state.cuisine !== '不限'
  || state.difficulty !== '不限' || Boolean(state.tag) || state.mine);

/* 已选筛选 chips（参考 Airbnb）：每枚标签可单独点掉，另有“清除全部” */
const activeChips = computed(() => {
  const chips = [];
  const refetch = () => { state.page = 1; fetchList(); };
  if (state.keyword) {
    chips.push({ key: 'keyword', label: `关键词「${state.keyword}」`, clear: () => { state.keyword = ''; refetch(); } });
  }
  if (state.cuisine !== '不限') {
    chips.push({ key: 'cuisine', label: `菜系：${state.cuisine}`, clear: () => { state.cuisine = '不限'; refetch(); } });
  }
  if (state.difficulty !== '不限') {
    chips.push({ key: 'difficulty', label: `难度：${state.difficulty}`, clear: () => { state.difficulty = '不限'; refetch(); } });
  }
  if (state.tag) {
    chips.push({ key: 'tag', label: `# ${state.tag}`, clear: () => { state.tag = ''; refetch(); } });
  }
  if (state.mine && !favorites.value) {
    chips.push({ key: 'mine', label: '只看我的', clear: () => { state.mine = false; refetch(); } });
  }
  return chips;
});

const hint = computed(() => {
  const pieces = [];
  if (state.keyword) pieces.push(`关键词「${state.keyword}」`);
  if (state.cuisine !== '不限') pieces.push(`菜系：${state.cuisine}`);
  if (state.difficulty !== '不限') pieces.push(`难度：${state.difficulty}`);
  if (state.tag) pieces.push(`标签：${state.tag}`);
  if (state.mine && !favorites.value) pieces.push('只看我的');
  return pieces.join(' · ');
});

async function fetchList() {
  const seq = ++fetchSeq;
  loading.value = true;
  error.value = '';
  try {
    const result = await api.listRecipes({
      page: state.page,
      size: PAGE_SIZE,
      keyword: state.keyword || undefined,
      cuisine: state.cuisine === '不限' ? undefined : state.cuisine,
      difficulty: state.difficulty === '不限' ? undefined : state.difficulty,
      tag: state.tag || undefined,
      favoriteOnly: favorites.value || undefined,
      mine: !favorites.value && state.mine ? true : undefined,
      sort: state.sort,
    });
    if (seq !== fetchSeq) return;
    data.value = result;
  } catch (e) {
    if (seq !== fetchSeq) return;
    error.value = e.message || '请稍后再试';
  } finally {
    if (seq === fetchSeq) loading.value = false;
  }
}

function resetFilters() {
  state.page = 1;
  state.keyword = '';
  state.cuisine = '不限';
  state.difficulty = '不限';
  state.tag = '';
  state.mine = false;
  state.sort = 'latest';
  fetchList();
}

function onSearchInput() {
  clearTimeout(searchTimer);
  searchTimer = setTimeout(() => {
    const value = state.keyword.trim();
    if (value === state.keyword && state.page === 1) return;
    state.keyword = value;
    state.page = 1;
    fetchList();
  }, 450);
}

function submitSearch() {
  clearTimeout(searchTimer);
  state.keyword = state.keyword.trim();
  state.page = 1;
  fetchList();
}

function toggleTag(tag) {
  state.tag = state.tag === tag ? '' : tag;
  state.page = 1;
  fetchList();
}

function changePage(page) {
  state.page = page;
  fetchList();
  document.querySelector('.filter-panel')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
}

function onFavChanged(result) {
  if (favorites.value && !result.favorited) fetchList();
}

onMounted(() => {
  setTitle(favorites.value ? '我的收藏' : '菜谱库');
  fetchList();
});

watch(favorites, () => {
  setTitle(favorites.value ? '我的收藏' : '菜谱库');
  state.page = 1;
  fetchList();
});
</script>

<template>
  <div class="page recipes-page">
    <header class="page-head">
      <div>
        <span class="eyebrow">{{ favorites ? '珍藏的味道' : '我的菜谱本' }}</span>
        <h1>{{ favorites ? '我的收藏' : '菜谱库' }}</h1>
        <p class="page-sub">{{ favorites ? '把喜欢的味道留在这里，随时回来翻一翻。' : '家常示例、写出来的新菜与手写菜谱都在这里。慢慢翻，找到今天的那一道。' }}</p>
      </div>
      <div class="page-actions">
        <a class="btn btn-ghost" href="#/recipes/new"><Icon name="edit" :size="16" /> 手写菜谱</a>
        <a class="btn btn-primary" href="#/generate"><Icon name="chefHat" :size="16" /> 写一道新菜</a>
      </div>
    </header>

    <section class="panel filter-panel">
      <div class="filter-main">
        <form class="search-box" role="search" @submit.prevent="submitSearch">
          <span class="search-icon"><Icon name="search" :size="18" /></span>
          <input v-model="state.keyword" type="search" placeholder="搜索菜名、简介或标签…" autocomplete="off"
                 aria-label="搜索菜谱" @input="onSearchInput">
          <button v-if="state.keyword" type="button" class="search-clear" aria-label="清空搜索"
                  @click="state.keyword = ''; state.page = 1; fetchList()"><Icon name="x" :size="15" /></button>
        </form>
        <select v-model="state.cuisine" class="select select-sm" aria-label="按菜系筛选" @change="state.page = 1; fetchList()">
          <option v-for="item in CUISINES" :key="item" :value="item">{{ item }}</option>
        </select>
        <select v-model="state.difficulty" class="select select-sm" aria-label="按难度筛选" @change="state.page = 1; fetchList()">
          <option v-for="item in DIFFICULTIES" :key="item" :value="item">{{ item }}</option>
        </select>
        <select v-model="state.sort" class="select select-sm" aria-label="排序方式" @change="state.page = 1; fetchList()">
          <option v-for="[value, label] in SORTS" :key="value" :value="value">{{ label }}</option>
        </select>
      </div>
      <div class="filter-bottom">
        <div class="tag-filters">
          <span class="filter-label">快捷标签</span>
          <button v-for="tag in TAG_OPTIONS" :key="tag" type="button" class="tag-filter"
                  :class="{ active: state.tag === tag }" @click="toggleTag(tag)"># {{ tag }}</button>
        </div>
        <div class="filter-side">
          <label v-if="!favorites" class="switch">
            <input v-model="state.mine" type="checkbox" @change="state.page = 1; fetchList()">
            <span class="switch-track"></span><span>只看我的</span>
          </label>
          <button type="button" class="text-link" @click="resetFilters"><Icon name="refresh" :size="14" /> 清空筛选</button>
        </div>
      </div>
    </section>

    <div class="result-meta-row">
      <span v-if="loading">正在加载…</span>
      <span v-else-if="data"><strong>共 {{ data.total }} 道菜谱{{ favorites ? '（在你收藏中）' : '' }}</strong></span>
      <span v-else>加载失败</span>
      <span v-if="!activeChips.length" class="muted">{{ hint }}</span>
    </div>
    <div v-if="activeChips.length" class="active-filter-row" aria-label="已选筛选条件">
      <span class="active-filter-label"><Icon name="sliders" :size="14" /> 已选条件</span>
      <button v-for="chip in activeChips" :key="chip.key" type="button" class="active-filter-chip"
              title="移出筛选" @click="chip.clear()">
        <span>{{ chip.label }}</span><Icon name="x" :size="12" />
      </button>
      <button type="button" class="text-link active-filter-clear" @click="resetFilters">
        <Icon name="refresh" :size="14" /> 清除全部
      </button>
    </div>

    <div v-if="loading">
      <div class="recipe-grid">
        <div v-for="n in 6" :key="n" class="skeleton-card">
          <div class="skeleton skeleton-art"></div>
          <div class="skeleton-body">
            <div class="skeleton skeleton-line short"></div>
            <div class="skeleton skeleton-line title"></div>
            <div class="skeleton skeleton-line"></div>
            <div class="skeleton skeleton-line"></div>
          </div>
        </div>
      </div>
    </div>
    <div v-else-if="error" class="error-state">
      <div class="error-emoji">🍳</div>
      <h3>菜谱加载失败</h3>
      <p>{{ error }}</p>
      <button type="button" class="btn btn-primary" @click="fetchList"><Icon name="refresh" :size="15" /> 重新加载</button>
    </div>
    <template v-else-if="data">
      <template v-if="data.total">
        <div class="recipe-grid">
          <RecipeCard v-for="recipe in data.items" :key="recipe.id" :recipe="recipe" @changed="onFavChanged" />
        </div>
        <Pagination :page-data="data" @change="changePage" />
      </template>
      <div v-else class="empty-state">
        <EmptyCat />
        <template v-if="favorites && !hasActiveFilter">
          <h3>还没有收藏的菜谱</h3>
          <p>在菜谱库中点亮爱心，喜欢的味道就会出现在这里。</p>
          <div class="empty-actions"><a class="btn btn-primary" href="#/recipes">去逛逛菜谱库</a></div>
        </template>
        <template v-else>
          <h3>{{ favorites ? '收藏里没有符合条件的菜谱' : '没有找到符合条件的菜谱' }}</h3>
          <p>{{ favorites ? '试试换一个关键词，或者清空筛选条件。' : '换个关键词，或者放宽筛选条件试试。' }}</p>
          <div class="empty-actions">
            <button type="button" class="btn btn-primary" @click="resetFilters">清空筛选</button>
            <a v-if="!favorites" class="btn btn-ghost" href="#/generate">写一道新菜</a>
          </div>
        </template>
      </div>
    </template>
  </div>
</template>
