<script setup>
import { onMounted } from 'vue';
import { setTitle } from '../lib/ui.js';

onMounted(() => setTitle('页面不存在'));
</script>

<template>
  <div class="page">
    <div class="error-state">
      <div class="error-emoji">🧭</div>
      <h3>这里没有菜谱，只有迷路的小厨师</h3>
      <p>页面地址可能写错了，回到工作台重新出发吧。</p>
      <a class="btn btn-primary" href="#/dashboard">回到工作台</a>
    </div>
  </div>
</template>
