<script setup>
import { ref, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import Icon from '../components/Icon.vue';
import Pagination from '../components/Pagination.vue';
import { api } from '../lib/api.js';
import { setTitle, formatDate } from '../lib/ui.js';

const PAGE_SIZE = 8;
const route = useRoute();
const page = ref(Math.max(1, parseInt(route.query.page, 10) || 1));
const loading = ref(true);
const error = ref('');
const data = ref(null);

function latencyText(ms) {
  if (ms === null || ms === undefined) return '—';
  return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`;
}

function constraintChips(request) {
  if (!request) return [];
  const chips = [];
  if (request.cuisine) chips.push(request.cuisine);
  if (request.taste) chips.push(`口味 ${request.taste}`);
  if (request.difficulty) chips.push(`难度 ${request.difficulty}`);
  if (request.servings) chips.push(`${request.servings} 人份`);
  if (request.maxCalories) chips.push(`≤ ${request.maxCalories} kcal/份`);
  if (request.maxMinutes) chips.push(`≤ ${request.maxMinutes} 分钟`);
  if (request.mealType) chips.push(request.mealType);
  (request.dietary || []).forEach((item) => chips.push(`饮食限制 ${item}`));
  (request.avoid || []).forEach((item) => chips.push(`忌口 ${item}`));
  (request.ingredients || []).forEach((item) => chips.push(`食材 ${item}`));
  if (request.extra) chips.push(`补充：${request.extra}`);
  return chips;
}

async function load() {
  loading.value = true;
  error.value = '';
  try {
    data.value = await api.listGenerations({ page: page.value, size: PAGE_SIZE });
  } catch (e) {
    error.value = e.message || '请稍后重试';
  } finally {
    loading.value = false;
  }
}

function changePage(next) {
  page.value = next;
  load();
  window.scrollTo({ top: 0, behavior: 'smooth' });
}

onMounted(() => {
  setTitle('写菜谱记录');
  load();
});
</script>

<template>
  <div class="page history-page">
    <header class="page-head">
      <div>
        <span class="eyebrow">写菜谱的足迹</span>
        <h1>写菜谱记录</h1>
        <p class="page-sub">每一次写菜谱都有记录：用了什么模式、试了几次、花了多久、结果如何，都能在这里回看。</p>
      </div>
      <div class="page-actions">
        <a class="btn btn-primary" href="#/generate"><Icon name="chefHat" :size="16" /> 再写一道</a>
      </div>
    </header>
    <div class="result-meta-row">
      <span v-if="loading">正在加载…</span>
      <span v-else-if="data"><strong>共 {{ data.total }} 条生成记录</strong></span>
      <span v-else>加载失败</span>
      <span class="muted">仅展示你自己的生成记录</span>
    </div>

    <div v-if="loading" class="history-skeleton">
      <div v-for="n in 3" :key="n" class="skeleton skeleton-history"></div>
    </div>
    <div v-else-if="error" class="error-state">
      <div class="error-emoji">🕰️</div>
      <h3>生成记录加载失败</h3>
      <p>{{ error }}</p>
      <button type="button" class="btn btn-primary" @click="load"><Icon name="refresh" :size="15" /> 重新加载</button>
    </div>
    <div v-else-if="data && !data.total" class="empty-state">
      <div class="empty-emoji" aria-hidden="true">📝</div>
      <h3>还没有生成记录</h3>
      <p>完成第一次写菜谱后，这里会留下尝试次数、耗时和校验结果的完整记录。</p>
      <div class="empty-actions"><a class="btn btn-primary" href="#/generate"><Icon name="chefHat" :size="15" /> 去写第一道菜</a></div>
    </div>
    <template v-else-if="data">
      <div class="history-list">
        <article v-for="record in data.items" :key="record.id" class="history-card"
                 :class="record.status === 'SUCCESS' ? 'success' : 'failed'">
          <div class="history-rail">
            <span class="history-status-dot"><Icon :name="record.status === 'SUCCESS' ? 'check' : 'alert'" :size="15" /></span>
            <span class="history-id">No.{{ record.id }}</span>
          </div>
          <div class="history-main">
            <div class="history-headline">
              <div>
                <span class="status-badge" :class="record.status === 'SUCCESS' ? 'ok' : 'fail'">
                  {{ record.status === 'SUCCESS' ? '写好了' : '这次没写成' }}
                </span>
                <h3>{{ (record.request && record.request.idea) || '未命名生成任务' }}</h3>
              </div>
              <time>{{ formatDate(record.createdAt) }}</time>
            </div>
            <div v-if="constraintChips(record.request).length" class="history-constraints">
              <span v-for="chip in constraintChips(record.request)" :key="chip" class="constraint-chip">{{ chip }}</span>
            </div>
            <div class="history-metrics">
              <span><Icon name="cpu" :size="13" /> {{ record.model || (record.provider === 'mock' ? '演示模式' : (record.provider || '在线模型')) }}</span>
              <span><Icon name="refresh" :size="13" /> 尝试 {{ record.attempts }} 次</span>
              <span><Icon name="clock" :size="13" /> {{ latencyText(record.latencyMs) }}</span>
              <span><Icon name="sparkles" :size="13" /> {{ record.promptTokens != null ? `${record.promptTokens} / ${record.completionTokens != null ? record.completionTokens : 0} tokens` : 'tokens 未统计' }}</span>
              <span v-if="record.promptVersion"><Icon name="sliders" :size="13" /> 模板 v{{ record.promptVersion }}</span>
            </div>
            <template v-if="record.status === 'SUCCESS'">
              <a v-if="record.recipeId" class="history-recipe-link" :href="`#/recipes/${record.recipeId}`">
                <Icon name="book" :size="16" /> <span>{{ record.recipeTitle || '查看生成的菜谱' }}</span> <Icon name="arrowRight" :size="15" />
              </a>
              <span v-else class="history-deleted"><Icon name="trash" :size="14" /> 生成的菜谱已被删除</span>
            </template>
            <div v-else class="history-error">
              <Icon name="alert" :size="16" /> <span>{{ record.errorMessage || '生成失败，原因未知' }}</span>
            </div>
          </div>
        </article>
      </div>
      <Pagination :page-data="data" @change="changePage" />
    </template>
  </div>
</template>
