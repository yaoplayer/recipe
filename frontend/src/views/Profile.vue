<script setup>
import { ref, computed, watch, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import Icon from '../components/Icon.vue';
import RecipeCard from '../components/RecipeCard.vue';
import { api } from '../lib/api.js';
import { store, requireLogin } from '../lib/store.js';
import { setTitle, formatDate, toast } from '../lib/ui.js';
import { translateValue } from '../lib/i18n.js';

const route = useRoute();
const loading = ref(true);
const profile = ref(null);
const error = ref('');
const errorStatus = ref(0);
const followBusy = ref(false);

const userId = computed(() => Number(route.params.id));
const initial = computed(() => Array.from(profile.value?.nickname || '厨')[0] || '厨');
const roleLabel = computed(() => translateValue(profile.value?.role === 'ADMIN' ? '系统管理员' : '拾味厨友'));
const joined = computed(() => (profile.value ? formatDate(profile.value.createdAt, false) : ''));

async function load() {
  loading.value = true;
  error.value = '';
  profile.value = null;
  if (!Number.isFinite(userId.value) || userId.value <= 0) {
    loading.value = false;
    error.value = '链接中的用户编号不正确。';
    errorStatus.value = 400;
    return;
  }
  try {
    profile.value = await api.getUserProfile(userId.value);
    setTitle(profile.value.nickname);
  } catch (e) {
    error.value = e.message || '请稍后再试';
    errorStatus.value = e.status || 0;
    if (e.status === 404) setTitle('找不到厨友');
  } finally {
    loading.value = false;
  }
}

async function toggleFollow() {
  if (store.guest && !store.user) {
    requireLogin('登录后就能关注喜欢的厨友，第一时间看到新菜谱。', '关注需要登录');
    return;
  }
  if (followBusy.value) return;
  followBusy.value = true;
  try {
    const res = await api.toggleFollow(profile.value.id);
    profile.value.following = res.following;
    profile.value.followerCount = res.followerCount;
    toast(res.following ? '已关注这位厨友' : '已取消关注', 'success');
  } catch (e) {
    toast(e.message || '操作失败，请稍后再试', 'error');
  } finally {
    followBusy.value = false;
  }
}

watch(userId, load);

onMounted(() => {
  setTitle('厨友主页');
  load();
});
</script>

<template>
  <div class="page profile-page">
    <div v-if="loading" class="page-loading"><span class="spinner"></span><p>正在拜访这位厨友的主页…</p></div>
    <template v-else-if="error">
      <div class="detail-topbar"><a class="back-link" href="#/community"><Icon name="arrowLeft" :size="16" /> 返回社区</a></div>
      <div class="error-state">
        <div class="error-emoji">🍵</div>
        <h3>{{ errorStatus === 404 ? '这位厨友不在' : '没有找到这位厨友' }}</h3>
        <p>{{ error }}</p>
        <a class="btn btn-primary" href="#/community">回到社区</a>
      </div>
    </template>
    <template v-else-if="profile">
      <div class="detail-topbar">
        <a class="back-link" href="#/community"><Icon name="arrowLeft" :size="16" /> 返回社区</a>
      </div>

      <section class="panel profile-hero">
        <div class="profile-avatar" aria-hidden="true">{{ initial }}</div>
        <div class="profile-main">
          <span class="eyebrow">{{ roleLabel }}</span>
          <h1>{{ profile.nickname }}</h1>
          <p class="page-sub">加入于 {{ joined }}</p>
          <div class="profile-stats">
            <div><strong>{{ profile.recipeCount }}</strong><span>道菜谱</span></div>
            <div><strong>{{ profile.followerCount }}</strong><span>粉丝</span></div>
            <div><strong>{{ profile.followingCount }}</strong><span>关注</span></div>
          </div>
        </div>
        <div class="profile-actions">
          <a v-if="profile.self" class="btn btn-ghost" href="#/favorites"><Icon name="heart" :size="16" /> 我的收藏</a>
          <button v-else type="button" class="btn" :class="profile.following ? 'btn-ghost' : 'btn-primary'"
                  :aria-pressed="profile.following" :disabled="followBusy" @click="toggleFollow">
            {{ profile.following ? '已关注' : '关注' }}
          </button>
        </div>
      </section>

      <section class="profile-recipes">
        <div class="section-head">
          <div><span class="eyebrow">TA 的菜谱</span><h2>发布的菜谱</h2></div>
          <span class="soft-pill">{{ profile.recipeCount }} 道</span>
        </div>
        <div v-if="profile.recipes && profile.recipes.length" class="recipe-grid">
          <RecipeCard v-for="recipe in profile.recipes" :key="recipe.id" :recipe="recipe" />
        </div>
        <div v-else class="panel empty-state profile-empty">
          <div class="empty-emoji" aria-hidden="true">🍳</div>
          <h3>还没有发布菜谱</h3>
          <p>等 TA 写出第一道菜谱吧。</p>
        </div>
      </section>
    </template>
  </div>
</template>
