<script setup>
import { ref, computed, watch, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import Icon from '../components/Icon.vue';
import RecipeCard from '../components/RecipeCard.vue';
import { api } from '../lib/api.js';
import { setTitle } from '../lib/ui.js';

const route = useRoute();
const following = computed(() => route.query.tab === 'following');
const items = ref([]);
const total = ref(0);
const page = ref(1);
const loading = ref(true);
const loadingMore = ref(false);
const error = ref('');
const SIZE = 12;

async function load(reset = true) {
  if (reset) {
    loading.value = true;
    page.value = 1;
  } else {
    loadingMore.value = true;
  }
  error.value = '';
  try {
    const data = await api.getCommunityFeed({ page: page.value, size: SIZE, following: following.value });
    total.value = data.total || 0;
    items.value = reset ? (data.items || []) : [...items.value, ...(data.items || [])];
  } catch (e) {
    error.value = e.message || '请稍后再试';
  } finally {
    loading.value = false;
    loadingMore.value = false;
  }
}

function loadMore() {
  page.value += 1;
  load(false);
}

watch(following, () => load(true));

onMounted(() => {
  setTitle('社区');
  load(true);
});
</script>

<template>
  <div class="page community-page">
    <header class="page-head">
      <div>
        <span class="eyebrow">厨友之间</span>
        <h1>{{ following ? '我关注的人' : '社区' }}</h1>
        <p class="page-sub">看看厨友们最近写了什么菜，点个赞、留句话，或者点进作者主页关注 TA。</p>
      </div>
      <div class="page-actions">
        <a class="btn btn-ghost" href="#/generate"><Icon name="chefHat" :size="16" /> 写一道新菜</a>
      </div>
    </header>

    <div class="community-tabs segmented" role="tablist" aria-label="社区动态筛选">
      <router-link class="seg-btn" :class="{ active: !following }" to="/community">全部动态</router-link>
      <router-link class="seg-btn" :class="{ active: following }" :to="{ path: '/community', query: { tab: 'following' } }">关注动态</router-link>
    </div>

    <div class="community-feed" aria-live="polite">
      <div v-if="loading" class="page-loading"><span class="spinner"></span><p>正在翻看大家的菜谱…</p></div>
      <div v-else-if="error" class="empty-state panel">
        <div class="empty-emoji" aria-hidden="true">🍂</div>
        <h3>社区动态暂时没有加载出来</h3>
        <p>{{ error }}</p>
        <div class="empty-actions"><button type="button" class="btn btn-primary" @click="load(true)">重新加载</button></div>
      </div>
      <div v-else-if="!total" class="empty-state community-empty panel">
        <div class="empty-emoji" aria-hidden="true">{{ following ? '🍵' : '🍽️' }}</div>
        <h3>{{ following ? '关注的人还没有发布菜谱' : '社区还没有菜谱' }}</h3>
        <p>{{ following ? '去菜谱库逛逛，点进作者主页关注几位喜欢的厨友吧。' : '写出第一道菜谱，和大家分享吧。' }}</p>
        <div class="empty-actions">
          <a class="btn btn-primary" href="#/recipes"><Icon name="book" :size="15" /> 去菜谱库</a>
          <a v-if="!following" class="btn btn-ghost" href="#/generate"><Icon name="chefHat" :size="15" /> 写菜谱</a>
        </div>
      </div>
      <template v-else>
        <div class="recipe-grid">
          <RecipeCard v-for="recipe in items" :key="recipe.id" :recipe="recipe" />
        </div>
        <div v-if="items.length < total" class="community-more">
          <button type="button" class="btn btn-ghost btn-lg" :disabled="loadingMore" @click="loadMore">加载更多</button>
        </div>
      </template>
    </div>
  </div>
</template>
