const TOKEN_KEY = 'shiwu_ai_token';

let token = '';
let unauthorizedHandler = null;

try {
  token = localStorage.getItem(TOKEN_KEY) || '';
} catch (e) {
  token = '';
}

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.name = 'ApiError';
    this.status = status || 0;
  }
}

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

function saveToken(value) {
  token = value || '';
  try {
    if (token) {
      localStorage.setItem(TOKEN_KEY, token);
    } else {
      localStorage.removeItem(TOKEN_KEY);
    }
  } catch (e) {
    // 无痕模式等场景下 localStorage 不可用，仍然允许本次会话使用内存 token
  }
}

function buildQuery(params) {
  const search = new URLSearchParams();
  Object.keys(params || {}).forEach((key) => {
    const value = params[key];
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, value);
    }
  });
  const query = search.toString();
  return query ? `?${query}` : '';
}

async function request(path, options = {}) {
  const method = options.method || 'GET';
  const headers = {};
  let body;
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(options.body);
  }
  if (options.auth !== false && token) {
    headers.Authorization = `Bearer ${token}`;
  }
  let response;
  try {
    response = await fetch(path, {
      method,
      headers,
      body,
    });
  } catch (e) {
    throw new ApiError('无法连接服务器，请确认后端服务已启动', 0);
  }
  if (!response.ok) {
    let message = `请求失败（HTTP ${response.status}）`;
    try {
      const payload = await response.json();
      if (payload && payload.message) {
        message = payload.message;
      }
    } catch (e) {
      // 非 JSON 错误响应，保留默认信息
    }
    if (response.status === 401 && options.auth !== false) {
      if (typeof unauthorizedHandler === 'function') {
        unauthorizedHandler();
      }
    }
    throw new ApiError(message, response.status);
  }
  if (options.raw) {
    return response;
  }
  let payload;
  try {
    payload = await response.json();
  } catch (e) {
    throw new ApiError('服务器返回了无法识别的数据', response.status);
  }
  if (payload && typeof payload === 'object' && Object.prototype.hasOwnProperty.call(payload, 'data')) {
    return payload.data;
  }
  return payload;
}

function downloadName(response, fallback) {
  const header = response.headers.get('content-disposition') || '';
  const utf8Match = /filename\*=UTF-8''([^;]+)/i.exec(header);
  if (utf8Match) {
    try {
      return decodeURIComponent(utf8Match[1]);
    } catch (e) {
      // ignore
    }
  }
  const plainMatch = /filename="?([^";]+)"?/i.exec(header);
  return plainMatch ? plainMatch[1] : fallback;
}

export const api = {
  hasToken() {
    return Boolean(token);
  },
  getToken() {
    return token;
  },
  clearToken() {
    saveToken('');
  },

  async login(payload) {
    const data = await request('/api/auth/login', { method: 'POST', body: payload, auth: false });
    saveToken(data.token);
    return data;
  },
  async register(payload) {
    const data = await request('/api/auth/register', { method: 'POST', body: payload, auth: false });
    saveToken(data.token);
    return data;
  },
  me() {
    return request('/api/auth/me');
  },
  async logout() {
    try {
      await request('/api/auth/logout', { method: 'POST' });
    } finally {
      saveToken('');
    }
  },
  health() {
    return request('/api/health', { auth: false });
  },

  overview() {
    return request('/api/stats/overview');
  },

  listRecipes(params) {
    return request(`/api/recipes${buildQuery(params)}`);
  },
  getRecipe(id) {
    return request(`/api/recipes/${id}`);
  },
  createRecipe(payload) {
    return request('/api/recipes', { method: 'POST', body: payload });
  },
  updateRecipe(id, payload) {
    return request(`/api/recipes/${id}`, { method: 'PUT', body: payload });
  },
  deleteRecipe(id) {
    return request(`/api/recipes/${id}`, { method: 'DELETE' });
  },
  toggleFavorite(id) {
    return request(`/api/recipes/${id}/favorite`, { method: 'POST' });
  },
  toggleLike(id) {
    return request(`/api/recipes/${id}/like`, { method: 'POST' });
  },
  listComments(id) {
    return request(`/api/recipes/${id}/comments`);
  },
  addComment(id, payload) {
    return request(`/api/recipes/${id}/comments`, { method: 'POST', body: payload });
  },
  deleteComment(commentId) {
    return request(`/api/comments/${commentId}`, { method: 'DELETE' });
  },
  toggleFollow(userId) {
    return request(`/api/users/${userId}/follow`, { method: 'POST' });
  },
  getUserProfile(userId) {
    return request(`/api/users/${userId}/profile`);
  },
  getCommunityFeed(params) {
    return request(`/api/community/feed${buildQuery(params)}`);
  },
  async exportRecipe(id) {
    const response = await request(`/api/recipes/${id}/export`, { raw: true });
    const blob = await response.blob();
    return { blob, filename: downloadName(response, `recipe-${id}.md`) };
  },
  reviseRecipe(id, payload) {
    return request(`/api/recipes/${id}/revise`, { method: 'POST', body: payload });
  },
  getRecipeOrigin(id) {
    return request(`/api/recipes/${id}/origin`);
  },
  getRecipeVersions(id) {
    return request(`/api/recipes/${id}/versions`);
  },
  getSimilarRecipes(id, limit = 4) {
    return request(`/api/recipes/${id}/similar?limit=${limit}`);
  },

  getPreferences() {
    return request('/api/preferences');
  },
  savePreferences(payload) {
    return request('/api/preferences', { method: 'PUT', body: payload });
  },

  generate(payload) {
    return request('/api/generations', { method: 'POST', body: payload });
  },
  listGenerations(params) {
    return request(`/api/generations${buildQuery(params)}`);
  },
  weeklyReport() {
    return request('/api/stats/weekly-report');
  },
  generateWeeklyReport() {
    return request('/api/stats/weekly-report/generate', { method: 'POST' });
  },
  evalHistory() {
    return request('/api/admin/eval/history');
  },
  adminDashboard() {
    return request('/api/admin/dashboard');
  },

  listMealPlans() {
    return request('/api/meal-plans');
  },
  createMealPlan(payload) {
    return request('/api/meal-plans', { method: 'POST', body: payload });
  },
  getMealPlan(id) {
    return request(`/api/meal-plans/${id}`);
  },
  deleteMealPlan(id) {
    return request(`/api/meal-plans/${id}`, { method: 'DELETE' });
  },
  getShoppingList(id) {
    return request(`/api/meal-plans/${id}/shopping-list`);
  },
  replaceMeal(planId, payload) {
    return request(`/api/meal-plans/${planId}/replace-meal`, { method: 'POST', body: payload });
  },
  checkShoppingItem(id, key, checked) {
    return request(`/api/meal-plans/${id}/shopping-list/check`, {
      method: 'POST',
      body: { key, checked },
    });
  },

  matchByIngredients(payload) {
    return request('/api/recommendations/by-ingredients', { method: 'POST', body: payload });
  },

  getPrompt() {
    return request('/api/admin/prompt');
  },
  updatePrompt(payload) {
    return request('/api/admin/prompt', { method: 'PUT', body: payload });
  },
  resetPrompt() {
    return request('/api/admin/prompt/reset', { method: 'POST' });
  },

  getEvalLatest() {
    return request('/api/admin/eval/latest');
  },
  runEval(provider) {
    return request(`/api/admin/eval/run?provider=${encodeURIComponent(provider)}`, { method: 'POST' });
  },
};
