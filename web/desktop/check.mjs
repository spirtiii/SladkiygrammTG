// Проверка программы на Windows: открылась ли наша веб-версия, работает ли связь с окном. Снимок — page.png.
// WebView2 слушает отладочный порт, если задать WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS=--remote-debugging-port=9222
import { chromium } from 'playwright-core';

const SITE = 'https://spirtiii.github.io/SladkiygrammTG/';
let browser;
for (let i = 0; i < 40 && !browser; i++) {
  browser = await chromium.connectOverCDP('http://127.0.0.1:9222').catch(() => undefined);
  if (!browser) await new Promise((r) => { setTimeout(r, 1000); });
}
if (!browser) throw new Error('Окно не открылось: порт отладки молчит');
let page;
for (let i = 0; i < 40 && !page; i++) {
  page = browser.contexts().flatMap((c) => c.pages()).find((p) => p.url().startsWith(SITE));
  if (!page) await new Promise((r) => { setTimeout(r, 1000); });
}
if (!page) throw new Error(`Нет нашей страницы: ${browser.contexts().flatMap((c) => c.pages()).map((p) => p.url())}`);
await page.waitForSelector('#auth-qr-form, #auth-phone-number-form', { timeout: 90000 });
await page.waitForTimeout(6000);
await page.screenshot({ path: 'page.png' });
const state = await page.evaluate(async () => {
  await window.tauri.setNotificationsCount(3, false); // связь страницы с окном: ошибка здесь уронит проверку
  await window.tauri.setNotificationsCount(0, false);
  return { title: document.title, version: window.tauri.version, qr: Boolean(document.querySelector('#auth-qr-form')) };
});
console.log(JSON.stringify(state));
await browser.close();
