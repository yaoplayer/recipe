import { reactive } from 'vue';
import { api, setUnauthorizedHandler } from './api.js';

export const store = reactive({
  user: null,
  health: null,
  ready: false,
  authError: '',
});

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
  }
  if (store.user) ensureHash();
  store.ready = true;
}

export async function login(payload) {
  const result = await api.login(payload);
  await afterAuth(result);
  return result;
}

export async function register(payload) {
  const result = await api.register(payload);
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
  if (!store.user) return;
  api.clearToken();
  store.user = null;
  store.health = null;
  store.authError = '登录状态已失效，请重新登录。';
  history.replaceState(null, '', location.pathname);
}
