<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue';
import { useRouter } from 'vue-router';
import Icon from './Icon.vue';
import PrefToggles from './PrefToggles.vue';
import CatMascot from './CatMascot.vue';
import { store, login, register, enterGuest } from '../lib/store.js';
import { toast } from '../lib/ui.js';

const router = useRouter();
const mode = ref('login');
const busy = ref(false);
const error = ref(store.authError || '');
const username = ref('');
const password = ref('');
const nickname = ref('');
const usernameInput = ref(null);
const passwordInput = ref(null);


/* 鼠标视差 + 点击飘落食材彩蛋 */
const parallax = ref({ x: 0, y: 0 });
const floats = ref([]);
const FOOD_EMOJIS = ['🍅', '🌿', '🥢', '🧅', '🥬', '🌶️', '🥕', '🍚'];
let floatSeq = 0;
let rafId = 0;
const decoStyle = computed(() => ({
  transform: `translate(${(parallax.value.x * 12).toFixed(1)}px, ${(parallax.value.y * 9).toFixed(1)}px)`,
}));
function onMove(e) {
  if (rafId) return;
  rafId = requestAnimationFrame(() => {
    rafId = 0;
    const cx = window.innerWidth / 2, cy = window.innerHeight / 2;
    parallax.value = { x: (e.clientX - cx) / cx * 1.5, y: (e.clientY - cy) / cy * 1.5 };
  });
}
function onClick(e) {
  if (e.target.closest('input, button, a, label, select, textarea, .auth-card')) return;
  const emoji = FOOD_EMOJIS[Math.floor(Math.random() * FOOD_EMOJIS.length)];
  const id = ++floatSeq;
  floats.value.push({ id, emoji, x: e.clientX, y: e.clientY, drift: Math.round((Math.random() - 0.5) * 130) });
  setTimeout(() => { floats.value = floats.value.filter((f) => f.id !== id); }, 1500);
}
onMounted(() => {
  window.addEventListener('mousemove', onMove, { passive: true });
  window.addEventListener('click', onClick);
});
onBeforeUnmount(() => {
  window.removeEventListener('mousemove', onMove);
  window.removeEventListener('click', onClick);
  if (rafId) cancelAnimationFrame(rafId);
});

const demos = [
  { username: 'demo', password: 'demo123', label: '普通用户', avatar: '厨' },
  { username: 'admin', password: 'admin123', label: '管理员', avatar: '管' },
];

function setMode(next) {
  mode.value = next;
  error.value = '';
  busy.value = false;
}

function fillDemo(demo) {
  setMode('login');
  username.value = demo.username;
  password.value = demo.password;
  toast('演示账号已填入，点击登录即可进入', 'info');
}

function showError(message) {
  error.value = message;
}

async function submit() {
  if (busy.value) return;
  error.value = '';
  const name = username.value.trim();
  const pwd = password.value;
  const nick = nickname.value.trim();
  if (!name) {
    showError('请输入用户名。');
    usernameInput.value?.focus();
    return;
  }
  if (!pwd) {
    showError('请输入密码。');
    passwordInput.value?.focus();
    return;
  }
  if (mode.value === 'register') {
    if (!/^[A-Za-z0-9_]{3,20}$/.test(name)) {
      showError('用户名需为 3-20 位字母、数字或下划线。');
      usernameInput.value?.focus();
      return;
    }
    if (pwd.length < 6) {
      showError('密码长度至少为 6 位。');
      passwordInput.value?.focus();
      return;
    }
    if (!nick) {
      showError('请填写一个昵称。');
      return;
    }
  }
  busy.value = true;
  try {
    if (mode.value === 'login') {
      const result = await login({ username: name, password: pwd });
      toast(`欢迎回来，${result.user.nickname}`, 'success');
    } else {
      await register({ username: name, password: pwd, nickname: nick });
      toast('注册成功，已自动登录', 'success');
    }
    router.replace('/dashboard');
  } catch (e) {
    busy.value = false;
    showError(e.message || '操作失败，请稍后重试');
  }
}
</script>

<template>
  <PrefToggles />
  <div class="auth-page">
    <section class="auth-visual">
      <div class="auth-brand">
        <span class="brand-mark">味</span>
        <div><strong>拾味</strong><span>家常菜谱与餐单</span></div>
      </div>
      <div class="auth-hero">
        <span class="eyebrow light">一日三餐 · 四季烟火</span>
        <h1>把灵感，<br><em>变成一桌好菜。</em></h1>
        <p class="auth-lead">告诉拾味你想吃什么、家里有什么、不吃什么。它会认真写下一份用料清楚、步骤完整的家常菜谱，还会替你核对忌口、份量、时长与热量目标。</p>
        <ul class="auth-points">
          <li><span class="auth-point-no">01</span><div><strong>说想法，出菜谱</strong><p>从一句“想吃番茄牛腩”开始，得到食材、步骤、小贴士齐全的完整做法。</p></div></li>
          <li><span class="auth-point-no">02</span><div><strong>忌口与饮食限制，记在心上</strong><p>素食、不吃辣、花生过敏……都会认真核对；不合适就带着原因重新想一份。</p></div></li>
          <li><span class="auth-point-no">03</span><div><strong>菜谱、餐单、购物清单，一处打理</strong><p>排好一周三餐，顺手汇总要买的食材；也能收藏、改写、手动编辑、导出和打印。</p></div></li>
        </ul>
      </div>
      <div class="auth-deco" aria-hidden="true" :style="decoStyle">
        <span class="deco-plate plate-1">🍲</span>
        <span class="deco-plate plate-2">🥗</span>
        <span class="deco-float df-1">🍅</span>
        <span class="deco-float df-2">🌿</span>
        <span class="deco-float df-3">🥢</span>
      </div>
      <div class="auth-visual-foot">
        <span><Icon name="leaf" :size="14" /> 家常味道，细细记下</span>
      </div>
    </section>

    <section class="auth-panel">
      <span v-for="f in floats" :key="f.id" class="float-food"
            :style="{ left: f.x + 'px', top: f.y + 'px', '--drift': f.drift + 'px' }" aria-hidden="true">{{ f.emoji }}</span>
      <div class="auth-card">
        <div class="auth-tabs" role="tablist" aria-label="登录或注册">
          <button type="button" class="auth-tab" :class="{ active: mode === 'login' }" role="tab"
                  :aria-selected="mode === 'login'" @click="setMode('login')">登录</button>
          <button type="button" class="auth-tab" :class="{ active: mode === 'register' }" role="tab"
                  :aria-selected="mode === 'register'" @click="setMode('register')">注册</button>
        </div>
        <div class="auth-title-row">
          <h2>{{ mode === 'login' ? '欢迎回来' : '创建你的账号' }}</h2>
          <CatMascot small />
        </div>
        <p class="auth-sub">{{ mode === 'login' ? '登录后继续你的厨房灵感。' : '注册后会自动登录，开始记录属于你的味道。' }}</p>
        <form novalidate @submit.prevent="submit">
          <label class="field">
            <span class="field-label">用户名</span>
            <div class="auth-input">
              <span class="auth-input-icon"><Icon name="users" :size="17" /></span>
              <input ref="usernameInput" v-model="username" type="text" maxlength="20" autocomplete="username"
                     placeholder="3-20 位字母、数字或下划线">
            </div>
          </label>
          <label v-if="mode === 'register'" class="field">
            <span class="field-label">昵称</span>
            <div class="auth-input">
              <span class="auth-input-icon"><Icon name="chefHat" :size="17" /></span>
              <input v-model="nickname" type="text" maxlength="20" autocomplete="nickname" placeholder="想让大家怎么称呼你">
            </div>
          </label>
          <label class="field">
            <span class="field-label">密码</span>
            <div class="auth-input">
              <span class="auth-input-icon"><Icon name="shield" :size="17" /></span>
              <input ref="passwordInput" v-model="password" type="password" maxlength="32"

                     :autocomplete="mode === 'login' ? 'current-password' : 'new-password'" placeholder="请输入密码">
            </div>
          </label>
          <div v-if="error" class="form-error"><Icon name="alert" :size="15" /> <span>{{ error }}</span></div>
          <button type="submit" class="btn btn-primary btn-block btn-lg" :disabled="busy">
            <template v-if="busy"><span class="spinner spinner-light"></span><span>请稍候…</span></template>
            <template v-else><span>{{ mode === 'login' ? '登录' : '创建账号并登录' }}</span><Icon name="arrowRight" :size="17" /></template>
          </button>
        </form>

        <button type="button" class="btn btn-ghost guest-btn" @click="enterGuest">
          <Icon name="leaf" :size="16" /> <span>先不登录，随便逛逛菜谱</span>
        </button>
        <div class="demo-box">
          <div class="demo-title"><Icon name="info" :size="14" /> 演示账号，点击即可填入</div>
          <button v-for="demo in demos" :key="demo.username" type="button" class="demo-account" :disabled="busy"
                  @click="fillDemo(demo)">
            <span class="demo-avatar" :class="{ admin: demo.username === 'admin' }">{{ demo.avatar }}</span>
            <span class="demo-copy"><strong>{{ demo.label }}</strong><small>{{ demo.username }} / {{ demo.password }}</small></span>
            <Icon name="arrowRight" :size="16" />
          </button>
        </div>
        <p class="auth-switch">还没有账号？
          <button type="button" class="text-link" :disabled="busy" @click="setMode(mode === 'login' ? 'register' : 'login')">
            {{ mode === 'login' ? '立即注册' : '返回登录' }}
          </button>
        </p>
        <p class="auth-interact-hint"><Icon name="sparkles" :size="13" /> 在页面空白处点一下，会掉落食材彩蛋；移动鼠标，装饰也会跟着动</p>
        <p class="auth-footnote"><Icon name="leaf" :size="13" /> 默认演示模式：不联网、不填密钥，也能从头到尾试一遍</p>
      </div>
    </section>
  </div>
</template>
