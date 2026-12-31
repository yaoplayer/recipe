<script setup>
import { ref, computed, onMounted } from 'vue';
import Icon from '../components/Icon.vue';
import { api } from '../lib/api.js';
import { store } from '../lib/store.js';
import { setTitle, toast, formatDate } from '../lib/ui.js';

const isAdmin = computed(() => store.user?.role === 'ADMIN');
const loading = ref(false);
const running = ref('');
const error = ref('');
const overview = ref(null);

const mockLatest = computed(() => overview.value?.mockLatest || null);
const realLatest = computed(() => overview.value?.realLatest || null);
const realAvailable = computed(() => Boolean(overview.value?.realAvailable));

const rows = computed(() => {
  const mockTasks = mockLatest.value?.tasks || [];
  const realTasks = realLatest.value?.tasks || [];
  const length = Math.max(mockTasks.length, realTasks.length);
  return Array.from({ length }, (_, i) => ({ mock: mockTasks[i], real: realTasks[i] }));
});

function pct(value) {
  return `${Number(value || 0).toFixed(1)}%`;
}
function secText(ms) {
  if (ms == null) return '—';
  return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`;
}

async function load() {
  if (!isAdmin.value) return;
  loading.value = true;
  error.value = '';
  try {
    overview.value = (await api.getEvalLatest()) || {};
  } catch (e) {
    error.value = e.message || '请稍后重试';
  } finally {
    loading.value = false;
  }
}

async function run(provider) {
  if (running.value) return;
  running.value = provider;
  try {
    await api.runEval(provider);
    toast(provider === 'real' ? '真实模型评测完成' : 'Mock 评测完成', 'success');
    await load();
  } catch (e) {
    toast(e.message || '评测失败，请稍后再试', 'error');
    await load();
  } finally {
    running.value = '';
  }
}

const trend = ref([]);
const dash = ref(null);
const trendOpen = ref(true);
const dashOpen = ref(true);
async function loadTrend() {
  try { trend.value = await api.evalHistory(); } catch (e) { trend.value = []; }
}
async function loadDash() {
  try {
    const d = await api.adminDashboard();
    d.tablesMax = Math.max(1, ...(d.tables || []).map((t) => t.rows || 0));
    dash.value = d;
  } catch (e) { dash.value = null; }
}
function trendPoints(metric) {
  const vals = trend.value.map((p) => p[metric] || 0);
  const max = Math.max(1, ...vals);
  const n = Math.max(1, trend.value.length - 1);
  return trend.value.map((p, i) => `${(i / n) * 100},${40 - ((p[metric] || 0) / max) * 36}`).join(' ');
}
onMounted(() => {
  setTitle('模型评测');
  load();

  loadTrend();
  loadDash();});
</script>

<template>
  <div class="page eval-page">
    <div v-if="!isAdmin" class="error-state">
      <div class="error-emoji">🔐</div>
      <h3>仅管理员可以访问</h3>
      <p>模型评测属于管理员功能。普通用户仍然可以正常生成、收藏和管理自己的菜谱。</p>
      <a class="btn btn-primary" href="#/dashboard">回到工作台</a>
    </div>
    <template v-else>
      <section class="panel trend-panel">
        <div class="panel-head">
          <div><span class="eyebrow">质量趋势</span><h2>评测趋势</h2></div>
          <span class="soft-pill">{{ trend.length }} 次评测</span>
        </div>
        <div v-if="trend.length >= 2" class="trend-chart-wrap">
          <svg viewBox="0 0 100 42" preserveAspectRatio="none" class="trend-svg" role="img" aria-label="评测趋势折线图">
            <g stroke="rgba(130,98,55,0.18)" stroke-width="0.3">
              <line v-for="i in 4" :key="i" x1="0" :y1="i * 8" x2="100" :y2="i * 8" />
            </g>
            <polyline class="tl tl-rate" :points="trendPoints('passRate')" fill="none" />
            <polyline class="tl tl-first" :points="trendPoints('firstPassRate')" fill="none" />
            <polyline class="tl tl-latency" :points="trendPoints('avgLatencyMs')" fill="none" />
            <polyline class="tl tl-token" :points="trendPoints('totalTokens')" fill="none" />
          </svg>
          <div class="trend-legend">
            <span class="lg lg-rate">通过率 %</span>
            <span class="lg lg-first">首轮通过率 %</span>
            <span class="lg lg-latency">平均耗时 ms</span>
            <span class="lg lg-token">总 Token</span>
          </div>
          <ul class="trend-dots">
            <li v-for="p in trend" :key="p.id">
              <span>No.{{ p.id }}</span><em>{{ p.provider }}</em>
              <strong>{{ p.passRate }}%</strong><small>{{ p.avgLatencyMs }}ms · {{ p.totalTokens }} tok</small>
            </li>
          </ul>
        </div>
        <p v-else class="muted">再多跑几次评测（演示模式不消耗 Token），这里会画出通过率、耗时与 Token 的趋势折线。</p>
      </section>
      <section class="panel dash-panel">
        <div class="panel-head">
          <div><span class="eyebrow">系统仪表盘</span><h2>架构与数据</h2></div>
          <span class="soft-pill">{{ dash ? '实时' : '加载中' }}</span>
        </div>
        <div v-if="dash" class="dash-grid">
          <div class="dash-cell">
            <span class="eyebrow">缓存命中</span>
            <strong>{{ dash.cache.hitRate == null ? '—' : dash.cache.hitRate + '%' }}</strong>
            <small>{{ dash.cache.hits }} 命中 / {{ dash.cache.misses }} 未命中 · {{ dash.cache.available ? 'Redis 在线' : '降级模式' }}</small>
          </div>
          <div class="dash-cell">
            <span class="eyebrow">生成总数</span>
            <strong>{{ dash.generation.total }}</strong>
            <small>成功 {{ dash.generation.success }} · 失败 {{ dash.generation.failed }}</small>
          </div>
          <div class="dash-cell">
            <span class="eyebrow">平均耗时</span>
            <strong>{{ Math.round(dash.generation.avgLatencyMs) }} ms</strong>
            <small>平均尝试 {{ Math.round(dash.generation.avgAttempts * 10) / 10 }} 次 · 累计 Token {{ dash.generation.tokens }}</small>
          </div>
          <div class="dash-cell">
            <span class="eyebrow">本周</span>
            <strong>{{ dash.week.generations }}</strong>
            <small>次生成 · 新增菜谱 {{ dash.week.newRecipes }} 道</small>
          </div>
        </div>
        <div v-if="dash" class="dash-tables">
          <div v-for="t in dash.tables" :key="t.name" class="dash-table-row">
            <span class="dash-tname">{{ t.name }}</span>
            <div class="dash-bar"><i :style="{ width: Math.min(100, Math.round(t.rows / Math.max(1, dash.tablesMax || 1) * 100)) + '%' }"></i></div>
            <em>{{ t.rows }}</em>
          </div>
        </div>
        <p v-else class="muted">正在读取缓存与数据库统计…</p>
      </section>
      <header class="page-head">
        <div>
          <span class="eyebrow">模型评测 · 管理员</span>
          <h1>Mock 与真实模型对比</h1>
          <p class="page-sub">用固定的 10 条典型需求（含素食、忌口、热量/时长上限、纯素早餐等）分别跑 Mock 与真实模型，走同一套解析、校验、带错重试流水线，比较通过率、重试次数、耗时与 Token 消耗。评测只读取，不会写入菜谱库。</p>
        </div>
        <div class="page-actions">
          <button type="button" class="btn btn-ghost" :disabled="Boolean(running)" @click="run('mock')">
            <Icon name="cpu" :size="16" /> Mock 评测
          </button>
          <button type="button" class="btn btn-primary" :disabled="Boolean(running) || !realAvailable"
                  :title="realAvailable ? '' : '当前环境未启用真实模型（需 LLM_MOCK=false 并配置 LLM_API_KEY）'" @click="run('real')">
            <Icon name="sparkles" :size="16" /> 真实模型评测
          </button>
        </div>
      </header>

      <div class="eval-note panel">
        <Icon name="shield" :size="16" />
        <p>真实模型评测会产生 Token 费用，请按需点击。评测结果保存在数据库，刷新页面仍可查看。</p>
      </div>

      <div class="eval-content">
        <div v-if="running" class="page-loading eval-loading">
          <span class="spinner"></span>
          <p>{{ running === 'real' ? '正在调用真实模型逐条评测，可能需要几十秒到几分钟，请稍候…' : '正在运行 Mock 评测…' }}</p>
        </div>
        <div v-else-if="loading" class="page-loading"><span class="spinner"></span><p>正在读取评测记录…</p></div>
        <div v-else-if="error" class="empty-state panel">
          <div class="empty-emoji" aria-hidden="true">🧪</div>
          <h3>评测记录加载失败</h3>
          <p>{{ error }}</p>
          <div class="empty-actions"><button type="button" class="btn btn-primary" @click="load"><Icon name="refresh" :size="15" /> 重新加载</button></div>
        </div>
        <div v-else-if="overview && !mockLatest && !realLatest" class="empty-state panel eval-empty-state">
          <div class="empty-emoji" aria-hidden="true">🧪</div>
          <h3>还没有评测记录</h3>
          <p>先点一次“Mock 评测”（几乎瞬时完成、不耗 Token），再视情况跑真实模型对比。</p>
        </div>
        <template v-else-if="overview">
          <div class="eval-grid">
            <article class="eval-card is-mock">
              <div class="eval-card-head">
                <div><span class="eyebrow">Mock</span><h2>离线 Mock</h2><p class="eval-sub">内置示例库 · 零 Token</p></div>
                <div v-if="mockLatest" class="eval-score"><strong>{{ Number(mockLatest.passRate || 0).toFixed(0) }}<small>%</small></strong><span>通过率</span></div>
              </div>
              <div v-if="!mockLatest" class="eval-empty">
                <p>还没有评测记录，点上方按钮开始跑一轮。</p>
                <small>离线 Mock</small>
              </div>
              <template v-else>
                <dl class="eval-metrics">
                  <div><dt>一次通过率</dt><dd>{{ pct(mockLatest.firstPassRate) }}</dd><small>{{ mockLatest.firstPass }} / {{ mockLatest.total }} 道一次写成</small></div>
                  <div><dt>最终通过</dt><dd>{{ mockLatest.passed }} / {{ mockLatest.total }}</dd><small>带错重试后通过数</small></div>
                  <div><dt>平均尝试</dt><dd>{{ Number(mockLatest.avgAttempts || 0).toFixed(2) }}</dd><small>含首次调用</small></div>
                  <div><dt>平均耗时</dt><dd>{{ secText(mockLatest.avgLatencyMs) }}</dd><small>单条需求端到端</small></div>
                  <div><dt>Token 消耗</dt><dd>{{ mockLatest.promptTokens + mockLatest.completionTokens }}</dd><small>输入 {{ mockLatest.promptTokens }} · 输出 {{ mockLatest.completionTokens }}</small></div>
                  <div><dt>营养待核</dt><dd>{{ mockLatest.deviationCount }} 道</dd><small>独立核算偏差 &gt; 30%</small></div>
                </dl>
                <footer class="eval-card-foot"><Icon name="clock" :size="13" /> 最近评测 {{ formatDate(mockLatest.createdAt) }} · {{ mockLatest.model || '—' }}</footer>
              </template>
            </article>

            <article class="eval-card is-real">
              <div class="eval-card-head">
                <div>
                  <span class="eyebrow">Real model</span><h2>真实模型</h2>
                  <p class="eval-sub">{{ realAvailable ? (realLatest ? (realLatest.model || '—') : '当前配置的真实模型') : '未启用（需 LLM_MOCK=false 且配置 LLM_API_KEY）' }}</p>
                </div>
                <div v-if="realLatest" class="eval-score"><strong>{{ Number(realLatest.passRate || 0).toFixed(0) }}<small>%</small></strong><span>通过率</span></div>
              </div>
              <div v-if="!realLatest" class="eval-empty">
                <p>{{ !realAvailable ? '当前环境未启用真实模型，无法评测。' : '还没有评测记录，点上方按钮开始跑一轮。' }}</p>
                <small>{{ !realAvailable ? '未启用（需 LLM_MOCK=false 且配置 LLM_API_KEY）' : '当前配置的真实模型' }}</small>
              </div>
              <template v-else>
                <dl class="eval-metrics">
                  <div><dt>一次通过率</dt><dd>{{ pct(realLatest.firstPassRate) }}</dd><small>{{ realLatest.firstPass }} / {{ realLatest.total }} 道一次写成</small></div>
                  <div><dt>最终通过</dt><dd>{{ realLatest.passed }} / {{ realLatest.total }}</dd><small>带错重试后通过数</small></div>
                  <div><dt>平均尝试</dt><dd>{{ Number(realLatest.avgAttempts || 0).toFixed(2) }}</dd><small>含首次调用</small></div>
                  <div><dt>平均耗时</dt><dd>{{ secText(realLatest.avgLatencyMs) }}</dd><small>单条需求端到端</small></div>
                  <div><dt>Token 消耗</dt><dd>{{ realLatest.promptTokens + realLatest.completionTokens }}</dd><small>输入 {{ realLatest.promptTokens }} · 输出 {{ realLatest.completionTokens }}</small></div>
                  <div><dt>营养待核</dt><dd>{{ realLatest.deviationCount }} 道</dd><small>独立核算偏差 &gt; 30%</small></div>
                </dl>
                <footer class="eval-card-foot"><Icon name="clock" :size="13" /> 最近评测 {{ formatDate(realLatest.createdAt) }} · {{ realLatest.model || '—' }}</footer>
              </template>
            </article>
          </div>

          <section v-if="rows.length" class="panel eval-table-panel">
            <div class="panel-head">
              <div><span class="eyebrow">逐题对照</span><h2>同一批需求的表现</h2></div>
              <span class="soft-pill"><Icon name="activity" :size="14" /> 固定 10 条任务</span>
            </div>
            <div class="eval-table-wrap">
              <table class="eval-table">
                <thead><tr><th>#</th><th>需求</th><th>Mock 表现</th><th>真实模型表现</th></tr></thead>
                <tbody>
                  <tr v-for="(row, index) in rows" :key="index">
                    <td class="eval-no">{{ String(index + 1).padStart(2, '0') }}</td>
                    <td class="eval-idea">{{ (row.mock && row.mock.idea) || (row.real && row.real.idea) || '—' }}</td>
                    <td v-for="(task, idx) in [row.mock, row.real]" :key="idx" class="eval-cell" :class="{ muted: !task }"
                        :data-label="idx === 0 ? 'Mock 表现' : '真实模型表现'">
                      <template v-if="task">
                        <span class="eval-pill" :class="task.success ? (task.firstPass ? 'ok' : 'retry') : 'fail'">
                          {{ task.success ? (task.firstPass ? '一次通过' : `重试 ${task.attempts - 1} 次后通过`) : '未通过' }}
                        </span>
                        <small>{{ task.attempts }} 次 · {{ secText(task.latencyMs) }}{{ task.auditStatus === 'DEVIATION' ? ' · 营养待核' : '' }}</small>
                      </template>
                      <template v-else>—</template>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>
        </template>
      </div>
    </template>
  </div>
</template>
