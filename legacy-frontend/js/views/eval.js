import { api } from '../api.js';
import { icon, esc, toast, formatDate } from '../ui.js';

function pct(value) {
  return `${Number(value || 0).toFixed(1)}%`;
}

function secText(ms) {
  if (ms == null) return '—';
  return ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(1)} s`;
}

function reportCard(report, kind, available) {
  const isReal = kind === 'real';
  const title = isReal ? '真实模型' : '离线 Mock';
  const sub = isReal
    ? (available ? (report ? report.model || '—' : '当前配置的真实模型') : '未启用（需 LLM_MOCK=false 且配置 LLM_API_KEY）')
    : '内置示例库 · 零 Token';
  if (!report) {
    return `
      <article class="eval-card ${isReal ? 'is-real' : 'is-mock'}">
        <div class="eval-card-head">
          <div><span class="eyebrow">${isReal ? 'Real model' : 'Mock'}</span><h2>${title}</h2></div>
          <span class="eval-badge">${isReal ? '真实调用' : '离线演示'}</span>
        </div>
        <div class="eval-empty">
          <p>${isReal && !available ? '当前环境未启用真实模型，无法评测。' : '还没有评测记录，点上方按钮开始跑一轮。'}</p>
          <small>${esc(sub)}</small>
        </div>
      </article>`;
  }
  return `
    <article class="eval-card ${isReal ? 'is-real' : 'is-mock'}">
      <div class="eval-card-head">
        <div><span class="eyebrow">${isReal ? 'Real model' : 'Mock'}</span><h2>${title}</h2><p class="eval-sub">${esc(sub)}</p></div>
        <div class="eval-score">
          <strong>${Number(report.passRate || 0).toFixed(0)}<small>%</small></strong>
          <span>通过率</span>
        </div>
      </div>
      <dl class="eval-metrics">
        <div><dt>一次通过率</dt><dd>${pct(report.firstPassRate)}</dd><small>${report.firstPass} / ${report.total} 道一次写成</small></div>
        <div><dt>最终通过</dt><dd>${report.passed} / ${report.total}</dd><small>带错重试后通过数</small></div>
        <div><dt>平均尝试</dt><dd>${Number(report.avgAttempts || 0).toFixed(2)}</dd><small>含首次调用</small></div>
        <div><dt>平均耗时</dt><dd>${secText(report.avgLatencyMs)}</dd><small>单条需求端到端</small></div>
        <div><dt>Token 消耗</dt><dd>${report.promptTokens + report.completionTokens}</dd><small>输入 ${report.promptTokens} · 输出 ${report.completionTokens}</small></div>
        <div><dt>营养待核</dt><dd>${report.deviationCount} 道</dd><small>独立核算偏差 &gt; 30%</small></div>
      </dl>
      <footer class="eval-card-foot">${icon('clock', 13)} 最近评测 ${esc(formatDate(report.createdAt))} · ${esc(report.model || '—')}</footer>
    </article>`;
}

function compareTable(mock, real) {
  const rows = [];
  const length = Math.max(mock ? mock.tasks.length : 0, real ? real.tasks.length : 0);
  for (let i = 0; i < length; i += 1) {
    rows.push({ mock: mock && mock.tasks[i], real: real && real.tasks[i] });
  }
  if (!rows.length) return '';
  const cell = (task, label) => {
    if (!task) return `<td class="eval-cell muted" data-label="${label}">—</td>`;
    return `<td class="eval-cell" data-label="${label}">
      <span class="eval-pill ${task.success ? (task.firstPass ? 'ok' : 'retry') : 'fail'}">
        ${task.success ? (task.firstPass ? '一次通过' : `重试 ${task.attempts - 1} 次后通过`) : '未通过'}
      </span>
      <small>${task.attempts} 次 · ${secText(task.latencyMs)}${task.auditStatus === 'DEVIATION' ? ' · 营养待核' : ''}</small>
    </td>`;
  };
  return `
    <section class="panel eval-table-panel">
      <div class="panel-head">
        <div><span class="eyebrow">逐题对照</span><h2>同一批需求的表现</h2></div>
        <span class="soft-pill">${icon('activity', 14)} 固定 10 条任务</span>
      </div>
      <div class="eval-table-wrap">
        <table class="eval-table">
          <thead>
            <tr><th>#</th><th>需求</th><th>Mock 表现</th><th>真实模型表现</th></tr>
          </thead>
          <tbody>
            ${rows.map((row, index) => {
              const idea = (row.mock && row.mock.idea) || (row.real && row.real.idea) || '—';
              return `<tr>
                <td class="eval-no">${String(index + 1).padStart(2, '0')}</td>
                <td class="eval-idea">${esc(idea)}</td>
                ${cell(row.mock, 'Mock 表现')}
                ${cell(row.real, '真实模型表现')}
              </tr>`;
            }).join('')}
          </tbody>
        </table>
      </div>
    </section>`;
}

export async function renderEval(view, ctx) {
  ctx.setTitle('模型评测');
  view.innerHTML = `
    <div class="page eval-page">
      <header class="page-head">
        <div>
          <span class="eyebrow">模型评测 · 管理员</span>
          <h1>Mock 与真实模型对比</h1>
          <p class="page-sub">用固定的 10 条典型需求（含素食、忌口、热量/时长上限、纯素早餐等）分别跑 Mock 与真实模型，走同一套解析、校验、带错重试流水线，比较通过率、重试次数、耗时与 Token 消耗。评测只读取，不会写入菜谱库。</p>
        </div>
        <div class="page-actions">
          <button type="button" class="btn btn-ghost" id="eval-run-mock">${icon('cpu', 16)} Mock 评测</button>
          <button type="button" class="btn btn-primary" id="eval-run-real">${icon('sparkles', 16)} 真实模型评测</button>
        </div>
      </header>

      <div class="eval-note panel">
        ${icon('shield', 16)}
        <p>真实模型评测会产生 Token 费用，请按需点击；建议答辩前跑一次并保留结果。评测结果保存在数据库，刷新页面仍可查看。</p>
      </div>

      <div id="eval-content" class="eval-content">
        <div class="page-loading"><span class="spinner"></span><p>正在读取评测记录…</p></div>
      </div>
    </div>`;

  const content = view.querySelector('#eval-content');
  const mockBtn = view.querySelector('#eval-run-mock');
  const realBtn = view.querySelector('#eval-run-real');
  const loadingText = (label) => `<div class="page-loading eval-loading"><span class="spinner"></span><p>${label}</p></div>`;

  function draw(overview) {
    if (!ctx.isCurrent()) return;
    const { mockLatest, realLatest, realAvailable } = overview;
    if (realBtn) {
      realBtn.disabled = !realAvailable;
      realBtn.title = realAvailable ? '' : '当前环境未启用真实模型（需 LLM_MOCK=false 并配置 LLM_API_KEY）';
    }
    if (!mockLatest && !realLatest) {
      content.innerHTML = `
        <div class="empty-state panel eval-empty-state">
          <div class="empty-emoji" aria-hidden="true">🧪</div>
          <h3>还没有评测记录</h3>
          <p>先点一次“Mock 评测”（几乎瞬时完成、不耗 Token），再视情况跑真实模型对比。</p>
        </div>`;
      return;
    }
    content.innerHTML = `
      <div class="eval-grid">
        ${reportCard(mockLatest, 'mock', true)}
        ${reportCard(realLatest, 'real', realAvailable)}
      </div>
      ${compareTable(mockLatest, realLatest)}`;
  }

  async function load() {
    try {
      const overview = await api.getEvalLatest();
      if (!ctx.isCurrent()) return;
      draw(overview || {});
    } catch (error) {
      if (!ctx.isCurrent()) return;
      content.innerHTML = `
        <div class="empty-state panel">
          <div class="empty-emoji" aria-hidden="true">🧪</div>
          <h3>评测记录加载失败</h3>
          <p>${esc(error.message || '请稍后重试')}</p>
          <div class="empty-actions"><button type="button" class="btn btn-primary" id="eval-retry">${icon('refresh', 15)} 重新加载</button></div>
        </div>`;
      const retry = content.querySelector('#eval-retry');
      if (retry) retry.addEventListener('click', load);
    }
  }

  async function run(provider) {
    if (mockBtn.disabled && realBtn.disabled) return;
    mockBtn.disabled = true;
    realBtn.disabled = true;
    content.innerHTML = loadingText(provider === 'real'
      ? '正在调用真实模型逐条评测，可能需要几十秒到几分钟，请稍候…'
      : '正在运行 Mock 评测…');
    try {
      await api.runEval(provider);
      if (!ctx.isCurrent()) return;
      toast(provider === 'real' ? '真实模型评测完成' : 'Mock 评测完成', 'success');
      await load();
    } catch (error) {
      if (!ctx.isCurrent()) return;
      toast(error.message || '评测失败，请稍后再试', 'error');
      await load();
    } finally {
      if (ctx.isCurrent()) {
        mockBtn.disabled = false;
        const overview = await api.getEvalLatest().catch(() => null);
        if (overview && ctx.isCurrent()) draw(overview);
      }
    }
  }

  mockBtn.addEventListener('click', () => run('mock'));
  realBtn.addEventListener('click', () => run('real'));
  await load();
}
