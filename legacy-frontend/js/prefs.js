import { icon } from './ui.js';
import { currentLang, toggleLanguage } from './i18n.js';

const THEME_KEY = 'shiwu_theme';

export function currentTheme() {
  return document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light';
}

export function applyTheme(theme) {
  const next = theme === 'dark' ? 'dark' : 'light';
  document.documentElement.dataset.theme = next;
  try {
    localStorage.setItem(THEME_KEY, next);
  } catch (e) { /* ignore */ }
}

export function toggleTheme() {
  applyTheme(currentTheme() === 'dark' ? 'light' : 'dark');
}

export function renderToggles() {
  const dark = currentTheme() === 'dark';
  document.querySelectorAll('#theme-toggle').forEach((btn) => {
    btn.innerHTML = `${icon(dark ? 'sun' : 'moon', 15)} <span>${dark ? '日间' : '夜间'}</span>`;
    btn.title = dark ? '切换到日间模式 / Light mode' : '切换到夜间模式 / Dark mode';
  });
  document.querySelectorAll('#lang-toggle').forEach((btn) => {
    btn.innerHTML = `${icon('globe', 15)} <span>${currentLang() === 'en' ? '中文' : 'EN'}</span>`;
    btn.title = '切换语言 / Switch language';
  });
}

export function initPrefs() {
  let saved = 'light';
  try {
    if (localStorage.getItem(THEME_KEY) === 'dark') saved = 'dark';
  } catch (e) { /* ignore */ }
  applyTheme(saved);
  document.addEventListener('click', (event) => {
    if (event.target.closest('#theme-toggle')) {
      toggleTheme();
      renderToggles();
      return;
    }
    if (event.target.closest('#lang-toggle')) {
      toggleLanguage();
      renderToggles();
    }
  });
}
