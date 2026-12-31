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
}));
function onDocFocusIn(e) {
  const t = e.target;
  covering.value = Boolean(t && t.matches && t.matches('input[type="password"]'));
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
      <ellipse cx="62" cy="94" rx="34" ry="24" fill="#eda75f" />
      <ellipse cx="62" cy="102" rx="22" ry="14" fill="#fdf3e3" />
      <!-- 耳朵 -->
      <path class="cat-ear ear-l" d="M28 26 L24 2 L48 14 Z" fill="#eda75f" />
      <path class="cat-ear ear-r" d="M88 26 L92 2 L68 14 Z" fill="#eda75f" />
      <path d="M31 20 L29 8 L41 14 Z" fill="#f3b9a6" />
      <path d="M85 20 L87 8 L75 14 Z" fill="#f3b9a6" />
      <!-- 头 -->
      <circle cx="58" cy="42" r="34" fill="#eda75f" />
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
</style>
