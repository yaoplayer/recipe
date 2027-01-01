<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import Icon from '../components/Icon.vue';
import Pagination from '../components/Pagination.vue';
import { api } from '../lib/api.js';
import EmptyCat from '../components/EmptyCat.vue';
import { setTitle, formatDate, toast } from '../lib/ui.js';

const PAGE_SIZE = 8;
const route = useRoute();
const page = ref(Math.max(1, parseInt(route.query.page, 10) || 1));
const loading = ref(true);
const error = ref('');
const data = ref(null);
const selectedIds = ref([]);
const compareOpen = ref(false);
const compareRecords = computed(() => selectedIds.value
  .map((id) => (data.value?.items || []).find((r) => r.id === id))
  .filter(Boolean));
function toggleSelect(id) {
  const i = selectedIds.value.indexOf(id);
  if (i >= 0) selectedIds.value.splice(i, 1);
  else if (selectedIds.value.length < 3) selectedIds.value.push(id);
  else toast('最多对比 3 条记录', 'info');
}
function clearSelect() { selectedIds.value = []; compareOpen.value = false; }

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
      <EmptyCat />
      <h3>还没有生成记录</h3>
      <p>完成第一次写菜谱后，这里会留下尝试次数、耗时和校验结果的完整记录。</p>
      <div class="empty-actions"><a class="btn btn-primary" href="#/generate"><Icon name="chefHat" :size="15" /> 去写第一道菜</a></div>
    </div>
    <template v-else-if="data">
      <div class="history-tools">
        <button type="button" class="btn btn-ghost" :disabled="selectedIds.length < 2" @click="compareOpen = true">
          <Icon name="sliders" :size="15" /> 对比选中（{{ selectedIds.length }}/3）
        </button>
        <button v-if="selectedIds.length" type="button" class="text-link" @click="clearSelect">清空选择</button>
      </div>
      <div class="history-list">
        <article v-for="record in data.items" :key="record.id" class="history-card"
                 :class="record.status === 'SUCCESS' ? 'success' : 'failed'">
          <div class="history-rail">
            <span class="history-status-dot"><Icon :name="record.status === 'SUCCESS' ? 'check' : 'alert'" :size="15" /></span>
            <span class="history-id">No.{{ record.id }}</span>
            <button type="button" class="history-select" :class="{ on: selectedIds.includes(record.id) }"
                    :title="selectedIds.includes(record.id) ? '移出对比' : '选入对比'" @click.stop="toggleSelect(record.id)">
              {{ selectedIds.includes(record.id) ? '✓' : '＋' }}
            </button>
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
<div v-if="compareOpen" class="compare-overlay" @click.self="compareOpen = false">
    <div class="compare-panel">
      <header class="compare-head">
        <div><span class="eyebrow">模型多样性</span><h2>生成结果对比</h2></div>
        <button type="button" class="icon-btn" aria-label="关闭对比" @click="compareOpen = false"><Icon name="x" :size="18" /></button>
      </header>
      <div class="compare-grid" :style="{ gridTemplateColumns: `repeat(${compareRecords.length}, minmax(0, 1fr))` }">
        <article v-for="r in compareRecords" :key="r.id" class="compare-col">
          <span class="compare-no">No.{{ r.id }} · {{ formatDate(r.createdAt) }}</span>
          <h3>{{ (r.request && r.request.idea) || '未命名生成任务' }}</h3>
          <div class="compare-row"><span>结果</span><strong>{{ r.status === 'SUCCESS' ? (r.recipeTitle || '已生成') : '失败' }}</strong></div>
          <div class="compare-row"><span>尝试次数</span><strong>{{ r.attempts }} 次</strong></div>
          <div class="compare-row"><span>耗时</span><strong>{{ latencyText(r.latencyMs) }}</strong></div>
          <div class="compare-row"><span>Token</span><strong>{{ r.promptTokens != null ? `${r.promptTokens} / ${r.completionTokens || 0}` : '未统计' }}</strong></div>
          <div class="compare-row"><span>模型</span><strong>{{ r.model || (r.provider === 'mock' ? '演示模式' : r.provider) }}</strong></div>
          <div class="compare-row"><span>模板</span><strong>v{{ r.promptVersion }}</strong></div>
          <a v-if="r.recipeId" class="btn btn-ghost compare-go" :href="`#/recipes/${r.recipeId}`">查看菜谱</a>
        </article>
      </div>
      <p class="compare-note">同一想法多次生成，尝试次数与耗时体现了规则校验与反馈重试的代价；菜名与搭配的差异来自模型的多样性。</p>
    </div>
  </div>
</template>
