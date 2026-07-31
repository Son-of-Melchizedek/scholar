const { chromium } = require('/home/alpha_/camofox/node_modules/playwright-core');
const fs = require('fs');

const executablePath = '/home/alpha_/.cache/ms-playwright/chromium-1228/chrome-linux64/chrome';
const baseURL = 'http://127.0.0.1:8765/scholar.html';
const screenshotPath = '/home/alpha_/Developer/scholar-mobile/tests/mobile-390.png';

function assert(condition, message) {
  if (!condition) throw new Error(message);
}

(async () => {
  const browser = await chromium.launch({ executablePath, headless: true, args: ['--no-sandbox'] });
  const results = [];
  try {
    for (const viewport of [{ width: 390, height: 844 }, { width: 1280, height: 900 }]) {
      const context = await browser.newContext({ viewport });
      const page = await context.newPage();
      const errors = [];
      page.on('pageerror', error => errors.push(error.message));
      page.on('console', message => {
        if (message.type() === 'error') {
          const location = message.location();
          errors.push(`${message.text()} @ ${location.url || 'unknown'}`);
        }
      });
      await page.route('**/chat/completions', async route => {
        const body = [
          'data:{"choices":[{"delta":{"reasoning_content":"REASONING_ONLY_OK"}}]}\r\n',
          'data: [DONE]\r\n\r\n'
        ].join('');
        await route.fulfill({ status: 200, contentType: 'text/event-stream', body });
      });
      await page.goto(baseURL, { waitUntil: 'networkidle' });
      assert(await page.evaluate(() => innerWidth) === viewport.width, `viewport mismatch at ${viewport.width}`);
      await page.getByRole('button', { name: 'ASK', exact: true }).click();
      await page.locator('#chat-input').fill('Use the stream test.');
      await page.locator('#chat-send').click();
      await page.waitForFunction(() => document.querySelectorAll('.chat-bubble').length === 2 && !document.body.classList.contains('chat-busy'));
      const aiText = await page.locator('.chat-msg-ai .chat-bubble').last().innerText();
      assert(aiText.includes('REASONING_ONLY_OK'), 'reasoning_content fallback did not render');
      const layout = await page.evaluate(() => ({
        viewport: innerWidth,
        body: document.body.scrollWidth,
        html: document.documentElement.scrollWidth,
        navDisplay: getComputedStyle(document.querySelector('.bottom-nav')).display,
        minNavHeight: Math.min(...[...document.querySelectorAll('.bottom-nav button')].map(node => node.getBoundingClientRect().height)),
        chatRight: Math.max(...[...document.querySelectorAll('#screen-chat *')].map(node => node.getBoundingClientRect().right))
      }));
      assert(layout.body <= viewport.width + 1 && layout.html <= viewport.width + 1, `horizontal overflow at ${viewport.width}: ${JSON.stringify(layout)}`);
      if (viewport.width === 390) {
        assert(layout.navDisplay === 'grid', 'mobile navigation is not visible');
        assert(layout.minNavHeight >= 44, `mobile nav touch target too short: ${layout.minNavHeight}`);
        await page.screenshot({ path: screenshotPath, fullPage: false });
      }
      await page.getByRole('button', { name: 'SETTINGS', exact: true }).click();
      assert(await page.locator('#set-key').getAttribute('type') === 'password', 'API key input is not masked');
      await page.getByRole('button', { name: 'Sapphire', exact: true }).click();
      await page.getByRole('button', { name: 'LIGHT', exact: true }).click();
      await page.reload({ waitUntil: 'networkidle' });
      const persistence = await page.evaluate(() => ({
        prefs: JSON.parse(localStorage.getItem('scholar.prefs')),
        mode: document.documentElement.dataset.mode,
        ink: getComputedStyle(document.documentElement).getPropertyValue('--ink').trim(),
        persistentConfigHasKey: Object.prototype.hasOwnProperty.call(JSON.parse(localStorage.getItem('scholar.config') || '{}'), 'key')
      }));
      assert(persistence.prefs.theme === 'sapphire' && persistence.prefs.dark === false, 'theme preference did not persist');
      assert(persistence.mode === 'light' && persistence.ink === '#eaf0f8', 'light theme tokens were not restored');
      assert(!persistence.persistentConfigHasKey, 'API key leaked into persistent config');
      assert(errors.length === 0, `browser errors at ${viewport.width}: ${errors.join(' | ')}`);
      results.push({ viewport: `${viewport.width}x${viewport.height}`, stream: 'PASS', overflow: 'PASS', theme: 'PASS', errors: 0 });
      await context.close();
    }
    console.log(JSON.stringify({ status: 'PASS', results, screenshotPath, screenshotExists: fs.existsSync(screenshotPath) }, null, 2));
  } finally {
    await browser.close();
  }
})().catch(error => {
  console.error('SMOKE_FAIL:', error.stack || error.message);
  process.exit(1);
});
