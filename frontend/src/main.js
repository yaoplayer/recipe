import { createApp } from 'vue';
import App from './App.vue';
import router from './router.js';
import { applyTheme } from './lib/prefs.js';
import { initI18n } from './lib/i18n.js';

// 恢复日间/夜间主题与中英文，然后再挂载 Vue 应用（i18n 的 DOM 观察器会翻译之后渲染出的界面）
let savedTheme = 'light';
try {
  if (localStorage.getItem('shiwu_theme') === 'dark') savedTheme = 'dark';
} catch (e) { /* ignore */ }
applyTheme(savedTheme);
initI18n();

createApp(App).use(router).mount('#app');
