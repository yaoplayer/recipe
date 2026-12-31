<script setup>
import { computed } from 'vue';
import { ICONS } from '../lib/ui.js';

const props = defineProps({
  name: { type: String, required: true },
  size: { type: [Number, String], default: 18 },
});

const body = computed(() => ICONS[props.name] || ICONS.info);
</script>

<template>
  <svg class="icon" :width="size" :height="size" viewBox="0 0 24 24" fill="none"
       stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"
       aria-hidden="true" v-html="body"></svg>
</template>
