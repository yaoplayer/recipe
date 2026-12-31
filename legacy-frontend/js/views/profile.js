import { api } from '../api.js';
import { icon, esc, recipeCard, bindFavButtons, toast, formatDate } from '../ui.js';

export async function renderProfile(view, ctx, idParam) {
  ctx.setTitle('厨友主页');
  const userId = Number(idParam);
  if (!Number.isFinite(userId) || userId <= 0) {
    view.innerHTML = `<div class="page"><div class="error-state"><div class="error-emoji">🍵</div><h3>没有找到这位厨友</h3><p>链接中的用户编号不正确。</p><a class="btn btn-primary" href="#/community">回到社区</a></div></div>`;
    return;
  }
  view.innerHTML = `<div class="page-loading"><span class="spinner"></span><p>正在拜访这位厨友的主页…</p></div>`;

  let profile;
  try {
    profile = await api.getUserProfile(userId);
  } catch (error) {
    if (!ctx.isCurrent()) return;
    if (error.status === 404) {
      view.innerHTML = `<div class="page"><div class="error-state"><div class="error-emoji">🍵</div><h3>这位厨友不在</h3><p>${esc(error.message || '该用户可能不存在或已注销。')}</p><a class="btn btn-primary" href="#/community">回到社区</a></div></div>`;
      ctx.setTitle('找不到厨友');
      return;
    }
    throw error;
  }
  if (!ctx.isCurrent()) return;
  ctx.setTitle(profile.nickname);

  const initial = Array.from(profile.nickname || '厨')[0] || '厨';
  const roleLabel = profile.role === 'ADMIN' ? '系统管理员' : '拾味厨友';
  const joined = formatDate(profile.createdAt, false);

  view.innerHTML = `
    <div class="page profile-page">
      <div class="detail-topbar">
        <a class="back-link" href="#/community">${icon('arrowLeft', 16)} 返回社区</a>
      </div>

      <section class="panel profile-hero">
        <div class="profile-avatar" aria-hidden="true">${esc(initial)}</div>
        <div class="profile-main">
          <span class="eyebrow">${roleLabel}</span>
          <h1>${esc(profile.nickname)}</h1>
          <p class="page-sub">加入于 ${joined}</p>
          <div class="profile-stats">
            <div><strong>${profile.recipeCount}</strong><span>道菜谱</span></div>
            <div><strong id="profile-followers">${profile.followerCount}</strong><span>粉丝</span></div>
            <div><strong>${profile.followingCount}</strong><span>关注</span></div>
          </div>
        </div>
        <div class="profile-actions">
          ${profile.self
            ? `<a class="btn btn-ghost" href="#/favorites">${icon('heart', 16)} 我的收藏</a>`
            : `<button type="button" class="btn ${profile.following ? 'btn-ghost' : 'btn-primary'}" id="follow-btn" aria-pressed="${profile.following}">${profile.following ? '已关注' : '关注'}</button>`}
        </div>
      </section>

      <section class="profile-recipes">
        <div class="section-head">
          <div><span class="eyebrow">TA 的菜谱</span><h2>发布的菜谱</h2></div>
          <span class="soft-pill">${profile.recipeCount} 道</span>
        </div>
        ${profile.recipes && profile.recipes.length
          ? `<div class="recipe-grid" id="profile-grid">${profile.recipes.map(recipeCard).join('')}</div>`
          : `<div class="panel empty-state profile-empty"><div class="empty-emoji" aria-hidden="true">🍳</div><h3>还没有发布菜谱</h3><p>等 TA 写出第一道菜谱吧。</p></div>`}
      </section>
    </div>`;

  const grid = view.querySelector('#profile-grid');
  if (grid) bindFavButtons(grid, () => {});

  const followBtn = view.querySelector('#follow-btn');
  if (followBtn) {
    followBtn.addEventListener('click', async () => {
      if (followBtn.disabled) return;
      followBtn.disabled = true;
      try {
        const res = await api.toggleFollow(profile.id);
        if (!ctx.isCurrent()) return;
        profile.following = res.following;
        followBtn.classList.toggle('btn-primary', !res.following);
        followBtn.classList.toggle('btn-ghost', res.following);
        followBtn.textContent = res.following ? '已关注' : '关注';
        followBtn.setAttribute('aria-pressed', String(res.following));
        view.querySelector('#profile-followers').textContent = String(res.followerCount);
        toast(res.following ? '已关注这位厨友' : '已取消关注', 'success');
      } catch (error) {
        if (ctx.isCurrent()) toast(error.message || '操作失败，请稍后再试', 'error');
      } finally {
        followBtn.disabled = false;
      }
    });
  }
}
