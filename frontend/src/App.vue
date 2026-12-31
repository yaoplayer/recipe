<script setup>
import { onMounted } from 'vue';
import { store, boot } from './lib/store.js';
import AuthView from './components/AuthView.vue';
import AppShell from './components/AppShell.vue';
import Icon from './components/Icon.vue';

onMounted(() => {
  boot();
});
</script>

<template>
  <div v-if="!store.ready" class="boot-screen">
    <div class="boot-plate">🍲</div>
    <strong>拾味</strong>
    <p>正在打开你的数字厨房…</p>
  </div>
  <AuthView v-else-if="!store.user && !store.guest" />
  <AppShell v-else />
</template>
