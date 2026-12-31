import { api } from '../api.js';
import { icon, esc, toast, confirmDialog, formatDate } from '../ui.js';

const VARIABLES = [
  ['{{idea}}', '菜品想法 / 目标'],
  ['{{ingredients}}', '现有食材，顿号分隔'],
  ['{{cuisine}}', '菜系偏好'],
  ['{{taste}}', '口味偏好'],
  ['{{difficulty}}', '难度要求'],
  ['{{servings}}', '用餐人数，必须与生成结果一致'],
  ['{{mealType}}', '餐次'],
  ['{{maxCalories}}', '每份热量上限'],
  ['{{maxMinutes}}', '准备 + 烹饪的总时长上限'],
  ['{{dietary}}', '饮食限制，顿号分隔'],
  ['{{avoid}}', '忌口 / 过敏食材，顿号分隔'],
  ['{{extra}}', '补充要求'],
];

export async function renderPrompt(view, ctx) {
  ctx.setTitle('写作设置');
  if (ctx.state.user.role !== 'ADMIN') {
    view.innerHTML = `
      <div class="page">
        <div class="error-state">
          <div class="error-emoji">🔐</div>
          <h3>仅管理员可以访问</h3>
          <p>提示词模板属于系统级配置。普通用户仍然可以正常生成、收藏和管理自己的菜谱。</p>
          <a class="btn btn-primary" href="#/dashboard">回到工作台</a>
        </div>
      </div>`;
    return;
  }

  view.innerHTML = `<div class="page-loading"><span class="spinner"></span><p>正在读取当前提示词模板…</p></div>`;
  let prompt;
  try {
    prompt = await api.getPrompt();
  } catch (error) {
    if (!ctx.isCurrent()) return;
    view.innerHTML = `
      <div class="page"><div class="error-state"><div class="error-emoji">⚙️</div>
      <h3>提示词模板加载失败</h3><p>${esc(error.message || '请稍后重试')}</p>
      <button type="button" class="btn btn-primary" id="prompt-retry">${icon('refresh', 15)} 重新加载</button></div></div>`;
    const retry = view.querySelector('#prompt-retry');
    if (retry) retry.addEventListener('click', () => renderPrompt(view, ctx));
    return;
  }
  if (!ctx.isCurrent()) return;

  view.innerHTML = `
    <div class="page prompt-page">
      <header class="page-head">
        <div>
          <span class="eyebrow">后台设置 · 管理员</span>
          <h1>写作设置</h1>
          <p class="page-sub">这里保存着写菜谱时给模型的说明文字。改了以后保存，下一次写菜谱就会按新的说明来。</p>
        </div>
        <div class="page-actions">
          <span class="version-pill" id="prompt-version">${icon('sliders', 14)} 当前版本 v${prompt.version}</span>
        </div>
      </header>

      <div class="prompt-grid">
        <form id="prompt-form" class="panel prompt-editor" novalidate>
          <div class="form-row form-row-4">
            <div class="field prompt-name-field">
              <label class="field-label" for="p-name">模板名称</label>
              <input id="p-name" class="input" type="text" maxlength="60" value="${esc(prompt.name)}">
            </div>
            <div class="field">
              <label class="field-label" for="p-temperature">Temperature <small>0 – 1.5</small></label>
              <div class="range-wrap">
                <input id="p-temperature" type="range" min="0" max="1.5" step="0.05" value="${esc(prompt.temperature)}">
                <output id="temp-value">${Number(prompt.temperature).toFixed(2)}</output>
              </div>
            </div>
            <div class="field">
              <label class="field-label" for="p-max-tokens">Max Tokens <small>200 – 8000</small></label>
              <input id="p-max-tokens" class="input" type="number" min="200" max="8000" step="100" value="${esc(prompt.maxTokens)}">
            </div>
            <div class="field">
              <span class="field-label">最近保存</span>
              <div class="readonly-value">${formatDate(prompt.updatedAt)}</div>
            </div>
          </div>

          <div class="field">
            <div class="field-label-row">
              <label class="field-label" for="p-system">系统提示词 <small>角色设定 + 硬性规则 + JSON Schema</small></label>
              <span class="char-count" id="system-count"></span>
            </div>
            <textarea id="p-system" class="textarea code-textarea" rows="22" spellcheck="false">${esc(prompt.systemPrompt)}</textarea>
          </div>

          <div class="field">
            <div class="field-label-row">
              <label class="field-label" for="p-user">用户提示词模板 <small>使用 {{变量名}} 注入本次请求的约束</small></label>
              <span class="char-count" id="user-count"></span>
            </div>
            <textarea id="p-user" class="textarea code-textarea" rows="14" spellcheck="false">${esc(prompt.userPromptTemplate)}</textarea>
          </div>

          <div class="form-error" id="prompt-error" hidden></div>
          <div class="prompt-actions">
            <button type="submit" class="btn btn-primary btn-lg" id="prompt-save">${icon('save', 17)} 保存并发布新版本</button>
            <button type="button" class="btn btn-ghost" id="prompt-reset">${icon('refresh', 16)} 恢复默认模板</button>
          </div>
        </form>

        <aside class="prompt-aside">
          <section class="panel prompt-side-card">
            <h3>${icon('sliders', 17)} 可用变量</h3>
            <p class="side-hint">在“用户提示词模板”中使用双花括号占位，如 {{idea}}；生成时会被替换为本次请求的真实内容。</p>
            <ul class="variable-list">
              ${VARIABLES.map(([key, desc]) => `<li><code>${esc(key)}</code><span>${esc(desc)}</span></li>`).join('')}
            </ul>
          </section>
          <section class="panel prompt-side-card guard-card">
            <h3>${icon('shield', 17)} 代码层的硬性兜底</h3>
            <p class="side-hint">提示词可以优化表达，但安全与约束不只依赖模型自觉。无论模板怎么改，下面这些规则都会在解析后由 Java 代码再次校验：</p>
            <ul class="guard-list">
              <li>返回内容必须是合法 JSON，且字段完整、数量合理</li>
              <li>忌口食材不能出现在菜名、简介、食材、备注或步骤中</li>
              <li>素食、纯素、无麸质、清真、不吃辣等饮食限制按禁忌词表检查</li>
              <li>份数、难度、时长上限、每份热量上限必须与需求一致</li>
              <li>校验不通过时，把错误原因带回给模型自动重试；仍失败则记录为 FAILED</li>
            </ul>
          </section>
          <section class="panel prompt-side-card note-card">
            <h3>${icon('info', 17)} 版本说明</h3>
            <p class="side-hint">每次保存或恢复默认都会让版本号自动 +1；生成记录中会保存当时使用的 promptVersion，便于对比不同提示词的效果与成功率。</p>
          </section>
        </aside>
      </div>
    </div>`;

  const $ = (selector) => view.querySelector(selector);
  const form = $('#prompt-form');
  const errorBox = $('#prompt-error');
  const saveButton = $('#prompt-save');
  const versionPill = $('#prompt-version');
  const systemInput = $('#p-system');
  const userInput = $('#p-user');
  const tempInput = $('#p-temperature');

  const updateCounts = () => {
    $('#system-count').textContent = `${systemInput.value.length} 字符`;
    $('#user-count').textContent = `${userInput.value.length} 字符`;
  };
  const updateTemp = () => {
    $('#temp-value').textContent = Number(tempInput.value).toFixed(2);
  };
  updateCounts();
  updateTemp();
  systemInput.addEventListener('input', updateCounts);
  userInput.addEventListener('input', updateCounts);
  tempInput.addEventListener('input', updateTemp);

  const showError = (message) => {
    errorBox.hidden = false;
    errorBox.innerHTML = `${icon('alert', 15)} <span>${esc(message)}</span>`;
    errorBox.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  };
  const hideError = () => {
    errorBox.hidden = true;
    errorBox.textContent = '';
  };

  const applyPrompt = (next) => {
    prompt = next;
    $('#p-name').value = next.name;
    systemInput.value = next.systemPrompt;
    userInput.value = next.userPromptTemplate;
    tempInput.value = next.temperature;
    $('#p-max-tokens').value = next.maxTokens;
    versionPill.innerHTML = `${icon('sliders', 14)} 当前版本 v${next.version}`;
    updateCounts();
    updateTemp();
  };

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (saveButton.disabled) return;
    hideError();
    const name = $('#p-name').value.trim();
    const systemPrompt = systemInput.value.trim();
    const userPromptTemplate = userInput.value.trim();
    const temperature = Number(tempInput.value);
    const maxTokens = Number($('#p-max-tokens').value);
    if (!name) {
      showError('模板名称不能为空。');
      return;
    }
    if (!systemPrompt) {
      showError('系统提示词不能为空。');
      return;
    }
    if (!userPromptTemplate) {
      showError('用户提示词模板不能为空。');
      return;
    }
    if (!Number.isFinite(temperature) || temperature < 0 || temperature > 1.5) {
      showError('Temperature 应在 0 到 1.5 之间。');
      return;
    }
    if (!Number.isInteger(maxTokens) || maxTokens < 200 || maxTokens > 8000) {
      showError('Max Tokens 应为 200 到 8000 之间的整数。');
      return;
    }
    saveButton.disabled = true;
    const original = saveButton.innerHTML;
    saveButton.innerHTML = `<span class="spinner spinner-light"></span> 正在保存…`;
    try {
      const next = await api.updatePrompt({ name, systemPrompt, userPromptTemplate, temperature, maxTokens });
      if (!ctx.isCurrent()) return;
      applyPrompt(next);
      toast(`提示词已保存为 v${next.version}，新生成立即生效`, 'success');
    } catch (error) {
      if (error.status === 401) return;
      showError(error.message || '保存失败，请稍后重试');
    } finally {
      if (ctx.isCurrent()) {
        saveButton.innerHTML = original;
        saveButton.disabled = false;
      }
    }
  });

  $('#prompt-reset').addEventListener('click', async () => {
    const ok = await confirmDialog({
      title: '恢复默认提示词模板？',
      message: '当前的自定义提示词将被内置的默认模板覆盖，版本号会自动 +1。已保存的其他数据不受影响。',
      confirmText: '恢复默认',
      danger: false,
    });
    if (!ok) return;
    try {
      const next = await api.resetPrompt();
      if (!ctx.isCurrent()) return;
      applyPrompt(next);
      toast(`已恢复默认模板（v${next.version}）`, 'success');
    } catch (error) {
      if (error.status === 401) return;
      showError(error.message || '恢复默认模板失败');
    }
  });
}
