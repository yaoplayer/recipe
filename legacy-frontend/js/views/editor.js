import { api } from '../api.js';
import { icon, esc, toast } from '../ui.js';

function val(value) {
  return value === null || value === undefined ? '' : String(value);
}

function ingredientRowHtml(item) {
  const data = item || {};
  return `
    <div class="editor-row ingredient-row">
      <input class="input row-name" type="text" maxlength="60" placeholder="食材名称，如 番茄" aria-label="食材名称" value="${esc(val(data.name))}">
      <input class="input row-amount" type="number" step="0.1" min="0" placeholder="用量" aria-label="用量" value="${esc(val(data.amount))}">
      <input class="input row-unit" type="text" maxlength="20" placeholder="单位" aria-label="单位" value="${esc(val(data.unit))}">
      <input class="input row-note" type="text" maxlength="120" placeholder="备注，如 切块" aria-label="备注" value="${esc(val(data.note))}">
      <button type="button" class="icon-btn row-remove" aria-label="删除这项食材" title="删除这项食材">${icon('trash', 16)}</button>
    </div>`;
}

function stepRowHtml(step) {
  const data = step || {};
  return `
    <div class="editor-row step-row">
      <span class="step-row-index">1</span>
      <textarea class="textarea row-action" rows="2" maxlength="500" placeholder="写清楚这一步做什么，比如：番茄切块，鸡蛋打散。">${esc(val(data.action))}</textarea>
      <div class="step-duration">
        <input class="input row-duration" type="number" min="0" max="1440" placeholder="时长" aria-label="步骤时长（分钟）" value="${esc(val(data.durationMinutes))}">
        <span>分钟</span>
      </div>
      <button type="button" class="icon-btn row-remove" aria-label="删除这一步" title="删除这一步">${icon('trash', 16)}</button>
    </div>`;
}

export async function renderEditor(view, ctx, idParam) {
  const editing = idParam !== null && idParam !== undefined && idParam !== '';
  ctx.setTitle(editing ? '编辑菜谱' : '手动录入');
  view.innerHTML = `<div class="page-loading"><span class="spinner"></span><p>正在准备编辑器…</p></div>`;

  let detail = null;
  if (editing) {
    detail = await api.getRecipe(idParam);
    if (!ctx.isCurrent()) return;
    if (!detail.editable) {
      view.innerHTML = `
        <div class="page">
          <div class="error-state">
            <div class="error-emoji">🔒</div>
            <h3>这道菜谱暂时不能编辑</h3>
            <p>只有菜谱的作者或管理员可以修改它。你仍然可以查看完整做法，或生成一份属于自己的菜谱。</p>
            <a class="btn btn-primary" href="#/recipes/${detail.id}">查看菜谱</a>
          </div>
        </div>`;
      return;
    }
  }

  const ingredients = detail ? detail.ingredients : [{}, {}];
  const steps = detail ? detail.steps : [{}, {}];
  const backHref = detail ? `#/recipes/${detail.id}` : '#/recipes';

  view.innerHTML = `
    <div class="page editor-page">
      <div class="detail-topbar">
        <a class="back-link" href="${backHref}">${icon('arrowLeft', 16)} ${editing ? '返回菜谱详情' : '返回菜谱库'}</a>
      </div>
      <header class="page-head">
        <div>
          <span class="eyebrow">${editing ? '修改菜谱' : '手写菜谱'}</span>
          <h1>${editing ? '修改菜谱' : '手写一份菜谱'}</h1>
          <p class="page-sub">${editing ? '修改食材与步骤后保存，更新会立即生效。' : '把你的拿手菜写下来。手写菜谱和写出来的菜谱放在同一个菜谱本里，方便统一查找和管理。'}</p>
        </div>
      </header>

      <form id="recipe-form" class="editor-layout" novalidate>
        <div class="editor-main">
          <section class="panel editor-panel">
            <div class="panel-title-row"><div><span class="eyebrow">基本资料</span><h2>基本信息</h2></div></div>
            <div class="field">
              <label class="field-label" for="f-title">菜谱标题 <em>*</em></label>
              <input id="f-title" class="input input-lg" type="text" maxlength="80" placeholder="给这道菜起个名字" value="${esc(val(detail && detail.title))}">
            </div>
            <div class="field">
              <label class="field-label" for="f-summary">一句话简介 <small>选填，不超过 500 字</small></label>
              <textarea id="f-summary" class="textarea" rows="2" maxlength="500" placeholder="用一两句话介绍这道菜的风味与亮点。">${esc(val(detail && detail.summary))}</textarea>
            </div>
            <div class="form-row form-row-4">
              <div class="field">
                <label class="field-label" for="f-cuisine">菜系</label>
                <input id="f-cuisine" class="input" type="text" maxlength="30" list="cuisine-list" placeholder="家常菜" value="${esc(val(detail && detail.cuisine))}">
                <datalist id="cuisine-list">
                  <option value="家常菜"></option><option value="川菜"></option><option value="粤菜"></option>
                  <option value="湘菜"></option><option value="鲁菜"></option><option value="苏菜"></option><option value="浙菜"></option>
                  <option value="闽菜"></option><option value="徽菜"></option><option value="东北菜"></option><option value="西北菜"></option>
                  <option value="云南菜"></option><option value="日韩料理"></option><option value="东南亚菜"></option>
                  <option value="西餐"></option><option value="轻食"></option><option value="早餐"></option><option value="其他"></option>
                </datalist>
              </div>
              <div class="field">
                <label class="field-label" for="f-difficulty">难度</label>
                <select id="f-difficulty" class="select">
                  ${['简单', '中等', '进阶'].map((level) => `<option value="${level}" ${(detail ? detail.difficulty : '中等') === level ? 'selected' : ''}>${level}</option>`).join('')}
                </select>
              </div>
              <div class="field">
                <label class="field-label" for="f-prep">准备时间 <small>分钟</small></label>
                <input id="f-prep" class="input" type="number" min="0" max="1440" step="1" placeholder="10" value="${esc(val(detail && detail.prepMinutes))}">
              </div>
              <div class="field">
                <label class="field-label" for="f-cook">烹饪时间 <small>分钟</small></label>
                <input id="f-cook" class="input" type="number" min="0" max="1440" step="1" placeholder="20" value="${esc(val(detail && detail.cookMinutes))}">
              </div>
            </div>
            <div class="form-row form-row-4">
              <div class="field">
                <label class="field-label" for="f-servings">份量 <small>人份</small></label>
                <input id="f-servings" class="input" type="number" min="1" max="20" step="1" placeholder="2" value="${esc(val(detail ? detail.servings : 2))}">
              </div>
              <div class="field">
                <label class="field-label" for="f-calories">每份热量 <small>kcal</small></label>
                <input id="f-calories" class="input" type="number" min="0" max="5000" step="1" placeholder="选填" value="${esc(val(detail && detail.caloriesPerServing))}">
              </div>
              <div class="field">
                <label class="field-label" for="f-protein">蛋白质 <small>g / 份</small></label>
                <input id="f-protein" class="input" type="number" min="0" max="1000" step="0.1" placeholder="选填" value="${esc(val(detail && detail.proteinPerServing))}">
              </div>
              <div class="field">
                <label class="field-label" for="f-carbs">碳水 <small>g / 份</small></label>
                <input id="f-carbs" class="input" type="number" min="0" max="1000" step="0.1" placeholder="选填" value="${esc(val(detail && detail.carbsPerServing))}">
              </div>
            </div>
            <div class="form-row form-row-2">
              <div class="field">
                <label class="field-label" for="f-fat">脂肪 <small>g / 份</small></label>
                <input id="f-fat" class="input" type="number" min="0" max="1000" step="0.1" placeholder="选填" value="${esc(val(detail && detail.fatPerServing))}">
              </div>
              <div class="field">
                <label class="field-label" for="f-tags">标签 <small>用逗号分隔，最多 10 个</small></label>
                <input id="f-tags" class="input" type="text" placeholder="快手菜, 下饭菜, 蛋奶素" value="${esc(detail ? (detail.tags || []).join(', ') : '')}">
              </div>
            </div>
          </section>

          <section class="panel editor-panel">
            <div class="section-head">
              <div><span class="eyebrow">食材</span><h2>食材清单</h2><p>用量可以填数字或留空表示“适量”。</p></div>
              <button type="button" class="btn btn-ghost btn-sm" id="add-ingredient">${icon('plus', 15)} 添加食材</button>
            </div>
            <div class="editor-rows ingredient-rows" id="ingredient-rows">
              ${ingredients.map(ingredientRowHtml).join('')}
            </div>
          </section>

          <section class="panel editor-panel">
            <div class="section-head">
              <div><span class="eyebrow">步骤</span><h2>烹饪步骤</h2><p>按实际操作顺序填写，每一步写清楚火力、动作和时间。</p></div>
              <button type="button" class="btn btn-ghost btn-sm" id="add-step">${icon('plus', 15)} 添加步骤</button>
            </div>
            <div class="editor-rows step-rows" id="step-rows">
              ${steps.map(stepRowHtml).join('')}
            </div>
          </section>

          <section class="panel editor-panel">
            <div class="panel-title-row"><div><span class="eyebrow">小贴士</span><h2>小贴士</h2></div></div>
            <div class="field">
              <label class="field-label" for="f-tips">每行一条小贴士 <small>选填，最多 10 条</small></label>
              <textarea id="f-tips" class="textarea" rows="4" placeholder="例如：番茄选熟透的，更容易炒出沙。">${esc(detail ? (detail.tips || []).join('\n') : '')}</textarea>
            </div>
          </section>
        </div>

        <aside class="editor-aside">
          <section class="panel editor-side-card">
            <h3>${icon('info', 17)} 保存前检查</h3>
            <ul>
              <li>菜谱标题和至少一项食材是必填的。</li>
              <li>用量为空时，请把单位写为“适量”。</li>
              <li>至少填写一个步骤，步骤顺序就是实际下锅顺序。</li>
              <li>保存后菜谱会立即出现在菜谱库中，可以随时回来编辑或删除。</li>
            </ul>
            <div class="form-error" id="editor-error" hidden></div>
            <div class="editor-submit">
              <button type="submit" class="btn btn-primary btn-lg" id="editor-submit">${icon('save', 17)} ${editing ? '保存修改' : '保存菜谱'}</button>
              <a class="btn btn-ghost" href="${backHref}">取消</a>
            </div>
          </section>
        </aside>
      </form>
    </div>`;

  const $ = (selector) => view.querySelector(selector);
  const form = $('#recipe-form');
  const errorBox = $('#editor-error');
  const submitBtn = $('#editor-submit');
  const ingredientRows = $('#ingredient-rows');
  const stepRows = $('#step-rows');

  const showError = (message) => {
    errorBox.hidden = false;
    errorBox.innerHTML = `${icon('alert', 15)} <span>${esc(message)}</span>`;
    errorBox.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  };
  const hideError = () => {
    errorBox.hidden = true;
    errorBox.textContent = '';
  };

  const renumberSteps = () => {
    stepRows.querySelectorAll('.step-row').forEach((row, index) => {
      row.querySelector('.step-row-index').textContent = String(index + 1);
    });
  };

  const bindRowContainer = (container) => {
    container.addEventListener('click', (event) => {
      const remove = event.target.closest('.row-remove');
      if (!remove) return;
      const row = remove.closest('.editor-row');
      if (row) row.remove();
      renumberSteps();
    });
  };
  bindRowContainer(ingredientRows);
  bindRowContainer(stepRows);

  $('#add-ingredient').addEventListener('click', () => {
    ingredientRows.insertAdjacentHTML('beforeend', ingredientRowHtml({}));
    const rows = ingredientRows.querySelectorAll('.ingredient-row');
    const last = rows[rows.length - 1];
    if (last) last.querySelector('.row-name').focus();
  });
  $('#add-step').addEventListener('click', () => {
    stepRows.insertAdjacentHTML('beforeend', stepRowHtml({}));
    renumberSteps();
    const rows = stepRows.querySelectorAll('.step-row');
    const last = rows[rows.length - 1];
    if (last) last.querySelector('.row-action').focus();
  });

  const inputValue = (selector) => {
    const el = $(selector);
    return el ? el.value.trim() : '';
  };
  const numberOrNull = (raw, label, options = {}) => {
    if (raw === '') return null;
    const value = Number(raw);
    if (!Number.isFinite(value)) throw new Error(`${label}必须是数字`);
    if (options.integer && !Number.isInteger(value)) throw new Error(`${label}必须是整数`);
    if (options.min !== undefined && value < options.min) throw new Error(`${label}不能小于 ${options.min}`);
    if (options.max !== undefined && value > options.max) throw new Error(`${label}不能大于 ${options.max}`);
    return value;
  };

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (submitBtn.disabled) return;
    hideError();
    try {
      const title = inputValue('#f-title');
      if (!title) {
        showError('请填写菜谱标题。');
        $('#f-title').focus();
        return;
      }

      const ingredientPayload = [];
      ingredientRows.querySelectorAll('.ingredient-row').forEach((row, index) => {
        const name = row.querySelector('.row-name').value.trim();
        const amountRaw = row.querySelector('.row-amount').value.trim();
        const unit = row.querySelector('.row-unit').value.trim();
        const note = row.querySelector('.row-note').value.trim();
        if (!name && !amountRaw && !unit && !note) return;
        if (!name) throw new Error(`第 ${index + 1} 项食材缺少名称`);
        let amount = null;
        if (amountRaw !== '') {
          amount = Number(amountRaw);
          if (!Number.isFinite(amount) || amount <= 0) throw new Error(`食材「${name}」的用量必须大于 0`);
        }
        ingredientPayload.push({ name, amount, unit: unit || null, note: note || null });
      });
      if (ingredientPayload.length === 0) {
        showError('至少需要一项食材。');
        return;
      }

      const stepPayload = [];
      stepRows.querySelectorAll('.step-row').forEach((row, index) => {
        const action = row.querySelector('.row-action').value.trim();
        const durationRaw = row.querySelector('.row-duration').value.trim();
        if (!action) {
          if (durationRaw !== '') throw new Error(`第 ${index + 1} 步缺少操作内容`);
          return;
        }
        let durationMinutes = null;
        if (durationRaw !== '') {
          durationMinutes = Number(durationRaw);
          if (!Number.isFinite(durationMinutes) || !Number.isInteger(durationMinutes)
              || durationMinutes < 0 || durationMinutes > 1440) {
            throw new Error(`第 ${index + 1} 步的时长应为 0 到 1440 分钟的整数`);
          }
        }
        stepPayload.push({ action, durationMinutes });
      });
      if (stepPayload.length === 0) {
        showError('至少需要填写一个步骤。');
        return;
      }

      const payload = {
        title,
        summary: inputValue('#f-summary') || null,
        cuisine: inputValue('#f-cuisine') || null,
        difficulty: $('#f-difficulty').value,
        prepMinutes: numberOrNull(inputValue('#f-prep'), '准备时间', { integer: true, min: 0, max: 1440 }),
        cookMinutes: numberOrNull(inputValue('#f-cook'), '烹饪时间', { integer: true, min: 0, max: 1440 }),
        servings: numberOrNull(inputValue('#f-servings'), '份量', { integer: true, min: 1, max: 20 }),
        caloriesPerServing: numberOrNull(inputValue('#f-calories'), '每份热量', { integer: true, min: 0, max: 5000 }),
        proteinPerServing: numberOrNull(inputValue('#f-protein'), '蛋白质', { min: 0, max: 1000 }),
        fatPerServing: numberOrNull(inputValue('#f-fat'), '脂肪', { min: 0, max: 1000 }),
        carbsPerServing: numberOrNull(inputValue('#f-carbs'), '碳水', { min: 0, max: 1000 }),
        tags: inputValue('#f-tags').split(/[,，]/).map((tag) => tag.trim()).filter(Boolean),
        tips: inputValue('#f-tips').split(/\r?\n/).map((tip) => tip.trim()).filter(Boolean),
        ingredients: ingredientPayload,
        steps: stepPayload,
      };

      submitBtn.disabled = true;
      const originalHtml = submitBtn.innerHTML;
      submitBtn.innerHTML = `<span class="spinner spinner-light"></span> 正在保存…`;
      try {
        const saved = editing
          ? await api.updateRecipe(detail.id, payload)
          : await api.createRecipe(payload);
        if (!ctx.isCurrent()) return;
        toast(editing ? '菜谱已更新' : '菜谱已保存到菜谱库', 'success');
        ctx.navigate(`#/recipes/${saved.id}`);
      } catch (error) {
        submitBtn.innerHTML = originalHtml;
        submitBtn.disabled = false;
        if (error.status === 401) return;
        showError(error.message || '保存失败，请稍后重试');
      }
    } catch (error) {
      showError(error.message || '请检查表单内容');
    }
  });

  renumberSteps();
}
