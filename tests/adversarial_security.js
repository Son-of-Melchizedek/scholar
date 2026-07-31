'use strict';

const crypto = require('crypto');
const fs = require('fs');
const http = require('http');
const path = require('path');
const { chromium } = require('/home/alpha_/camofox/node_modules/playwright-core');

const PROJECT_ROOT = '/home/alpha_/Developer/scholar-mobile';
const CANDIDATE_PATH = path.join(PROJECT_ROOT, 'web', 'scholar.html');
const TEST_PATH = path.join(PROJECT_ROOT, 'tests', 'adversarial_security.js');
const EXECUTABLE_PATH = '/home/alpha_/.cache/ms-playwright/chromium-1228/chrome-linux64/chrome';
const DEFAULT_PROVIDER_ORIGIN = 'https://api.deepseek.com';
const MOCK_PROVIDER_ORIGIN = 'https://provider-one.invalid';
const MOCK_PROVIDER_ORIGIN_2 = 'https://provider-two.invalid';
const ALLOWED_SANITIZED_TAGS = new Set(['P', 'STRONG', 'EM', 'UL', 'LI']);
const secrets = new Set();

function sha256File(filePath) {
  return crypto.createHash('sha256').update(fs.readFileSync(filePath)).digest('hex');
}

function syntheticKey() {
  const value = `synthetic-${crypto.randomBytes(18).toString('hex')}`;
  secrets.add(value);
  return value;
}

function redact(value) {
  let text = String(value == null ? '' : value);
  for (const secret of secrets) text = text.split(secret).join('[REDACTED]');
  return text
    .replace(/Bearer\s+[^\s"']+/gi, 'Bearer [REDACTED]')
    .replace(/\bsk-[A-Za-z0-9_-]+\b/g, '[REDACTED]');
}

function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms));
}

async function waitFor(predicate, label, timeoutMs = 5000) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    if (await predicate()) return;
    await sleep(20);
  }
  throw new Error(`Timed out waiting for ${label}`);
}

function startServer() {
  const server = http.createServer((request, response) => {
    const requestURL = new URL(request.url, 'http://127.0.0.1');
    if (request.method === 'GET' && requestURL.pathname === '/scholar.html') {
      const bytes = fs.readFileSync(CANDIDATE_PATH);
      response.writeHead(200, {
        'Content-Type': 'text/html; charset=utf-8',
        'Content-Length': bytes.length,
        'Cache-Control': 'no-store'
      });
      response.end(bytes);
      return;
    }
    if (requestURL.pathname === '/favicon.ico') {
      response.writeHead(204);
      response.end();
      return;
    }
    response.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    response.end('not found');
  });

  return new Promise((resolve, reject) => {
    server.once('error', reject);
    server.listen(0, '127.0.0.1', () => {
      const address = server.address();
      resolve({
        server,
        port: address.port,
        origin: `http://127.0.0.1:${address.port}`,
        alternateOrigin: `http://localhost:${address.port}`
      });
    });
  });
}

class ProviderController {
  constructor() {
    this.calls = [];
    this.pending = [];
    this.autoJSON = null;
  }

  async handle(route) {
    const request = route.request();
    const headers = request.headers();
    this.calls.push({
      authorizationPresent: Boolean(headers.authorization || headers['x-api-key']),
      pathname: new URL(request.url()).pathname,
      method: request.method()
    });

    if (this.autoJSON !== null) {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ choices: [{ message: { content: this.autoJSON } }] })
      });
      return;
    }

    this.pending.push({ route, fulfilled: false });
  }

  async waitForCalls(count, timeoutMs = 5000) {
    await waitFor(() => this.calls.length >= count, `${count} mocked provider request(s)`, timeoutMs);
  }

  async fulfillLesson(pendingIndex, lesson) {
    const item = this.pending[pendingIndex];
    if (!item) throw new Error(`No deferred provider request at index ${pendingIndex}`);
    if (item.fulfilled) throw new Error(`Deferred provider request ${pendingIndex} was already fulfilled`);
    item.fulfilled = true;
    const serializedLesson = JSON.stringify(lesson);
    const event = JSON.stringify({ choices: [{ delta: { content: serializedLesson } }] });
    await item.route.fulfill({
      status: 200,
      contentType: 'text/event-stream; charset=utf-8',
      body: `data: ${event}\n\ndata: [DONE]\n\n`
    });
  }
}

function basicLesson(marker) {
  return {
    retrieve: {
      q: `<p>Question ${marker} with <strong>focus</strong>.</p>`,
      opts: [['Correct', true], ['Incorrect A', false], ['Incorrect B', false]],
      ok: 'Correct.',
      no: 'Try again.',
      xp: 30
    },
    learn: `<p>${marker} lesson body.</p><ul><li>Concrete item</li></ul>`,
    forge: { intro: 'Explain the mechanism with a concrete example.', reveal: 'Names the mechanism and applies it.', xp: 45 },
    falsify: { text: 'Challenge the claim.', reveal: 'Resolve the challenge with evidence.' },
    boss: { name: 'Boundary Test', task: 'Synthesize the mechanism.', gold: 'A precise synthesis.', dmg: 70 },
    mission: { name: 'Field Test', why: 'Practice matters.', task: 'Run one real test and log the result.' },
    quote: ['Precision beats confidence.', 'Mentor // Tester'],
    structureType: 'Reference Build'
  };
}

function hostileLesson() {
  const attack = "window.__scholarAttackSignals.push('executed')";
  return {
    retrieve: {
      q: `<p style="color:red" onclick="${attack}">Question <strong onmouseover="${attack}">kept strong</strong><script>${attack}</script><x-unknown onfocus="${attack}">unknown question text <em data-evil="1">kept emphasis</em></x-unknown></p><style>body{display:none}</style><img src="data:image/gif;base64,R0lGODlhAQABAAAAACw=" onload="${attack}">`,
      opts: [['Correct', true], ['Incorrect A', false], ['Incorrect B', false]],
      ok: 'Correct.',
      no: 'Try again.',
      xp: 30
    },
    learn: `TEXT BEFORE<p id="hostile-p" class="hostile" style="position:fixed" onclick="${attack}">Allowed paragraph <strong onmouseover="${attack}">kept strong</strong> and <em data-evil="1">kept emphasis</em>.</p><ul style="display:none"><li onclick="${attack}">kept list item</li></ul><section data-unknown="1">unknown wrapper text</section><script>${attack};window.SCRIPT_BODY_MARKER=true</script><style>window.STYLE_BODY_MARKER{display:none}</style><iframe srcdoc="<script>${attack}</script>"></iframe><svg onload="${attack}"><circle></circle></svg><img src="data:image/gif;base64,R0lGODlhAQABAAAAACw=" onload="${attack}">`,
    forge: { intro: '<img src=x onerror=attack> Forge text', reveal: 'Criteria', xp: 45 },
    falsify: { text: '<svg onload=attack> falsify text', reveal: 'Resolution' },
    boss: { name: '<script>attack</script> Boss', task: 'Boss task', gold: 'Boss criteria', dmg: 70 },
    mission: { name: '<img onerror=attack> Mission', why: 'Practice', task: 'Mission task' },
    quote: ['<svg onload=attack> quote', '<script>attack</script>'],
    structureType: '<img onerror=attack> Reference Build'
  };
}

function coursePayload(topic, options = {}) {
  const payload = {
    id: options.id || `raw-${topic}`,
    topic,
    mission: options.mission || 'Test ownership and rendering boundaries.',
    difficulty: 60,
    realism: 70,
    stageCount: 1,
    extra: '',
    deck: options.deck || 'One deterministic stage.',
    syllabus: [{
      no: options.stageNo || '01',
      title: options.stageTitle || 'Adversarial Stage',
      mentor: options.mentor || 'Independent Tester',
      mtag: options.mtag || 'VERIFY',
      objective: options.objective || 'Verify the boundary behavior.'
    }],
    structureTypes: ['Reference Build'],
    lessons: {},
    lessonDiff: {},
    progress: options.progress || { xp: 0, missions: [], bosses: {}, reviews: {} },
    created: Date.now()
  };
  if (options.lesson) payload.lessons['0'] = options.lesson;
  return payload;
}

async function importCourse(page, payload, filename = 'adversarial-course.json') {
  await page.evaluate(() => go('home'));
  await page.locator('#screen-home input[type="file"]').setInputFiles({
    name: filename,
    mimeType: 'application/json',
    buffer: Buffer.from(JSON.stringify(payload), 'utf8')
  });
  await page.waitForFunction(expectedTopic => {
    const screen = document.getElementById('screen-syllabus');
    return screen.classList.contains('active') && document.getElementById('syl-title').textContent === expectedTopic;
  }, payload.topic);
}

async function selectLibraryCourse(page, topic) {
  await page.evaluate(() => go('home'));
  const card = page.locator('.ccard').filter({ hasText: topic });
  await card.click();
  await page.waitForFunction(expectedTopic => document.getElementById('syl-title').textContent === expectedTopic, topic);
}

async function setupDeterministicProvider(page, baseURL, key) {
  await page.getByRole('button', { name: 'SETTINGS', exact: true }).click();
  await page.locator('#set-provider').selectOption('custom');
  await page.locator('#set-baseurl').fill(baseURL);
  await page.locator('#set-model').fill('deterministic-mock-model');
  await page.locator('#set-key').fill(key);
  await page.getByRole('button', { name: 'SAVE', exact: true }).click();
  await page.waitForFunction(() => sessionStorage.getItem('scholar.apiKey') !== '');
}

async function sanitizerProbe(page) {
  await sleep(100);
  return page.evaluate(allowedTags => {
    const allowed = new Set(allowedTags);
    const scopes = [document.querySelector('.qt'), document.querySelector('.ph-learn')].filter(Boolean);
    const elements = [];
    for (const scope of scopes) {
      for (const element of scope.querySelectorAll('*')) {
        if (scope.classList.contains('ph-learn') && element.closest('.ph')) continue;
        elements.push(element);
      }
    }
    const forbidden = elements.filter(element => !allowed.has(element.tagName));
    const attributes = elements.flatMap(element => Array.from(element.attributes).map(attribute => ({
      name: attribute.name,
      value: attribute.value
    })));
    const allText = scopes.map(scope => scope.textContent || '').join('\n');
    const tags = new Set(elements.map(element => element.tagName));
    const dangerousNodeCount = scopes.reduce((sum, scope) => sum + scope.querySelectorAll('script,style,iframe,object,embed,link,meta,img,svg,form,input,button,audio,video,base,template').length, 0);
    const eventAttributeCount = attributes.filter(attribute => /^on/i.test(attribute.name) || /javascript:/i.test(attribute.value)).length;
    const attackCount = Array.isArray(window.__scholarAttackSignals) ? window.__scholarAttackSignals.length : -1;
    return {
      forbiddenTagCount: forbidden.length,
      attributeCount: attributes.length,
      dangerousNodeCount,
      eventAttributeCount,
      attackCount,
      hasP: tags.has('P'),
      hasStrong: tags.has('STRONG'),
      hasEm: tags.has('EM'),
      hasUL: tags.has('UL'),
      hasLI: tags.has('LI'),
      preservedExpectedText: allText.includes('TEXT BEFORE') && allText.includes('unknown wrapper text') && allText.includes('unknown question text'),
      removedActiveText: !allText.includes('SCRIPT_BODY_MARKER') && !allText.includes('STYLE_BODY_MARKER')
    };
  }, Array.from(ALLOWED_SANITIZED_TAGS));
}

function assertSanitizerProbe(probe) {
  if (probe.attackCount !== 0) throw new Error('hostile markup executed');
  if (probe.forbiddenTagCount !== 0 || probe.dangerousNodeCount !== 0) throw new Error('forbidden markup survived');
  if (probe.attributeCount !== 0 || probe.eventAttributeCount !== 0) throw new Error('executable or styling attributes survived');
  if (!(probe.hasP && probe.hasStrong && probe.hasEm && probe.hasUL && probe.hasLI)) throw new Error('allowed structure was not preserved');
  if (!probe.preservedExpectedText) throw new Error('safe text inside unknown wrappers was not preserved');
  if (!probe.removedActiveText) throw new Error('active-node text survived removal');
}

async function readStoredCourse(page, topic) {
  return page.evaluate(expectedTopic => {
    const library = JSON.parse(localStorage.getItem('scholar.library') || '[]');
    return library.find(course => course.topic === expectedTopic) || null;
  }, topic);
}

async function createIsolatedPage(browser, serverInfo, controller) {
  const context = await browser.newContext({ viewport: { width: 1024, height: 900 } });
  const key = syntheticKey();
  await context.addInitScript(({ syntheticValue, providerOrigin }) => {
    try {
      localStorage.clear();
      sessionStorage.clear();
      sessionStorage.setItem('scholar.apiKey', syntheticValue);
      sessionStorage.setItem('scholar.keyOrigin', providerOrigin);
    } catch (_) {
      // The script is also evaluated for opaque initial documents; the real HTTP document is initialized below.
    }
    window.__scholarAttackSignals = [];
  }, { syntheticValue: key, providerOrigin: DEFAULT_PROVIDER_ORIGIN });

  const telemetry = { pageErrors: 0, consoleErrors: 0, blockedUnexpected: 0, blockedExternal: 0, mockedStaticAssets: 0 };
  await context.route('**/*', async route => {
    const requestURL = new URL(route.request().url());
    const isMockProvider = (requestURL.origin === MOCK_PROVIDER_ORIGIN || requestURL.origin === MOCK_PROVIDER_ORIGIN_2) && /^\/mock(?:2)?\/v1\//.test(requestURL.pathname);
    if (isMockProvider) {
      await controller.handle(route);
      return;
    }
    if (requestURL.hostname === 'fonts.googleapis.com') {
      telemetry.mockedStaticAssets += 1;
      await route.fulfill({ status: 200, contentType: 'text/css; charset=utf-8', body: '' });
      return;
    }
    if (requestURL.hostname === 'fonts.gstatic.com') {
      telemetry.mockedStaticAssets += 1;
      await route.fulfill({ status: 204, body: '' });
      return;
    }
    if (requestURL.origin === serverInfo.origin && (requestURL.pathname === '/scholar.html' || requestURL.pathname === '/favicon.ico')) {
      await route.continue();
      return;
    }
    telemetry.blockedUnexpected += 1;
    if (requestURL.protocol === 'http:' || requestURL.protocol === 'https:') telemetry.blockedExternal += 1;
    await route.abort('blockedbyclient');
  });

  const page = await context.newPage();
  page.on('pageerror', () => { telemetry.pageErrors += 1; });
  page.on('console', message => { if (message.type() === 'error') telemetry.consoleErrors += 1; });
  await page.goto(`${serverInfo.origin}/scholar.html`, { waitUntil: 'domcontentloaded' });
  await page.waitForFunction(() => document.querySelectorAll('.screen').length > 0 && document.getElementById('screen-home').classList.contains('active'));
  return { context, page, key, telemetry };
}

function makeCase(name) {
  return { name, status: 'PASS', assertions: [], failures: [] };
}

function check(testCase, condition, assertion) {
  const passed = Boolean(condition);
  testCase.assertions.push({ assertion, status: passed ? 'PASS' : 'FAIL' });
  if (!passed) testCase.failures.push(assertion);
  return passed;
}

async function runCase(results, name, body) {
  const testCase = makeCase(name);
  try {
    await body((condition, assertion) => check(testCase, condition, assertion));
  } catch (error) {
    testCase.failures.push(`fatal: ${redact(error && (error.stack || error.message || error))}`);
  }
  if (testCase.failures.length) testCase.status = 'FAIL';
  results.push(testCase);
}

(async () => {
  if (!fs.existsSync(CANDIDATE_PATH)) throw new Error(`Candidate not found: ${CANDIDATE_PATH}`);
  if (!fs.existsSync(EXECUTABLE_PATH)) throw new Error(`Chromium executable not found: ${EXECUTABLE_PATH}`);

  const candidateHashBefore = sha256File(CANDIDATE_PATH);
  const serverInfo = await startServer();
  const browser = await chromium.launch({ executablePath: EXECUTABLE_PATH, headless: true, args: ['--no-sandbox'] });
  const results = [];
  let mutationCaught = false;

  try {
    await runCase(results, 'hostile import and strict rendered HTML', async expect => {
      const controller = new ProviderController();
      const env = await createIsolatedPage(browser, serverInfo, controller);
      try {
        const rawId = "raw');window.__scholarAttackSignals.push('id-breakout');//";
        const topic = 'Hostile <img src=x onerror=attack> Imported Course';
        const lesson = hostileLesson();
        const payload = coursePayload(topic, {
          id: rawId,
          lesson,
          stageNo: "x');/*",
          stageTitle: '<svg onload=attack>Adversarial Stage</svg>',
          progress: { xp: 0, missions: [0], bosses: {}, reviews: { 0: { count: 1, lastReview: 1, nextDue: 1 } } }
        });

        await importCourse(env.page, payload, 'hostile-import.json');
        const stored = await readStoredCourse(env.page, topic);
        expect(Boolean(stored), 'hostile-but-valid import is normalized and stored');
        expect(Boolean(stored && stored.id !== rawId && /^c[a-z0-9]+$/.test(stored.id)), 'attacker-controlled course ID is replaced by an inert generated ID');
        expect(Boolean(stored && stored.revision === 1), 'imported course receives a fresh revision owned by Scholar');

        await env.page.evaluate(() => go('home'));
        const reviewControl = env.page.locator('.rq-item');
        expect(await reviewControl.count() === 1, 'due imported review renders one review control');
        const reviewSafety = await reviewControl.evaluate(button => {
          const nodes = [button, ...button.querySelectorAll('*')];
          const attributes = nodes.flatMap(node => Array.from(node.attributes));
          return {
            inlineHandlers: attributes.filter(attribute => /^on/i.test(attribute.name)).length,
            javascriptURLs: attributes.filter(attribute => /javascript:/i.test(attribute.value)).length,
            hostileIdInAttribute: attributes.some(attribute => attribute.value.includes("raw');window.__scholarAttackSignals"))
          };
        });
        expect(reviewSafety.inlineHandlers === 0 && reviewSafety.javascriptURLs === 0, 'review control has no executable inline handler or javascript URL');
        expect(!reviewSafety.hostileIdInAttribute, 'hostile imported ID is absent from review-control attributes');

        await reviewControl.click();
        await env.page.waitForSelector('.review-mode-banner');
        expect(await env.page.evaluate(() => window.__scholarAttackSignals.length) === 0, 'hostile review markup and ID do not execute');

        await env.page.evaluate(() => openLesson(0));
        await env.page.waitForSelector('.ph-learn');
        const probe = await sanitizerProbe(env.page);
        expect(probe.attackCount === 0, 'hostile lesson markup does not execute');
        expect(probe.forbiddenTagCount === 0 && probe.dangerousNodeCount === 0, 'script, style, active, and unknown elements are removed');
        expect(probe.attributeCount === 0 && probe.eventAttributeCount === 0, 'event, style, id, class, data, and all other attributes are stripped');
        expect(probe.hasP && probe.hasStrong && probe.hasEm && probe.hasUL && probe.hasLI, 'only the allowed p/strong/em/ul/li structure is preserved');
        expect(probe.preservedExpectedText, 'ordinary text and text inside unknown wrappers are preserved');
        expect(probe.removedActiveText, 'script/style node contents are removed rather than rendered as text');
        expect(env.telemetry.pageErrors === 0 && env.telemetry.consoleErrors === 0, 'real candidate produces no browser errors during hostile import/render');
        expect(env.telemetry.blockedExternal === 0, 'hostile import causes no live external provider/network request');
      } finally {
        await env.context.close();
      }
    });

    await runCase(results, 'same lesson request coalescing', async expect => {
      const controller = new ProviderController();
      const env = await createIsolatedPage(browser, serverInfo, controller);
      try {
        await setupDeterministicProvider(env.page, `${MOCK_PROVIDER_ORIGIN}/mock/v1`, syntheticKey());
        const topic = 'Coalescing Course';
        await importCourse(env.page, coursePayload(topic));

        await env.page.evaluate(() => {
          void openLesson(0);
          void openLesson(0);
        });
        await controller.waitForCalls(1);
        await sleep(150);
        expect(controller.calls.length === 1, 'two concurrent opens of the same lesson issue exactly one generation request');

        const marker = 'COALESCED_RESULT_MARKER';
        await controller.fulfillLesson(0, basicLesson(marker));
        await env.page.waitForFunction(expected => document.querySelector('.ph-learn') && document.querySelector('.ph-learn').textContent.includes(expected), marker);
        const stored = await readStoredCourse(env.page, topic);
        expect(controller.calls.length === 1, 'coalesced request does not fall back to a second provider call');
        expect(Boolean(stored && stored.lessons && stored.lessons['0'] && stored.lessons['0'].learn.includes(marker)), 'the single generated result is persisted once for its course');
        expect(env.telemetry.blockedExternal === 0, 'coalescing test uses only the deterministic local provider mock');
        expect(env.telemetry.pageErrors === 0 && env.telemetry.consoleErrors === 0, 'coalesced render completes without browser errors');
      } finally {
        await env.context.close();
      }
    });

    await runCase(results, 'course switch before deferred lesson resolution', async expect => {
      const controller = new ProviderController();
      const env = await createIsolatedPage(browser, serverInfo, controller);
      try {
        await setupDeterministicProvider(env.page, `${MOCK_PROVIDER_ORIGIN}/mock/v1`, syntheticKey());
        const courseA = 'Ownership Course A';
        const courseB = 'Ownership Course B';
        await importCourse(env.page, coursePayload(courseA));
        await importCourse(env.page, coursePayload(courseB));
        await selectLibraryCourse(env.page, courseA);
        await env.page.locator('.lcard').click();
        await controller.waitForCalls(1);

        await selectLibraryCourse(env.page, courseB);
        const marker = 'RESULT_OWNED_BY_COURSE_A';
        await controller.fulfillLesson(0, basicLesson(marker));
        await waitFor(async () => {
          const storedA = await readStoredCourse(env.page, courseA);
          return Boolean(storedA && storedA.lessons && storedA.lessons['0']);
        }, 'original course to own its deferred result');
        await sleep(100);

        const state = await env.page.evaluate(({ firstTopic, secondTopic, resultMarker }) => {
          const library = JSON.parse(localStorage.getItem('scholar.library') || '[]');
          const first = library.find(course => course.topic === firstTopic);
          const second = library.find(course => course.topic === secondTopic);
          return {
            activeScreen: document.querySelector('.screen.active').id,
            syllabusTitle: document.getElementById('syl-title').textContent,
            bodyContainsMarker: document.body.textContent.includes(resultMarker),
            firstOwnsMarker: Boolean(first && first.lessons && first.lessons['0'] && first.lessons['0'].learn.includes(resultMarker)),
            secondHasLesson: Boolean(second && second.lessons && second.lessons['0'])
          };
        }, { firstTopic: courseA, secondTopic: courseB, resultMarker: marker });

        expect(state.firstOwnsMarker, 'deferred result remains owned by the course that requested it');
        expect(!state.secondHasLesson, 'deferred result does not mutate the newly selected course');
        expect(state.activeScreen === 'screen-syllabus' && state.syllabusTitle === courseB, 'course switch keeps the newly selected course view active');
        expect(!state.bodyContainsMarker, 'stale lesson result does not render over the newly selected course');
        expect(controller.calls.length === 1, 'course-switch ownership scenario uses one deferred generation');
        expect(env.telemetry.blockedExternal === 0, 'course-switch scenario uses only the deterministic local provider mock');
      } finally {
        await env.context.close();
      }
    });

    await runCase(results, 'retune revision wins over older deferred lesson', async expect => {
      const controller = new ProviderController();
      const env = await createIsolatedPage(browser, serverInfo, controller);
      try {
        await setupDeterministicProvider(env.page, `${MOCK_PROVIDER_ORIGIN}/mock/v1`, syntheticKey());
        const topic = 'Retune Revision Course';
        await importCourse(env.page, coursePayload(topic));
        await env.page.locator('.lcard').click();
        await controller.waitForCalls(1);

        await env.page.evaluate(() => { void retuneLesson(0, 'harder'); });
        await controller.waitForCalls(2);
        expect(controller.calls.length === 2, 'retune creates a new generation request under a new revision');

        const newMarker = 'NEW_REVISION_RESULT';
        const oldMarker = 'STALE_OLD_REVISION_RESULT';
        await controller.fulfillLesson(1, basicLesson(newMarker));
        await env.page.waitForFunction(expected => document.querySelector('.ph-learn') && document.querySelector('.ph-learn').textContent.includes(expected), newMarker);
        await controller.fulfillLesson(0, basicLesson(oldMarker));
        await sleep(200);

        const state = await env.page.evaluate(({ expectedTopic, fresh, stale }) => {
          const library = JSON.parse(localStorage.getItem('scholar.library') || '[]');
          const course = library.find(item => item.topic === expectedTopic);
          const learn = course && course.lessons && course.lessons['0'] ? course.lessons['0'].learn : '';
          const visible = document.getElementById('screen-lesson').textContent;
          return {
            revision: course && course.revision,
            storedFresh: learn.includes(fresh),
            storedStale: learn.includes(stale),
            visibleFresh: visible.includes(fresh),
            visibleStale: visible.includes(stale)
          };
        }, { expectedTopic: topic, fresh: newMarker, stale: oldMarker });

        expect(state.revision === 2, 'retune increments course revision');
        expect(state.storedFresh && !state.storedStale, 'new-revision result persists and stale result cannot overwrite it');
        expect(state.visibleFresh && !state.visibleStale, 'new-revision result remains rendered and stale result cannot replace the view');
        expect(env.telemetry.blockedExternal === 0, 'retune scenario uses only the deterministic local provider mock');
        expect(env.telemetry.pageErrors === 0 && env.telemetry.consoleErrors === 0, 'out-of-order retune completion produces no browser errors');
      } finally {
        await env.context.close();
      }
    });

    await runCase(results, 'provider-origin credential clearing', async expect => {
      const controller = new ProviderController();
      controller.autoJSON = 'OK';
      const env = await createIsolatedPage(browser, serverInfo, controller);
      try {
        await setupDeterministicProvider(env.page, `${MOCK_PROVIDER_ORIGIN}/mock/v1`, syntheticKey());
        const hadSyntheticKey = await env.page.locator('#set-key').evaluate(input => input.value.length > 0);
        expect(hadSyntheticKey, 'synthetic session credential is present before the origin transition');

        await env.page.locator('#set-baseurl').fill(`${MOCK_PROVIDER_ORIGIN_2}/mock2/v1`);
        await env.page.getByRole('button', { name: 'SAVE', exact: true }).click();
        const afterFirstSave = await env.page.evaluate(() => ({
          sessionCleared: (sessionStorage.getItem('scholar.apiKey') || '') === '',
          inputCleared: document.getElementById('set-key').value === ''
        }));
        expect(afterFirstSave.sessionCleared, 'saving a changed provider origin clears the active session credential');
        expect(afterFirstSave.inputCleared, 'saving a changed provider origin clears the unchanged credential from the settings field');

        await env.page.getByRole('button', { name: 'SAVE', exact: true }).click();
        const remainsCleared = await env.page.evaluate(() => (sessionStorage.getItem('scholar.apiKey') || '') === '');
        expect(remainsCleared, 'a second unchanged save cannot resurrect the previous-origin credential');

        await env.page.getByRole('button', { name: 'TEST CONNECTION', exact: true }).click();
        await controller.waitForCalls(1);
        await env.page.waitForFunction(() => /connected|responded/.test(document.getElementById('test-result').textContent));
        expect(controller.calls.length === 1, 'credential-origin probe makes exactly one deterministic mocked connection request');
        expect(controller.calls[0].authorizationPresent === false, 'request to the new provider origin carries no previous-origin authorization credential');
        expect(env.telemetry.blockedExternal === 0, 'credential-origin test contacts no live provider');
      } finally {
        await env.context.close();
      }
    });

    await runCase(results, 'in-memory sanitizer regression mutation proof', async expect => {
      const controller = new ProviderController();
      const env = await createIsolatedPage(browser, serverInfo, controller);
      try {
        const topic = 'Mutation Proof Course';
        await importCourse(env.page, coursePayload(topic, { lesson: hostileLesson() }), 'mutation-proof.json');
        await env.page.evaluate(() => {
          window.safeHTML = value => String(value == null ? '' : value);
          void openLesson(0);
        });
        await env.page.waitForSelector('.ph-learn', { state: 'attached' });
        const probe = await sanitizerProbe(env.page);
        let caughtReason = '';
        try {
          assertSanitizerProbe(probe);
        } catch (error) {
          caughtReason = error.message;
        }
        mutationCaught = Boolean(caughtReason);
        expect(mutationCaught, 'the same sanitizer oracle rejects a deliberate in-memory sanitizer bypass');
        expect(probe.attackCount > 0 || probe.forbiddenTagCount > 0 || probe.attributeCount > 0, 'the mutation creates an observable security regression rather than a synthetic test-only failure');
        expect(sha256File(CANDIDATE_PATH) === candidateHashBefore, 'mutation proof leaves the real candidate bytes unchanged');
      } finally {
        await env.context.close();
      }
    });
  } finally {
    await browser.close();
    await new Promise(resolve => serverInfo.server.close(resolve));
  }

  const candidateHashAfter = sha256File(CANDIDATE_PATH);
  const sourceUnchanged = candidateHashBefore === candidateHashAfter;
  const failedCases = results.filter(result => result.status === 'FAIL');
  const assertionTotal = results.reduce((sum, result) => sum + result.assertions.length, 0);
  const assertionFailures = results.reduce((sum, result) => sum + result.assertions.filter(assertion => assertion.status === 'FAIL').length, 0);
  const status = failedCases.length === 0 && sourceUnchanged && mutationCaught ? 'PASS' : 'FAIL';

  const report = {
    status,
    candidatePath: CANDIDATE_PATH,
    testPath: TEST_PATH,
    command: `node ${TEST_PATH}`,
    candidateSha256Before: candidateHashBefore,
    candidateSha256After: candidateHashAfter,
    sourceUnchanged,
    providerMode: 'deterministic local mocks only; synthetic credential values redacted',
    mutationProof: {
      method: 'isolated browser context replaced safeHTML in memory with an unsafe identity renderer',
      caught: mutationCaught,
      candidateFileEdited: false
    },
    summary: {
      cases: results.length,
      passedCases: results.length - failedCases.length,
      failedCases: failedCases.length,
      assertions: assertionTotal,
      failedAssertions: assertionFailures
    },
    cases: results
  };

  console.log(JSON.stringify(report, null, 2));
  process.exitCode = status === 'PASS' ? 0 : 1;
})().catch(error => {
  console.error(JSON.stringify({ status: 'HARNESS_ERROR', error: redact(error && (error.stack || error.message || error)) }, null, 2));
  process.exitCode = 2;
});
