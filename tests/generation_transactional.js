'use strict';

const crypto = require('crypto');
const fs = require('fs');
const http = require('http');
const path = require('path');
const { chromium } = require('/home/alpha_/camofox/node_modules/playwright-core');

const PROJECT_ROOT = '/home/alpha_/Developer/scholar-mobile';
const CANDIDATE_PATH = path.join(PROJECT_ROOT, 'web', 'scholar.html');
const TEST_PATH = path.join(PROJECT_ROOT, 'tests', 'generation_transactional.js');
const EXECUTABLE_PATH = '/home/alpha_/.cache/ms-playwright/chromium-1228/chrome-linux64/chrome';
const MOCK_BASE_URL = 'https://mock.scholar.test/v1';
const MOCK_ORIGIN = new URL(MOCK_BASE_URL).origin;
const CONFIG_VERSION = 'deepseek-v4-flash-private-v1';
const SYNTHETIC_KEY = 'synthetic-generation-transaction-key';
const BASE_TIME = 2_100_000_000_000;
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
    this.calls.push({
      route,
      payload,
      stream: payload.stream === true,
      settled: false
    });
  }

  async waitForCalls(count, timeoutMs = 5000) {
    await waitFor(() => this.calls.length >= count, `${count} deterministic provider request(s)`, timeoutMs);
  }

  getCall(index) {
    const call = this.calls[index];
    if (!call) throw new Error(`No provider request at index ${index}`);
    if (call.settled) throw new Error(`Provider request ${index} was already settled`);
    call.settled = true;
    return call;
  }

  async fulfillSSE(index, content) {
    const call = this.getCall(index);
    const event = JSON.stringify({ choices: [{ delta: { content } }] });
    await call.route.fulfill({
      status: 200,
      contentType: 'text/event-stream; charset=utf-8',
      body: `data: ${event}\n\ndata: [DONE]\n\n`
    });
  }

  async fulfillRawSSE(index, body, status = 200) {
    const call = this.getCall(index);
    await call.route.fulfill({
      status,
      contentType: 'text/event-stream; charset=utf-8',
      body
    });
  }

  async fulfillJSON(index, content) {
    const call = this.getCall(index);
    await call.route.fulfill({
      status: 200,
      contentType: 'application/json; charset=utf-8',
      body: JSON.stringify({ choices: [{ message: { content } }] })
    });
  }

  async fulfillHTTPError(index, status, body) {
    const call = this.getCall(index);
    await call.route.fulfill({
      status,
      contentType: 'text/plain; charset=utf-8',
      body: body || 'deterministic provider failure'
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

function stage(marker, index = 0) {
  return {
    no: String(index + 1).padStart(2, '0'),
    title: `${marker} Stage ${index + 1}`,
    mentor: 'Deterministic Tester',
    mtag: 'VERIFY',
    objective: `Verify ${marker} stage ${index + 1}.`
  };
}

function syllabusResult(stageCount, marker) {
  return {
    deck: `${marker} deterministic course overview.`,
    stages: Array.from({ length: stageCount }, (_, index) => stage(marker, index))
  };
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
    boss: { name: 'Transaction Boss', task: 'Synthesize the mechanism.', gold: 'A precise synthesis.', dmg: 70 },
    mission: { name: 'Field Test', why: 'Practice matters.', task: 'Run one real test and log the result.' },
    quote: ['Precision beats confidence.', 'Mentor // Tester'],
    structureType: 'Reference Build'
  };
}

function coursePayload(topic, options = {}) {
  const stageCount = options.stageCount || 1;
  const syllabus = Array.from({ length: stageCount }, (_, index) => stage(options.stageMarker || topic, index));
  const lessons = {};
  if (options.withLessons !== false) {
    for (let index = 0; index < stageCount; index += 1) lessons[String(index)] = basicLesson(`${options.lessonMarker || topic} / ${index}`);
  }
  return {
    id: `raw-${topic}`,
    topic,
    mission: 'Verify generation transactions.',
    difficulty: options.difficulty == null ? 60 : options.difficulty,
    realism: options.realism == null ? 70 : options.realism,
    stageCount,
    extra: 'Deterministic test instructions.',
    deck: `${topic} original overview.`,
    syllabus,
    structureTypes: syllabus.map(() => 'Reference Build'),
    lessons,
    lessonDiff: options.lessonDiff || {},
    revision: options.revision == null ? 7 : options.revision,
    progress: options.progress || { xp: 0, missions: [], bosses: {}, reviews: {}, rewards: {}, rewardsVersion: 1 },
    created: BASE_TIME
  };
}

function seededProgress() {
  return {
    xp: 321,
    missions: [0],
    bosses: { 0: 23 },
    reviews: { 0: { count: 3, lastReview: BASE_TIME - 1000, nextDue: BASE_TIME + 1000 } },
    rewards: { '7:0:retrieve': 30, '7:0:mission': 50 },
    rewardsVersion: 1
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

async function createIsolatedPage(browser, serverInfo, controller) {
  const context = await browser.newContext({ viewport: { width: 1024, height: 900 } });
  await context.addInitScript(({ storageSeed, fixedNow }) => {
    const nativeNow = Date.now.bind(Date);
    Date.now = () => {
      try { return Number(localStorage.getItem('__scholar.testNow')) || fixedNow; } catch (_) { return fixedNow || nativeNow(); }
    };
    let randomState = 0x5eed5678;
    Math.random = () => {
      randomState = (Math.imul(randomState, 1664525) + 1013904223) >>> 0;
      return randomState / 0x100000000;
    };
    try {
      if (!localStorage.getItem('__scholar.transactionHarnessInitialized')) {
        localStorage.clear();
        sessionStorage.clear();
        Object.entries(storageSeed.local || {}).forEach(([key, value]) => localStorage.setItem(key, value));
        Object.entries(storageSeed.session || {}).forEach(([key, value]) => sessionStorage.setItem(key, value));
        localStorage.setItem('__scholar.testNow', String(fixedNow));
        localStorage.setItem('__scholar.transactionHarnessInitialized', '1');
      }
    } catch (_) {
      // The init script also runs in an opaque initial document.
    }
  }, { storageSeed: normalSeed(), fixedNow: BASE_TIME });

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
      await route.fulfill({ status: 204 });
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

async function withEnvironment(browser, serverInfo, body) {
  const controller = new ProviderController();
  const env = await createIsolatedPage(browser, serverInfo, controller);
  try {
    return await body(env, controller);
  } finally {
    await controller.releaseAll();
    await env.context.close();
  }
}

async function importCourse(page, payload, filename = 'transaction-course.json') {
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

async function readStoredCourse(page, topic) {
  return page.evaluate(expectedTopic => {
    const library = JSON.parse(localStorage.getItem('scholar.library') || '[]');
    return library.find(course => course.topic === expectedTopic) || null;
  }, topic);
}

async function serializedStoredCourse(page, topic) {
  return page.evaluate(expectedTopic => {
    const library = JSON.parse(localStorage.getItem('scholar.library') || '[]');
    const course = library.find(item => item.topic === expectedTopic);
    return course ? JSON.stringify(course) : null;
  }, topic);
}

async function serializedActiveCourse(page) {
  return page.evaluate(() => COURSE ? JSON.stringify(COURSE) : null);
}

async function startLibraryWriteCounter(page) {
  await page.evaluate(() => {
    window.__scholarLibraryWrites = 0;
    if (!window.__scholarOriginalSetItem) {
      window.__scholarOriginalSetItem = Storage.prototype.setItem;
      Storage.prototype.setItem = function(key, value) {
        if (this === localStorage && key === 'scholar.library') window.__scholarLibraryWrites += 1;
        return window.__scholarOriginalSetItem.call(this, key, value);
      };
    }
  });
}

async function libraryWriteCount(page) {
  return page.evaluate(() => window.__scholarLibraryWrites || 0);
}

async function startGeneration(page, topic, stageCount = 5) {
  await page.locator('#in-topic').fill(topic);
  await page.locator('#in-stages').evaluate((input, value) => {
    input.value = String(value);
    input.dispatchEvent(new Event('input', { bubbles: true }));
  }, stageCount);
  await page.locator('#gen-btn').click();
}

async function waitForGenerationFailure(page, topic) {
  await page.waitForFunction(expectedTopic => {
    const home = document.getElementById('screen-home');
    const library = JSON.parse(localStorage.getItem('scholar.library') || '[]');
    return home.classList.contains('active') && COURSE === null && !library.some(course => course.topic === expectedTopic);
  }, topic);
  await page.waitForFunction(() => !document.getElementById('gen-btn').disabled);
}

async function openLesson(page, index = 0) {
  await page.locator('.lcard').nth(index).click();
  await page.waitForSelector('#screen-lesson.active .ph-retrieve');
}

async function confirmRetune(page, name) {
  await page.getByRole('button', { name, exact: true }).click();
  await page.locator('#confirm-overlay.open').waitFor();
  await page.locator('#confirm-yes').click();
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

function exactResetState(course) {
  return Boolean(course)
    && JSON.stringify(course.lessons) === '{}'
    && JSON.stringify(course.lessonDiff) === '{}'
    && JSON.stringify(course.progress) === JSON.stringify({
      xp: 0,
      missions: [],
      bosses: {},
      reviews: {},
      rewards: {},
      rewardsVersion: 1
    });
}

async function transportProbe(browser, serverInfo, mode) {
  return withEnvironment(browser, serverInfo, async (env, controller) => {
    if (mode === 'timeout') {
      const result = await env.page.evaluate(async () => {
        try {
          await askJSON([{ role: 'user', content: 'typed timeout probe' }], { stream: true, timeoutMs: 35 });
          return { resolved: true };
        } catch (error) {
          return { resolved: false, code: error && error.code || '', message: error && error.message || '' };
        }
      });
      await controller.waitForCalls(1);
      await sleep(70);
      return { result, calls: controller.calls.map(call => ({ stream: call.stream })), telemetry: env.telemetry };
    }

    if (mode === 'abort') {
      const result = await env.page.evaluate(async () => {
        const aborter = new AbortController();
        const pending = askJSON([{ role: 'user', content: 'typed abort probe' }], {
          stream: true,
          timeoutMs: 5000,
          signal: aborter.signal
        });
        setTimeout(() => aborter.abort(), 25);
        try {
          await pending;
          return { resolved: true };
        } catch (error) {
          return { resolved: false, code: error && error.code || '', name: error && error.name || '', message: error && error.message || '' };
        }
      });
      await controller.waitForCalls(1);
      await sleep(70);
      return { result, calls: controller.calls.map(call => ({ stream: call.stream })), telemetry: env.telemetry };
    }

    const pending = env.page.evaluate(async probeMode => {
      let fallbackCount = 0;
      let originalBodyDescriptor = null;
      if (probeMode === 'unsupported') {
        originalBodyDescriptor = Object.getOwnPropertyDescriptor(Response.prototype, 'body');
        let hideFirstResponseBody = true;
        Object.defineProperty(Response.prototype, 'body', {
          configurable: true,
          get() {
            if (hideFirstResponseBody) {
              hideFirstResponseBody = false;
              return null;
            }
            return originalBodyDescriptor.get.call(this);
          }
        });
      }
      try {
        const value = await askJSON([{ role: 'user', content: `typed ${probeMode} probe` }], {
          stream: true,
          timeoutMs: 5000,
          onFallback() { fallbackCount += 1; }
        });
        return { resolved: true, value, fallbackCount };
      } catch (error) {
        return {
          resolved: false,
          code: error && error.code || '',
          message: error && error.message || '',
          fallbackCount
        };
      } finally {
        if (originalBodyDescriptor) Object.defineProperty(Response.prototype, 'body', originalBodyDescriptor);
      }
    }, mode);

    await controller.waitForCalls(1);
    if (mode === 'http') {
      await controller.fulfillHTTPError(0, 503, 'deterministic unavailable');
    } else if (mode === 'empty') {
      await controller.fulfillRawSSE(0, 'data: [DONE]\n\n');
    } else if (mode === 'malformed') {
      await controller.fulfillRawSSE(0, 'data: {not-json}\n\ndata: [DONE]\n\n');
    } else if (mode === 'unsupported') {
      await controller.fulfillRawSSE(0, 'data: [DONE]\n\n');
      await controller.waitForCalls(2);
      await controller.fulfillJSON(1, JSON.stringify({ accepted: true }));
    } else {
      throw new Error(`Unknown transport probe: ${mode}`);
    }

    const result = await pending;
    await sleep(70);
    return {
      result,
      calls: controller.calls.map(call => ({ stream: call.stream })),
      telemetry: env.telemetry
    };
  });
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
    await runCase(results, 'generated syllabus schema rejection precedes persistence', async expect => {
      await withEnvironment(browser, serverInfo, async (env, controller) => {
        await startLibraryWriteCounter(env.page);

        const wrongCountTopic = 'Rejected Wrong Count Course';
        await startGeneration(env.page, wrongCountTopic, 5);
        await controller.waitForCalls(1);
        await controller.fulfillSSE(0, JSON.stringify(syllabusResult(4, 'WRONG_COUNT')));
        await waitForGenerationFailure(env.page, wrongCountTopic);
        expect(await serializedStoredCourse(env.page, wrongCountTopic) === null, 'wrong generated stage count is rejected before a course is stored');
        expect(await libraryWriteCount(env.page) === 0, 'wrong-count rejection performs zero scholar.library writes');

        const wrongTypeTopic = 'Rejected Wrong Type Course';
        await startGeneration(env.page, wrongTypeTopic, 5);
        await controller.waitForCalls(2);
        const wrongType = syllabusResult(5, 'WRONG_TYPE');
        wrongType.stages[2] = 'not-a-stage-object';
        await controller.fulfillSSE(1, JSON.stringify(wrongType));
        await waitForGenerationFailure(env.page, wrongTypeTopic);

        const state = await env.page.evaluate(() => ({
          libraryLength: JSON.parse(localStorage.getItem('scholar.library') || '[]').length,
          activeCourse: COURSE === null,
          homeActive: document.getElementById('screen-home').classList.contains('active')
        }));
        expect(state.libraryLength === 0 && state.activeCourse && state.homeActive, 'wrong generated stage type leaves no active or persisted course');
        expect(await libraryWriteCount(env.page) === 0, 'wrong-type rejection also performs zero scholar.library writes');
        expect(controller.calls.length === 2 && controller.calls.every(call => call.stream), 'two malformed syllabi use exactly two streamed transports with no fallback');
        expect(env.telemetry.blockedExternal === 0, 'syllabus rejection contacts no live external service');
      });
    });

    await runCase(results, 'generated lesson schema rejection is transactional', async expect => {
      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topic = 'Malformed Lesson Course';
        await importCourse(env.page, coursePayload(topic, { withLessons: false, revision: 4 }));
        const baseline = await serializedStoredCourse(env.page, topic);
        await startLibraryWriteCounter(env.page);

        const malformedLessons = [];
        const missingNested = basicLesson('MISSING_NESTED');
        delete missingNested.boss.gold;
        malformedLessons.push(missingNested);
        const zeroCorrect = basicLesson('ZERO_CORRECT');
        zeroCorrect.retrieve.opts.forEach(option => { option[1] = false; });
        malformedLessons.push(zeroCorrect);
        const multipleCorrect = basicLesson('MULTIPLE_CORRECT');
        multipleCorrect.retrieve.opts[1][1] = true;
        malformedLessons.push(multipleCorrect);

        for (let index = 0; index < malformedLessons.length; index += 1) {
          if (index === 0) await env.page.locator('.lcard').first().click();
          else await env.page.getByRole('button', { name: 'RETRY', exact: true }).click();
          await controller.waitForCalls(index + 1);
          await controller.fulfillSSE(index, JSON.stringify(malformedLessons[index]));
          await env.page.getByText('Authoring failed', { exact: true }).waitFor();
          expect(await serializedStoredCourse(env.page, topic) === baseline, `malformed lesson variant ${index + 1} preserves the exact serialized course`);
        }

        const stored = await readStoredCourse(env.page, topic);
        expect(stored.revision === 4 && Object.keys(stored.lessons).length === 0, 'missing nested data and zero/multiple correct options cannot persist a lesson or revision');
        expect(await libraryWriteCount(env.page) === 0, 'all malformed lesson responses perform zero scholar.library writes');
        expect(controller.calls.length === 3 && controller.calls.every(call => call.stream), 'three malformed lessons use exactly three streamed transports without repair/fallback calls');
        expect(env.telemetry.blockedExternal === 0, 'lesson schema rejection contacts no live external service');
      });
    });

    await runCase(results, 'failed course and lesson retunes preserve exact state', async expect => {
      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topic = 'Failed Whole Course Retune';
        await importCourse(env.page, coursePayload(topic, {
          stageCount: 2,
          revision: 7,
          progress: seededProgress(),
          lessonDiff: { 0: { difficulty: 74, realism: 81 } },
          lessonMarker: 'WHOLE_ORIGINAL'
        }));
        const baseline = await serializedStoredCourse(env.page, topic);
        await startLibraryWriteCounter(env.page);

        await confirmRetune(env.page, 'HARDER');
        await controller.waitForCalls(1);
        await controller.fulfillSSE(0, JSON.stringify(syllabusResult(1, 'INVALID_REPLACEMENT')));
        await env.page.waitForFunction(expectedTopic => document.getElementById('screen-syllabus').classList.contains('active') && document.getElementById('syl-title').textContent === expectedTopic, topic);

        expect(await serializedStoredCourse(env.page, topic) === baseline, 'failed whole-course retune preserves the exact stored course object');
        expect(await serializedActiveCourse(env.page) === baseline, 'failed whole-course retune preserves the exact active object, revision, progress, and lessons');
        expect(await libraryWriteCount(env.page) === 0, 'failed whole-course retune performs zero scholar.library writes');
        expect(controller.calls.length === 1 && controller.calls[0].stream, 'failed whole-course retune uses one streamed transport with no fallback');
        expect(env.telemetry.blockedExternal === 0, 'failed whole-course retune contacts no live external service');
      });

      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topic = 'Failed Lesson Retune';
        const originalMarker = 'LESSON_ORIGINAL';
        await importCourse(env.page, coursePayload(topic, {
          revision: 7,
          progress: seededProgress(),
          lessonDiff: { 0: { difficulty: 67, realism: 73 } },
          lessonMarker: originalMarker
        }));
        await openLesson(env.page, 0);
        const baseline = await serializedStoredCourse(env.page, topic);
        await startLibraryWriteCounter(env.page);

        await env.page.getByRole('button', { name: 'HARDER', exact: true }).click();
        await controller.waitForCalls(1);
        const malformedReplacement = basicLesson('INVALID_LESSON_RETUNE');
        delete malformedReplacement.mission.task;
        await controller.fulfillSSE(0, JSON.stringify(malformedReplacement));
        await env.page.waitForFunction(marker => document.getElementById('screen-lesson').textContent.includes(marker), originalMarker);

        expect(await serializedStoredCourse(env.page, topic) === baseline, 'failed lesson retune preserves the exact stored course object');
        expect(await serializedActiveCourse(env.page) === baseline, 'failed lesson retune preserves the exact active revision, progress, lessonDiff, and lesson');
        expect((await env.page.locator('#screen-lesson').innerText()).includes(originalMarker), 'failed lesson retune restores the original lesson UI');
        expect(await libraryWriteCount(env.page) === 0, 'failed lesson retune performs zero scholar.library writes');
        expect(controller.calls.length === 1 && controller.calls[0].stream, 'failed lesson retune uses one streamed transport with no fallback');
        expect(env.telemetry.blockedExternal === 0, 'failed lesson retune contacts no live external service');
      });
    });

    await runCase(results, 'newest whole-course retune wins once and resets dependent state', async expect => {
      await withEnvironment(browser, serverInfo, async (env, controller) => {
        const topic = 'Concurrent Whole Course Retunes';
        const baselineDifficulty = 60;
        await importCourse(env.page, coursePayload(topic, {
          stageCount: 2,
          difficulty: baselineDifficulty,
          revision: 7,
          progress: seededProgress(),
          lessonDiff: { 0: { difficulty: 76, realism: 88 }, 1: { difficulty: 82, realism: 91 } },
          lessonMarker: 'DEPENDENT_OLD_LESSON'
        }));
        await openLesson(env.page, 0);
        await env.page.getByRole('button', { name: 'CURRICULUM', exact: true }).click();
        const before = await readStoredCourse(env.page, topic);
        await startLibraryWriteCounter(env.page);

        await confirmRetune(env.page, 'HARDER');
        await controller.waitForCalls(1);
        await env.page.evaluate(() => retuneCourse('easier'));
        await env.page.locator('#confirm-overlay.open').waitFor();
        await env.page.locator('#confirm-yes').click();
        await controller.waitForCalls(2);

        const newestMarker = 'NEWEST_RETUNE_RESULT';
        const staleMarker = 'STALE_OLDER_RETUNE_RESULT';
        await controller.fulfillSSE(1, JSON.stringify(syllabusResult(2, newestMarker)));
        await waitFor(async () => {
          const stored = await readStoredCourse(env.page, topic);
          return Boolean(stored && stored.deck.includes(newestMarker) && stored.revision === before.revision + 1);
        }, 'newest whole-course retune commit');

        const afterNewestSerialized = await serializedStoredCourse(env.page, topic);
        const afterNewest = JSON.parse(afterNewestSerialized);
        const writesAfterNewest = await libraryWriteCount(env.page);
        await controller.fulfillSSE(0, JSON.stringify(syllabusResult(2, staleMarker)));
        await sleep(200);
        const finalSerialized = await serializedStoredCourse(env.page, topic);
        const finalCourse = JSON.parse(finalSerialized);
        const activeContext = await env.page.evaluate(() => ({
          stage: activeLessonStage(),
          raw: JSON.parse(JSON.stringify(ACTIVE_LESSON_CONTEXT)),
          screen: document.querySelector('.screen.active').id
        }));

        expect(controller.calls.length === 2 && controller.calls.every(call => call.stream), 'two concurrent whole-course retunes issue exactly two streamed transports');
        expect(afterNewest.revision === before.revision + 1 && finalCourse.revision === before.revision + 1, 'only the newest retune increments revision exactly once');
        expect(writesAfterNewest === 1 && await libraryWriteCount(env.page) === 1, 'only the newest retune performs one scholar.library commit');
        expect(finalSerialized === afterNewestSerialized, 'out-of-order stale completion cannot change any byte of the newest serialized course');
        expect(finalCourse.difficulty === baselineDifficulty - 15 && finalCourse.deck.includes(newestMarker), 'the newer easier retune owns difficulty and syllabus content');
        expect(!finalSerialized.includes(staleMarker) && !finalSerialized.includes('DEPENDENT_OLD_LESSON'), 'stale retune output and old generated lessons are absent after commit');
        expect(exactResetState(finalCourse), 'successful whole-course retune exactly resets lessons, lessonDiff, XP, missions, bosses, reviews, and rewards');
        expect(activeContext.stage === null && activeContext.raw.courseId === null && activeContext.raw.stageIndex === null, 'successful whole-course retune clears dependent active-lesson context');
        expect(activeContext.screen === 'screen-syllabus', 'successful newest retune returns the active course to its syllabus');

        const mutant = JSON.parse(finalSerialized);
        mutant.lessons['0'] = basicLesson('MUTATED_STALE_LESSON');
        mutant.progress.xp = 1;
        mutationCaught = exactResetState(finalCourse) && !exactResetState(mutant);
        expect(mutationCaught, 'the exact reset oracle rejects a deliberate stale-lesson/progress mutation');
        expect(sha256File(CANDIDATE_PATH) === candidateHashBefore, 'mutation proof leaves candidate source bytes unchanged');
        expect(env.telemetry.blockedExternal === 0, 'concurrent retunes contact no live external service');
      });
    });

    await runCase(results, 'typed stream failures never trigger untyped fallback', async expect => {
      const timeout = await transportProbe(browser, serverInfo, 'timeout');
      expect(!timeout.result.resolved && timeout.result.code === 'TIMEOUT', 'stream timeout rejects with typed TIMEOUT');
      expect(timeout.calls.length === 1 && timeout.calls[0].stream, 'stream timeout makes exactly one streamed transport call');

      const abort = await transportProbe(browser, serverInfo, 'abort');
      expect(!abort.result.resolved, 'external abort rejects the original stream operation');
      expect(abort.calls.length === 1 && abort.calls[0].stream, 'external abort makes exactly one streamed transport call');

      const httpError = await transportProbe(browser, serverInfo, 'http');
      expect(!httpError.result.resolved && httpError.result.message.includes('HTTP 503'), 'HTTP stream error rejects the original operation');
      expect(httpError.calls.length === 1 && httpError.calls[0].stream && httpError.result.fallbackCount === 0, 'HTTP error makes exactly one streamed call and zero fallbacks');

      const empty = await transportProbe(browser, serverInfo, 'empty');
      expect(!empty.result.resolved && empty.result.message.includes('empty stream'), 'empty SSE rejects the original operation');
      expect(empty.calls.length === 1 && empty.calls[0].stream && empty.result.fallbackCount === 0, 'empty SSE makes exactly one streamed call and zero fallbacks');

      const malformed = await transportProbe(browser, serverInfo, 'malformed');
      expect(!malformed.result.resolved && malformed.result.message.includes('empty stream'), 'malformed SSE rejects instead of being retyped as unsupported');
      expect(malformed.calls.length === 1 && malformed.calls[0].stream && malformed.result.fallbackCount === 0, 'malformed SSE makes exactly one streamed call and zero fallbacks');

      const unsupported = await transportProbe(browser, serverInfo, 'unsupported');
      expect(unsupported.result.resolved && unsupported.result.value.accepted === true, 'explicit STREAM_UNSUPPORTED succeeds through standard mode');
      expect(unsupported.result.fallbackCount === 1, 'explicit STREAM_UNSUPPORTED invokes the fallback callback exactly once');
      expect(JSON.stringify(unsupported.calls) === JSON.stringify([{ stream: true }, { stream: false }]), 'explicit STREAM_UNSUPPORTED makes one streamed attempt and exactly one nonstream fallback');

      const probes = [timeout, abort, httpError, empty, malformed, unsupported];
      expect(probes.every(probe => probe.telemetry.blockedExternal === 0), 'all typed transport probes use intercepted HTTPS mocks with no live network');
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
    providerMode: 'deterministic intercepted HTTPS mocks only; no live network; synthetic credential values redacted',
    mutationProof: {
      method: 'cloned the successful newest-retune commit, reintroduced a stale lesson and nonzero XP, and required the same exact reset oracle to reject it',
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
