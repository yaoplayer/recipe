<script setup>
import { ref, computed, watch, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Icon from '../components/Icon.vue';
import CookOverlay from '../components/CookOverlay.vue';
import { api } from '../lib/api.js';
import { store, requireLogin } from '../lib/store.js';
import { currentLang, langRef, translateValue } from '../lib/i18n.js';
import { setTitle, toast, confirmDialog, downloadBlob, formatDate, artEmoji, toneOf, difficultyClass } from '../lib/ui.js';

const route = useRoute();
const router = useRouter();

const loading = ref(true);
const error = ref('');
const errorStatus = ref(0);
const detail = ref(null);
const origin = ref(null);
const versions = ref(null);
const similar = ref([]);
const comments = ref([]);
const commentsLoading = ref(true);
const commentsError = ref('');

const servings = ref(1);
const likeBusy = ref(false);
const favBusy = ref(false);
const exporting = ref(false);
const deleting = ref(false);
const revisionInput = ref('');
const revisionError = ref('');
const revisionBusy = ref(false);
const commentInput = ref('');
const commentError = ref('');
const commentBusy = ref(false);
const cooking = ref(false);
/* 备料勾选进度：已备 x / y（与烹饪模式备料清单一致的勾选体验） */
const checkedIngredients = ref(new Set());
function toggleIngredient(index) {
  const next = new Set(checkedIngredients.value);
  if (next.has(index)) next.delete(index); else next.add(index);
  checkedIngredients.value = next;
}
const prepDone = computed(() => ingredients.value.length > 0 && checkedIngredients.value.size >= ingredients.value.length);

/* 继续上次烹饪：读取本菜谱保存的烹饪进度（第几步），关闭烹饪模式后刷新按钮文案 */
const cookTick = ref(0);
const cookResumable = computed(() => {
  void cookTick.value;
  const id = detail.value?.id;
  const total = detail.value?.steps?.length || 0;
  if (!id || total === 0) return 0;
  try {
    const raw = localStorage.getItem(`shiwu_cook_${id}`);
    if (!raw) return 0;
    const saved = JSON.parse(raw);
    if (!saved || !Number.isInteger(saved.idx) || saved.total !== total) return 0;
    return saved.idx > 0 && saved.idx < total ? saved.idx : 0;
  } catch (e) {
    return 0;
  }
});
const cookButtonLabel = computed(() => {
  const idx = cookResumable.value;
  return idx > 0 ? `继续烹饪 · 第 ${idx + 1} 步` : '开始烹饪';
});
function onCookClose() {
  cooking.value = false;
  cookTick.value += 1;
}

const baseServings = computed(() => detail.value?.servings || 1);
const steps = computed(() => detail.value?.steps || []);
const ingredients = computed(() => detail.value?.ingredients || []);
const tips = computed(() => detail.value?.tips || []);
const tags = computed(() => detail.value?.tags || []);
const allergens = computed(() => detail.value?.allergens || []);
const revisionIdeas = computed(() => ['少油少盐一点', '做成素食版', `份量改成 ${baseServings.value === 2 ? 3 : 2} 人份`, '换成不辣的做法']);
const tone = computed(() => (detail.value ? toneOf(detail.value) : 0));
const emoji = computed(() => (detail.value ? artEmoji(detail.value) : '🍽️'));
const sourceLabel = computed(() => {
  const source = detail.value?.source;
  if (source === 'AI') return { cls: 'source-ai', icon: 'chefHat', label: '智能生成' };
  if (source === 'SEED') return { cls: 'source-seed', icon: 'leaf', label: '家常示例' };
  return { cls: 'source-manual', icon: 'edit', label: '手写菜谱' };
});
const versionItems = computed(() => (versions.value && Array.isArray(versions.value.versions) ? versions.value.versions : []));

function quantityText(value) {
  if (!Number.isFinite(value)) return '';
  const rounded = value >= 20 ? Math.round(value) : Math.round(value * 10) / 10;
  return String(rounded);
}

function unitText(unit) {
  // 单位也走翻译：英文模式生成的菜谱（piece/clove…）在中文界面译回「个/瓣」
  return unit ? translateValue(unit) : '';
}

function ingredientText(amount, unit) {
  const u = unitText(unit);
  if (amount === null || amount === undefined || amount === '') return u || '适量';
  return `${quantityText(Number(amount))} ${u}`.trim();
}

function scaledAmount(item) {
  const amount = item.amount;
  if (amount === null || amount === undefined || amount === '') return unitText(item.unit) || '适量';
  return ingredientText(Number(amount) * (servings.value / baseServings.value), item.unit);
}

const macroStyle = computed(() => {
  const d = detail.value;
  if (!d) return {};
  const protein = Number(d.proteinPerServing || 0);
  const fat = Number(d.fatPerServing || 0);
  const carbs = Number(d.carbsPerServing || 0);
  const pCal = protein * 4;
  const fCal = fat * 9;
  const cCal = carbs * 4;
  const total = pCal + fCal + cCal;
  const pPct = total > 0 ? Math.round((pCal / total) * 100) : 0;
  const fPct = total > 0 ? Math.round((fCal / total) * 100) : 0;
  const cEnd = Math.min(100, pPct + fPct);
  const gradient = total > 0
    ? `conic-gradient(#4f8f70 0% ${pPct}%, #e2a04a ${pPct}% ${cEnd}%, #d97254 ${cEnd}% 100%)`
    : 'var(--line)';
  return { background: gradient };
});

const auditInfo = computed(() => {
  const audit = detail.value?.nutritionAudit;
  if (!audit || !audit.status) return null;
  const status = audit.status;
  const label = status === 'CONSISTENT' ? '数值自洽' : status === 'DEVIATION' ? '偏差待核' : '样本不足';
  const sub = status === 'CONSISTENT' ? '与本地食材成分表独立核算结果一致'
    : status === 'DEVIATION' ? '与独立核算偏差较大，建议核对用量'
      : '可折算用量的食材不足，未作偏差判断';
  return { status, label, sub, message: audit.message || '' };
});

function allergenName(item) {
  // 读响应式语言状态：切换语言时过敏原名称跟着切换（此前用非响应式 currentLang 会卡在旧语言）
  return langRef.value === 'en' ? item.nameEn : item.name;
}

function adjustServings(delta) {
  servings.value = Math.min(20, Math.max(1, servings.value + delta));
}

async function load(id) {
  loading.value = true;
  error.value = '';
  detail.value = null;
  if (!Number.isFinite(id) || id <= 0) {
    error.value = '链接中的菜谱编号不正确。';
    errorStatus.value = 400;
    loading.value = false;
    return;
  }
  setTitle('菜谱详情');
  try {
    const [d, o, v, s] = await Promise.all([
      api.getRecipe(id),
      api.getRecipeOrigin(id).catch(() => null),
      api.getRecipeVersions(id).catch(() => null),
      api.getSimilarRecipes(id, 4).catch(() => []),
    ]);
    detail.value = d;
    checkedIngredients.value = new Set();
    cookTick.value += 1;
    origin.value = o;
    versions.value = v;
    similar.value = Array.isArray(s) ? s : [];
    servings.value = d.servings || 1;
    setTitle(d.title);
    loadComments();
  } catch (e) {
    if (e.status === 404) {
      errorStatus.value = 404;
      error.value = '它可能已被作者删除，或者链接有误。';
      setTitle('菜谱不存在');
    } else {
      error.value = e.message || '请稍后再试';
      errorStatus.value = e.status || 0;
    }
  } finally {
    loading.value = false;
  }
}

async function loadComments() {
  commentsLoading.value = true;
  commentsError.value = '';
  try {
    comments.value = await api.listComments(detail.value.id);
  } catch (e) {
    commentsError.value = e.message || '请刷新重试';
  } finally {
    commentsLoading.value = false;
  }
}

async function toggleLike() {
  if (store.guest && !store.user) {
    requireLogin('登录后就能给喜欢的菜谱点赞，鼓励一下写菜谱的人。', '点赞需要登录');
    return;
  }
  if (likeBusy.value) return;
  likeBusy.value = true;
  try {
    const result = await api.toggleLike(detail.value.id);
    detail.value.liked = result.liked;
    detail.value.likeCount = result.likeCount;
    toast(result.liked ? '已点赞' : '已取消点赞', 'success');
  } catch (e) {
    toast(e.message || '点赞失败，请稍后再试', 'error');
  } finally {
    likeBusy.value = false;
  }
}

async function toggleFav() {
  if (store.guest && !store.user) {
    requireLogin('登录后就能把这道菜收进你的收藏，随时翻出来做。', '收藏需要登录');
    return;
  }
  if (favBusy.value) return;
  favBusy.value = true;
  try {
    const result = await api.toggleFavorite(detail.value.id);
    detail.value.favorited = result.favorited;
    detail.value.favoriteCount = result.favoriteCount;
    toast(result.favorited ? '已加入收藏' : '已取消收藏', 'success');
  } catch (e) {
    toast(e.message || '收藏操作失败', 'error');
  } finally {
    favBusy.value = false;
  }
}

async function exportRecipe() {
  if (exporting.value) return;
  exporting.value = true;
  try {
    const { blob, filename } = await api.exportRecipe(detail.value.id);
    downloadBlob(blob, filename);
    toast('Markdown 菜谱已开始下载', 'success');
  } catch (e) {
    toast(e.message || '导出失败', 'error');
  } finally {
    exporting.value = false;
  }
}

async function removeRecipe() {
  if (deleting.value) return;
  const ok = await confirmDialog({
    title: '删除这道菜谱？',
    message: `「${detail.value.title}」将被永久删除，相关的食材、步骤和收藏记录也会一并移除。`,
    confirmText: '确认删除',
    danger: true,
  });
  if (!ok) return;
  deleting.value = true;
  try {
    await api.deleteRecipe(detail.value.id);
    toast('菜谱已删除', 'success');
    router.push('/recipes');
  } catch (e) {
    deleting.value = false;
    toast(e.message || '删除失败', 'error');
  }
}

function pickRevision(text) {
  revisionInput.value = text;
  revisionError.value = '';
}

async function submitRevision() {
  if (revisionBusy.value) return;
  const instruction = revisionInput.value.trim();
  if (!instruction) {
    revisionError.value = '请先说说想怎么改这道菜。';
    return;
  }
  revisionError.value = '';
  revisionBusy.value = true;
  try {
    const outcome = await api.reviseRecipe(detail.value.id, {
      instruction,
      lang: currentLang() === 'en' ? 'en' : 'zh',
    });
    if (outcome && outcome.status === 'SUCCESS' && outcome.recipeId) {
      toast('已经改好啦，正在打开新菜谱', 'success');
      router.push(`/recipes/${outcome.recipeId}`);
    } else {
      revisionError.value = (outcome && outcome.errorMessage) || '这次改写没有成功，可以换个说法再试一次。';
      toast('这次改写没有成功', 'error');
    }
  } catch (e) {
    if (e.status !== 401) {
      revisionError.value = e.message || '改写失败，请稍后再试';
      toast(e.message || '改写失败', 'error');
    }
  } finally {
    revisionBusy.value = false;
  }
}

async function addComment() {
  if (store.guest && !store.user) {
    requireLogin('登录后就能和大家聊聊这道菜的做法与心得。', '评论需要登录');
    return;
  }
  if (commentBusy.value) return;
  const content = commentInput.value.trim();
  if (!content) {
    commentError.value = '请先写点评论内容。';
    return;
  }
  commentError.value = '';
  commentBusy.value = true;
  try {
    const created = await api.addComment(detail.value.id, { content });
    comments.value = [created, ...comments.value];
    detail.value.commentCount = (detail.value.commentCount ?? 0) + 1;
    commentInput.value = '';
    toast('评论已发布', 'success');
  } catch (e) {
    commentError.value = e.message || '发布失败，请稍后再试';
  } finally {
    commentBusy.value = false;
  }
}

async function removeComment(comment) {
  const ok = await confirmDialog({
    title: '删除这条评论？',
    message: '删除后无法恢复。',
    confirmText: '删除',
    danger: true,
  });
  if (!ok) return;
  try {
    await api.deleteComment(comment.id);
    comments.value = comments.value.filter((item) => item.id !== comment.id);
    detail.value.commentCount = Math.max(0, (detail.value.commentCount ?? 1) - 1);
    toast('评论已删除', 'success');
  } catch (e) {
    toast(e.message || '删除失败', 'error');
  }
}

function printPage() {
  window.print();
}

function initialOf(name) {
  return Array.from(name || '厨')[0] || '厨';
}

watch(() => route.params.id, (id) => load(Number(id)), { immediate: false });

onMounted(() => load(Number(route.params.id)));
</script>

<template>
  <div class="detail-page">
    <div v-if="loading" class="page-loading"><span class="spinner"></span><p>正在摆盘…</p></div>
    <div v-else-if="error" class="page">
      <div class="error-state">
        <div class="error-emoji">🍽️</div>
        <h3>{{ errorStatus === 404 ? '这道菜谱不见了' : '没有找到这道菜谱' }}</h3>
        <p>{{ error }}</p>
        <a class="btn btn-primary" href="#/recipes">回到菜谱库</a>
      </div>
    </div>
    <div v-else-if="detail" class="page">
      <div class="detail-topbar">
        <router-link class="back-link" to="/recipes"><Icon name="arrowLeft" :size="16" /> 返回菜谱库</router-link>
        <div class="detail-actions">
          <button v-if="steps.length" type="button" class="btn btn-primary" @click="cooking = true">
            <Icon name="chefHat" :size="17" /> {{ cookButtonLabel }}
          </button>
          <button type="button" class="btn btn-soft-fav btn-soft-like" :class="{ 'is-fav': detail.liked }"
                  :aria-pressed="detail.liked" title="点赞或取消点赞" :disabled="likeBusy" @click="toggleLike">
            <Icon name="thumbsUp" :size="17" /> <span>{{ detail.liked ? '已赞' : '点赞' }}</span> <em>{{ detail.likeCount ?? 0 }}</em>
          </button>
          <button type="button" class="btn btn-soft-fav" :class="{ 'is-fav': detail.favorited }"
                  :aria-pressed="detail.favorited" title="收藏或取消收藏" :disabled="favBusy" @click="toggleFav">
            <Icon name="heart" :size="17" /> <span>{{ detail.favorited ? '已收藏' : '收藏' }}</span> <em>{{ detail.favoriteCount }}</em>
          </button>
          <router-link v-if="detail.editable" class="btn btn-ghost" :to="`/recipes/${detail.id}/edit`">
            <Icon name="edit" :size="16" /> 编辑
          </router-link>
          <button type="button" class="btn btn-ghost" :disabled="exporting" @click="exportRecipe"><Icon name="download" :size="16" /> 导出</button>
          <button type="button" class="btn btn-ghost" @click="printPage"><Icon name="printer" :size="16" /> 打印</button>
          <button v-if="detail.editable" type="button" class="btn btn-ghost btn-danger-text" :disabled="deleting" @click="removeRecipe">
            <Icon name="trash" :size="16" /> 删除
          </button>
        </div>
      </div>

      <section class="detail-hero" :class="`tone-${tone}`">
        <div class="detail-hero-copy">
          <div class="detail-hero-kicker">
            <span class="source-badge" :class="sourceLabel.cls"><Icon :name="sourceLabel.icon" :size="12" /> {{ sourceLabel.label }}</span>
            <span class="hero-cuisine">{{ detail.cuisine || '家常菜' }}</span>
            <span class="hero-difficulty" :class="difficultyClass(detail.difficulty)">{{ detail.difficulty || '中等' }}</span>
          </div>
          <h1>{{ detail.title }}</h1>
          <p class="detail-summary">{{ detail.summary || '这道菜还没有写简介。' }}</p>
          <div class="detail-meta">
            <span class="meta-pill"><Icon name="clock" :size="15" /> 约 {{ detail.totalMinutes }} 分钟</span>
            <span class="meta-pill"><Icon name="users" :size="15" /> {{ detail.servings }} 人份</span>
            <span class="meta-pill"><Icon name="flame" :size="15" /> {{ detail.caloriesPerServing != null ? `${detail.caloriesPerServing} kcal / 份` : '热量待估算' }}</span>
            <span class="meta-pill ghost"><Icon name="eye" :size="15" /> {{ detail.viewCount }} 次浏览</span>
          </div>
          <div v-if="tags.length" class="detail-tag-row">
            <span v-for="tag in tags" :key="tag" class="tag"># {{ tag }}</span>
          </div>
          <div v-if="allergens.length" class="allergen-row" aria-label="过敏原提示">
            <span class="allergen-label">含：</span>
            <span v-for="item in allergens" :key="item.code" class="allergen-chip" :data-allergen="item.code">{{ allergenName(item) }}</span>
          </div>
        </div>
        <div class="detail-art" aria-hidden="true">
          <span class="detail-emoji">{{ emoji }}</span>
          <span class="detail-ring r1"></span>
          <span class="detail-ring r2"></span>
          <span class="detail-ring r3"></span>
        </div>
      </section>

      <div v-if="origin && origin.sourceRecipeId" class="origin-banner">
        <span class="origin-icon"><Icon name="notebook" :size="19" /></span>
        <div>
          <span>改写自 <router-link :to="`/recipes/${origin.sourceRecipeId}`">「{{ origin.sourceTitle }}」</router-link></span>
          <p>“{{ origin.instruction }}”</p>
        </div>
      </div>

      <div v-if="versionItems.length > 1" class="version-strip" aria-label="改写版本">
        <span class="version-strip-label"><Icon name="history" :size="15" /> 版本链 · 共 {{ versionItems.length }} 版</span>
        <div class="version-list">
          <template v-for="(ver, index) in versionItems" :key="ver.recipeId">
            <span v-if="index > 0" class="version-arrow" aria-hidden="true">→</span>
            <router-link class="version-chip" :class="{ 'is-current': ver.current }" :to="`/recipes/${ver.recipeId}`"
                         :title="ver.instruction || '最初的版本'">
              <span>v{{ index + 1 }}</span><strong>{{ ver.title }}</strong>
            </router-link>
          </template>
        </div>
      </div>

      <div class="detail-grid">
        <aside class="detail-side">
          <section class="panel ingredients-panel">
            <div class="panel-head">
              <div><span class="eyebrow">备料清单</span><h2>食材清单</h2></div>
              <div class="ingredient-tools">
                <span v-if="ingredients.length" class="prep-progress" :class="{ done: prepDone }" aria-live="polite">
                  <Icon name="check" :size="13" /> 已备 {{ checkedIngredients.size }} / {{ ingredients.length }}
                </span>
                <div class="serving-scaler" title="换算当前展示的食材用量，不会修改已保存的菜谱">
                  <button type="button" aria-label="减少一人份" :disabled="servings <= 1" @click="adjustServings(-1)"><Icon name="minus" :size="14" /></button>
                  <span><strong>{{ servings }}</strong> 人份</span>
                  <button type="button" aria-label="增加一人份" :disabled="servings >= 20" @click="adjustServings(1)"><Icon name="plus" :size="14" /></button>
                </div>
              </div>
            </div>
            <ul class="ingredient-list">
              <li v-for="(item, index) in ingredients" :key="index" class="ingredient-item">
                <label class="ingredient-check">
                  <input type="checkbox" :checked="checkedIngredients.has(index)" @change="toggleIngredient(index)">
                  <span class="checkmark"><Icon name="check" :size="12" /></span>
                  <span class="ing-text">
                    <span class="ing-name">{{ item.name }}</span>
                    <em class="ing-amount">{{ scaledAmount(item) }}</em>
                    <small v-if="item.note">{{ item.note }}</small>
                  </span>
                </label>
              </li>
            </ul>
            <p class="scale-hint">
              <Icon name="info" :size="13" />
              <template v-if="servings !== baseServings">当前按 {{ servings }} 人份换算显示，原始菜谱为 {{ baseServings }} 人份。</template>
              <template v-else>用 +/- 调整份数，可换算食材用量（仅影响当前显示）。</template>
            </p>
          </section>

          <section class="panel nutrition-panel">
            <div class="panel-head">
              <div><span class="eyebrow">营养参考</span><h2>营养估算</h2></div>
              <span class="soft-pill">每份</span>
            </div>
            <div class="nutrition-body">
              <div class="macro-donut" :style="macroStyle">
                <div class="macro-hole">
                  <strong>{{ detail.caloriesPerServing ?? '—' }}</strong>
                  <span>kcal</span>
                </div>
              </div>
              <div class="macro-list">
                <div class="macro-row"><span class="macro-dot protein"></span><span>蛋白质</span><strong>{{ detail.proteinPerServing != null ? `${detail.proteinPerServing} g` : '—' }}</strong></div>
                <div class="macro-row"><span class="macro-dot fat"></span><span>脂肪</span><strong>{{ detail.fatPerServing != null ? `${detail.fatPerServing} g` : '—' }}</strong></div>
                <div class="macro-row"><span class="macro-dot carb"></span><span>碳水化合物</span><strong>{{ detail.carbsPerServing != null ? `${detail.carbsPerServing} g` : '—' }}</strong></div>
              </div>
            </div>
            <p class="nutrition-note"><Icon name="info" :size="13" /> 热量与宏量营养素为模型估算值，仅供日常饮食参考，不作为医疗或营养处方依据。</p>
            <div v-if="auditInfo" class="audit-row" :class="`audit-${auditInfo.status.toLowerCase()}`">
              <span class="audit-badge"><Icon name="shield" :size="13" /> {{ auditInfo.label }}</span>
              <div class="audit-copy">
                <strong>{{ auditInfo.sub }}</strong>
                <p>{{ auditInfo.message }}</p>
              </div>
            </div>
          </section>
        </aside>

        <div class="detail-main">
          <section class="panel steps-panel">
            <div class="panel-head">
              <div><span class="eyebrow">做法</span><h2>烹饪步骤</h2></div>
              <span class="soft-pill">{{ steps.length }} 步 · 约 {{ detail.totalMinutes }} 分钟</span>
            </div>
            <ol class="step-list">
              <li v-for="step in steps" :key="step.stepNo" class="step-item">
                <span class="step-num">{{ String(step.stepNo).padStart(2, '0') }}</span>
                <div class="step-body">
                  <p>{{ step.action }}</p>
                  <span v-if="step.durationMinutes != null" class="step-time"><Icon name="clock" :size="13" /> 约 {{ step.durationMinutes }} 分钟</span>
                </div>
              </li>
            </ol>
          </section>

          <section v-if="tips.length" class="panel detail-tips">
            <h2><Icon name="lightbulb" :size="19" /> 厨房小贴士</h2>
            <ul><li v-for="(tip, index) in tips" :key="index">{{ tip }}</li></ul>
          </section>

          <section class="detail-info-strip">
            <div class="detail-info-item">
              <span>创建者</span>
              <strong><router-link class="author-link" :to="`/users/${detail.ownerId}`"><Icon name="chefHat" :size="13" /> {{ detail.ownerName || '匿名厨友' }}</router-link></strong>
            </div>
            <div class="detail-info-item"><span>收录时间</span><strong>{{ formatDate(detail.createdAt, false) }}</strong></div>
            <div class="detail-info-item"><span>菜谱来源</span><strong>{{ detail.source === 'AI' ? '智能生成' : detail.source === 'SEED' ? '家常示例菜谱' : '手写菜谱' }}</strong></div>
            <div v-if="detail.aiModel" class="detail-info-item"><span>使用模型</span><strong>{{ detail.aiModel }}</strong></div>
            <div class="detail-info-item"><span>最近更新</span><strong>{{ formatDate(detail.updatedAt, false) }}</strong></div>
          </section>

          <section class="panel revision-panel">
            <div class="revision-head">
              <div>
                <span class="eyebrow">想换个做法</span>
                <h2>让拾味改一改这道菜</h2>
                <p>说出想改的地方，会另存为一份新菜谱，原来的这道不会被改动。</p>
              </div>
              <span class="soft-pill"><Icon name="chefHat" :size="14" /> 在原菜谱基础上改写</span>
            </div>
            <div class="revision-quick">
              <button v-for="text in revisionIdeas" :key="text" type="button" class="idea-pill" @click="pickRevision(text)">{{ text }}</button>
            </div>
            <form class="revision-form" novalidate @submit.prevent="submitRevision">
              <div class="revision-input-wrap">
                <input v-model="revisionInput" class="input input-lg" type="text" maxlength="300"
                       placeholder="例如：少油一点、把牛肉换成鸡胸肉、做成素食版、份量改成 3 人份…" autocomplete="off"
                       @input="revisionError = ''">
                <button type="submit" class="btn btn-primary" :disabled="revisionBusy">
                  <template v-if="revisionBusy"><span class="spinner spinner-light"></span> <span>正在改写菜谱…</span></template>
                  <template v-else><Icon name="edit" :size="17" /> <span>改写菜谱</span></template>
                </button>
              </div>
              <p class="revision-hint"><Icon name="info" :size="14" /> 改写后仍会核对份数、饮食限制与时长热量；不满意可以再改一次。</p>
              <div v-if="revisionError" class="form-error"><Icon name="alert" :size="15" /> <span>{{ revisionError }}</span></div>
            </form>
          </section>

          <section class="panel comments-panel">
            <div class="panel-head">
              <div><span class="eyebrow">厨友交流</span><h2>评论</h2></div>
              <span class="soft-pill">{{ detail.commentCount ?? comments.length }} 条</span>
            </div>
            <div class="comment-list" aria-live="polite">
              <div v-if="commentsLoading" class="comment-empty">正在加载评论…</div>
              <div v-else-if="commentsError" class="comment-empty">评论加载失败：{{ commentsError }}</div>
              <div v-else-if="!comments.length" class="comment-empty">还没有评论，来说说第一句话吧。</div>
              <template v-else>
                <article v-for="comment in comments" :key="comment.id" class="comment-item">
                  <span class="comment-avatar" aria-hidden="true">{{ initialOf(comment.nickname) }}</span>
                  <div class="comment-body">
                    <div class="comment-head">
                      <router-link class="comment-author" :to="`/users/${comment.userId}`">{{ comment.nickname }}</router-link>
                      <span v-if="comment.userId === detail.ownerId" class="comment-tag">作者</span>
                      <span v-else-if="comment.role === 'ADMIN'" class="comment-tag">管理员</span>
                      <span class="comment-time">{{ comment.createdAt ? formatDate(comment.createdAt, true) : '' }}</span>
                      <button v-if="comment.canDelete" type="button" class="comment-delete" title="删除评论" @click="removeComment(comment)">
                        <Icon name="trash" :size="13" />
                      </button>
                    </div>
                    <p class="comment-content">{{ comment.content }}</p>
                  </div>
                </article>
              </template>
            </div>
            <form class="comment-form" novalidate @submit.prevent="addComment">
              <textarea v-model="commentInput" class="textarea" rows="2" maxlength="500"
                        placeholder="说点什么…比如做出来的味道、想改的地方（最多 500 字）" @input="commentError = ''"></textarea>
              <div class="comment-form-foot">
                <span v-if="commentError" class="form-error"><Icon name="alert" :size="14" /> {{ commentError }}</span>
                <button type="submit" class="btn btn-primary" :disabled="commentBusy">
                  <template v-if="commentBusy"><span class="spinner spinner-light"></span> <span>发布中…</span></template>
                  <template v-else><Icon name="message" :size="16" /> <span>发表评论</span></template>
                </button>
              </div>
            </form>
          </section>
        </div>
      </div>

      <section v-if="similar.length" class="similar-section" aria-label="相似菜谱推荐">
        <div class="section-head">
          <div><span class="eyebrow">还可以试试</span><h2>相似菜谱</h2></div>
        </div>
        <div class="similar-grid">
          <router-link v-for="item in similar" :key="item.id" class="similar-card" :to="`/recipes/${item.id}`">
            <div class="similar-top">
              <span>{{ item.cuisine || '家常菜' }} · {{ item.difficulty || '中等' }}</span>
              <em>{{ item.caloriesPerServing ?? '—' }} kcal</em>
            </div>
            <h3>{{ item.title }}</h3>
            <p>{{ item.summary || '' }}</p>
            <div class="similar-foot">
              <span><Icon name="clock" :size="13" /> {{ item.totalMinutes }} 分钟</span>
              <span v-if="item.sharedIngredients && item.sharedIngredients.length" class="similar-shared">
                同用 {{ item.sharedIngredients.slice(0, 3).join('、') }}
              </span>
            </div>
          </router-link>
        </div>
      </section>

      <Teleport to="body">
        <CookOverlay v-if="cooking" :detail="detail" @close="onCookClose" />
      </Teleport>
    </div>
  </div>
</template>
