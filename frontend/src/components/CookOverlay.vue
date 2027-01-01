<script setup>
import { ref, computed, watch, onMounted, onUnmounted } from 'vue';
import Icon from './Icon.vue';
import { currentLang, translateValue } from '../lib/i18n.js';
import { toast, markCookDay } from '../lib/ui.js';

const props = defineProps({
  detail: { type: Object, required: true },
});
const emit = defineEmits(['close']);

const steps = computed(() => props.detail.steps || []);
const items = computed(() => props.detail.ingredients || []);
const PROGRESS_KEY = `shiwu_cook_${props.detail.id}`;
function readSavedProgress() {
  try {
    const raw = localStorage.getItem(PROGRESS_KEY);
    if (!raw) return null;
    const saved = JSON.parse(raw);
    if (!saved || !Number.isInteger(saved.idx) || saved.total !== steps.value.length) return null;
    if (saved.idx <= 0 || saved.idx >= steps.value.length) return null;
    return saved;
  } catch (e) {
    return null;
  }
}
const savedProgress = readSavedProgress();
const idx = ref(savedProgress ? savedProgress.idx : 0);
function saveProgress(stepIdx) {
  try {
    localStorage.setItem(PROGRESS_KEY, JSON.stringify({ idx: stepIdx, total: steps.value.length, at: Date.now() }));
  } catch (e) { /* ignore */ }
}
function clearProgress() {
  try { localStorage.removeItem(PROGRESS_KEY); } catch (e) { /* ignore */ }
}
const finished = ref(false);
const running = ref(false);
const checked = ref(new Set());
const remaining = ref([]);
let timer = null;

function initRemaining() {
  remaining.value = steps.value.map((step) => (step.durationMinutes ? step.durationMinutes * 60 : 0));
}
initRemaining();

const currentStep = computed(() => steps.value[idx.value] || {});
const duration = computed(() => (currentStep.value.durationMinutes ? currentStep.value.durationMinutes * 60 : 0));
const remain = computed(() => remaining.value[idx.value] ?? 0);
const started = computed(() => duration.value > 0 && remain.value > 0 && remain.value < duration.value);
const pct = computed(() => Math.round(((idx.value + 1) / Math.max(1, steps.value.length)) * 100));

function L(zh, en) {
  return currentLang() === 'en' ? en : zh;
}

function fmt(sec) {
  const safe = Math.max(0, sec);
  return `${String(Math.floor(safe / 60)).padStart(2, '0')}:${String(safe % 60).padStart(2, '0')}`;
}

function quantityText(value) {
  if (!Number.isFinite(value)) return '';
  const rounded = value >= 20 ? Math.round(value) : Math.round(value * 10) / 10;
  return String(rounded);
}

function ingredientText(amount, unit) {
  const u = unit ? translateValue(unit) : '';
  if (amount === null || amount === undefined || amount === '') return u || '适量';
  return `${quantityText(Number(amount))} ${u}`.trim();
}

function toggleIngredient(index) {
  const next = new Set(checked.value);
  if (next.has(index)) next.delete(index); else next.add(index);
  checked.value = next;
}

function stopTimer() {
  if (timer) {
    clearInterval(timer);
    timer = null;
  }
  running.value = false;
}

function toggleTimer() {
  if (running.value) {
    stopTimer();
    return;
  }
  if (remaining.value[idx.value] <= 0) remaining.value[idx.value] = duration.value;
  running.value = true;
  timer = setInterval(() => {
    remaining.value[idx.value] -= 1;
    if (remaining.value[idx.value] <= 0) {
      stopTimer();
      toast(L('时间到！', 'Time is up!'), 'success');
      speak(L('时间到，这一步完成啦。', 'Time is up.'));
    }
  }, 1000);
}

function resetTimer() {
  stopTimer();
  remaining.value[idx.value] = duration.value;
}

function go(delta) {
  const next = idx.value + delta;
  if (next < 0 || next >= steps.value.length) return;
  stopTimer();
  idx.value = next;
}

function finish() {
  stopTimer();
  finished.value = true;
  clearProgress();
  markCookDay();
}

function close() {
  stopTimer();
  emit('close');
}

function onKey(event) {
  if (event.key === 'Escape') close();
}

/* 语音播报（浏览器原生 SpeechSynthesis） */
const speechOn = ref((() => { try { return localStorage.getItem('shiwu_speech') !== 'off'; } catch (e) { return true; } })());
function toggleSpeech() {
  speechOn.value = !speechOn.value;
  try { localStorage.setItem('shiwu_speech', speechOn.value ? 'on' : 'off'); } catch (e) { /* ignore */ }
  if (!speechOn.value && window.speechSynthesis) window.speechSynthesis.cancel();
  else speakStep();
}
function speak(text) {
  if (!speechOn.value || !window.speechSynthesis) return;
  try {
    window.speechSynthesis.cancel();
    const u = new SpeechSynthesisUtterance(text);
    u.lang = 'zh-CN';
    u.rate = 1.05;
    u.pitch = 1;
    window.speechSynthesis.speak(u);
  } catch (e) { /* 静默 */ }
}
function speakStep() {
  const step = steps.value[idx.value];
  if (!step || !step.action) return;
  speak(`${L('第', 'Step')} ${idx.value + 1} ${L('步，', '')}${step.action}`);
}
watch(idx, (value) => {
  saveProgress(value);
  if (speechOn.value) setTimeout(speakStep, 350);
});

/* ===== 屏幕常亮（Wake Lock API）：烹饪时防止手机/平板自动熄屏 ===== */
const wakeLocked = ref(false);
let wakeLock = null;
async function requestWakeLock() {
  try {
    if (!('wakeLock' in navigator) || document.visibilityState !== 'visible') return;
    wakeLock = await navigator.wakeLock.request('screen');
    wakeLocked.value = true;
    wakeLock.addEventListener('release', () => { wakeLock = null; wakeLocked.value = false; });
  } catch (e) {
    wakeLocked.value = false;
  }
}
function releaseWakeLock() {
  try { if (wakeLock) wakeLock.release(); } catch (e) { /* ignore */ }
  wakeLock = null;
  wakeLocked.value = false;
}
function onVisibilityChange() {
  if (document.visibilityState === 'visible' && !finished.value) requestWakeLock();
}

onMounted(() => {
  document.body.classList.add('cook-open');
  document.addEventListener('keydown', onKey);
  document.addEventListener('visibilitychange', onVisibilityChange);
  requestWakeLock();
  if (savedProgress) {
    setTimeout(() => toast(`已回到上次的第 ${idx.value + 1} 步`, 'info'), 260);
  }
  if (speechOn.value) setTimeout(speakStep, 500);
});

onUnmounted(() => {
  stopTimer();
  releaseWakeLock();
  document.removeEventListener('visibilitychange', onVisibilityChange);
  if (window.speechSynthesis) window.speechSynthesis.cancel();
  document.body.classList.remove('cook-open');
  document.removeEventListener('keydown', onKey);
});
</script>

<template>
  <div class="cook-overlay" role="dialog" aria-modal="true" aria-label="烹饪模式">
    <div v-if="finished" class="cook-shell cook-done">
      <div class="cook-done-mark"><Icon name="check" :size="36" /></div>
      <span class="eyebrow">{{ L('烹饪完成', 'Finished') }}</span>
      <h2>{{ L('做好了，开饭吧！', 'All done — enjoy your meal!') }}</h2>
      <p>{{ detail.title }}</p>
      <button type="button" class="btn btn-primary btn-lg" @click="close">{{ L('关闭', 'Close') }}</button>
    </div>
    <div v-else class="cook-shell">
      <header class="cook-top">
        <button type="button" class="cook-close cook-speech" @click="toggleSpeech" :title="speechOn ? '关闭语音播报' : '开启语音播报'">
          <Icon :name="speechOn ? 'volume' : 'x'" :size="15" /> <span>{{ speechOn ? '语音开' : '语音关' }}</span>
        </button>
        <button type="button" class="cook-close" @click="close"><Icon name="x" :size="16" /> <span>退出</span></button>
        <div class="cook-progress">
          <span class="eyebrow">{{ L('烹饪模式', 'Cooking mode') }}</span>
          <strong>{{ idx + 1 }} / {{ steps.length }}</strong>
          <span v-if="wakeLocked" class="cook-wake" :title="L('屏幕保持常亮，不会自动熄屏', 'Screen stays awake')">
            <Icon name="sparkles" :size="12" /> {{ L('屏幕常亮', 'Screen on') }}
          </span>
        </div>
        <div class="cook-progress-track"><i :style="{ width: `${pct}%` }"></i></div>
      </header>
      <div class="cook-body">
        <aside class="cook-side">
          <span class="eyebrow">{{ L('备料清单', 'Prep list') }}</span>
          <h2>{{ detail.title }}</h2>
          <p class="cook-side-hint">{{ L('点击食材可勾选已备好', 'Tap ingredients as you prep them') }}</p>
          <ul class="cook-ingredients">
            <li v-for="(item, index) in items" :key="index">
              <button type="button" class="cook-ing" :class="{ 'is-checked': checked.has(index) }" @click="toggleIngredient(index)">
                <span class="cook-ing-tick"><Icon name="check" :size="12" /></span>
                <span class="cook-ing-name">{{ item.name }}</span>
                <em>{{ ingredientText(item.amount, item.unit) }}</em>
              </button>
            </li>
          </ul>
        </aside>
        <section class="cook-stage">
          <span class="cook-step-no">{{ L(`第 ${idx + 1} 步 / 共 ${steps.length} 步`, `Step ${idx + 1} of ${steps.length}`) }}</span>
          <p class="cook-action">{{ currentStep.action }}</p>
          <div v-if="currentStep.durationMinutes" class="cook-timer-box">
            <span class="cook-timer">{{ fmt(remain) }}</span>
            <div class="cook-timer-actions">
              <button type="button" class="btn btn-ghost" @click="toggleTimer">
                {{ running ? L('暂停', 'Pause') : (started ? L('继续计时', 'Resume') : L('开始计时', 'Start timer')) }}
              </button>
              <button type="button" class="btn btn-ghost" @click="resetTimer">{{ L('重置', 'Reset') }}</button>
            </div>
          </div>
          <div class="cook-nav">
            <button type="button" class="btn btn-ghost btn-lg" :disabled="idx === 0" @click="go(-1)">
              <Icon name="arrowLeft" :size="16" /> {{ L('上一步', 'Previous') }}
            </button>
            <button v-if="idx === steps.length - 1" type="button" class="btn btn-primary btn-lg" @click="finish">
              <Icon name="check" :size="17" /> {{ L('完成烹饪', 'Finish cooking') }}
            </button>
            <button v-else type="button" class="btn btn-primary btn-lg" @click="go(1)">
              {{ L('下一步', 'Next step') }} <Icon name="arrowRight" :size="17" />
            </button>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>
