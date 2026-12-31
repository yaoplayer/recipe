import { api, setUnauthorizedHandler } from './api.js';
import { icon, esc, toast } from './ui.js';
import { renderDashboard } from './views/dashboard.js';
import { renderGenerate } from './views/generate.js';
import { renderRecipes } from './views/recipes.js';
import { renderDetail } from './views/detail.js';
import { renderEditor } from './views/editor.js';
import { renderHistory } from './views/history.js';
import { renderPrompt } from './views/prompt.js';
import { renderEval } from './views/eval.js';
import { renderPlans } from './views/plans.js';
import { renderPlanDetail } from './views/plan-detail.js';
import { renderPantry } from './views/pantry.js';
import { renderCommunity } from './views/community.js';
import { renderProfile } from './views/profile.js';
import { initI18n } from './i18n.js';
import { initPrefs, renderToggles } from './prefs.js';

const state = { user: null, health: null };
let viewEl = null;
let routeSeq = 0;

const NAV_ITEMS = [
  { key: 'dashboard', href: '#/dashboard', label: '工作台', icon: 'home' },
  { key: 'generate', href: '#/generate', label: '写菜谱', icon: 'chefHat' },
  { key: 'recipes', href: '#/recipes', label: '菜谱库', icon: 'book' },
  { key: 'community', href: '#/community', label: '社区', icon: 'users' },
  { key: 'plans', href: '#/plans', label: '一周餐单', icon: 'calendar' },
  { key: 'pantry', href: '#/pantry', label: '冰箱推荐', icon: 'fridge' },
  { key: 'favorites', href: '#/favorites', label: '我的收藏', icon: 'heart' },
  { key: 'history', href: '#/history', label: '写菜谱记录', icon: 'history' },
  { key: 'prompt', href: '#/prompt', label: '写作设置', icon: 'sliders', admin: true },
  { key: 'eval', href: '#/eval', label: '模型评测', icon: 'activity', admin: true },
];

const VIEW_LABEL = {
  dashboard: '工作台',
  generate: '写菜谱',
  recipes: '菜谱库',
  community: '社区',
  profile: '厨友主页',
  plans: '一周餐单',
  pantry: '冰箱推荐',
  favorites: '我的收藏',
  history: '写菜谱记录',
  prompt: '写作设置',
  eval: '模型评测',
};

function roleLabel(role) {
  return role === 'ADMIN' ? '系统管理员' : '普通用户';
}

function initialOf(user) {
  const name = (user && (user.nickname || user.username)) || '客';
  return Array.from(name)[0] || '客';
}

function closeSidebar() {
  const sidebar = document.getElementById('sidebar');
  const backdrop = document.getElementById('sidebar-backdrop');
  if (sidebar) sidebar.classList.remove('open');
  if (backdrop) backdrop.classList.remove('show');
}

/* ------------------------------------------------------------------ */
/* 登录 / 注册页                                                        */
/* ------------------------------------------------------------------ */

function renderAuth(initialError = '') {
  state.user = null;
  viewEl = null;
  routeSeq += 1;
  document.title = '登录 · 拾味';
  const app = document.getElementById('app');
  app.innerHTML = `
    <div class="pref-toggles auth-toggles">
      <button type="button" class="pref-toggle" id="theme-toggle" aria-label="切换主题"></button>
      <button type="button" class="pref-toggle" id="lang-toggle" aria-label="切换语言"></button>
    </div>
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
        <div class="auth-deco" aria-hidden="true">
          <span class="deco-plate plate-1">🍲</span>
          <span class="deco-plate plate-2">🥗</span>
          <span class="deco-float df-1">🍅</span>
          <span class="deco-float df-2">🌿</span>
          <span class="deco-float df-3">🥢</span>
        </div>
        <div class="auth-visual-foot">
          <span>${icon('leaf', 14)} 家常味道，细细记下</span>
          <span>毕业设计项目 · 拾味</span>
        </div>
      </section>

      <section class="auth-panel">
        <div class="auth-card">
          <div class="auth-tabs" role="tablist" aria-label="登录或注册">
            <button type="button" class="auth-tab active" data-auth-tab="login" role="tab" aria-selected="true">登录</button>
            <button type="button" class="auth-tab" data-auth-tab="register" role="tab" aria-selected="false">注册</button>
          </div>
          <h2 id="auth-title">欢迎回来</h2>
          <p class="auth-sub" id="auth-sub">登录后继续你的厨房灵感。</p>
          <form id="auth-form" novalidate>
            <label class="field">
              <span class="field-label">用户名</span>
              <div class="auth-input">
                <span class="auth-input-icon">${icon('users', 17)}</span>
                <input id="auth-username" type="text" maxlength="20" autocomplete="username" placeholder="3-20 位字母、数字或下划线">
              </div>
            </label>
            <label class="field" id="auth-nickname-field" hidden>
              <span class="field-label">昵称</span>
              <div class="auth-input">
                <span class="auth-input-icon">${icon('chefHat', 17)}</span>
                <input id="auth-nickname" type="text" maxlength="20" autocomplete="nickname" placeholder="想让大家怎么称呼你">
              </div>
            </label>
            <label class="field">
              <span class="field-label">密码</span>
              <div class="auth-input">
                <span class="auth-input-icon">${icon('shield', 17)}</span>
                <input id="auth-password" type="password" maxlength="32" autocomplete="current-password" placeholder="请输入密码">
              </div>
            </label>
            <div class="form-error" id="auth-error" hidden></div>
            <button type="submit" class="btn btn-primary btn-block btn-lg" id="auth-submit">
              <span>登录</span> ${icon('arrowRight', 17)}
            </button>
          </form>

          <div class="demo-box">
            <div class="demo-title">${icon('info', 14)} 演示账号，点击即可填入</div>
            <button type="button" class="demo-account" data-demo-username="demo" data-demo-password="demo123">
              <span class="demo-avatar">厨</span>
              <span class="demo-copy"><strong>普通用户</strong><small>demo / demo123</small></span>
              ${icon('arrowRight', 16)}
            </button>
            <button type="button" class="demo-account" data-demo-username="admin" data-demo-password="admin123">
              <span class="demo-avatar admin">管</span>
              <span class="demo-copy"><strong>管理员</strong><small>admin / admin123</small></span>
              ${icon('arrowRight', 16)}
            </button>
          </div>
          <p class="auth-switch">还没有账号？<button type="button" class="text-link" id="auth-switch">立即注册</button></p>
          <p class="auth-footnote">${icon('leaf', 13)} 默认演示模式：不联网、不填密钥，也能从头到尾试一遍</p>
        </div>
      </section>
    </div>`;

  renderToggles();
  let mode = 'login';
  const errorBox = document.getElementById('auth-error');
  const submit = document.getElementById('auth-submit');
  const usernameInput = document.getElementById('auth-username');
  const passwordInput = document.getElementById('auth-password');
  const nicknameInput = document.getElementById('auth-nickname');
  const nicknameField = document.getElementById('auth-nickname-field');
  const tabs = Array.from(app.querySelectorAll('[data-auth-tab]'));

  const showError = (message) => {
    errorBox.hidden = false;
    errorBox.innerHTML = `${icon('alert', 15)} <span>${esc(message)}</span>`;
  };
  const hideError = () => {
    errorBox.hidden = true;
    errorBox.textContent = '';
  };
  let busy = false;
  const setBusy = (value) => {
    busy = value;
    submit.disabled = value;
    app.querySelectorAll('.auth-tab, .demo-account, #auth-switch').forEach((el) => { el.disabled = value; });
    submit.innerHTML = value
      ? `<span class="spinner spinner-light"></span><span>请稍候…</span>`
      : `<span>${mode === 'login' ? '登录' : '创建账号并登录'}</span> ${icon('arrowRight', 17)}`;
  };
  const setMode = (next) => {
    mode = next;
    tabs.forEach((tab) => {
      const active = tab.dataset.authTab === mode;
      tab.classList.toggle('active', active);
      tab.setAttribute('aria-selected', String(active));
    });
    nicknameField.hidden = mode !== 'register';
    document.getElementById('auth-title').textContent = mode === 'login' ? '欢迎回来' : '创建你的账号';
    document.getElementById('auth-sub').textContent = mode === 'login'
      ? '登录后继续你的厨房灵感。'
      : '注册后会自动登录，开始记录属于你的味道。';
    passwordInput.setAttribute('autocomplete', mode === 'login' ? 'current-password' : 'new-password');
    document.getElementById('auth-switch').textContent = mode === 'login' ? '立即注册' : '返回登录';
    hideError();
    setBusy(false);
  };

  tabs.forEach((tab) => tab.addEventListener('click', () => setMode(tab.dataset.authTab)));
  document.getElementById('auth-switch').addEventListener('click', () => {
    setMode(mode === 'login' ? 'register' : 'login');
  });
  app.querySelectorAll('.demo-account').forEach((button) => {
    button.addEventListener('click', () => {
      setMode('login');
      usernameInput.value = button.dataset.demoUsername;
      passwordInput.value = button.dataset.demoPassword;
      hideError();
      submit.focus();
      toast('演示账号已填入，点击登录即可进入', 'info');
    });
  });

  document.getElementById('auth-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    if (busy) return;
    hideError();
    const username = usernameInput.value.trim();
    const password = passwordInput.value;
    const nickname = nicknameInput.value.trim();
    if (!username) {
      showError('请输入用户名。');
      usernameInput.focus();
      return;
    }
    if (!password) {
      showError('请输入密码。');
      passwordInput.focus();
      return;
    }
    if (mode === 'register') {
      if (!/^[A-Za-z0-9_]{3,20}$/.test(username)) {
        showError('用户名需为 3-20 位字母、数字或下划线。');
        usernameInput.focus();
        return;
      }
      if (password.length < 6) {
        showError('密码长度至少为 6 位。');
        passwordInput.focus();
        return;
      }
      if (!nickname) {
        showError('请填写一个昵称。');
        nicknameInput.focus();
        return;
      }
    }
    setBusy(true);
    try {
      const result = mode === 'login'
        ? await api.login({ username, password })
        : await api.register({ username, password, nickname });
      state.user = result.user;
      try {
        state.health = await api.health();
      } catch (error) {
        state.health = null;
      }
      if (!location.hash || location.hash === '#' || location.hash === '#/' || location.hash.startsWith('#/login')) {
        history.replaceState(null, '', '#/dashboard');
      }
      mountShell();
      await renderRoute();
      toast(mode === 'login' ? `欢迎回来，${result.user.nickname}` : '注册成功，已自动登录', 'success');
    } catch (error) {
      setBusy(false);
      showError(error.message || '操作失败，请稍后重试');
    }
  });

  setMode('login');
  if (initialError) showError(initialError);
  usernameInput.focus();
}

/* ------------------------------------------------------------------ */
/* 已登录后的外壳                                                       */
/* ------------------------------------------------------------------ */

function mountShell() {
  const user = state.user;
  const navHtml = NAV_ITEMS
    .filter((item) => !item.admin || user.role === 'ADMIN')
    .map((item) => `
      <a class="nav-item" data-nav="${item.key}" href="${item.href}">
        ${icon(item.icon, 19)}<span>${item.label}</span>${item.admin ? '<em>ADMIN</em>' : ''}
      </a>`).join('');

  const health = state.health;
  const engineMock = health && health.mock === true;
  const engineTitle = health ? (engineMock ? '演示模式' : '在线写作') : '状态未知';
  const engineSub = health
    ? (engineMock ? '内置家常菜谱 · 无需联网' : (health.model || '在线模型'))
    : '请检查后端服务';

  document.getElementById('app').innerHTML = `
    <div class="app-shell">
      <aside class="sidebar" id="sidebar">
        <a class="sidebar-brand" href="#/dashboard" aria-label="拾味首页">
          <span class="brand-mark">味</span>
          <span class="brand-copy"><strong>拾味</strong><small>家常菜谱 · 一周餐单</small></span>
        </a>
        <nav class="sidebar-nav" aria-label="主导航">${navHtml}</nav>
        <div class="sidebar-note">
          <span class="sidebar-note-mark">${icon('leaf', 15)}</span>
          <p>好好吃饭，认真生活。</p>
          <small>一日三餐 · 四季烟火</small>
        </div>
        <div class="sidebar-bottom">
          <div class="pref-toggles sidebar-toggles">
            <button type="button" class="pref-toggle" id="theme-toggle" aria-label="切换主题"></button>
            <button type="button" class="pref-toggle" id="lang-toggle" aria-label="切换语言"></button>
          </div>
          <div class="engine-card ${engineMock ? 'is-mock' : 'is-live'}">
            <span class="engine-dot"></span>
            <div><strong>${esc(engineTitle)}</strong><small>${esc(engineSub)}</small></div>
          </div>
          <div class="user-card">
            <span class="avatar">${esc(initialOf(user))}</span>
            <div class="user-meta"><strong>${esc(user.nickname)}</strong><span>${roleLabel(user.role)}</span></div>
            <button type="button" class="icon-btn logout-btn" id="logout-btn" title="退出登录" aria-label="退出登录">${icon('logout', 18)}</button>
          </div>
        </div>
      </aside>
      <div class="sidebar-backdrop" id="sidebar-backdrop"></div>
      <div class="main-wrap">
        <header class="mobile-topbar">
          <button type="button" class="icon-btn" id="menu-btn" aria-label="打开导航">${icon('menu', 21)}</button>
          <span class="mobile-brand"><span class="brand-mark small">味</span> 拾味</span>
          <span class="avatar small">${esc(initialOf(user))}</span>
        </header>
        <main class="main"><div id="view" class="view" role="main"></div></main>
      </div>
    </div>`;

  viewEl = document.getElementById('view');
  renderToggles();
  document.getElementById('logout-btn').addEventListener('click', async (event) => {
    const button = event.currentTarget;
    if (button.disabled) return;
    button.disabled = true;
    try {
      await api.logout();
    } catch (error) {
      // 即使网络异常，也清除本地登录态
    }
    api.clearToken();
    state.user = null;
    state.health = null;
    history.replaceState(null, '', location.pathname);
    renderAuth();
    toast('已退出登录', 'info');
  });
  document.getElementById('menu-btn').addEventListener('click', () => {
    document.getElementById('sidebar').classList.add('open');
    document.getElementById('sidebar-backdrop').classList.add('show');
  });
  document.getElementById('sidebar-backdrop').addEventListener('click', closeSidebar);
  document.querySelectorAll('.nav-item').forEach((link) => {
    link.addEventListener('click', () => closeSidebar());
  });
}

function updateNav(active) {
  document.querySelectorAll('.nav-item').forEach((item) => {
    const on = item.dataset.nav === active;
    item.classList.toggle('active', on);
    if (on) {
      item.setAttribute('aria-current', 'page');
    } else {
      item.removeAttribute('aria-current');
    }
  });
}

/* ------------------------------------------------------------------ */
/* 路由与启动                                                           */
/* ------------------------------------------------------------------ */

function parseRoute() {
  const raw = location.hash.replace(/^#\/?/, '') || 'dashboard';
  const queryIndex = raw.indexOf('?');
  const path = queryIndex >= 0 ? raw.slice(0, queryIndex) : raw;
  const queryString = queryIndex >= 0 ? raw.slice(queryIndex + 1) : '';
  const parts = path.split('/').filter(Boolean).map((part) => {
    try {
      return decodeURIComponent(part);
    } catch (error) {
      return part;
    }
  });
  const query = {};
  new URLSearchParams(queryString).forEach((value, key) => { query[key] = value; });
  const top = parts[0] || 'dashboard';
  let active = top;
  if (top === 'recipes') active = 'recipes';
  else if (top === 'favorites') active = 'favorites';
  else if (top === 'users') active = 'community';
  else if (!['dashboard', 'generate', 'plans', 'pantry', 'history', 'prompt', 'eval', 'community'].includes(top)) active = '';
  return { parts, query, active, top };
}

function errorState(message) {
  return `
    <div class="page">
      <div class="error-state">
        <div class="error-emoji">🍳</div>
        <h3>页面加载出了点问题</h3>
        <p>${esc(message || '请稍后再试')}</p>
        <div class="empty-actions">
          <button type="button" class="btn btn-primary" id="error-retry">${icon('refresh', 15)} 重新加载</button>
          <a class="btn btn-ghost" href="#/dashboard">回到工作台</a>
        </div>
      </div>
    </div>`;
}

async function renderRoute() {
  if (!state.user || !viewEl) return;
  const route = parseRoute();
  const seq = ++routeSeq;
  closeSidebar();
  updateNav(route.active);
  window.scrollTo(0, 0);
  // 每个页面使用全新的 #view 元素，避免上一页绑定在容器上的事件监听器残留到下一页。
  const freshView = viewEl.cloneNode(false);
  viewEl.replaceWith(freshView);
  viewEl = freshView;
  const ctx = {
    state,
    isCurrent: () => seq === routeSeq,
    navigate: (hash) => {
      if (location.hash === hash) {
        renderRoute();
      } else {
        location.hash = hash;
      }
    },
    setTitle: (title) => {
      document.title = title ? `${title} · 拾味` : '拾味';
    },
  };
  viewEl.innerHTML = `<div class="page-loading"><span class="spinner"></span><p>正在准备…</p></div>`;
  document.title = '拾味';
  try {
    const top = route.top;
    if (top === 'dashboard') {
      await renderDashboard(viewEl, ctx);
    } else if (top === 'generate') {
      await renderGenerate(viewEl, ctx, route.query);
    } else if (top === 'recipes' && route.parts[1] === 'new') {
      await renderEditor(viewEl, ctx, null);
    } else if (top === 'recipes' && route.parts.length === 2) {
      await renderDetail(viewEl, ctx, route.parts[1]);
    } else if (top === 'recipes' && route.parts.length === 3 && route.parts[2] === 'edit') {
      await renderEditor(viewEl, ctx, route.parts[1]);
    } else if (top === 'recipes') {
      await renderRecipes(viewEl, ctx, route.query, { favorites: false });
    } else if (top === 'favorites') {
      await renderRecipes(viewEl, ctx, route.query, { favorites: true });
    } else if (top === 'community') {
      await renderCommunity(viewEl, ctx, route.query);
    } else if (top === 'users' && route.parts[1]) {
      await renderProfile(viewEl, ctx, route.parts[1]);
    } else if (top === 'plans' && route.parts.length >= 2) {
      await renderPlanDetail(viewEl, ctx, route.parts[1]);
    } else if (top === 'plans') {
      await renderPlans(viewEl, ctx);
    } else if (top === 'pantry') {
      await renderPantry(viewEl, ctx);
    } else if (top === 'history') {
      await renderHistory(viewEl, ctx, route.query);
    } else if (top === 'prompt') {
      await renderPrompt(viewEl, ctx);
    } else if (top === 'eval') {
      await renderEval(viewEl, ctx);
    } else {
      viewEl.innerHTML = `
        <div class="page">
          <div class="error-state">
            <div class="error-emoji">🧭</div>
            <h3>这里没有菜谱，只有迷路的小厨师</h3>
            <p>页面地址可能写错了，回到工作台重新出发吧。</p>
            <a class="btn btn-primary" href="#/dashboard">回到工作台</a>
          </div>
        </div>`;
    }
  } catch (error) {
    if (seq !== routeSeq) return;
    if (error && error.status === 401) return;
    viewEl.innerHTML = errorState(error && error.message ? error.message : '');
    document.title = '出错了 · 拾味';
    const retry = viewEl.querySelector('#error-retry');
    if (retry) retry.addEventListener('click', renderRoute);
  }
}

function handleUnauthorized() {
  if (!state.user) return;
  api.clearToken();
  state.user = null;
  state.health = null;
  history.replaceState(null, '', location.pathname);
  renderAuth('登录状态已失效，请重新登录。');
}

async function boot() {
  setUnauthorizedHandler(handleUnauthorized);
  window.addEventListener('hashchange', () => {
    if (state.user) renderRoute();
  });

  let initialError = '';
  if (api.hasToken()) {
    try {
      state.user = await api.me();
    } catch (error) {
      api.clearToken();
      state.user = null;
      if (error.status === 0) {
        initialError = '无法连接服务器，请确认后端服务已启动，然后刷新页面。';
      } else if (error.status !== 401) {
        initialError = error.message || '';
      }
    }
  }

  if (state.user) {
    try {
      state.health = await api.health();
    } catch (error) {
      state.health = null;
    }
    mountShell();
    if (!location.hash || location.hash === '#' || location.hash === '#/') {
      history.replaceState(null, '', '#/dashboard');
    }
    await renderRoute();
  } else {
    renderAuth(initialError);
  }
}

initPrefs();
initI18n();
boot();
