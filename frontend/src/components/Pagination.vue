<script setup>
import { computed } from 'vue';
import Icon from './Icon.vue';

const props = defineProps({
  pageData: { type: Object, required: true },
});
const emit = defineEmits(['change']);

const visible = computed(() => props.pageData && props.pageData.pages > 1);
</script>

<template>
  <nav v-if="visible" class="pagination" aria-label="分页">
    <button class="page-btn" type="button" :disabled="pageData.page <= 1" @click="emit('change', pageData.page - 1)">
      <Icon name="chevronLeft" :size="16" /> 上一页
    </button>
    <span class="page-info">第 <strong>{{ pageData.page }}</strong> / {{ pageData.pages }} 页 · 共 {{ pageData.total }} 条</span>
    <button class="page-btn" type="button" :disabled="pageData.page >= pageData.pages" @click="emit('change', pageData.page + 1)">
      下一页 <Icon name="chevronRight" :size="16" />
    </button>
  </nav>
</template>
