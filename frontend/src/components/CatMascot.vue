<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue';
import { toast } from '../lib/ui.js';

const props = defineProps({
  covering: { type: Boolean, default: false },
  small: { type: Boolean, default: false },
  words: { type: Array, default: null },
});

/* 眼睛跟随鼠标 */
const pupil = ref({ x: 0, y: 0 });
const catRef = ref(null);
const excited = ref(false);
const blink = ref(false);
const meowText = ref('');
let meowTimer = 0;
let blinkTimer = 0;
let exciteTimer = 0;
let idleTalkTimer = 0;
let audioCtx = null;

function onMove(e) {
  const el = catRef.value;
  if (!el) return;
  const r = el.getBoundingClientRect();
  const cx = r.left + r.width / 2;
  const cy = r.top + r.height * 0.4;
  const dx = e.clientX - cx;
  const dy = e.clientY - cy;
  const dist = Math.hypot(dx, dy) || 1;
  const max = 4.2;
  pupil.value = { x: (dx / dist) * max, y: (dy / dist) * max };
}

let meowBuffer = null;
function loadMeow() {
  try {
    audioCtx = audioCtx || new (window.AudioContext || window.webkitAudioContext)();
    if (audioCtx.state === 'suspended') audioCtx.resume();
    fetch('/sounds/meow-1.ogg')
      .then((r) => r.arrayBuffer())
      .then((buf) => audioCtx.decodeAudioData(buf))
      .then((decoded) => { meowBuffer = decoded; })
      .catch(() => { meowBuffer = null; });
  } catch (e) { meowBuffer = null; }
}
function synthMeow() {
  try {
    audioCtx = audioCtx || new (window.AudioContext || window.webkitAudioContext)();
    if (audioCtx.state === 'suspended') audioCtx.resume();
    const t0 = audioCtx.currentTime;
    const out = audioCtx.createGain();
    out.gain.value = 0.16;
    const lp = audioCtx.createBiquadFilter();
    lp.type = 'lowpass';
    lp.frequency.value = 1500;
    out.connect(lp).connect(audioCtx.destination);
    [0, 5].forEach((semi) => {
      const o = audioCtx.createOscillator();
      const g = audioCtx.createGain();
      o.type = 'triangle';
      const base = 620 * Math.pow(2, semi / 12);
      o.frequency.setValueAtTime(base * 0.82, t0);
      o.frequency.exponentialRampToValueAtTime(base * 1.35, t0 + 0.09);
      o.frequency.exponentialRampToValueAtTime(base * 0.66, t0 + 0.34);
      g.gain.setValueAtTime(0.0001, t0);
      g.gain.exponentialRampToValueAtTime(0.5, t0 + 0.05);
      g.gain.setValueAtTime(0.4, t0 + 0.18);
      g.gain.exponentialRampToValueAtTime(0.0001, t0 + 0.4);
      o.connect(g).connect(out);
      o.start(t0);
      o.stop(t0 + 0.42);
    });
  } catch (e) { /* 静默 */ }
}
function meow() {
  try {
    audioCtx = audioCtx || new (window.AudioContext || window.webkitAudioContext)();
    if (audioCtx.state === 'suspended') audioCtx.resume();
    if (meowBuffer) {
      const src = audioCtx.createBufferSource();
      src.buffer = meowBuffer;
      src.playbackRate.value = 0.9 + Math.random() * 0.25;
      const g = audioCtx.createGain();
      g.gain.value = 0.6;
      src.connect(g).connect(audioCtx.destination);
      src.start();
    } else {
      synthMeow();
    }
  } catch (e) { /* 静默 */ }
}
const wordQueue = [];
let showing = false;
let lastMeowAt = 0;
let lastClickAt = 0;
let fastTipAt = 0;

/** 抽一句话，避免与队列尾或当前正在显示的句子重复。 */
function pickWord(pool) {
  if (!pool || !pool.length) return null;
  const last = wordQueue.length ? wordQueue[wordQueue.length - 1] : meowText.value;
  for (let i = 0; i < 6; i++) {
    const w = pool[Math.floor(Math.random() * pool.length)];
    if (w !== last) return w;
  }
  return pool[Math.floor(Math.random() * pool.length)];
}

function onCatClick() {
  const now = Date.now();
  const gap = now - lastClickAt;
  lastClickAt = now;
  // 连点过快：提示并忽略这次点击，防止刷屏与高并发
  if (gap < 700) {
    if (now - fastTipAt > 2000) {
      fastTipAt = now;
      toast('点太快啦，让小猫一条条说完～', 'info');
    }
    return;
  }
  // 每次点击都排进队列，气泡会一条条缓缓冒出（队列上限 6 条防刷屏）
  const pool = (props.words && props.words.length) ? props.words : ['喵~', '喵呜！', '喵？', '喵喵~'];
  if (wordQueue.length >= 6) {
    if (now - fastTipAt > 2000) {
      fastTipAt = now;
      toast('排队的冷知识有点多，等我慢慢说完～', 'info');
    }
    return;
  }
  if (idleAction.value) {
    cancelIdleAction();
    scheduleIdleAction(9000 + Math.random() * 5000);
  }
  const w = pickWord(pool);
  if (w) wordQueue.push(w);
  // 喵叫与兴奋动画做轻节流：300ms 内只触发一次，避免音效重叠
  if (now - lastMeowAt > 300) {
    lastMeowAt = now;
    excited.value = true;
    meow();
    clearTimeout(exciteTimer);
    exciteTimer = setTimeout(() => { excited.value = false; }, 900);
  }
  pumpQueue();
}

/** 逐条显示队列里的话：当前一条冒出→停留→散去后，再冒下一条。 */
function pumpQueue() {
  if (showing) return;
  const next = wordQueue.shift();
  if (!next) return;
  showing = true;
  const dur = (props.words && props.words.length) ? 4300 : 1100;
  meowText.value = next;
  clearTimeout(meowTimer);
  meowTimer = setTimeout(() => {
    meowText.value = '';
    // 等淡出动画走完再放下一条，视觉上"一个个冒出来"
    setTimeout(() => {
      showing = false;
      pumpQueue();
    }, 150);
  }, dur);
}

/** 没人撸猫时，小猫也会自己冒一句冷知识（右上角泡泡，缓缓冒出并停留 3 秒）。 */
function scheduleIdleTalk() {
  idleTalkTimer = setTimeout(() => {
    if (!showing && !meowText.value && props.words && props.words.length) {
      if (wordQueue.length < 2) {
        const w = pickWord(props.words);
        if (w) wordQueue.push(w);
      }
      pumpQueue();
    }
    scheduleIdleTalk();
  }, 12000 + Math.random() * 6000);
}

/* ===== 待机小动作（idle antics）：伸懒腰打哈欠 / 睡觉 / 散步 / 扒拉小飞虫 / 吃小鱼干 / 冒爱心 ===== */
const idleAction = ref('');
let idleActionTimer = 0;
let idleNextTimer = 0;
const IDLE_ACTIONS = [
  { key: 'stretch', ms: 3600 }, // 伸懒腰打哈欠
  { key: 'sleep', ms: 6400 },   // 趴下睡觉
  { key: 'walk', ms: 4400 },    // 站起来散步
  { key: 'play', ms: 3700 },    // 扒拉小飞虫
  { key: 'fish', ms: 3900 },    // 掏出小鱼干吃
  { key: 'heart', ms: 2900 },   // 冒爱心
];
let idleDeck = [];
function prefersReducedMotion() {
  return typeof window !== 'undefined' && window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}
function nextIdleAction() {
  if (!idleDeck.length) {
    // 洗牌轮换：每轮六个动作各出现一次，并避免与刚才重复
    idleDeck = IDLE_ACTIONS.map((a) => a.key);
    for (let i = idleDeck.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [idleDeck[i], idleDeck[j]] = [idleDeck[j], idleDeck[i]];
    }
    if (idleDeck[idleDeck.length - 1] === idleAction.value && idleDeck.length > 1) {
      [idleDeck[0], idleDeck[idleDeck.length - 1]] = [idleDeck[idleDeck.length - 1], idleDeck[0]];
    }
  }
  return idleDeck.pop();
}
function cancelIdleAction() {
  clearTimeout(idleActionTimer);
  idleAction.value = '';
}
function pickIdleAction() {
  if (idleAction.value || covering.value || excited.value || showing || meowText.value) return;
  if (document.hidden || prefersReducedMotion()) return;
  const key = nextIdleAction();
  const act = IDLE_ACTIONS.find((a) => a.key === key);
  if (!act) return;
  idleAction.value = key;
  clearTimeout(idleActionTimer);
  idleActionTimer = setTimeout(() => { idleAction.value = ''; }, act.ms);
}
function scheduleIdleAction(delay) {
  clearTimeout(idleNextTimer);
  idleNextTimer = setTimeout(() => {
    pickIdleAction();
    scheduleIdleAction();
  }, delay !== undefined ? delay : 7000 + Math.random() * 6000);
}

function scheduleBlink() {
  blinkTimer = setTimeout(() => {
    blink.value = true;
    setTimeout(() => { blink.value = false; }, 160);
    scheduleBlink();
  }, 2600 + Math.random() * 3400);
}

const eyesShut = computed(() => covering.value || excited.value);
const covering = ref(props.covering);
const rootClass = computed(() => ({
  excited: excited.value,
  blink: blink.value,
  covering: covering.value,
  small: props.small,
  [`act-${idleAction.value}`]: Boolean(idleAction.value),
}));
function onDocFocusIn(e) {
  const t = e.target;
  covering.value = Boolean(t && t.matches && t.matches('input[type="password"]'));
  if (covering.value) cancelIdleAction();
}
function onDocFocusOut(e) {
  const t = e.target;
  if (t && t.matches && t.matches('input[type="password"]')) covering.value = false;
}
let coverPoll = 0;
onMounted(() => {
  window.addEventListener('mousemove', onMove, { passive: true });
  document.addEventListener('focusin', onDocFocusIn);
  document.addEventListener('focusout', onDocFocusOut);
  coverPoll = setInterval(() => {
    const el = document.activeElement;
    covering.value = Boolean(el && el.matches && el.matches('input[type="password"]'));
  }, 350);
  scheduleBlink();
  scheduleIdleTalk();
  scheduleIdleAction(4200 + Math.random() * 2600);
  loadMeow();
});
onBeforeUnmount(() => {
  window.removeEventListener('mousemove', onMove);
  document.removeEventListener('focusin', onDocFocusIn);
  document.removeEventListener('focusout', onDocFocusOut);
  clearInterval(coverPoll);
  clearTimeout(blinkTimer);
  clearTimeout(meowTimer);
  clearTimeout(exciteTimer);
  clearTimeout(idleTalkTimer);
  clearTimeout(idleActionTimer);
  clearTimeout(idleNextTimer);
});
</script>

<template>
  <div ref="catRef" class="cat-mascot" :class="rootClass" @click="onCatClick"
       role="img" :aria-label="covering ? '小猫捂住了眼睛' : '拾味小猫'" :title="covering ? '喵！我不看密码' : '点我一下试试'">
    <span v-if="meowText" class="cat-meow" aria-hidden="true">{{ meowText }}</span>
    <svg viewBox="0 0 130 120" :width="small ? 92 : 112" :height="small ? 80 : 103" fill="none">
      <!-- 尾巴 -->
      <path class="cat-tail" d="M96 96 Q126 92 122 66 Q120 52 108 54" stroke="#d98b3f" stroke-width="11" stroke-linecap="round" />
      <!-- 身体 -->
      <ellipse class="cat-body" cx="62" cy="94" rx="34" ry="24" fill="#eda75f" />
      <ellipse class="cat-belly" cx="62" cy="102" rx="22" ry="14" fill="#fdf3e3" />
      <!-- 耳朵 -->
      <path class="cat-ear ear-l" d="M28 26 L24 2 L48 14 Z" fill="#eda75f" />
      <path class="cat-ear ear-r" d="M88 26 L92 2 L68 14 Z" fill="#eda75f" />
      <path d="M31 20 L29 8 L41 14 Z" fill="#f3b9a6" />
      <path d="M85 20 L87 8 L75 14 Z" fill="#f3b9a6" />
      <!-- 头 -->
      <circle class="cat-head" cx="58" cy="42" r="34" fill="#eda75f" />
      <path d="M30 34 Q42 24 50 30 M66 26 Q78 22 86 32" stroke="#d98b3f" stroke-width="5" stroke-linecap="round" />
      <!-- 眼睛 -->
      <g class="cat-eye eye-l">
        <ellipse cx="44" cy="40" rx="8.5" ry="9" fill="#fffdf7" />
        <g class="pupil" :transform="`translate(${pupil.x.toFixed(2)} ${pupil.y.toFixed(2)})`">
          <ellipse cx="44" cy="40" rx="4.6" ry="5.4" fill="#3a2d1e" />
          <circle cx="46" cy="37.5" r="1.7" fill="#fff" />
        </g>
        <path class="shut-eye" d="M37 40 Q44 34 51 40" stroke="#3a2d1e" stroke-width="3" stroke-linecap="round" />
      </g>
      <g class="cat-eye eye-r">
        <ellipse cx="74" cy="40" rx="8.5" ry="9" fill="#fffdf7" />
        <g class="pupil" :transform="`translate(${pupil.x.toFixed(2)} ${pupil.y.toFixed(2)})`">
          <ellipse cx="74" cy="40" rx="4.6" ry="5.4" fill="#3a2d1e" />
          <circle cx="76" cy="37.5" r="1.7" fill="#fff" />
        </g>
        <path class="shut-eye" d="M67 40 Q74 34 81 40" stroke="#3a2d1e" stroke-width="3" stroke-linecap="round" />
      </g>
      <!-- 鼻子与嘴 -->
      <path d="M56 51 L62 51 L59 55 Z" fill="#c96a52" />
      <path class="cat-mouth" d="M53 58 Q56.5 61 59 58 Q61.5 61 65 58" stroke="#8a6b4a" stroke-width="2.2" stroke-linecap="round" />
      <!-- 打哈欠张开的嘴与腮红（待机动作时由 CSS 显隐） -->
      <ellipse class="cat-yawn" cx="59" cy="58.5" rx="5" ry="6.2" fill="#8b3f33" opacity="0" />
      <ellipse class="cat-blush blush-l" cx="33" cy="51" rx="6.5" ry="3.6" fill="#f2a48d" opacity="0" />
      <ellipse class="cat-blush blush-r" cx="83" cy="51" rx="6.5" ry="3.6" fill="#f2a48d" opacity="0" />
      <!-- 胡须 -->
      <g stroke="#b98a52" stroke-width="1.4" stroke-linecap="round" opacity="0.85">
        <path d="M30 48 L14 44" /><path d="M31 53 L15 54" /><path d="M31 58 L17 63" />
        <path d="M88 48 L104 44" /><path d="M87 53 L103 54" /><path d="M87 58 L101 63" />
      </g>
      <!-- 前爪（输入密码时捂眼） -->
      <g class="cat-paws">
        <ellipse class="paw paw-l" cx="48" cy="104" rx="9.5" ry="7" fill="#fdf3e3" stroke="#d9b98c" stroke-width="1.2" />
        <ellipse class="paw paw-r" cx="72" cy="104" rx="9.5" ry="7" fill="#fdf3e3" stroke="#d9b98c" stroke-width="1.2" />
      </g>
      <!-- 项圈与铃铛 -->
      <path d="M34 68 Q58 80 82 68" stroke="#a5413b" stroke-width="6" stroke-linecap="round" />
      <circle cx="58" cy="80" r="6" fill="#e9c46a" stroke="#c49a3f" stroke-width="1.5" />
      <path d="M55 80 L61 80 M58 81 L58 84" stroke="#a37b2e" stroke-width="1.3" />
    </svg>
    <span v-if="idleAction === 'sleep'" class="cat-zzz" aria-hidden="true"><i>z</i><i>Z</i><i>z</i></span>
    <span v-if="idleAction === 'play'" class="cat-bug" aria-hidden="true"></span>
    <span v-if="idleAction === 'fish'" class="cat-fish" aria-hidden="true">
      <svg viewBox="0 0 34 18" width="28" height="15" fill="none">
        <path d="M2 9 Q10 2 21 5 Q26 6.5 30 3 Q28 9 30 15 Q26 11.5 21 13 Q10 16 2 9 Z" fill="#d99a4e" stroke="#a86a2c" stroke-width="1.4" stroke-linejoin="round" />
        <circle cx="8.5" cy="8" r="1.3" fill="#5b3a1a" />
        <path d="M13 7 Q16 9 13 11 M18 6.5 Q21 9 18 11.5" stroke="#f3d3a0" stroke-width="1.1" stroke-linecap="round" />
      </svg>
    </span>
    <span v-if="idleAction === 'heart'" class="cat-hearts" aria-hidden="true"><i>♥</i><i>♥</i><i>♥</i><i>♥</i></span>
  </div>
</template>

<style>
.cat-mascot {
  display: inline-block; line-height: 0;
  cursor: pointer; user-select: none;
  filter: drop-shadow(0 8px 12px rgba(80, 55, 20, 0.2));
  transition: filter 0.25s ease, transform 0.25s ease;
}
.cat-mascot:hover { filter: drop-shadow(0 12px 16px rgba(80, 55, 20, 0.28)); transform: translateY(-2px); }
.cat-mascot svg { overflow: visible; }
.cat-mascot .cat-tail { transform-origin: 96px 96px; animation: catSway 3.2s ease-in-out infinite alternate; }
.cat-mascot .pupil { transition: transform 0.12s ease, opacity 0.15s ease; }
.cat-mascot .shut-eye { opacity: 0; transition: opacity 0.12s ease; }
.cat-mascot.blink .cat-eye { transform: scaleY(0.12); transform-origin: center; transform-box: fill-box; }
.cat-mascot .cat-paws .paw { transition: transform 0.45s cubic-bezier(0.34, 1.4, 0.5, 1); transform-origin: center; transform-box: fill-box; }
/* 输入密码：捂住眼睛 */
.cat-mascot.covering .pupil { opacity: 0; }
.cat-mascot.covering .shut-eye { opacity: 1; }
.cat-mascot.covering .paw-l { transform: translate(-6px, -60px) rotate(-12deg); }
.cat-mascot.covering .paw-r { transform: translate(8px, -60px) rotate(12deg); }
.cat-mascot.covering .cat-tail { animation-duration: 1.6s; }
/* 点击开心 */
.cat-mascot.excited .shut-eye { opacity: 1; }
.cat-mascot.excited .pupil { opacity: 0; }
.cat-mascot.excited .cat-paws .paw { transform: translate(0, -8px); }
.cat-mascot.excited svg { animation: catBounce 0.42s ease; }
.cat-mascot.excited .cat-ear { transform-origin: center; transform-box: fill-box; animation: earWiggle 0.36s ease; }
@keyframes catSway { from { transform: rotate(-7deg); } to { transform: rotate(9deg); } }
@keyframes catBounce {
  0% { transform: translateY(0) scale(1, 1); }
  25% { transform: translateY(-9px) scale(0.94, 1.06); }
  55% { transform: translateY(0) scale(1.05, 0.94); }
  80% { transform: translateY(-3px) scale(0.99, 1.01); }
  100% { transform: translateY(0) scale(1, 1); }
}
@keyframes earWiggle { 0%, 100% { transform: rotate(0); } 30% { transform: rotate(-9deg); } 65% { transform: rotate(8deg); } }
.cat-meow {
  position: absolute; top: -26px; left: 50%; transform: translateX(-50%);
  background: var(--surface, #fff8ec); border: 1px solid rgba(176, 138, 74, 0.5);
  color: #7c5a34; font-family: var(--font-display), serif; font-size: 14px; line-height: 1;
  padding: 5px 12px; border-radius: 10px; white-space: nowrap;
  box-shadow: 0 6px 14px rgba(80, 55, 20, 0.15);
  animation: meowPop 1.1s ease forwards;
}
.cat-meow::after {
  content: ''; position: absolute; bottom: -5px; left: 50%; transform: translateX(-50%) rotate(45deg);
  width: 8px; height: 8px; background: var(--surface, #fff8ec); border-right: 1px solid rgba(176, 138, 74, 0.5);
  border-bottom: 1px solid rgba(176, 138, 74, 0.5);
}
@keyframes meowPop {
  0% { opacity: 0; transform: translateX(-50%) translateY(6px) scale(0.85); }
  18% { opacity: 1; transform: translateX(-50%) translateY(0) scale(1); }
  80% { opacity: 1; }
  100% { opacity: 0; transform: translateX(-50%) translateY(-8px); }
}

/* ===================== 待机小动作（idle antics） ===================== */
.cat-mascot { position: relative; }
.cat-mascot .cat-yawn, .cat-mascot .cat-blush { opacity: 0; }
.cat-mascot .cat-yawn { transform-box: fill-box; transform-origin: center; }

/* 1) 伸懒腰打哈欠：先伏低蓄力，再高高抻开，同时眯眼张嘴打哈欠 */
.cat-mascot.act-stretch svg { animation: catStretch 3.5s ease-in-out; transform-origin: 50% 88%; }
@keyframes catStretch {
  0% { transform: translateY(0) scale(1, 1) rotate(0); }
  14% { transform: translateY(5px) scale(1.06, 0.9) rotate(-2deg); }
  34% { transform: translateY(-5px) scale(0.9, 1.15) rotate(3deg); }
  46% { transform: translateY(-6px) scale(0.92, 1.13) rotate(2deg); }
  62% { transform: translateY(-4px) scale(0.95, 1.08) rotate(0); }
  80% { transform: translateY(2px) scale(1.03, 0.97) rotate(-1deg); }
  100% { transform: translateY(0) scale(1, 1) rotate(0); }
}
.cat-mascot.act-stretch .cat-yawn { animation: yawnShow 3.5s ease forwards; }
@keyframes yawnShow {
  0%, 26% { opacity: 0; transform: scale(0.4); }
  36%, 64% { opacity: 1; transform: scale(1); }
  74%, 100% { opacity: 0; transform: scale(0.6); }
}
.cat-mascot.act-stretch .cat-mouth { animation: mouthHide 3.5s ease forwards; }
@keyframes mouthHide { 0%, 30% { opacity: 1; } 38%, 64% { opacity: 0; } 74%, 100% { opacity: 1; } }
.cat-mascot.act-stretch .pupil { animation: pupilHide 3.5s ease forwards; }
@keyframes pupilHide { 0%, 26% { opacity: 1; } 34%, 66% { opacity: 0; } 76%, 100% { opacity: 1; } }
.cat-mascot.act-stretch .shut-eye { animation: shutShow 3.5s ease forwards; }
@keyframes shutShow { 0%, 26% { opacity: 0; } 34%, 66% { opacity: 1; } 76%, 100% { opacity: 0; } }
.cat-mascot.act-stretch .cat-paws .paw { animation: pawStretch 3.5s ease-in-out; }
@keyframes pawStretch {
  0%, 100% { transform: translate(0, 0); }
  30%, 60% { transform: translate(0, -5px) scale(1.08, 0.9); }
}
.cat-mascot.act-stretch .cat-tail { animation: tailStretch 3.5s ease-in-out; }
@keyframes tailStretch {
  0%, 100% { transform: rotate(0); }
  30%, 60% { transform: rotate(-22deg); }
  80% { transform: rotate(8deg); }
}

/* 2) 睡觉：身子伏下去轻微呼吸起伏，闭眼，头顶飘 zZz */
.cat-mascot.act-sleep svg { animation: catSleep 6.4s ease-in-out; transform-origin: 50% 92%; }
@keyframes catSleep {
  0% { transform: translateY(0) scale(1, 1); }
  8% { transform: translateY(7px) scale(1.04, 0.88); }
  26% { transform: translateY(8px) scale(1.06, 0.86); }
  44% { transform: translateY(6px) scale(1.03, 0.9); }
  62% { transform: translateY(8px) scale(1.06, 0.86); }
  80% { transform: translateY(6px) scale(1.03, 0.9); }
  92% { transform: translateY(3px) scale(1.02, 0.95); }
  100% { transform: translateY(0) scale(1, 1); }
}
.cat-mascot.act-sleep .pupil { opacity: 0; }
.cat-mascot.act-sleep .shut-eye { opacity: 1; }
.cat-mascot.act-sleep .cat-mouth { opacity: 0.5; }
.cat-mascot.act-sleep .cat-tail { animation-duration: 5.4s; }
.cat-mascot.act-sleep .cat-paws .paw { transform: translateY(2px); }
.cat-zzz { position: absolute; right: -2%; top: -28%; display: block; width: 0; height: 0; pointer-events: none; }
.cat-zzz i {
  position: absolute; left: 0; bottom: 0; font-style: normal; font-weight: 700; line-height: 1;
  font-family: Georgia, 'Times New Roman', serif; color: #7c5a34;
  text-shadow: 0 1px 0 rgba(255, 248, 236, 0.9);
  opacity: 0; animation: zzzFloat 2.9s ease-out infinite;
}
.cat-zzz i:nth-child(1) { font-size: 16px; animation-delay: 0s; }
.cat-zzz i:nth-child(2) { font-size: 22px; animation-delay: 0.55s; }
.cat-zzz i:nth-child(3) { font-size: 17px; animation-delay: 1.1s; }
@keyframes zzzFloat {
  0% { opacity: 0; transform: translate(0, 6px) scale(0.7) rotate(-8deg); }
  22% { opacity: 0.95; }
  100% { opacity: 0; transform: translate(16px, -36px) scale(1.15) rotate(10deg); }
}

/* 3) 站起来散步：左右来回踱几步、小步颠着走，四爪交替点地 */
.cat-mascot.act-walk svg { animation: catWalk 4.3s ease-in-out; }
@keyframes catWalk {
  0% { transform: translate(0, 0) rotate(0); }
  6% { transform: translate(-2px, -3px) rotate(-2deg); }
  13% { transform: translate(4px, -1px) rotate(2deg); }
  20% { transform: translate(10px, -4px) rotate(2deg); }
  27% { transform: translate(15px, -1px) rotate(0); }
  34% { transform: translate(12px, -4px) rotate(-2deg); }
  41% { transform: translate(6px, -1px) rotate(-2deg); }
  48% { transform: translate(-2px, -4px) rotate(1deg); }
  55% { transform: translate(-10px, -1px) rotate(2deg); }
  62% { transform: translate(-15px, -4px) rotate(2deg); }
  69% { transform: translate(-12px, -1px) rotate(-1deg); }
  76% { transform: translate(-6px, -4px) rotate(-2deg); }
  84% { transform: translate(1px, -1px) rotate(1deg); }
  92% { transform: translate(2px, -2px) rotate(0); }
  100% { transform: translate(0, 0) rotate(0); }
}
.cat-mascot.act-walk .cat-paws .paw { animation: pawStep 0.46s ease-in-out infinite alternate; }
.cat-mascot.act-walk .paw-r { animation-delay: 0.23s !important; }
@keyframes pawStep { from { transform: translateY(0); } to { transform: translateY(-3.2px); } }
.cat-mascot.act-walk .cat-tail { animation-duration: 1.1s; }
.cat-mascot.act-walk .cat-ear { transform-origin: center; transform-box: fill-box; animation: earWiggle 0.9s ease-in-out infinite; }

/* 4) 扒拉小飞虫：小虫在头顶绕飞，两只前爪轮流去扑 */
.cat-mascot.act-play svg { animation: catPlay 3.6s ease-in-out; transform-origin: 50% 85%; }
@keyframes catPlay {
  0% { transform: rotate(0) translateY(0); }
  15% { transform: rotate(-4deg) translateY(-3px); }
  35% { transform: rotate(-2deg) translateY(-1px); }
  55% { transform: rotate(-5deg) translateY(-4px); }
  75% { transform: rotate(-1deg) translateY(0); }
  100% { transform: rotate(0) translateY(0); }
}
.cat-mascot.act-play .pupil { transform: translate(-3.6px, -3.4px); }
.cat-mascot.act-play .cat-paws .paw-l { animation: pawSwipe 0.86s ease-in-out infinite; }
.cat-mascot.act-play .cat-paws .paw-r { animation: pawSwipe 0.86s ease-in-out 0.42s infinite; }
@keyframes pawSwipe {
  0%, 100% { transform: translate(0, 0) rotate(0); }
  35% { transform: translate(-4px, -11px) rotate(-16deg); }
  55% { transform: translate(-1px, -6px) rotate(6deg); }
}
.cat-mascot.act-play .cat-tail { animation-duration: 0.7s; }
.cat-bug {
  position: absolute; top: 5%; left: 22%; width: 10px; height: 8px; border-radius: 50%;
  background: #4e3f31; pointer-events: none; opacity: 0;
  box-shadow: 0 0 0 1.5px rgba(255, 248, 236, 0.7);
  animation: bugFly 3.5s ease-in-out forwards;
}
.cat-bug::before, .cat-bug::after {
  content: ''; position: absolute; top: -5px; width: 9px; height: 7px; border-radius: 60% 60% 40% 40%;
  background: rgba(255, 255, 255, 0.82); border: 1px solid rgba(91, 74, 58, 0.55);
  transform-origin: 50% 100%; animation: bugWing 0.12s ease-in-out infinite alternate;
}
.cat-bug::before { left: -5px; transform: rotate(-28deg); }
.cat-bug::after { right: -5px; transform: rotate(28deg); animation-direction: alternate-reverse; }
@keyframes bugWing { from { scale: 1 1; } to { scale: 1 0.55; } }
@keyframes bugFly {
  0% { opacity: 0; transform: translate(14px, 8px) rotate(0); }
  6% { opacity: 1; }
  22% { transform: translate(-16px, -8px) rotate(-30deg); }
  40% { transform: translate(-4px, -16px) rotate(20deg); }
  58% { transform: translate(14px, -4px) rotate(40deg); }
  76% { transform: translate(2px, 2px) rotate(-20deg); }
  88% { opacity: 1; transform: translate(20px, -12px) rotate(30deg); }
  100% { opacity: 0; transform: translate(44px, -30px) rotate(60deg); }
}

/* 5) 掏出小鱼干吃：小鱼干从底下掏出来晃两下，再一口口啃掉 */
.cat-mascot.act-fish svg { animation: catFish 3.8s ease-in-out; transform-origin: 50% 90%; }
@keyframes catFish {
  0%, 100% { transform: translateY(0) scale(1, 1); }
  12% { transform: translateY(-3px) scale(0.98, 1.04); }
  26% { transform: translateY(0) scale(1.02, 0.98); }
  77% { transform: translateY(0) scale(1.02, 0.98); }
  86% { transform: translateY(-6px) scale(0.96, 1.06); }
}
.cat-mascot.act-fish .cat-paws .paw-l { animation: fishPawL 3.8s ease-in-out; }
.cat-mascot.act-fish .cat-paws .paw-r { animation: fishPawR 3.8s ease-in-out; }
@keyframes fishPawL {
  0%, 100% { transform: translate(0, 0) rotate(0); }
  18%, 78% { transform: translate(6px, -10px) rotate(14deg); }
  88% { transform: translate(0, -5px) rotate(0); }
}
@keyframes fishPawR {
  0%, 100% { transform: translate(0, 0) rotate(0); }
  18%, 78% { transform: translate(-6px, -10px) rotate(-14deg); }
  88% { transform: translate(0, -5px) rotate(0); }
}
.cat-mascot.act-fish .pupil { transform: translate(0, 2.6px); }
.cat-mascot.act-fish .cat-mouth { transform-box: fill-box; transform-origin: center; animation: catChew 0.3s ease-in-out 1.3s infinite alternate; }
@keyframes catChew { from { transform: scale(1, 1); } to { transform: scale(0.72, 0.45) translateY(1px); } }
.cat-mascot.act-fish .cat-tail { animation-duration: 1.3s; }
.cat-fish {
  position: absolute; left: 50%; bottom: 15%; transform: translateX(-50%);
  line-height: 0; pointer-events: none;
  filter: drop-shadow(0 2px 2px rgba(80, 55, 20, 0.25));
  animation: fishSnack 3.8s ease-in-out forwards;
}
.cat-fish svg { display: block; width: 27px; height: 15px; }
/* 覆盖布局里对站点/登录页大猫 svg 的尺寸规则（否则小鱼干会被放大到 110px 盖住脸） */
.cat-mascot.cat-site .cat-fish svg,
.cat-mascot.cat-login .cat-fish svg { width: 27px; height: 15px; }
@keyframes fishSnack {
  0% { opacity: 0; transform: translate(-50%, 16px) scale(0.5) rotate(-24deg); }
  16% { opacity: 1; transform: translate(-50%, -3px) scale(1) rotate(6deg); }
  26% { transform: translate(-50%, 0) scale(1) rotate(-8deg); }
  36% { transform: translate(-50%, 0) scale(1) rotate(8deg); }
  46% { transform: translate(-50%, 0) scale(1) rotate(-6deg); }
  57% { transform: translate(-50%, 0) scale(0.96) rotate(5deg); }
  66% { transform: translate(-50%, 0) scale(0.74) rotate(0); }
  76% { transform: translate(-50%, 1px) scale(0.52) rotate(-10deg); opacity: 1; }
  88% { transform: translate(-50%, 1px) scale(0.3) rotate(8deg); opacity: 0; }
  100% { opacity: 0; transform: translate(-50%, 1px) scale(0.2); }
}

/* 6) 冒爱心：眯眼笑、两颊泛红、举起爪子，头顶飘出几颗小爱心 */
.cat-mascot.act-heart svg { animation: catLove 2.9s ease-in-out; transform-origin: 50% 88%; }
@keyframes catLove {
  0%, 100% { transform: scale(1, 1) translateY(0); }
  18% { transform: scale(0.96, 1.05) translateY(-3px); }
  36% { transform: scale(1.04, 0.96) translateY(0); }
  54% { transform: scale(0.97, 1.04) translateY(-2px); }
  74% { transform: scale(1.02, 0.98) translateY(0); }
}
.cat-mascot.act-heart .pupil { opacity: 0; }
.cat-mascot.act-heart .shut-eye { opacity: 1; }
.cat-mascot.act-heart .cat-blush { animation: blushShow 2.9s ease-in-out forwards; }
@keyframes blushShow { 0%, 8% { opacity: 0; } 24%, 78% { opacity: 0.75; } 100% { opacity: 0; } }
.cat-mascot.act-heart .cat-paws .paw-l { transform: translate(5px, -7px) rotate(10deg); }
.cat-mascot.act-heart .cat-paws .paw-r { transform: translate(-5px, -7px) rotate(-10deg); }
.cat-mascot.act-heart .cat-ear { transform-origin: center; transform-box: fill-box; animation: earWiggle 0.9s ease-in-out 2; }
.cat-mascot.act-heart .cat-tail { animation-duration: 1s; }
.cat-hearts { position: absolute; left: 50%; top: -4%; width: 0; height: 0; pointer-events: none; }
.cat-hearts i {
  position: absolute; left: 0; bottom: 0; font-style: normal; font-size: 18px; line-height: 1;
  color: #e05a4e; text-shadow: 0 1px 2px rgba(255, 248, 236, 0.8);
  opacity: 0; animation: heartFloat 2.1s ease-out forwards;
}
.cat-hearts i:nth-child(1) { --hx: -18px; font-size: 18px; animation-delay: 0.1s; }
.cat-hearts i:nth-child(2) { --hx: 8px; font-size: 15px; animation-delay: 0.35s; }
.cat-hearts i:nth-child(3) { --hx: -7px; font-size: 21px; animation-delay: 0.6s; }
.cat-hearts i:nth-child(4) { --hx: 16px; font-size: 14px; animation-delay: 0.85s; }
@keyframes heartFloat {
  0% { opacity: 0; transform: translate(0, 4px) scale(0.4) rotate(0); }
  18% { opacity: 1; transform: translate(calc(var(--hx) * 0.35), -10px) scale(1.05) rotate(-6deg); }
  70% { opacity: 0.95; }
  100% { opacity: 0; transform: translate(var(--hx), -46px) scale(1.25) rotate(10deg); }
}

@media (prefers-reduced-motion: reduce) {
  .cat-mascot.act-stretch svg,
  .cat-mascot.act-sleep svg,
  .cat-mascot.act-walk svg,
  .cat-mascot.act-play svg,
  .cat-mascot.act-fish svg,
  .cat-mascot.act-heart svg { animation: none; }
}
</style>
