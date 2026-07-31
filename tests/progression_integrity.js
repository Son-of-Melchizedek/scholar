'use strict';

const crypto = require('crypto');
const fs = require('fs');
const http = require('http');
const path = require('path');
const { chromium } = require('/home/alpha_/camofox/node_modules/playwright-core');

const PROJECT_ROOT = '/home/alpha_/Developer/scholar-mobile';
const CANDIDATE_PATH = path.join(PROJECT_ROOT, 'web', 'scholar.html');
const TEST_PATH = path.join(PROJECT_ROOT, 'tests', 'progression_integrity.js');
const EXECUTABLE_PATH = '/home/alpha_/.cache/ms-playwright/chromium-1228/chrome-linux64/chrome';
const MOCK_BASE_URL = 'https://mock.scholar.test/v1';
const MOCK_ORIGIN = new URL(MOCK_BASE_URL).origin;
const CONFIG_VERSION = 'deepseek-v4-flash-private-v1';
const SYNTHETIC_KEY = 'synthetic-scholar-regression-key';
const BASE_TIME = 2_000_000_000_000;
const DAY = 86_400_000;
const secrets = new Set([SYNTHETIC_KEY]);

function sha256File(filePath) {
  return crypto.createHash('sha256').update(fs.readFileSync(filePath)).digest('hex');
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
      resolve({ server, origin: `http://127.0.0.1:${address.port}` });
    });
  });
}

class ProviderController {
  constructor() {
    this.calls = [];
  }

  async handle(route) {
    const request = route.request();
    let payload = {};
    try { payload = request.postDataJSON() || {}; } catch (_) {}
    const messages = Array.isArray(payload.messages) ? payload.messages : [];
    const lastContent = messages.length ? String(messages[messages.length - 1].content || '') : '';
    this.calls.push({
      route,
      stream: payload.stream === true,
      originalCourseContext: lastContent,
      settled: false
    });
  }

  async waitForCalls(count, timeoutMs = 5000) {
    await waitFor(() => this.calls.length >= count, `${count} deterministic provider request(s)`, timeoutMs);
  }

  async fulfillJSON(index, content) {
    const call = this.calls[index];
    if (!call) throw new Error(`No provider request at index ${index}`);
    if (call.settled) throw new Error(`Provider request ${index} was already settled`);
    call.settled = true;
    await call.route.fulfill({
      status: 200,
      contentType: 'application/json; charset=utf-8',
      body: JSON.stringify({ choices: [{ message: { content } }] })
    });
  }

  async fulfillSSE(index, content) {
    const call = this.calls[index];
    if (!call) throw new Error(`No provider request at index ${index}`);
    if (call.settled) throw new Error(`Provider request ${index} was already settled`);
    call.settled = true;
    const event = JSON.stringify({ choices: [{ delta: { content } }] });
    await call.route.fulfill({
      status: 200,
      contentType: 'text/event-stream; charset=utf-8',
      body: `data: ${event}\n\ndata: [DONE]\n\n`
    });
  }

  async release(index) {
    const call = this.calls[index];
    if (!call || call.settled) return;
    call.settled = true;
    try { await call.route.abort('aborted'); } catch (_) {}
  }

  async releaseAll() {
    await Promise.all(this.calls.map((_, index) => this.release(index)));
  }
}

function modelResult(score, verdict) {
  return JSON.stringify({
    score,
    verdict,
    strengths: ['deterministic evidence'],
    gaps: ['deterministic gap'],
    sharper: 'Make the evidence more specific.'
  });
}

function basicLesson(marker) {
  return {
    retrieve: {
      q: `<p>Question ${marker}?</p>`,
      opts: [['Correct', true], ['Incorrect A', false], ['Incorrect B', false]],
      ok: 'Correct.',
      no: 'Try again.',
      xp: 30
    },
    learn: `<p>${marker} lesson body.</p><ul><li>Concrete item</li></ul>`,
    forge: { intro: 'Explain the mechanism with a concrete example.', reveal: 'Names and applies the mechanism.', xp: 45 },
    falsify: { text: 'Challenge the claim.', reveal: 'Resolve the challenge with evidence.' },
    boss: { name: 'Integrity Boss', task: 'Synthesize the mechanism.', gold: 'A precise synthesis.', dmg: 70 },
    mission: { name: 'Field Test', why: 'Practice matters.', task: 'Run one real test and log the result.' },
    quote: ['Precision beats confidence.', 'Mentor // Tester'],
    structureType: 'Reference Build'
  };
}

function coursePayload(topic, options = {}) {
  const stageCount = options.stageCount || 1;
  const syllabus = Array.from({ length: stageCount }, (_, index) => ({
    no: String(index + 1).padStart(2, '0'),
    title: options.stageTitles ? options.stageTitles[index] : `Stage ${index + 1}`,
    mentor: 'Deterministic Tester',
    mtag: 'VERIFY',
    objective: `Verify stage ${index + 1} behavior.`
  }));
  const lessons = {};
  for (let index = 0; index < stageCount; index += 1) lessons[String(index)] = basicLesson(`${topic} / stage ${index + 1}`);
  return {
    id: `raw-${topic}`,
    topic,
    mission: 'Verify progression invariants.',
    difficulty: options.difficulty == null ? 60 : options.difficulty,
    realism: 70,
    stageCount,
    extra: '',
    deck: 'Deterministic regression course.',
    syllabus,
    structureTypes: syllabus.map(() => 'Reference Build'),
    lessons,
    lessonDiff: {},
    progress: options.progress || { xp: 0, missions: [], bosses: {}, reviews: {} },
    created: BASE_TIME
  };
}

function normalSeed() {
  return {
    local: {
      'scholar.config': JSON.stringify({
        provider: 'custom',
        kind: 'openai',
        baseURL: MOCK_BASE_URL,
        model: 'deterministic-mock-model',
        temperature: 0.2,
        defaultsVersion: CONFIG_VERSION
      })
    },
    session: {
      'scholar.apiKey': SYNTHETIC_KEY,
      'scholar.keyOrigin': MOCK_ORIGIN
    }
  };
}

async function createIsolatedPage(browser, serverInfo, controller, seed = normalSeed()) {
  const context = await browser.newContext({ viewport: { width: 1024, height: 900 } });
  await context.addInitScript(({ storageSeed, fixedNow }) => {
    const nativeNow = Date.now.bind(Date);
    Date.now = () => {
      try { return Number(localStorage.getItem('__scholar.testNow')) || fixedNow; } catch (_) { return fixedNow || nativeNow(); }
    };
    window.__setScholarTestNow = value => localStorage.setItem('__scholar.testNow', String(value));
    let randomState = 0x5eed1234;
    Math.random = () => {
      randomState = (Math.imul(randomState, 1664525) + 1013904223) >>> 0;
      return randomState / 0x100000000;
    };
    try {
      if (!localStorage.getItem('__scholar.harnessInitialized')) {
        localStorage.clear();
        sessionStorage.clear();
        Object.entries(storageSeed.local || {}).forEach(([key, value]) => localStorage.setItem(key, value));
        Object.entries(storageSeed.session || {}).forEach(([key, value]) => sessionStorage.setItem(key, value));
        localStorage.setItem('__scholar.testNow', String(fixedNow));
        localStorage.setItem('__scholar.harnessInitialized', '1');
      }
    } catch (_) {
      // The init script also runs in an opaque initial document.
    }
  }, { storageSeed: seed, fixedNow: BASE_TIME });

  const telemetry = { pageErrors: 0, consoleErrors: 0, blockedExternal: 0, mockedStaticAssets: 0 };
  await context.route('**/*', async route => {
    const requestURL = new URL(route.request().url());
    if (requestURL.origin === MOCK_ORIGIN) {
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
    if (requestURL.protocol === 'http:' || requestURL.protocol === 'https:') telemetry.blockedExternal += 1;
    await route.abort('blockedbyclient');
  });

  const page = await context.newPage();
  page.on('pageerror', () => { telemetry.pageErrors += 1; });
  page.on('console', message => { if (message.type() === 'error') telemetry.consoleErrors += 1; });
  await page.goto(`${serverInfo.origin}/scholar.html`, { waitUntil: 'domcontentloaded' });
  await page.waitForFunction(() => document.querySelectorAll('.screen').length > 0 && document.getElementById('screen-home').classList.contains('active'));
  return { context, page, telemetry };
}

async function importCourse(page, payload, filename = 'progression-course.json') {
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
  await page.locator('.ccard').filter({ hasText: topic }).click();
  await page.waitForFunction(expectedTopic => document.getElementById('syl-title').textContent === expectedTopic, topic);
}

async function deleteLibraryCourse(page, topic) {
  await page.evaluate(() => go('home'));
  const card = page.locator('.ccard').filter({ hasText: topic });
  await card.locator('.del').click();
  await page.locator('#confirm-yes').click();
  await page.waitForFunction(expectedTopic => !Array.from(document.querySelectorAll('.ccard .ct')).some(node => node.textContent === expectedTopic), topic);
}

async function readStoredCourse(page, topic) {
  return page.evaluate(expectedTopic => {
    const library = JSON.parse(localStorage.getItem('scholar.library') || '[]');
    return library.find(course => course.topic === expectedTopic) || null;
  }, topic);
}

async function openLessonFromSyllabus(page, index) {
  await page.locator('.lcard').nth(index).click();
  await page.waitForSelector('#screen-lesson.active .ph-retrieve');
}

async function clickCorrect(page) {
  const scope = page.locator('#screen-lesson.active .ph-retrieve');
  await scope.locator('.opt[data-c="true"]:not([disabled])').first().click();
  await page.waitForFunction(() => {
    const node = document.querySelector('#screen-lesson.active .ph-retrieve');
    return node && node.dataset.answered === '1';
  });
}

async function clickReveal(page) {
  await page.locator('#screen-lesson.active .reveal-btn:not([disabled])').first().click();
  await page.waitForFunction(() => {
    const body = document.querySelector('#screen-lesson.active .reveal-body');
    return body && body.classList.contains('show');
  });
}

async function beginEvaluation(page, controller, rootSelector, answer = 'A concrete deterministic response with enough detail.') {
  const callIndex = controller.calls.length;
  const root = page.locator(rootSelector);
  await root.locator('textarea.resp').fill(answer);
  await root.locator('.submit-btn').click();
  await controller.waitForCalls(callIndex + 1);
  return callIndex;
}

async function completeEvaluation(page, controller, rootSelector, score, suppliedVerdict) {
  const callIndex = await beginEvaluation(page, controller, rootSelector);
  await controller.fulfillJSON(callIndex, modelResult(score, suppliedVerdict));
  await page.waitForFunction(({ selector, expectedScore }) => {
    const root = document.querySelector(selector);
    const scoreNode = root && root.querySelector('.verdict.show .vscore');
    return scoreNode && Number(scoreNode.textContent) === expectedScore;
  }, { selector: rootSelector, expectedScore: score });
  return page.locator(`${rootSelector} .verdict.show .vtag`).textContent();
}

function intervalDays(review) {
  if (!review) return null;
  return (review.nextDue - review.lastReview) / DAY;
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

async function withEnvironment(browser, serverInfo, body, seed) {
  const controller = new ProviderController();
  const env = await createIsolatedPage(browser, serverInfo, controller, seed || normalSeed());
  try {
    return await body(env, controller);
  } finally {
    await controller.releaseAll();
    await env.context.close();
  }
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
    await runCase(results, 'legacy credential migration is origin-bound', async expect => {
      const probe = async savedConfig => withEnvironment(browser, serverInfo, async env => env.page.evaluate(synthetic => {
        const persisted = JSON.parse(localStorage.getItem('scholar.config') || '{}');
        return {
          retainedSynthetic: sessionStorage.getItem('scholar.apiKey') === synthetic,
          persistentCredentialRemoved: !Object.prototype.hasOwnProperty.call(persisted, 'key'),
          sessionOriginMatchesConfig: sessionStorage.getItem('scholar.keyOrigin') === new URL(persisted.baseURL).origin
        };
      }, SYNTHETIC_KEY), {
        local: { 'scholar.config': JSON.stringify(savedConfig) },
        session: {}
      });

      const same = await probe({
        provider: 'deepseek', kind: 'openai', baseURL: 'https://api.deepseek.com/v1', model: 'legacy-model',
        temperature: 0.2, defaultsVersion: 'legacy-defaults', key: SYNTHETIC_KEY
      });
      const changed = await probe({
        provider: 'custom', kind: 'openai', baseURL: 'https://legacy-provider.invalid/v1', model: 'legacy-model',
        temperature: 0.2, defaultsVersion: 'legacy-defaults', key: SYNTHETIC_KEY
      });
      const unknown = await probe({
        provider: 'custom', kind: 'openai', baseURL: '', model: 'legacy-model',
        temperature: 0.2, defaultsVersion: CONFIG_VERSION, key: SYNTHETIC_KEY
      });

      expect(same.retainedSynthetic, 'legacy credential is retained when the saved original origin still matches');
      expect(same.persistentCredentialRemoved && same.sessionOriginMatchesConfig, 'same-origin migration removes the persistent credential and binds the session origin');
      expect(!changed.retainedSynthetic, 'legacy credential is cleared when defaults move configuration to a different origin');
      expect(changed.persistentCredentialRemoved && changed.sessionOriginMatchesConfig, 'changed-origin migration persists no credential and binds the resulting config origin');
      expect(!unknown.retainedSynthetic, 'legacy credential with an unknown original origin is cleared');
      expect(unknown.persistentCredentialRemoved && unknown.sessionOriginMatchesConfig, 'unknown-origin migration persists no credential');
    });

    await runCase(results, 'evaluation ownership survives course switch, delete, and retune', async expect => {
      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topicA = 'Evaluation Owner A';
        const topicB = 'Evaluation Owner B';
        await importCourse(env.page, coursePayload(topicA));
        await importCourse(env.page, coursePayload(topicB));
        await selectLibraryCourse(env.page, topicA);
        await openLessonFromSyllabus(env.page, 0);
        const switchedCall = await beginEvaluation(env.page, controller, '#forge0');
        const requestOwnedByA = controller.calls[switchedCall].originalCourseContext.includes(topicA);
        await selectLibraryCourse(env.page, topicB);
        await controller.fulfillJSON(switchedCall, modelResult(100, 'PASS'));
        await sleep(100);
        const switchedA = await readStoredCourse(env.page, topicA);
        const switchedB = await readStoredCourse(env.page, topicB);
        expect(requestOwnedByA, 'course-switch evaluation request carries the original course context');
        expect(switchedA.progress.xp === 0 && switchedB.progress.xp === 0, 'course-switch completion cannot award either the original or newly active course');
        expect(await env.page.locator('#syl-title').textContent() === topicB, 'course-switch completion leaves the newly selected course view intact');
        expect(controller.calls.length === 1, 'course-switch grading uses exactly one provider call');
      });

      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topic = 'Deleted Evaluation Owner';
        await importCourse(env.page, coursePayload(topic));
        await openLessonFromSyllabus(env.page, 0);
        const deletedCall = await beginEvaluation(env.page, controller, '#bossbox0');
        await deleteLibraryCourse(env.page, topic);
        await controller.fulfillJSON(deletedCall, modelResult(100, 'PASS'));
        await sleep(100);
        expect(await readStoredCourse(env.page, topic) === null, 'deleted course cannot be recreated by a deferred grade');
        expect(await env.page.locator('.ccard').filter({ hasText: topic }).count() === 0, 'deleted course remains absent from public library UI');
        expect(controller.calls.length === 1, 'delete-during-grade uses exactly one provider call');
      });

      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topic = 'Retuned Evaluation Owner';
        const freshMarker = 'FRESH_RETUNED_LESSON';
        await importCourse(env.page, coursePayload(topic));
        await openLessonFromSyllabus(env.page, 0);
        const staleGrade = await beginEvaluation(env.page, controller, '#missionbox0');
        await env.page.getByRole('button', { name: 'HARDER', exact: true }).click();
        await controller.waitForCalls(2);
        expect(controller.calls[1].stream, 'retune starts one streamed lesson request after the pending grade');
        await controller.fulfillSSE(1, JSON.stringify(basicLesson(freshMarker)));
        await env.page.waitForFunction(marker => document.getElementById('screen-lesson').textContent.includes(marker), freshMarker);
        await controller.fulfillJSON(staleGrade, modelResult(100, 'PASS'));
        await sleep(100);
        const retuned = await readStoredCourse(env.page, topic);
        const visible = await env.page.locator('#screen-lesson').innerText();
        expect(retuned.revision === 2, 'retune advances the course revision');
        expect(retuned.progress.xp === 0 && retuned.progress.missions.length === 0 && Object.keys(retuned.progress.reviews || {}).length === 0, 'old-revision grade cannot award, unlock, or seed review state');
        expect(visible.includes(freshMarker) && !(await env.page.locator('#missionbox0 .verdict.show').count()), 'old-revision grade cannot replace or annotate the fresh lesson view');
        expect(controller.calls.length === 2, 'retune ownership scenario uses one grade call and one lesson call');
        expect(env.telemetry.blockedExternal === 0, 'evaluation ownership scenarios contact no live external service');
      });
    });

    await runCase(results, 'model verdict is canonicalized from score and course threshold', async expect => {
      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topic = 'Canonical Verdict Course';
        await importCourse(env.page, coursePayload(topic, { difficulty: 60 }));
        await openLessonFromSyllabus(env.page, 0);
        const pass = await completeEvaluation(env.page, controller, '#forge0', 70, 'RETRY');
        const partial = await completeEvaluation(env.page, controller, '#forge0', 69, 'PASS');
        const retry = await completeEvaluation(env.page, controller, '#forge0', 49, 'PASS');
        expect(pass === 'PASS', 'score at the course pass bar canonicalizes to PASS despite model verdict');
        expect(partial === 'PARTIAL', 'score below pass bar but within twenty points canonicalizes to PARTIAL');
        expect(retry === 'RETRY', 'score below the partial band canonicalizes to RETRY');
        expect(controller.calls.length === 3, 'three verdict checks make exactly three grading calls');
        expect(env.telemetry.blockedExternal === 0, 'verdict checks use deterministic mocks only');
      });
    });

    await runCase(results, 'persistent reward ledger and monotonic boss state', async expect => {
      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topic = 'Persistent Reward Course';
        await importCourse(env.page, coursePayload(topic));
        await openLessonFromSyllabus(env.page, 0);
        await clickCorrect(env.page);
        await clickReveal(env.page);
        await completeEvaluation(env.page, controller, '#forge0', 40, 'PASS');
        await completeEvaluation(env.page, controller, '#bossbox0', 80, 'RETRY');
        await completeEvaluation(env.page, controller, '#missionbox0', 80, 'RETRY');
        const first = await readStoredCourse(env.page, topic);
        const firstReview = first.progress.reviews && first.progress.reviews['0'];
        expect(first.progress.xp === 164, 'first retrieve, reveal, forge, boss, and mission claims award their exact XP once');
        expect(first.progress.bosses['0'] === 20, 'first boss score stores twenty remaining HP');
        expect(intervalDays(firstReview) === 1, 'first mission completion seeds a one-day review without extra review advancement');

        await env.page.evaluate(() => openLesson(0));
        await env.page.waitForSelector('#screen-lesson.active .ph-retrieve');
        const rerenderLocks = await env.page.evaluate(() => ({
          retrieveDisabled: document.querySelector('#screen-lesson.active .ph-retrieve .opt')?.disabled === true,
          revealDisabled: document.querySelector('#screen-lesson.active .reveal-btn')?.disabled === true
        }));
        expect(rerenderLocks.retrieveDisabled && rerenderLocks.revealDisabled, 'rerender restores fixed-reward controls as completed and disabled');
        await completeEvaluation(env.page, controller, '#forge0', 40, 'RETRY');
        await completeEvaluation(env.page, controller, '#forge0', 80, 'RETRY');
        await completeEvaluation(env.page, controller, '#bossbox0', 20, 'PASS');
        const rerendered = await readStoredCourse(env.page, topic);
        const rerenderedReview = rerendered.progress.reviews && rerendered.progress.reviews['0'];
        expect(rerendered.progress.xp === 182, 'rerender blocks replay while awarding only the forge score-improvement delta');
        expect(rerendered.progress.bosses['0'] === 20, 'lower later boss score cannot increase stored HP');
        expect(rerenderedReview && rerenderedReview.nextDue === firstReview.nextDue && rerenderedReview.lastReview === firstReview.lastReview, 'repeated passing mission cannot advance the seeded review');

        await env.page.reload({ waitUntil: 'domcontentloaded' });
        await selectLibraryCourse(env.page, topic);
        await openLessonFromSyllabus(env.page, 0);
        const reloadLocks = await env.page.evaluate(() => ({
          retrieveDisabled: document.querySelector('#screen-lesson.active .ph-retrieve .opt')?.disabled === true,
          revealDisabled: document.querySelector('#screen-lesson.active .reveal-btn')?.disabled === true
        }));
        expect(reloadLocks.retrieveDisabled && reloadLocks.revealDisabled, 'reload restores fixed-reward controls as completed and disabled');
        await completeEvaluation(env.page, controller, '#forge0', 100, 'RETRY');
        await completeEvaluation(env.page, controller, '#bossbox0', 100, 'RETRY');
        const reloaded = await readStoredCourse(env.page, topic);
        expect(reloaded.progress.xp === 205, 'reload blocks fixed-reward replay and awards only forge and boss improvement deltas');
        expect(reloaded.progress.bosses['0'] === 0, 'perfect boss score reduces stored HP to zero');
        expect(await env.page.locator('#stamp0').evaluate(node => node.classList.contains('show')), 'defeated boss stamp is visible immediately');

        await env.page.reload({ waitUntil: 'domcontentloaded' });
        await selectLibraryCourse(env.page, topic);
        await openLessonFromSyllabus(env.page, 0);
        const restored = await env.page.evaluate(() => ({
          hpWidth: document.getElementById('hp0').style.width,
          stampVisible: document.getElementById('stamp0').classList.contains('show')
        }));
        expect(restored.hpWidth === '0%' && restored.stampVisible, 'zero boss HP and defeated presentation restore after reload');
        expect(controller.calls.length === 8, 'reward and boss scenario makes exactly eight grading calls');
        expect(env.telemetry.blockedExternal === 0, 'reward scenario contacts no live external service');
      });
    });

    await runCase(results, 'mission-only SRS seeding and exact review intervals', async expect => {
      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topic = 'Exact SRS Course';
        await importCourse(env.page, coursePayload(topic));
        await openLessonFromSyllabus(env.page, 0);
        await completeEvaluation(env.page, controller, '#missionbox0', 59, 'PASS');
        const failedMission = await readStoredCourse(env.page, topic);
        expect(failedMission.progress.missions.length === 0 && Object.keys(failedMission.progress.reviews || {}).length === 0, 'sub-threshold mission neither completes nor seeds SRS');

        await completeEvaluation(env.page, controller, '#missionbox0', 60, 'RETRY');
        const seeded = await readStoredCourse(env.page, topic);
        const seededReview = seeded.progress.reviews && seeded.progress.reviews['0'];
        expect(seeded.progress.missions.length === 1 && intervalDays(seededReview) === 1, 'first passing mission alone seeds the one-day interval');

        await completeEvaluation(env.page, controller, '#missionbox0', 100, 'RETRY');
        const repeatedMission = await readStoredCourse(env.page, topic);
        const repeatedReview = repeatedMission.progress.reviews && repeatedMission.progress.reviews['0'];
        expect(repeatedReview && repeatedReview.nextDue === seededReview.nextDue && repeatedReview.lastReview === seededReview.lastReview, 'later passing mission cannot masquerade as a review');

        const observedIntervals = [intervalDays(seededReview)];
        let current = repeatedMission;
        for (const expectedInterval of [3, 7, 14, 30]) {
          const due = current.progress.reviews['0'].nextDue;
          await env.page.evaluate(value => window.__setScholarTestNow(value), due);
          await env.page.evaluate(() => go('home'));
          const queueItem = env.page.locator('.rq-item').filter({ hasText: topic });
          expect(await queueItem.count() === 1, `scheduled ${expectedInterval}-day review appears exactly once in the public queue`);
          await queueItem.click();
          await env.page.waitForSelector('.review-mode-banner');
          await clickCorrect(env.page);
          current = await readStoredCourse(env.page, topic);
          const interval = intervalDays(current.progress.reviews['0']);
          observedIntervals.push(interval);
          expect(interval === expectedInterval, `review schedules the exact ${expectedInterval}-day interval`);
        }
        expect(JSON.stringify(observedIntervals) === JSON.stringify([1, 3, 7, 14, 30]), 'public mission and review flow yields exactly 1, 3, 7, 14, 30 days');

        const beforeReplay = await readStoredCourse(env.page, topic);
        const beforeReplayReview = beforeReplay.progress.reviews['0'];
        const beforeReplayXP = beforeReplay.progress.xp;
        await env.page.evaluate(courseId => openReviewMode(courseId, 0), beforeReplay.id);
        const replayButton = env.page.locator('#screen-lesson.active .ph-retrieve .opt[data-c="true"]:not([disabled])');
        if (await replayButton.count()) await clickCorrect(env.page);
        const afterRerenderReplay = await readStoredCourse(env.page, topic);
        expect(afterRerenderReplay.progress.xp === beforeReplayXP && afterRerenderReplay.progress.reviews['0'].nextDue === beforeReplayReview.nextDue, 'review rerender cannot replay XP or advance SRS early');

        await env.page.reload({ waitUntil: 'domcontentloaded' });
        await env.page.evaluate(courseId => openReviewMode(courseId, 0), beforeReplay.id);
        const reloadReplayButton = env.page.locator('#screen-lesson.active .ph-retrieve .opt[data-c="true"]:not([disabled])');
        if (await reloadReplayButton.count()) await clickCorrect(env.page);
        const afterReloadReplay = await readStoredCourse(env.page, topic);
        expect(afterReloadReplay.progress.xp === beforeReplayXP && afterReloadReplay.progress.reviews['0'].nextDue === beforeReplayReview.nextDue, 'review reload cannot replay XP or advance SRS early');
        expect(controller.calls.length === 3, 'SRS scenario makes exactly three mission grading calls and no review transport calls');
        expect(env.telemetry.blockedExternal === 0, 'SRS scenario contacts no live external service');
      });
    });

    await runCase(results, 'active lesson context is course-owned and locked clicks are inert', async expect => {
      await withEnvironment(browser, serverInfo, async env => {
        const topicA = 'Context Course A';
        const topicB = 'Context Course B';
        const titlesA = ['A Foundation', 'A Advanced'];
        const titlesB = ['B Foundation', 'B Locked'];
        await importCourse(env.page, coursePayload(topicA, {
          stageCount: 2,
          stageTitles: titlesA,
          progress: { xp: 0, missions: [0], bosses: {}, reviews: {} }
        }));
        await importCourse(env.page, coursePayload(topicB, { stageCount: 2, stageTitles: titlesB }));

        await selectLibraryCourse(env.page, topicA);
        await openLessonFromSyllabus(env.page, 1);
        await env.page.getByRole('button', { name: 'ASK', exact: true }).click();
        const contextA = await env.page.locator('#chat-context').innerText();
        expect(contextA.includes(topicA) && contextA.includes(titlesA[1]), 'opened lesson appears in its owning course chat context');

        await selectLibraryCourse(env.page, topicB);
        await env.page.getByRole('button', { name: 'ASK', exact: true }).click();
        const switchedContext = await env.page.locator('#chat-context').innerText();
        expect(switchedContext.includes(topicB) && !switchedContext.includes('Current stage') && !switchedContext.includes(titlesA[1]), 'course switch clears a lesson context owned by another course');

        await selectLibraryCourse(env.page, topicB);
        await openLessonFromSyllabus(env.page, 0);
        await env.page.evaluate(() => openSyllabus());
        const lockedDisabled = await env.page.locator('.lcard.locked').evaluate(node => {const disabled=node.disabled;node.click();return disabled;});
        expect(lockedDisabled, 'locked stage is exposed as a native disabled control');
        expect(await env.page.locator('#screen-syllabus').evaluate(node => node.classList.contains('active')), 'locked stage click leaves the syllabus view active');
        await env.page.getByRole('button', { name: 'ASK', exact: true }).click();
        const lockedContext = await env.page.locator('#chat-context').innerText();
        expect(lockedContext.includes(topicB) && lockedContext.includes(titlesB[0]), 'locked stage click preserves the last valid lesson context');
        expect(!lockedContext.includes(titlesB[1]), 'locked stage click cannot install the locked stage as active context');
        expect(env.telemetry.blockedExternal === 0, 'context ownership scenario contacts no live external service');
      });
    });

    await runCase(results, 'stream timeout and abort never start fallback transport', async expect => {
      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const timeoutResult = await env.page.evaluate(async () => {
          try {
            await askJSON([{ role: 'user', content: 'deterministic timeout probe' }], { stream: true, timeoutMs: 35 });
            return { rejected: false };
          } catch (_) {
            return { rejected: true };
          }
        });
        await controller.waitForCalls(1);
        await sleep(75);
        expect(timeoutResult.rejected, 'stream timeout rejects the original operation');
        expect(controller.calls.length === 1, 'stream timeout issues exactly one transport call with no fallback request');
        expect(controller.calls[0].stream, 'timeout probe call is the streamed transport attempt');
        expect(env.telemetry.blockedExternal === 0, 'timeout probe contacts only the intercepted deterministic endpoint');
      });

      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const abortResult = await env.page.evaluate(async () => {
          const controller = new AbortController();
          const pending = askJSON([{ role: 'user', content: 'deterministic abort probe' }], {
            stream: true,
            timeoutMs: 5000,
            signal: controller.signal
          });
          setTimeout(() => controller.abort(), 25);
          try {
            await pending;
            return { rejected: false };
          } catch (_) {
            return { rejected: true };
          }
        });
        await controller.waitForCalls(1);
        await sleep(75);
        expect(abortResult.rejected, 'external abort rejects the original operation');
        expect(controller.calls.length === 1, 'external abort issues exactly one transport call with no fallback request');
        expect(controller.calls[0].stream, 'abort probe call is the streamed transport attempt');
        expect(env.telemetry.blockedExternal === 0, 'abort probe contacts only the intercepted deterministic endpoint');
      });
    });

    await runCase(results, 'persistent reward mutation proof', async expect => {
      await withEnvironment(browser, serverInfo, async env => {
        const topic = 'Reward Mutation Proof';
        await importCourse(env.page, coursePayload(topic));
        await openLessonFromSyllabus(env.page, 0);
        const before = await readStoredCourse(env.page, topic);
        await clickCorrect(env.page);
        const claimed = await readStoredCourse(env.page, topic);
        expect(claimed.progress.xp === 30, 'mutation fixture first retrieve claim establishes the oracle baseline');

        await env.page.evaluate(({ expectedTopic, oldProgress, retainedXP }) => {
          const library = JSON.parse(localStorage.getItem('scholar.library') || '[]');
          const course = library.find(item => item.topic === expectedTopic);
          course.progress = JSON.parse(JSON.stringify(oldProgress));
          course.progress.xp = retainedXP;
          localStorage.setItem('scholar.library', JSON.stringify(library));
        }, { expectedTopic: topic, oldProgress: before.progress, retainedXP: claimed.progress.xp });
        await env.page.reload({ waitUntil: 'domcontentloaded' });
        await selectLibraryCourse(env.page, topic);
        await openLessonFromSyllabus(env.page, 0);
        await clickCorrect(env.page);
        const mutated = await readStoredCourse(env.page, topic);
        let caughtReason = '';
        try {
          if (mutated.progress.xp !== claimed.progress.xp) throw new Error('reward replay invariant rejected the deliberately removed claim history');
        } catch (error) {
          caughtReason = error.message;
        }
        mutationCaught = Boolean(caughtReason);
        expect(mutationCaught, 'the reward replay oracle catches removal of persisted claim history in an isolated context');
        expect(mutated.progress.xp > claimed.progress.xp, 'the mutation creates an observable replay regression rather than a synthetic test-only failure');
        expect(sha256File(CANDIDATE_PATH) === candidateHashBefore, 'in-memory/storage mutation leaves candidate source bytes unchanged during its case');
      });
    });
  } finally {
    await browser.close();
    await new Promise(resolve => serverInfo.server.close(resolve));
  }

  const candidateHashAfter = sha256File(CANDIDATE_PATH);
  const testHash = sha256File(TEST_PATH);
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
    testSha256: testHash,
    sourceUnchanged,
    providerMode: 'deterministic intercepted mocks only; no live network; synthetic credential values redacted',
    mutationProof: {
      method: 'isolated context removed persisted claim history while retaining awarded XP, then replayed the public retrieve interaction',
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
