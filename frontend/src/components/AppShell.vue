<script setup>
import { computed, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Icon from './Icon.vue';
import PrefToggles from './PrefToggles.vue';
import { store, logout } from '../lib/store.js';
import { toast } from '../lib/ui.js';

const route = useRoute();
const router = useRouter();
const sidebarOpen = ref(false);

const NAV_ITEMS = [
  { key: 'dashboard', to: '/dashboard', label: '工作台', icon: 'home' },
  { key: 'generate', to: '/generate', label: '写菜谱', icon: 'chefHat' },
  { key: 'recipes', to: '/recipes', label: '菜谱库', icon: 'book' },
  { key: 'community', to: '/community', label: '社区', icon: 'users' },
  { key: 'plans', to: '/plans', label: '一周餐单', icon: 'calendar' },
  { key: 'pantry', to: '/pantry', label: '冰箱推荐', icon: 'fridge' },
  { key: 'favorites', to: '/favorites', label: '我的收藏', icon: 'heart' },
  { key: 'history', to: '/history', label: '写菜谱记录', icon: 'history' },
  { key: 'prompt', to: '/prompt', label: '写作设置', icon: 'sliders', admin: true },
  { key: 'eval', to: '/eval', label: '模型评测', icon: 'activity', admin: true },
];

const navItems = computed(() => NAV_ITEMS.filter((item) => !item.admin || store.user?.role === 'ADMIN'));
const activeNav = computed(() => route.meta.nav || '');
const initial = computed(() => {
  const name = store.user?.nickname || store.user?.username || '客';
  return Array.from(name)[0] || '客';
});
const roleLabel = computed(() => (store.user?.role === 'ADMIN' ? '系统管理员' : '普通用户'));

const MOTTOS = [
  { text: '好好吃饭，认真生活。', sub: '一日三餐 · 四季烟火' },
  { text: '不时不食，顺季而烹。', sub: '应季而食 · 本味为上' },
  { text: '一箪一食，皆有来处。', sub: '手作有温度 · 家常亦讲究' },
  { text: '灶上有汤，心中有数。', sub: '慢火细炖 · 从容过日子' },
  { text: '人间烟火，最抚人心。', sub: '围炉而坐 · 灯火可亲' },
];
const mottoIndex = ref(0);
const mottoTurn = ref(0);
const motto = computed(() => MOTTOS[mottoIndex.value]);
function nextMotto() {
  mottoIndex.value = (mottoIndex.value + 1) % MOTTOS.length;
  mottoTurn.value += 1;
}
const engineMock = computed(() => store.health && store.health.mock === true);
const engineTitle = computed(() => (store.health ? (engineMock.value ? '演示模式' : '在线写作') : '状态未知'));
const engineSub = computed(() => (store.health
  ? (engineMock.value ? '内置家常菜谱 · 无需联网' : (store.health.model || '在线模型'))
  : '请检查后端服务'));

watch(() => route.fullPath, () => {
  sidebarOpen.value = false;
});

async function doLogout() {
  await logout();
  toast('已退出登录', 'info');
  router.replace('/dashboard');
}
</script>

<template>
  <div class="app-shell">
    <aside class="sidebar" :class="{ open: sidebarOpen }">
      <router-link class="sidebar-brand" to="/dashboard" aria-label="拾味首页">
        <span class="brand-mark">味</span>
        <span class="brand-copy"><strong>拾味</strong><small>家常菜谱 · 一周餐单</small></span>
      </router-link>
      <nav class="sidebar-nav" aria-label="主导航">
        <router-link v-for="item in navItems" :key="item.key" class="nav-item" :class="{ active: activeNav === item.key }"
                     :to="item.to" :aria-current="activeNav === item.key ? 'page' : undefined">
          <Icon :name="item.icon" :size="19" /><span>{{ item.label }}</span><em v-if="item.admin">ADMIN</em>
        </router-link>
      </nav>
      <button type="button" class="sidebar-note" :title="'点一下，换一句联语'" @click="nextMotto">
        <Transition name="motto" mode="out-in">
          <p :key="mottoTurn">{{ motto.text }}</p>
        </Transition>
        <Transition name="motto" mode="out-in">
          <small :key="'sub-' + mottoTurn">{{ motto.sub }}</small>
        </Transition>
        <span class="sidebar-note-seal" aria-hidden="true">食</span>
      </button>
    </aside>
    <div class="sidebar-backdrop" :class="{ show: sidebarOpen }" @click="sidebarOpen = false"></div>
    <div class="main-wrap">
      <header class="mobile-topbar app-topbar">
        <div class="topbar-left">
          <button type="button" class="icon-btn topbar-menu" aria-label="打开导航" @click="sidebarOpen = true"><Icon name="menu" :size="21" /></button>
          <span class="mobile-brand"><span class="brand-mark small">味</span> 拾味</span>
        </div>
        <div class="topbar-right">
          <div class="engine-badge" :class="engineMock ? 'is-mock' : 'is-live'" :title="engineSub">
            <span class="engine-dot"></span><span>{{ engineTitle }}</span>
          </div>
          <PrefToggles compact />
          <div class="user-card">
            <span class="avatar small">{{ initial }}</span>
            <div class="user-meta"><strong>{{ store.user.nickname }}</strong><span>{{ roleLabel }}</span></div>
            <button type="button" class="icon-btn logout-btn" title="退出登录" aria-label="退出登录" @click="doLogout">
              <Icon name="logout" :size="18" />
            </button>
          </div>
        </div>
      </header>
      <main class="main">
        <div id="view" class="view" role="main">
          <router-view v-slot="{ Component }">
            <component :is="Component" :key="route.fullPath" />
          </router-view>
        </div>
      </main>
    </div>
  </div>
</template>
