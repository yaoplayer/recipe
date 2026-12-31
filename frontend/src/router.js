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

/* 游客模式：未登录只能浏览菜谱库与菜谱详情，其余页面引导回登录。 */
router.beforeEach((to) => {
  if (store.user) return true;
  const open = to.path === '/recipes'
    || (/^\/recipes\/\d+$/.test(to.path))
    || to.name === 'NotFound';
  if (store.guest) {
    if (open) return true;
    // 游客访问受限功能：礼貌地送回菜谱库并提示登录
    import('./lib/ui.js').then((m) => m.toast('该功能需要登录后使用，已回到菜谱库。', 'info'));
    return { path: '/recipes' };
  }
  return true;
});

export default router;