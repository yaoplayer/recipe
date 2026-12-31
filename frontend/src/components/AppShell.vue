<script setup>
import { computed, ref, watch, onMounted, onBeforeUnmount } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Icon from './Icon.vue';
import PrefToggles from './PrefToggles.vue';
import CatMascot from './CatMascot.vue';
import { store, logout, exitGuest, closeGuestGate, requireLogin } from '../lib/store.js';
import { toast, artEmoji } from '../lib/ui.js';
import { api } from '../lib/api.js';
import { translateValue } from '../lib/i18n.js';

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
  const name = store.user?.nickname || store.user?.username || '游';
  return Array.from(name)[0] || '游';
});
const roleLabel = computed(() => translateValue(store.user?.role === 'ADMIN' ? '系统管理员' : '普通用户'));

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
const mottoText = computed(() => translateValue(motto.value.text));
const mottoSub = computed(() => translateValue(motto.value.sub));
function nextMotto() {
  mottoIndex.value = (mottoIndex.value + 1) % MOTTOS.length;
  mottoTurn.value += 1;
}

/* 厨房冷知识（小猫常驻全站） */
const COOK_FACTS = [
  '番茄熟吃更营养。',
  '牛奶最解辣。',
  '冷饭升糖更慢。',
  '姜能去鱼腥。',
  '发芽土豆别吃。',
  '冰糖上色更亮。',
  '煮蛋冰水好剥壳。',
  '洋葱冷藏不辣眼。',
  '腌肉先盐后煎更嫩。',
  '撇浮沫汤更清。',
  '蜂蜜不易变质。',
  '香蕉是浆果。',
  '煮饺子点三次凉水。',
  '焯青菜加点盐更绿。',
  '茄子泡盐水不发黑。',
  '炒蛋加勺水更滑嫩。',
  '蒸鱼水开再上锅。',
  '虾仁淀粉抓洗更透。',
  '绿叶菜大火快炒。',
  '猕猴桃维C比橙子高。',
  '鸡蛋大头朝上存放。',
  '冻豆腐蜂窝吸汤汁。',
  '糯米冷了会回生。',
  '炖肉后放盐肉不柴。',
  '煮玉米加点盐更甜。',
  '鲜香菇晒晒维D翻倍。',
  '花生冷油冷锅小火炒。',
  '葱姜蒜冷油才出香。',
  '土豆挨着苹果不易发芽。',
  '剩菜要趁热放冰箱。',
  '豆腐焯水去豆腥。',
  '草莓盐水泡十分钟。'
];
/* 两端小配件：时令语、悬浮抽菜球、食材漂浮 */
const SEASON_LINES = [
  { t: '立冬补冬，补嘴空。', s: '一月 · 仲冬' },
  { t: '春吃芽，夏吃瓜。', s: '二月 · 早春' },
  { t: '清明螺，赛肥鹅。', s: '三月 · 暮春' },
  { t: '五月苋，金不换。', s: '四月 · 初夏' },
  { t: '夏吃瓜，药不抓。', s: '五月 · 仲夏' },
  { t: '小暑黄鳝赛人参。', s: '六月 · 盛夏' },
  { t: '头伏饺子二伏面。', s: '七月 · 伏天' },
  { t: '秋风起，蟹脚痒。', s: '八月 · 初秋' },
  { t: '九月团脐十月尖。', s: '九月 · 秋分' },
  { t: '霜降吃柿子，不会流鼻涕。', s: '十月 · 霜降' },
  { t: '冬吃萝卜夏吃姜，不劳医生开药方。', s: '十一月 · 立冬' },
  { t: '冬进补，春打虎。', s: '十二月 · 仲冬进补' },
];
const seasonNow = computed(() => SEASON_LINES[new Date().getMonth()]);

const parallax = ref({ x: 0, y: 0 });
let parallaxRaf = 0;
function onGlobalMove(e) {
  if (parallaxRaf) return;
  parallaxRaf = requestAnimationFrame(() => {
    parallaxRaf = 0;
    const cx = window.innerWidth / 2, cy = window.innerHeight / 2;
    parallax.value = { x: (e.clientX - cx) / cx, y: (e.clientY - cy) / cy };
  });
}
const decorStyle = computed(() => ({
  transform: `translate(${(parallax.value.x * 10).toFixed(1)}px, ${(parallax.value.y * 8).toFixed(1)}px)`,
}));

const fabOpen = ref(false);
const fabResult = ref(null);
const fabBusy = ref(false);
let fabPool = null;
let fabSlot = null;
async function fabPick() {
  try {
    if (!fabPool) {
      const res = await api.listRecipes({ page: 1, size: 100 });
      fabPool = res.items || [];
    }
    if (!fabPool.length) { toast('菜谱库还是空的，先去写一道吧', 'info'); return; }
    fabBusy.value = true;
    fabOpen.value = true;
    if (fabSlot) clearInterval(fabSlot);
    let ticks = 0;
    fabSlot = setInterval(() => {
      const it = fabPool[Math.floor(Math.random() * fabPool.length)];
      fabResult.value = { id: it.id, title: it.title, emoji: artEmoji(it) };
      ticks += 1;
      if (ticks >= 8) { clearInterval(fabSlot); fabSlot = null; fabBusy.value = false; }
    }, 130);
  } catch (e) { toast('抽一下失败了，稍后再试', 'error'); }
}
onMounted(() => { window.addEventListener('mousemove', onGlobalMove, { passive: true }); });
onBeforeUnmount(() => {
  window.removeEventListener('mousemove', onGlobalMove);
  if (parallaxRaf) cancelAnimationFrame(parallaxRaf);
  if (fabSlot) clearInterval(fabSlot);
});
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

/* 游客登录引导弹窗 */
function gateLogin() {
  exitGuest();
  closeGuestGate();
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
          <p :key="mottoTurn">{{ mottoText }}</p>
        </Transition>
        <Transition name="motto" mode="out-in">
          <small :key="'sub-' + mottoTurn">{{ mottoSub }}</small>
        </Transition>
        <span class="sidebar-note-seal" aria-hidden="true">食</span>
      </button>
    </aside>
    <aside class="side-season" aria-hidden="true">
      <span class="side-season-line">{{ translateValue(seasonNow.t) }}</span>
      <span class="side-season-sub">{{ translateValue(seasonNow.s) }}</span>
      <span class="side-season-seal">食</span>
    </aside>
    <div class="side-decor" :style="decorStyle" aria-hidden="true">
      <span class="decor-float df-a">🥬</span>
      <span class="decor-float df-b">🍅</span>
      <span class="decor-float df-c">🥢</span>
      <span class="decor-float df-d">🌿</span>
    </div>
    <CatMascot class="cat-site" :words="COOK_FACTS" />
    <div class="fab-pick-wrap">
      <button type="button" class="fab-pick" :disabled="fabBusy" title="随机抽一道菜" @click="fabPick">
        <Icon name="chefHat" :size="20" /><span>抽一道</span>
      </button>
      <Transition name="motto">
        <a v-if="fabOpen && fabResult" :key="fabResult.id" class="fab-bubble" :href="`#/recipes/${fabResult.id}`">
          <span class="fab-bubble-emoji">{{ fabResult.emoji }}</span>
          <span class="fab-bubble-body"><strong>{{ fabResult.title }}</strong><small>点这里看看这道菜</small></span>
        </a>
      </Transition>
    </div>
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
            <div class="user-meta"><strong>{{ store.user ? store.user.nickname : '游客' }}</strong><span>{{ store.user ? roleLabel : '未登录 · 仅可浏览' }}</span></div>
            <a v-if="!store.user" class="icon-btn logout-btn" title="去登录" aria-label="去登录" href="#/" @click="exitGuest"><Icon name="users" :size="17" /></a>
            <button v-else type="button" class="icon-btn logout-btn" title="退出登录" aria-label="退出登录" @click="doLogout">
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

    <!-- 游客登录引导弹窗：统一的"提醒但不打扰"体验 -->
    <Teleport to="body">
      <Transition name="gate">
        <div v-if="store.guestGate && store.guestGate.show" class="gate-mask" @click.self="closeGuestGate">
          <div class="gate-card" role="dialog" aria-modal="true" :aria-label="store.guestGate.title">
            <span class="gate-emoji" aria-hidden="true">🐱</span>
            <h3 class="gate-title">{{ store.guestGate.title }}</h3>
            <p class="gate-msg">{{ store.guestGate.message }}</p>
            <p class="gate-hint">登录后还可以收藏菜谱、点赞、写评论，把你的味道记下来。</p>
            <div class="gate-actions">
              <a class="btn btn-primary gate-login" href="#/" @click="gateLogin">去登录 / 注册</a>
              <button type="button" class="btn btn-ghost" @click="closeGuestGate">先逛逛</button>
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>
