<script setup>
import { ref } from 'vue';
import Icon from './Icon.vue';
import { currentTheme, toggleTheme } from '../lib/prefs.js';
import { currentLang, toggleLanguage } from '../lib/i18n.js';

defineProps({
  compact: { type: Boolean, default: false },
});

const theme = ref(currentTheme());
const lang = ref(currentLang());

function switchTheme() {
  toggleTheme();
  theme.value = currentTheme();
}

function switchLang() {
  toggleLanguage();
  lang.value = currentLang();
}
</script>

<template>
  <div class="pref-toggles" :class="{ 'sidebar-toggles': compact, 'auth-toggles': !compact }">
    <button type="button" class="pref-toggle" aria-label="切换主题" @click="switchTheme">
      <Icon :name="theme === 'dark' ? 'sun' : 'moon'" :size="15" />
      <span>{{ theme === 'dark' ? '日间' : '夜间' }}</span>
    </button>
    <button type="button" class="pref-toggle" aria-label="切换语言" @click="switchLang">
      <Icon name="globe" :size="15" />
      <span>{{ lang === 'en' ? '中文' : 'EN' }}</span>
    </button>
  </div>
</template>
