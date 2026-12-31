<script setup>
import { computed } from 'vue';
import Icon from './Icon.vue';
import { api } from '../lib/api.js';
import { toast, toneOf, artEmoji } from '../lib/ui.js';
import { foodImageUrl } from '../lib/foodImage.js';

const props = defineProps({
  recipe: { type: Object, required: true },
});
const emit = defineEmits(['changed']);

const tone = computed(() => toneOf(props.recipe));
const tags = computed(() => (props.recipe.tags || []).slice(0, 3));
const fav = computed(() => Boolean(props.recipe.favorited));

const sourceMap = {
  AI: { cls: 'source-ai', icon: 'chefHat', label: '智能生成' },
  SEED: { cls: 'source-seed', icon: 'leaf', label: '家常示例' },
  MANUAL: { cls: 'source-manual', icon: 'edit', label: '手写菜谱' },
};
const source = computed(() => sourceMap[props.recipe.source] || sourceMap.MANUAL);

async function toggleFav() {
  try {
    const result = await api.toggleFavorite(props.recipe.id);
    toast(result.favorited ? '已加入收藏' : '已取消收藏', 'success');
    emit('changed', result);
  } catch (error) {
    toast(error.message || '收藏操作失败', 'error');
  }
}
const imgFail = ref(false);
</script>

<template>
  <article class="recipe-card" :data-tone="tone">
    <router-link class="recipe-card-link" :to="`/recipes/${recipe.id}`" :aria-label="`查看菜谱：${recipe.title}`">
      <div class="card-art" :class="`tone-${tone}`">
        <img v-if="!imgFail" class="art-photo" loading="lazy" :src="foodImageUrl(recipe.title, (recipe.ingredients || []).map(i => i.name))"
             :alt="recipe.title" @error="imgFail = true" />
        <span v-if="imgFail" class="art-emoji" aria-hidden="true">{{ artEmoji(recipe) }}</span>
        <span class="art-cuisine">{{ recipe.cuisine || '家常' }}</span>
        <span v-if="imgFail" class="art-ring ring-a"></span>
        <span v-if="imgFail" class="art-ring ring-b"></span>
      </div>
      <div class="card-body">
        <div class="card-topline">
          <span class="source-badge" :class="source.cls"><Icon :name="source.icon" :size="12" /> {{ source.label }}</span>
          <span class="card-time"><Icon name="clock" :size="13" /> {{ recipe.totalMinutes }} 分钟</span>
        </div>
        <h3 class="card-title">{{ recipe.title }}</h3>
        <p class="card-summary">{{ recipe.summary || '这道菜还没有写简介。' }}</p>
        <div class="card-meta">
          <span><Icon name="users" :size="14" /> {{ recipe.servings }} 人份</span>
          <span><Icon name="flame" :size="14" /> {{ recipe.caloriesPerServing ? `${recipe.caloriesPerServing} kcal` : '热量待估算' }}</span>
          <span><Icon name="thumbsUp" :size="14" /> {{ recipe.likeCount ?? 0 }}</span>
          <span><Icon name="message" :size="14" /> {{ recipe.commentCount ?? 0 }}</span>
        </div>
        <div class="card-author-row"><Icon name="chefHat" :size="13" /> <span>{{ recipe.ownerName || '匿名厨友' }}</span></div>
        <div class="card-tags">
          <span v-for="tag in tags" :key="tag" class="tag"># {{ tag }}</span>
        </div>
      </div>
    </router-link>
    <button type="button" class="fav-btn" :class="{ 'is-fav': fav }" :aria-pressed="fav"
            :aria-label="fav ? '取消收藏' : '收藏菜谱'" :title="fav ? '取消收藏' : '收藏菜谱'"
            @click.prevent.stop="toggleFav">
      <Icon name="heart" :size="18" />
    </button>
  </article>
</template>
