<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue';
import Icon from '../components/Icon.vue';
import RecipeCard from '../components/RecipeCard.vue';
import { api } from '../lib/api.js';
import { store } from '../lib/store.js';
import { setTitle, greeting, todayText, formatDate, formatLatency, artEmoji, toast, cookStreak, markCookDay } from '../lib/ui.js';
import { langRef, translateValue } from '../lib/i18n.js';

const welcomeHeading = computed(() => {
  const g = translateValue(greeting());
  const name = translateValue(store.user?.nickname || '');
  return g + (langRef.value === 'en' ? ', ' : '，') + name;
});

/* 连续下厨打卡：今天做过饭（生成/烹饪）就点亮 */
const streakInfo = ref(cookStreak());
function refreshStreak() {
  streakInfo.value = cookStreak();
}
function checkinToday() {
  if (streakInfo.value.todayDone) return;
  markCookDay();
  refreshStreak();
  toast('今日打卡成功，连续下厨又多一天！', 'success');
}

const QUICK_IDEAS = ['番茄牛腩', '减脂晚餐', '10 分钟快手菜', '早餐三明治'];

const loading = ref(true);
const error = ref('');
const data = ref(null);
const history = ref({ items: [], total: 0 });

const weeklyTotal = computed(() => (data.value?.generationTrend || []).reduce((sum, item) => sum + item.total, 0));
const maxTrend = computed(() => Math.max(1, ...(data.value?.generationTrend || []).map((item) => item.total)));
const maxCuisine = computed(() => Math.max(1, ...(data.value?.cuisineDistribution || []).map((item) => item.count)));

/* 今天吃什么：本地随机抽一道 */
const picking = ref(false);
const pickResult = ref(null);
let pickPool = null;
let pickSlot = null;
async function pickLunch() {
  try {
    if (!pickPool) {
      const res = await api.listRecipes({ page: 1, size: 100 });
      pickPool = res.items || [];
    }
    if (!pickPool.length) return;
    picking.value = true;
    const metaOf = (it) => [it.cuisine, it.difficulty, it.totalMinutes ? `${it.totalMinutes} 分钟` : ''].filter(Boolean).join(' · ') || '家常美味';
    // 老虎机式滚动：快速轮换菜名后停下
    if (pickSlot) clearInterval(pickSlot);
    let ticks = 0;
    pickSlot = setInterval(() => {
      const item = pickPool[Math.floor(Math.random() * pickPool.length)];
      pickResult.value = { id: item.id, title: item.title, emoji: artEmoji(item), meta: metaOf(item) };
      ticks += 1;
      if (ticks >= 9) {
        clearInterval(pickSlot);
        pickSlot = null;
        picking.value = false;
      }
    }, 140);
  } catch (e) { /* 静默失败，不打断工作台 */ }
}

function trendLabel(date) {
  return `${Number(String(date).slice(5, 7))}/${Number(String(date).slice(8, 10))}`;
}

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const [overview, records] = await Promise.all([
      api.overview(),
      api.listGenerations({ page: 1, size: 4 }).catch(() => ({ items: [], total: 0 })),
    ]);
    data.value = overview;
    history.value = records;
  } catch (e) {
    error.value = e.message || '请稍后再试';
  } finally {
    loading.value = false;
  }
}

/* 一周饮食周报 */
const weekly = ref(null);
const reportBusy = ref(false);async function loadWeekly() {
  try { weekly.value = await api.weeklyReport(); } catch (e) { weekly.value = null; }
}
async function genReport() {
  reportBusy.value = true;
  try {
    const text = await api.generateWeeklyReport();
    if (weekly.value) weekly.value.report = text;
    toast('周报已生成', 'success');
  } catch (e) {
    toast(e.message || '周报生成失败', 'error');
  } finally {
    reportBusy.value = false;
  }
}

/* 今日推荐轮播：横向定时切换，一组四道菜；右侧"换一换"重新抽一批 */
const carouselPages = ref([]);
const carouselIdx = ref(0);
const carouselTimer = ref(0);
const carouselHover = ref(false);
const CAROUSEL_LINES = [
  '今晚吃点什么好？',
  '家常滋味，慢慢挑。',
  '热乎的，都值得认真对待。',
  '下饭的灵感，一次四道。',
  '换换口味，厨房不重样。',
];

function shuffleArr(arr) {
  const a = [...arr];
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}

async function loadCarousel() {
  try {
    const res = await api.listRecipes({ page: 1, size: 48, sort: 'popular' });
    const items = (res.items || []).filter((it) => it && it.title);
    if (!items.length) { carouselPages.value = []; return; }
    const pool = shuffleArr(items).slice(0, 16);
    const pages = [];
    for (let i = 0; i < pool.length; i += 4) pages.push(pool.slice(i, i + 4));
    carouselPages.value = pages;
    carouselIdx.value = 0;
    startCarousel();
  } catch (e) { /* 轮播加载失败不影响工作台其他区块 */ }
}

function startCarousel() {
  stopCarousel();
  carouselTimer.value = setInterval(() => {
    if (!carouselHover.value && carouselPages.value.length > 1) {
      carouselIdx.value = (carouselIdx.value + 1) % carouselPages.value.length;
    }
  }, 5000);
}

function stopCarousel() {
  if (carouselTimer.value) { clearInterval(carouselTimer.value); carouselTimer.value = 0; }
}

function carouselGo(d) {
  const n = carouselPages.value.length;
  if (!n) return;
  carouselIdx.value = (carouselIdx.value + d + n) % n;
}

function carouselMeta(it) {
  const parts = [it.cuisine || '家常', it.difficulty, it.totalMinutes ? `约 ${it.totalMinutes} 分钟` : ''];
  return parts.filter(Boolean);
}

const shuffleBusy = ref(false);
let lastShuffleAt = 0;

function shuffleCarousel() {
  // 连点节流：防止高并发重复拉取
  const now = Date.now();
  if (shuffleBusy.value || now - lastShuffleAt < 1500) {
    if (now - lastShuffleAt > 800) toast('点太快啦，推荐正在换～', 'info');
    return;
  }
  lastShuffleAt = now;
  shuffleBusy.value = true;
  const started = Date.now();
  loadCarousel().finally(() => {
    // 至少转满一圈（0.7s），让"转起来"的反馈可见
    const wait = Math.max(0, 700 - (Date.now() - started));
    setTimeout(() => { shuffleBusy.value = false; }, wait);
  });
  toast('换了一批推荐，慢慢挑～', 'success');
}

onMounted(() => {
  setTitle('工作台');
  refreshStreak();
  // 游客瞬态：守卫很快会带去菜谱库，这里不再发起需要登录的请求。
  if (store.guest && !store.user) return;
  load();
  loadWeekly();
  loadCarousel();
});

onBeforeUnmount(() => {
  stopCarousel();
});
</script>

<template>
  <div class="page dashboard-page">
    <div v-if="loading" class="page-loading"><span class="spinner"></span><p>正在整理你的厨房…</p></div>
    <div v-else-if="error" class="error-state">
      <div class="error-emoji">🍳</div>
      <h3>页面加载出了点问题</h3>
      <p>{{ error }}</p>
      <div class="empty-actions">
        <button type="button" class="btn btn-primary" @click="load"><Icon name="refresh" :size="15" /> 重新加载</button>
        <a class="btn btn-ghost" href="#/dashboard">回到工作台</a>
      </div>
    </div>
    <template v-else-if="data">
      <header class="page-head">
        <div>
          <span class="eyebrow">{{ todayText() }}</span>
          <h1>{{ welcomeHeading }}</h1>
          <p class="page-sub">今天想吃什么？把想法告诉拾味，很快就有一份可以照着做的菜谱。</p>
          <div class="streak-row">
            <span class="streak-badge" :class="{ on: streakInfo.todayDone }">
              <Icon name="flame" :size="15" /> 连续下厨 {{ streakInfo.streak }} 天
            </span>
            <button v-if="!streakInfo.todayDone" type="button" class="streak-checkin" @click="checkinToday">
              <Icon name="check" :size="13" /> 今日打卡
            </button>
            <span v-else class="streak-done"><Icon name="check" :size="13" /> 今日已打卡</span>
          </div>
        </div>
        <div class="page-actions">
          <a class="btn btn-ghost" href="#/plans"><Icon name="calendar" :size="16" /> 一周餐单</a>
          <a class="btn btn-ghost" href="#/recipes/new"><Icon name="edit" :size="16" /> 手写菜谱</a>
          <a class="btn btn-primary" href="#/generate"><Icon name="chefHat" :size="16" /> 写一道新菜</a>
        </div>
      </header>

      <section class="hero-banner">
        <div class="hero-copy">
          <span class="eyebrow light">一日三餐 · 四季烟火</span>
          <h2>把灵感，<br>变成一桌好菜。</h2>
          <p>说说你想吃的菜、手边有哪些食材、有什么忌口。拾味会写下一份用料清楚、步骤完整的家常菜谱。</p>
          <div class="hero-actions">
            <a class="btn btn-light" href="#/generate"><Icon name="chefHat" :size="16" /> 写一道想吃的菜</a>
            <div class="hero-ideas">
              <a v-for="idea in QUICK_IDEAS" :key="idea" class="idea-chip" :href="`#/generate?idea=${encodeURIComponent(idea)}`">{{ idea }}</a>
            </div>
          </div>
        </div>
        <div class="hero-art" aria-hidden="true">
          <span class="hero-ring ring-1"></span>
          <span class="hero-ring ring-2"></span>
          <span class="hero-ring ring-3"></span>
          <span class="hero-plate"><span class="hero-dish">🍲</span></span>
          <span class="hero-float float-1">🍅</span>
          <span class="hero-float float-2">🌿</span>
          <span class="hero-float float-3">🥢</span>
        </div>
      </section>

      <section class="carousel-row" aria-label="今日推荐">
        <div class="hero-carousel" @mouseenter="carouselHover = true" @mouseleave="carouselHover = false">
          <div class="carousel-stage">
            <Transition name="carousel-fade" mode="out-in">
              <div v-if="carouselPages.length" :key="carouselIdx" class="carousel-slide">
                <a v-for="it in carouselPages[carouselIdx]" :key="it.id" class="carousel-item"
                   :href="`#/recipes/${it.id}`">
                  <span class="ci-emoji" aria-hidden="true">{{ artEmoji(it) }}</span>
                  <strong class="ci-title">{{ it.title }}</strong>
                  <span class="ci-meta"><span v-for="(seg, si) in carouselMeta(it)" :key="si" class="ci-seg">{{ seg }}</span></span>
                </a>
              </div>
              <div v-else :key="'empty'" class="carousel-slide carousel-empty">
                <span>菜谱库还在筹备中，先去写一道吧 🍳</span>
              </div>
            </Transition>
          </div>
          <div class="carousel-bar">
            <span class="carousel-line">{{ CAROUSEL_LINES[carouselIdx % CAROUSEL_LINES.length] }}</span>
            <div class="carousel-dots">
              <button v-for="(p, i) in carouselPages" :key="i" type="button" class="carousel-dot"
                      :class="{ on: i === carouselIdx }" :aria-label="`第 ${i + 1} 组推荐`" @click="carouselIdx = i" />
            </div>
            <div class="carousel-arrows">
              <button type="button" class="carousel-arrow" aria-label="上一组" @click="carouselGo(-1)">
                <Icon name="arrowLeft" :size="15" />
              </button>
              <button type="button" class="carousel-arrow" aria-label="下一组" @click="carouselGo(1)">
                <Icon name="arrowRight" :size="15" />
              </button>
            </div>
          </div>
        </div>
        <button type="button" class="shuffle-btn" :disabled="shuffleBusy" title="换一批推荐" @click="shuffleCarousel">
          <span class="shuffle-icon"><Icon name="refresh" :size="17" /></span>
          <span class="shuffle-text">换一换</span>
        </button>
      </section>

      <section class="stat-grid" aria-label="数据概览">
        <article class="stat-card picker-card" :class="{ picking }">
          <span class="stat-icon"><Icon name="chefHat" :size="22" /></span>
          <div class="stat-main">
            <span class="stat-label">今天吃什么？</span>
              <a v-if="pickResult" :key="pickResult.id" class="picker-result" :href="`#/recipes/${pickResult.id}`">
                <span class="picker-emoji" aria-hidden="true">{{ pickResult.emoji }}</span>
                <strong>{{ pickResult.title }}</strong>
                <small>{{ pickResult.meta }}</small>
              </a>
              <span v-else class="picker-hint">让拾味替你拿个主意</span>
          </div>
          <button type="button" class="btn picker-btn" :disabled="picking" @click="pickLunch">
            <Icon name="refresh" :size="15" /> <span>{{ picking ? '翻一翻…' : (pickResult ? '换一道' : '抽一道') }}</span>
          </button>
          <span class="stat-ghost" aria-hidden="true">食</span>
        </article>
        <article class="stat-card stat-book">
          <span class="stat-icon"><Icon name="book" :size="22" /></span>
          <div class="stat-main">
            <span class="stat-label">菜谱总数</span>
            <strong class="stat-value">{{ data.recipeTotal }}</strong>
            <span class="stat-note">道可探索的美味{{ data.userTotal ? ` · 共 ${data.userTotal} 位用户` : '' }}</span>
          </div>
          <span class="stat-ghost" aria-hidden="true">01</span>
        </article>
        <article class="stat-card stat-heart">
          <span class="stat-icon"><Icon name="heart" :size="22" /></span>
          <div class="stat-main">
            <span class="stat-label">我的收藏</span>
            <strong class="stat-value">{{ data.favoriteTotal }}</strong>
            <span class="stat-note">份私藏的厨房灵感</span>
          </div>
          <span class="stat-ghost" aria-hidden="true">02</span>
        </article>
        <article class="stat-card stat-spark">
          <span class="stat-icon"><Icon name="sparkles" :size="22" /></span>
          <div class="stat-main">
            <span class="stat-label">写菜谱次数</span>
            <strong class="stat-value">{{ data.generationTotal }}</strong>
            <span class="stat-note">顺利写成 {{ data.generationSuccess }} 次 · 没写成 {{ data.generationFailed }} 次</span>
          </div>
          <span class="stat-ghost" aria-hidden="true">03</span>
        </article>
        <article class="stat-card stat-shield">
          <span class="stat-icon"><Icon name="shield" :size="22" /></span>
          <div class="stat-main">
            <span class="stat-label">写成的比例</span>
            <strong class="stat-value">
              {{ data.generationTotal ? data.successRate.toFixed(1) : '—' }}<small v-if="data.generationTotal">%</small>
            </strong>
            <span class="stat-note">通过核对才算写成 · 平均 {{ formatLatency(data.avgLatencyMs) }}</span>
          </div>
          <span class="stat-ghost" aria-hidden="true">04</span>
        </article>
      </section>

      <section class="dash-grid">
        <div class="panel recent-panel">
          <div class="panel-head">
            <div><span class="eyebrow">厨房近况</span><h2>最近上新</h2></div>
            <a class="text-link" href="#/recipes">浏览全部 <Icon name="arrowRight" :size="14" /></a>
          </div>
          <div v-if="data.recentRecipes.length" class="recipe-grid recipe-grid-2">
            <RecipeCard v-for="recipe in data.recentRecipes" :key="recipe.id" :recipe="recipe" @changed="load" />
          </div>
          <div v-else class="empty-state">
            <div class="empty-emoji" aria-hidden="true">🍳</div>
            <h3>还没有菜谱</h3>
            <p>生成第一道菜，或者手动录入一份家传菜谱。</p>
            <div class="empty-actions"><a class="btn btn-primary" href="#/generate">开始生成</a></div>
          </div>
        </div>
        <div class="dash-side">
          <div class="panel trend-panel">
            <div class="panel-head">
              <div><span class="eyebrow">这一周</span><h2>写菜谱的趋势</h2></div>
              <span class="soft-pill">本周 {{ weeklyTotal }} 次</span>
            </div>
            <div class="trend-chart" role="img" aria-label="近 7 天生成次数柱状图">
              <div v-for="item in data.generationTrend" :key="item.date" class="trend-col"
                   :title="`${item.date}：生成 ${item.total} 次，成功 ${item.success} 次`">
                <span class="trend-count">{{ item.total }}</span>
                <div class="trend-bar-wrap">
                  <div class="trend-bar" :style="{ height: item.total === 0 ? '0%' : `${Math.max(8, Math.round(item.total / maxTrend * 100))}%` }">
                    <span class="trend-success" :style="{ height: item.total === 0 ? '0%' : `${Math.round(item.success / item.total * 100)}%` }"></span>
                  </div>
                </div>
                <span class="trend-label">{{ trendLabel(item.date) }}</span>
              </div>
            </div>
            <div class="chart-legend"><span><i class="legend-dot total"></i>生成次数</span><span><i class="legend-dot success"></i>成功</span></div>
          </div>
          <div class="panel cuisine-panel">
            <div class="panel-head">
              <div><span class="eyebrow">家里的口味</span><h2>菜系风味</h2></div>
              <a class="text-link" href="#/recipes">去逛逛 <Icon name="arrowRight" :size="14" /></a>
            </div>
            <div class="cuisine-list">
              <template v-if="data.cuisineDistribution.length">
                <div v-for="item in data.cuisineDistribution" :key="item.name" class="cuisine-row">
                  <span class="cuisine-name">{{ item.name }}</span>
                  <span class="cuisine-track"><span class="cuisine-fill" :style="{ width: `${Math.max(6, Math.round(item.count / maxCuisine * 100))}%` }"></span></span>
                  <span class="cuisine-count">{{ item.count }}</span>
                </div>
              </template>
              <p v-else class="muted">还没有菜谱分类数据。</p>
            </div>
          </div>
        </div>
      </section>

      <section class="panel history-panel">
        <div class="panel-head">
          <div><span class="eyebrow">最近记录</span><h2>最近的记录</h2></div>
          <a class="text-link" href="#/history">全部记录 <Icon name="arrowRight" :size="14" /></a>
        </div>
        <ul v-if="history.items.length" class="history-mini-list">
          <li v-for="record in history.items" :key="record.id" class="history-mini">
            <span class="status-dot" :class="record.status === 'SUCCESS' ? 'ok' : 'fail'"></span>
            <div class="history-mini-main">
              <strong>{{ (record.request && record.request.idea) || '未命名生成任务' }}</strong>
              <span>{{ formatDate(record.createdAt) }} · {{ record.provider === 'mock' ? '演示模式' : '在线模型' }}</span>
            </div>
            <a v-if="record.recipeId" class="history-mini-link" :href="`#/recipes/${record.recipeId}`">查看菜谱 <Icon name="arrowRight" :size="13" /></a>
          </li>
        </ul>
        <ul v-else class="history-mini-list"><li class="history-mini-empty">还没有记录，去「写菜谱」写下第一道吧。</li></ul>
      </section>
    </template>
  </div>
</template>
