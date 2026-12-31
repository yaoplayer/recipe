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

/* 游客模式：可浏览菜谱库/详情、体验 AI 生成、社区与冰箱推荐；个人数据页引导登录。 */
router.beforeEach((to) => {
  if (store.user) return true;
  const open = to.path === '/recipes'
    || (/^\/recipes\/\d+$/.test(to.path))
    || to.path === '/generate'
    || to.path === '/community'
    || to.path === '/pantry'
    || (/^\/users\/\d+$/.test(to.path))
    || to.name === 'NotFound';
  if (store.guest) {
    if (open) return true;
    // 游客访问个人数据页（工作台/收藏/餐单/历史等）：送回菜谱库并说明
    import('./lib/ui.js').then((m) => m.toast('个人专属页面需要登录后使用，先去逛逛菜谱库或试试 AI 写菜谱吧。', 'info'));
    return { path: '/recipes' };
  }
  return true;
});

export default router;