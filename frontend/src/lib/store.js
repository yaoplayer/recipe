import { reactive } from 'vue';
import { api, setUnauthorizedHandler } from './api.js';

export const store = reactive({
  user: null,
  guest: false,
  health: null,
  ready: false,
  authError: '',
  // 游客登录引导弹窗：{ show, title, message }；互动操作（点赞/收藏/评论/保存）与受限页均通过它提醒
  guestGate: null,
});

/** 游客尝试互动/进入受限页时，弹出登录引导（而非粗暴报错或跳转）。 */
export function requireLogin(message, title) {
  store.guestGate = {
    show: true,
    title: title || '这一步需要登录',
    message: message || '登录后就能把喜欢的菜谱收进你的厨房。',
  };
}

export function closeGuestGate() {
  store.guestGate = null;
}

/** 游客模式：免登录浏览菜谱库；写操作会引导回登录页。 */
export function enterGuest() {
  store.authError = '';
  // 直接赋值 hash 触发 hashchange 让路由真正切到菜谱库；
  // 若已在 /recipes 则无需导航。60ms 后再置游客态，避免受限页瞬态触发 401。
  if (location.hash !== '#/recipes') {
    location.hash = '#/recipes';
  }
  setTimeout(() => { store.guest = true; }, 60);
  // 游客也拉一次引擎状态，顶栏徽章不再显示"状态未知"（/api/health 是公开接口）
  api.health().then((h) => { store.health = h; }).catch(() => { store.health = null; });
}
export function exitGuest() {
  store.guest = false;
}

function ensureHash() {
  if (!location.hash || location.hash === '#' || location.hash === '#/' || location.hash.startsWith('#/login')) {
    history.replaceState(null, '', '#/dashboard');
  }
}

export async function boot() {
  setUnauthorizedHandler(handleUnauthorized);
  if (api.hasToken()) {
    try {
      store.user = await api.me();
      store.health = await api.health().catch(() => null);
    } catch (error) {
      api.clearToken();
      store.user = null;
      if (error.status === 0) {
        store.authError = '无法连接服务器，请确认后端服务已启动，然后刷新页面。';
      } else if (error.status !== 401) {
        store.authError = error.message || '';
      }
    }
  } else {
    // 未登录访客也拉一次引擎状态，避免顶栏显示"状态未知"
    store.health = await api.health().catch(() => null);
  }
  if (store.user) ensureHash();
  store.ready = true;
}

export async function login(payload) {
  const result = await api.login(payload);
  exitGuest();
  await afterAuth(result);
  return result;
}

export async function register(payload) {
  const result = await api.register(payload);
  exitGuest();
  await afterAuth(result);
  return result;
}

async function afterAuth(result) {
  store.user = result.user;
  store.authError = '';
  store.health = await api.health().catch(() => null);
  ensureHash();
}

export async function logout() {
  try {
    await api.logout();
  } catch (error) {
    // 即使网络异常，也清除本地登录态
  }
  api.clearToken();
  store.user = null;
  store.health = null;
  history.replaceState(null, '', location.pathname);
}

export async function refreshHealth() {
  store.health = await api.health().catch(() => null);
}

function handleUnauthorized() {
  // 游客态下受限接口的 401 属预期行为：路由守卫会把访客带回菜谱库，这里不踢出游客态。
  if (store.guest) return;
  if (!store.user) return;
  api.clearToken();
  store.user = null;
  store.health = null;
  store.authError = '登录状态已失效，请重新登录。';
  history.replaceState(null, '', location.pathname);
}
