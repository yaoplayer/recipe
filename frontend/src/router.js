import { createRouter, createWebHashHistory } from 'vue-router';

import Dashboard from './views/Dashboard.vue';
import Generate from './views/Generate.vue';
import Recipes from './views/Recipes.vue';
import Detail from './views/Detail.vue';
import Editor from './views/Editor.vue';
import Plans from './views/Plans.vue';
import PlanDetail from './views/PlanDetail.vue';
import Pantry from './views/Pantry.vue';
import History from './views/History.vue';
import Prompt from './views/Prompt.vue';
import Eval from './views/Eval.vue';
import Community from './views/Community.vue';
import Profile from './views/Profile.vue';
import NotFound from './views/NotFound.vue';
import { store } from './lib/store.js';

const routes = [
  { path: '/', redirect: '/dashboard' },
  { path: '/dashboard', component: Dashboard, meta: { nav: 'dashboard' } },
  { path: '/generate', component: Generate, meta: { nav: 'generate' } },
  { path: '/recipes', component: Recipes, meta: { nav: 'recipes' } },
  { path: '/recipes/new', component: Editor, meta: { nav: 'recipes' } },
  { path: '/recipes/:id', component: Detail, meta: { nav: 'recipes' } },
  { path: '/recipes/:id/edit', component: Editor, meta: { nav: 'recipes' } },
  { path: '/favorites', component: Recipes, meta: { nav: 'favorites', favorites: true } },
  { path: '/community', component: Community, meta: { nav: 'community' } },
  { path: '/users/:id', component: Profile, meta: { nav: 'community' } },
  { path: '/plans', component: Plans, meta: { nav: 'plans' } },
  { path: '/plans/:id', component: PlanDetail, meta: { nav: 'plans' } },
  { path: '/pantry', component: Pantry, meta: { nav: 'pantry' } },
  { path: '/history', component: History, meta: { nav: 'history' } },
  { path: '/prompt', component: Prompt, meta: { nav: 'prompt', admin: true } },
  { path: '/eval', component: Eval, meta: { nav: 'eval', admin: true } },
  { path: '/:pathMatch(.*)*', component: NotFound, meta: { nav: '' } },
];

const router = createRouter({
  history: createWebHashHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 };
  },
});

/* 游客模式：可浏览菜谱库/详情、写与生成菜谱（不保存）、社区与冰箱推荐；
   受限页弹登录引导弹窗并留在当前页（即上一个合法页面）。 */
router.beforeEach((to) => {
  if (store.user) return true;
  const open = to.path === '/recipes'
    || (/^\/recipes\/\d+$/.test(to.path))
    || to.path === '/recipes/new'
    || (/^\/recipes\/\d+\/edit$/.test(to.path))
    || to.path === '/generate'
    || to.path === '/community'
    || to.path === '/pantry'
    || (/^\/users\/\d+$/.test(to.path))
    || to.name === 'NotFound';
  if (store.guest) {
    if (open) return true;
    // 受限页（工作台/收藏/餐单/历史等个人页）：弹窗说明，导航取消 → 留在原页面
    import('./lib/store.js').then((m) => m.requireLogin(
      '这一页是你的个人空间（收藏、餐单、生成记录等），登录后就能使用。',
      '个人页面需要登录',
    ));
    return false;
  }
  return true;
});

export default router;