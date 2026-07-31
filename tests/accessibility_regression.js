'use strict';

const crypto = require('crypto');
const fs = require('fs');
const http = require('http');
const path = require('path');
const { chromium } = require('/home/alpha_/camofox/node_modules/playwright-core');

const PROJECT_ROOT = '/home/alpha_/Developer/scholar-mobile';
const SOURCE_PATH = path.join(PROJECT_ROOT, 'web', 'scholar.html');
const TEST_PATH = path.join(PROJECT_ROOT, 'tests', 'accessibility_regression.js');
const EXECUTABLE_PATH = '/home/alpha_/.cache/ms-playwright/chromium-1228/chrome-linux64/chrome';
const COMMAND = `cd ${PROJECT_ROOT} && node tests/accessibility_regression.js`;
const VIEWPORTS = [
  { name: 'mobile', width: 390, height: 844 },
  { name: 'desktop', width: 1280, height: 900 }
];
const MIN_TARGET_SIZE = 44;
const SYNTHETIC_KEY = 'synthetic-accessibility-key-not-a-secret';

function sha256(bytes) {
  return crypto.createHash('sha256').update(bytes).digest('hex');
}

function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms));
}

function clone(value) {
  return JSON.parse(JSON.stringify(value));
}

function makeLesson(stageNumber) {
  return {
    structureType: stageNumber === 1 ? 'Reference Build' : 'Case Study',
    retrieve: {
      q: `What is the deterministic answer for stage ${stageNumber}?`,
      opts: [['The accessible answer', true], ['A distractor', false], ['Another distractor', false]],
      ok: 'Correct.',
      no: 'Try again.',
      xp: 30
    },
    learn: `<p>Deterministic lesson ${stageNumber}.</p>`,
    forge: { intro: 'Explain the mechanism.', reveal: 'Names and applies the mechanism.', xp: 45 },
    falsify: { text: 'Challenge the mechanism.', reveal: 'Resolve the challenge.' },
    boss: { name: 'Deterministic Boss', task: 'Synthesize the mechanism.', gold: 'A precise synthesis.', dmg: 70 },
    mission: { name: 'Deterministic Mission', why: 'Practice matters.', task: 'Run one synthetic practice step.' },
    quote: ['Accessibility is behavior.', 'Regression Suite']
  };
}

function syntheticCourse() {
  return {
    id: 'synthetic-accessibility-course',
    revision: 1,
    topic: 'Synthetic Accessibility Course',
    mission: 'Exercise deterministic keyboard and accessibility contracts.',
    difficulty: 60,
    realism: 70,
    stageCount: 3,
    extra: '',
    deck: 'A synthetic three-stage course stored only in this isolated browser context.',
    syllabus: [
      { no: '01', title: 'Keyboard Foundations', mentor: 'Test Harness', mtag: 'FOCUS', objective: 'Verify focus behavior.' },
      { no: '02', title: 'Dialog Mechanics', mentor: 'Test Harness', mtag: 'MODAL', objective: 'Verify modal behavior.' },
      { no: '03', title: 'Target Geometry', mentor: 'Test Harness', mtag: 'TARGET', objective: 'Verify target geometry.' }
    ],
    structureTypes: ['Reference Build', 'Case Study', 'Synthesis Sprint'],
    lessons: { 0: makeLesson(1), 1: makeLesson(2), 2: makeLesson(3) },
    lessonDiff: {},
    progress: { xp: 120, missions: [0, 1], bosses: {}, reviews: {} },
    created: 1700000000000
  };
}

function startServer(candidateBytes) {
  const server = http.createServer((request, response) => {
    const requestURL = new URL(request.url, 'http://127.0.0.1');
    if (request.method === 'GET' && requestURL.pathname === '/scholar.html') {
      response.writeHead(200, {
        'Content-Type': 'text/html; charset=utf-8',
        'Content-Length': candidateBytes.length,
        'Cache-Control': 'no-store'
      });
      response.end(candidateBytes);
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
        origin: `http://127.0.0.1:${address.port}`
      });
    });
  });
}

function makeViewportResult(viewport) {
  return {
    viewport: `${viewport.width}x${viewport.height}`,
    profile: viewport.name,
    status: 'PASS',
    assertions: [],
    failures: [],
    telemetry: null
  };
}

function record(result, contract, condition, evidence) {
  const status = condition ? 'PASS' : 'FAIL';
  const assertion = { contract, status, evidence };
  result.assertions.push(assertion);
  if (!condition) result.failures.push({ contract, evidence });
  return condition;
}

async function step(result, contract, body) {
  try {
    const outcome = await body();
    if (!outcome || typeof outcome.pass !== 'boolean') {
      throw new Error('step did not return { pass, evidence }');
    }
    record(result, contract, outcome.pass, outcome.evidence);
  } catch (error) {
    record(result, contract, false, `fatal: ${error && (error.stack || error.message || error)}`);
  }
}

async function activeScreen(page) {
  return page.evaluate(() => {
    const active = document.querySelector('.screen.active');
    return active ? active.id : null;
  });
}

async function resetHome(page) {
  await page.evaluate(() => {
    const overlay = document.getElementById('confirm-overlay');
    if (overlay && overlay.classList.contains('open') && typeof closeConfirm === 'function') closeConfirm();
    if (typeof go === 'function') go('home');
  });
  await page.waitForFunction(() => {
    const home = document.getElementById('screen-home');
    return home && home.classList.contains('active') && document.querySelectorAll('.ccard').length === 1;
  });
}

async function openSyntheticSyllabus(page) {
  await resetHome(page);
  await page.locator('.course-open').first().click();
  await page.waitForFunction(() => {
    const screen = document.getElementById('screen-syllabus');
    return screen && screen.classList.contains('active') && document.querySelectorAll('.lcard').length === 3;
  });
}

async function createEnvironment(browser, serverInfo, viewport) {
  const context = await browser.newContext({
    viewport: { width: viewport.width, height: viewport.height },
    reducedMotion: 'reduce'
  });
  const course = syntheticCourse();
  await context.addInitScript(({ storedCourse, syntheticKey, origin }) => {
    try {
      localStorage.clear();
      sessionStorage.clear();
      localStorage.setItem('scholar.library', JSON.stringify([storedCourse]));
      localStorage.setItem('scholar.chatThreads', JSON.stringify({
        general: [{ role: 'user', content: 'Synthetic message for the clear-confirmation flow.', at: 1700000000000 }]
      }));
      localStorage.setItem('scholar.prefs', JSON.stringify({ theme: 'dossier', dark: true }));
      localStorage.setItem('scholar.config', JSON.stringify({
        provider: 'custom',
        kind: 'openai',
        baseURL: `${origin}/mock/v1`,
        model: 'synthetic-no-network',
        temperature: 0,
        defaultsVersion: 'deepseek-v4-flash-private-v1'
      }));
      sessionStorage.setItem('scholar.apiKey', syntheticKey);
      sessionStorage.setItem('scholar.keyOrigin', origin);
    } catch (_) {
      // The opaque initial document cannot use storage; the HTTP document can.
    }
  }, { storedCourse: course, syntheticKey: SYNTHETIC_KEY, origin: serverInfo.origin });

  const telemetry = {
    localDocumentRequests: 0,
    mockedFontRequests: 0,
    unexpectedExternalAttempts: [],
    unexpectedLocalAttempts: [],
    pageErrors: [],
    consoleErrors: []
  };

  await context.route('**/*', async route => {
    const requestURL = new URL(route.request().url());
    if (requestURL.origin === serverInfo.origin && (requestURL.pathname === '/scholar.html' || requestURL.pathname === '/favicon.ico')) {
      telemetry.localDocumentRequests += 1;
      await route.continue();
      return;
    }
    if (requestURL.hostname === 'fonts.googleapis.com') {
      telemetry.mockedFontRequests += 1;
      await route.fulfill({ status: 200, contentType: 'text/css; charset=utf-8', body: '' });
      return;
    }
    if (requestURL.hostname === 'fonts.gstatic.com') {
      telemetry.mockedFontRequests += 1;
      await route.fulfill({ status: 204, body: '' });
      return;
    }
    const destination = `${requestURL.origin}${requestURL.pathname}`;
    if (requestURL.origin === serverInfo.origin) telemetry.unexpectedLocalAttempts.push(destination);
    else telemetry.unexpectedExternalAttempts.push(destination);
    await route.abort('blockedbyclient');
  });

  const page = await context.newPage();
  page.on('pageerror', error => telemetry.pageErrors.push(error.message));
  page.on('console', message => {
    if (message.type() === 'error') {
      const location = message.location();
      telemetry.consoleErrors.push(`${message.text()} @ ${location.url || 'unknown'}`);
    }
  });
  await page.goto(`${serverInfo.origin}/scholar.html`, { waitUntil: 'domcontentloaded' });
  await page.waitForFunction(() => {
    const home = document.getElementById('screen-home');
    return home && home.classList.contains('active') && document.querySelectorAll('.ccard').length === 1;
  });
  return { context, page, telemetry };
}

async function assertStaticControlNames(page, result) {
  await step(result, 'Every static input, select, and textarea has a non-placeholder accessible name', async () => {
    const probe = await page.evaluate(() => {
      function textFromIds(value) {
        return String(value || '').split(/\s+/).filter(Boolean).map(id => {
          const node = document.getElementById(id);
          return node ? (node.textContent || '').trim() : '';
        }).filter(Boolean).join(' ').trim();
      }
      function accessibleName(element) {
        const labelled = textFromIds(element.getAttribute('aria-labelledby'));
        if (labelled) return labelled;
        const aria = (element.getAttribute('aria-label') || '').trim();
        if (aria) return aria;
        const labels = element.labels ? Array.from(element.labels) : [];
        const labelText = labels.map(label => (label.innerText || label.textContent || '').trim()).filter(Boolean).join(' ').trim();
        if (labelText) return labelText;
        if ((element.type === 'button' || element.type === 'submit' || element.type === 'reset') && element.value) return element.value.trim();
        return (element.getAttribute('title') || '').trim();
      }
      const controls = Array.from(document.querySelectorAll('input:not([type="hidden"]), select, textarea'));
      const unnamed = controls.filter(control => !accessibleName(control)).map(control => ({
        element: `${control.tagName.toLowerCase()}${control.id ? `#${control.id}` : ''}${control.type ? `[type=${control.type}]` : ''}`,
        placeholderIgnored: control.getAttribute('placeholder') || null
      }));
      return { count: controls.length, unnamed };
    });
    return {
      pass: probe.count > 0 && probe.unnamed.length === 0,
      evidence: probe.unnamed.length ? `${probe.unnamed.length}/${probe.count} unnamed: ${JSON.stringify(probe.unnamed)}` : `${probe.count}/${probe.count} controls named`
    };
  });
}

async function assertSegmentedControls(page, result) {
  await resetHome(page);
  await step(result, 'Segmented controls expose named group semantics', async () => {
    const probe = await page.evaluate(() => {
      function name(element) {
        const labelled = String(element.getAttribute('aria-labelledby') || '').split(/\s+/).filter(Boolean).map(id => {
          const node = document.getElementById(id);
          return node ? (node.textContent || '').trim() : '';
        }).filter(Boolean).join(' ').trim();
        return labelled || (element.getAttribute('aria-label') || '').trim();
      }
      return Array.from(document.querySelectorAll('.seg')).map(group => ({
        id: group.id,
        role: group.getAttribute('role'),
        name: name(group)
      }));
    });
    const invalid = probe.filter(group => !['group', 'radiogroup'].includes(group.role) || !group.name);
    return { pass: probe.length === 2 && invalid.length === 0, evidence: invalid.length ? JSON.stringify(invalid) : JSON.stringify(probe) };
  });

  await step(result, 'Segmented options expose exactly one pressed or checked state', async () => {
    const probe = await page.evaluate(() => Array.from(document.querySelectorAll('.seg')).map(group => {
      const groupRole = group.getAttribute('role');
      const options = Array.from(group.querySelectorAll('button')).map(button => ({
        text: button.textContent.trim(),
        role: button.getAttribute('role') || 'button',
        pressed: button.getAttribute('aria-pressed'),
        checked: button.getAttribute('aria-checked')
      }));
      const valid = groupRole === 'radiogroup'
        ? options.every(option => option.role === 'radio' && /^(true|false)$/.test(option.checked || '')) && options.filter(option => option.checked === 'true').length === 1
        : groupRole === 'group'
          ? options.every(option => option.role === 'button' && /^(true|false)$/.test(option.pressed || '')) && options.filter(option => option.pressed === 'true').length === 1
          : false;
      return { id: group.id, groupRole, valid, options };
    }));
    const invalid = probe.filter(group => !group.valid);
    return { pass: probe.length === 2 && invalid.length === 0, evidence: invalid.length ? JSON.stringify(invalid) : '2/2 segmented controls expose one selected state' };
  });

  await step(result, 'Segmented options update exposed state when selected with Space', async () => {
    const outcomes = [];
    for (const id of ['seg-diff', 'seg-real']) {
      const group = page.locator(`#${id}`);
      const option = group.locator('button').last();
      await option.focus();
      await page.keyboard.press('Space');
      const state = await group.evaluate(node => {
        const groupRole = node.getAttribute('role');
        const options = Array.from(node.querySelectorAll('button'));
        const values = options.map(button => groupRole === 'radiogroup' ? button.getAttribute('aria-checked') : button.getAttribute('aria-pressed'));
        return {
          id: node.id,
          groupRole,
          lastSelected: values[values.length - 1] === 'true',
          selectedCount: values.filter(value => value === 'true').length,
          values
        };
      });
      outcomes.push(state);
    }
    const invalid = outcomes.filter(outcome => !outcome.lastSelected || outcome.selectedCount !== 1);
    return { pass: invalid.length === 0, evidence: invalid.length ? JSON.stringify(invalid) : JSON.stringify(outcomes) };
  });
}

async function semanticKeyboardProbe(locator) {
  return locator.evaluate(element => ({
    active: document.activeElement === element,
    tabIndex: element.tabIndex,
    role: element.getAttribute('role') || '',
    tag: element.tagName,
    name: (element.getAttribute('aria-label') || element.textContent || '').trim().replace(/\s+/g, ' ').slice(0, 120)
  }));
}

function hasButtonSemantics(probe) {
  return probe.active && probe.tabIndex >= 0 && (probe.tag === 'BUTTON' || probe.role === 'button' || probe.role === 'link' || (probe.tag === 'A' && probe.href));
}

async function assertBrandKeyboard(page, result) {
  for (const key of ['Enter', 'Space']) {
    await step(result, `Brand is keyboard reachable and activates Home with ${key}`, async () => {
      await resetHome(page);
      await page.getByRole('button', { name: 'SETTINGS', exact: true }).click();
      const brand = page.locator('.brand');
      await brand.focus();
      const semantics = await semanticKeyboardProbe(brand);
      await page.keyboard.press(key);
      await sleep(40);
      const screen = await activeScreen(page);
      return {
        pass: hasButtonSemantics(semantics) && screen === 'screen-home',
        evidence: JSON.stringify({ semantics, activeScreenAfterKey: screen })
      };
    });
  }
}

async function assertCourseCardKeyboard(page, result) {
  for (const key of ['Enter', 'Space']) {
    await step(result, `Course card is keyboard reachable and activates with ${key}`, async () => {
      await resetHome(page);
      const card = page.locator('.course-open').first();
      await card.focus();
      const semantics = await semanticKeyboardProbe(card);
      await page.keyboard.press(key);
      await sleep(40);
      const state = await page.evaluate(() => ({
        screen: document.querySelector('.screen.active')?.id || null,
        title: document.getElementById('syl-title')?.textContent || ''
      }));
      return {
        pass: hasButtonSemantics(semantics) && state.screen === 'screen-syllabus' && state.title === 'Synthetic Accessibility Course',
        evidence: JSON.stringify({ semantics, state })
      };
    });
  }
}

async function assertSyllabusCardKeyboard(page, result) {
  for (const key of ['Enter', 'Space']) {
    await step(result, `Syllabus card is keyboard reachable and activates with ${key}`, async () => {
      await openSyntheticSyllabus(page);
      const card = page.locator('.lcard').first();
      await card.focus();
      const semantics = await semanticKeyboardProbe(card);
      await page.keyboard.press(key);
      await sleep(40);
      const state = await page.evaluate(() => ({
        screen: document.querySelector('.screen.active')?.id || null,
        stageText: (document.querySelector('#screen-lesson .eyebrow')?.textContent || '').trim()
      }));
      return {
        pass: hasButtonSemantics(semantics) && state.screen === 'screen-lesson' && /STAGE\s+01\b/.test(state.stageText),
        evidence: JSON.stringify({ semantics, state })
      };
    });
  }
}

async function openClearConfirmation(page) {
  await resetHome(page);
  await page.getByRole('button', { name: 'ASK', exact: true }).click();
  const trigger = page.getByRole('button', { name: 'CLEAR', exact: true });
  await trigger.click();
  await page.waitForFunction(() => document.getElementById('confirm-overlay')?.classList.contains('open'));
  await page.waitForFunction(() => document.getElementById('confirm-overlay')?.contains(document.activeElement));
  return trigger;
}

async function assertModal(page, result) {
  await step(result, 'Confirmation modal exposes dialog semantics and moves initial focus inside', async () => {
    await openClearConfirmation(page);
    const state = await page.evaluate(() => {
      const dialog = document.getElementById('confirm-overlay');
      return {
        role: dialog.getAttribute('role'),
        ariaModal: dialog.getAttribute('aria-modal'),
        labelledBy: dialog.getAttribute('aria-labelledby'),
        visible: getComputedStyle(dialog).display !== 'none',
        focusInside: dialog.contains(document.activeElement),
        activeId: document.activeElement?.id || null
      };
    });
    return { pass: state.role === 'dialog' && state.ariaModal === 'true' && Boolean(state.labelledBy) && state.visible && state.focusInside, evidence: JSON.stringify(state) };
  });

  await step(result, 'Confirmation modal makes all background regions inert or aria-hidden while open', async () => {
    if (!(await page.locator('#confirm-overlay').evaluate(node => node.classList.contains('open')))) await openClearConfirmation(page);
    const regions = await page.evaluate(() => ['.rail', '.wrap', '.bottom-nav'].map(selector => {
      const node = document.querySelector(selector);
      return {
        selector,
        present: Boolean(node),
        inert: Boolean(node && (node.inert || node.hasAttribute('inert'))),
        ariaHidden: node ? node.getAttribute('aria-hidden') : null
      };
    }));
    const invalid = regions.filter(region => !region.present || (!region.inert && region.ariaHidden !== 'true'));
    return { pass: invalid.length === 0, evidence: invalid.length ? JSON.stringify(invalid) : JSON.stringify(regions) };
  });

  await step(result, 'Confirmation modal wraps Tab from its last focusable control to its first', async () => {
    if (!(await page.locator('#confirm-overlay').evaluate(node => node.classList.contains('open')))) await openClearConfirmation(page);
    const buttons = page.locator('#confirm-overlay button');
    const count = await buttons.count();
    await buttons.nth(count - 1).focus();
    await page.keyboard.press('Tab');
    const state = await page.evaluate(() => ({
      inside: document.getElementById('confirm-overlay').contains(document.activeElement),
      activeId: document.activeElement?.id || null,
      activeText: (document.activeElement?.textContent || '').trim()
    }));
    const firstIsActive = await buttons.first().evaluate(element => document.activeElement === element);
    return { pass: count >= 2 && state.inside && firstIsActive, evidence: JSON.stringify({ count, state, firstIsActive }) };
  });

  await step(result, 'Confirmation modal wraps Shift+Tab from its first focusable control to its last', async () => {
    if (!(await page.locator('#confirm-overlay').evaluate(node => node.classList.contains('open')))) await openClearConfirmation(page);
    const buttons = page.locator('#confirm-overlay button');
    const count = await buttons.count();
    await buttons.first().focus();
    await page.keyboard.press('Shift+Tab');
    const state = await page.evaluate(() => ({
      inside: document.getElementById('confirm-overlay').contains(document.activeElement),
      activeId: document.activeElement?.id || null,
      activeText: (document.activeElement?.textContent || '').trim()
    }));
    const lastIsActive = await buttons.nth(count - 1).evaluate(element => document.activeElement === element);
    return { pass: count >= 2 && state.inside && lastIsActive, evidence: JSON.stringify({ count, state, lastIsActive }) };
  });

  await step(result, 'Escape closes confirmation, restores trigger focus, and releases background', async () => {
    const trigger = await openClearConfirmation(page);
    await page.keyboard.press('Escape');
    await sleep(40);
    const state = await page.evaluate(() => {
      const overlay = document.getElementById('confirm-overlay');
      const regions = ['.rail', '.wrap', '.bottom-nav'].map(selector => document.querySelector(selector)).filter(Boolean);
      return {
        closed: !overlay.classList.contains('open') && getComputedStyle(overlay).display === 'none',
        activeText: (document.activeElement?.textContent || '').trim(),
        backgroundReleased: regions.every(node => !node.inert && !node.hasAttribute('inert') && node.getAttribute('aria-hidden') !== 'true')
      };
    });
    const restored = await trigger.evaluate(element => document.activeElement === element);
    return { pass: state.closed && restored && state.backgroundReleased, evidence: JSON.stringify({ state, restored }) };
  });

  await step(result, 'Cancel closes confirmation and restores focus to its trigger', async () => {
    const trigger = await openClearConfirmation(page);
    const cancel = page.getByRole('button', { name: 'CANCEL', exact: true });
    await cancel.focus();
    await page.keyboard.press('Enter');
    await sleep(40);
    const closed = await page.locator('#confirm-overlay').evaluate(node => !node.classList.contains('open') && getComputedStyle(node).display === 'none');
    const restored = await trigger.evaluate(element => document.activeElement === element);
    return { pass: closed && restored, evidence: JSON.stringify({ closed, restored }) };
  });

  await step(result, 'Confirm closes confirmation and restores focus to its trigger', async () => {
    const trigger = await openClearConfirmation(page);
    const confirm = page.getByRole('button', { name: 'CONFIRM', exact: true });
    await confirm.focus();
    await page.keyboard.press('Enter');
    await sleep(40);
    const closed = await page.locator('#confirm-overlay').evaluate(node => !node.classList.contains('open') && getComputedStyle(node).display === 'none');
    const restored = await trigger.evaluate(element => document.activeElement === element);
    return { pass: closed && restored, evidence: JSON.stringify({ closed, restored }) };
  });
}

async function collectSmallTargets(page, screenLabel) {
  return page.evaluate(({ label, minimum }) => {
    function visible(element) {
      const style = getComputedStyle(element);
      const rect = element.getBoundingClientRect();
      return style.display !== 'none' && style.visibility !== 'hidden' && rect.width > 0 && rect.height > 0;
    }
    function descriptor(element) {
      const text = (element.getAttribute('aria-label') || element.textContent || element.value || '').trim().replace(/\s+/g, ' ').slice(0, 70);
      return `${element.tagName.toLowerCase()}${element.id ? `#${element.id}` : ''}${element.classList.length ? `.${Array.from(element.classList).slice(0, 3).join('.')}` : ''}${text ? ` “${text}”` : ''}`;
    }
    const selectors = [
      'button:not([disabled])',
      'input:not([type="hidden"]):not([type="file"]):not([disabled])',
      'select:not([disabled])',
      'textarea:not([disabled])',
      '[role="button"]',
      '[role="radio"]',
      '.brand',
      '.ccard',
      '.lcard',
      '.filebtn'
    ];
    const elements = Array.from(new Set(selectors.flatMap(selector => Array.from(document.querySelectorAll(selector))))).filter(visible);
    return elements.map(element => {
      const rect = element.getBoundingClientRect();
      return {
        screen: label,
        control: descriptor(element),
        width: Number(rect.width.toFixed(2)),
        height: Number(rect.height.toFixed(2))
      };
    }).filter(item => item.width + 0.01 < minimum || item.height + 0.01 < minimum);
  }, { label: screenLabel, minimum: MIN_TARGET_SIZE });
}

async function assertTargetSizes(page, result) {
  await step(result, `Visible key controls have at least ${MIN_TARGET_SIZE}x${MIN_TARGET_SIZE} CSS-pixel target rectangles`, async () => {
    const issues = [];
    await resetHome(page);
    issues.push(...await collectSmallTargets(page, 'home'));

    await page.getByRole('button', { name: 'SETTINGS', exact: true }).click();
    issues.push(...await collectSmallTargets(page, 'settings'));

    await page.getByRole('button', { name: 'ASK', exact: true }).click();
    issues.push(...await collectSmallTargets(page, 'chat'));

    await openSyntheticSyllabus(page);
    issues.push(...await collectSmallTargets(page, 'syllabus'));

    await openClearConfirmation(page);
    issues.push(...await collectSmallTargets(page, 'confirmation'));
    await page.keyboard.press('Escape');

    return {
      pass: issues.length === 0,
      evidence: issues.length ? `${issues.length} undersized target(s): ${JSON.stringify(issues)}` : `all visible key controls across home/settings/chat/syllabus/confirmation are >=${MIN_TARGET_SIZE}x${MIN_TARGET_SIZE}`
    };
  });
}

async function focusIndicatorProbe(page, locator, label) {
  try {
    await page.keyboard.press('Tab');
    await locator.focus();
    return await locator.evaluate((element, controlLabel) => {
      const style = getComputedStyle(element);
      const outlineWidth = Number.parseFloat(style.outlineWidth) || 0;
      const outlineVisible = style.outlineStyle !== 'none' && outlineWidth > 0 && !/rgba?\([^)]*,\s*0\s*\)$/.test(style.outlineColor);
      const shadowVisible = style.boxShadow !== 'none' && !/^rgba?\(0,\s*0,\s*0,\s*0\)/.test(style.boxShadow);
      return {
        label: controlLabel,
        focused: document.activeElement === element,
        focusVisible: element.matches(':focus-visible'),
        outline: `${style.outlineStyle} ${style.outlineWidth} ${style.outlineColor}`,
        boxShadow: style.boxShadow,
        indicatorVisible: outlineVisible || shadowVisible
      };
    }, label);
  } catch (error) {
    return { label, focused: false, focusVisible: false, indicatorVisible: false, error: error.message };
  }
}

async function assertFocusIndicators(page, result) {
  await step(result, 'Representative brand, segmented, course, syllabus, and modal controls show visible keyboard focus indicators', async () => {
    const probes = [];
    await resetHome(page);
    probes.push(await focusIndicatorProbe(page, page.locator('.brand'), 'brand'));
    probes.push(await focusIndicatorProbe(page, page.locator('#seg-diff button').first(), 'segmented option'));
    probes.push(await focusIndicatorProbe(page, page.locator('.course-open').first(), 'course card'));

    await openSyntheticSyllabus(page);
    probes.push(await focusIndicatorProbe(page, page.locator('.lcard').first(), 'syllabus card'));

    await openClearConfirmation(page);
    probes.push(await focusIndicatorProbe(page, page.locator('#confirm-yes'), 'confirmation button'));
    await page.keyboard.press('Escape');

    const invalid = probes.filter(probe => !probe.focused || !probe.focusVisible || !probe.indicatorVisible);
    return { pass: invalid.length === 0, evidence: invalid.length ? JSON.stringify(invalid) : JSON.stringify(probes) };
  });
}

async function assertDocumentedShortcuts(page, result) {
  await step(result, 'Documented j shortcut moves keyboard focus to the next syllabus card without leaving the curriculum', async () => {
    await openSyntheticSyllabus(page);
    const cards = page.locator('.lcard');
    await cards.first().focus();
    await page.keyboard.press('j');
    await sleep(40);
    const secondFocused = await cards.nth(1).evaluate(element => document.activeElement === element);
    const screen = await activeScreen(page);
    return { pass: secondFocused && screen === 'screen-syllabus', evidence: JSON.stringify({ secondFocused, activeScreen: screen }) };
  });

  await step(result, 'Documented k shortcut moves keyboard focus to the previous syllabus card without leaving the curriculum', async () => {
    await openSyntheticSyllabus(page);
    const cards = page.locator('.lcard');
    await cards.nth(1).focus();
    await page.keyboard.press('k');
    await sleep(40);
    const firstFocused = await cards.first().evaluate(element => document.activeElement === element);
    const screen = await activeScreen(page);
    return { pass: firstFocused && screen === 'screen-syllabus', evidence: JSON.stringify({ firstFocused, activeScreen: screen }) };
  });

  await step(result, 'Documented number shortcut opens the matching syllabus stage', async () => {
    await openSyntheticSyllabus(page);
    await page.keyboard.press('2');
    await sleep(40);
    const state = await page.evaluate(() => ({
      activeScreen: document.querySelector('.screen.active')?.id || null,
      stageText: (document.querySelector('#screen-lesson .eyebrow')?.textContent || '').trim()
    }));
    return { pass: state.activeScreen === 'screen-lesson' && /STAGE\s+02\b/.test(state.stageText), evidence: JSON.stringify(state) };
  });

  await step(result, 'Documented Escape shortcut returns lesson to syllabus and syllabus to Home', async () => {
    await openSyntheticSyllabus(page);
    await page.keyboard.press('1');
    await sleep(30);
    const lessonOpened = await activeScreen(page) === 'screen-lesson';
    await page.keyboard.press('Escape');
    await sleep(30);
    const returnedToSyllabus = await activeScreen(page) === 'screen-syllabus';
    await page.keyboard.press('Escape');
    await sleep(30);
    const returnedHome = await activeScreen(page) === 'screen-home';
    return {
      pass: lessonOpened && returnedToSyllabus && returnedHome,
      evidence: JSON.stringify({ lessonOpened, returnedToSyllabus, returnedHome })
    };
  });
}

async function runViewport(browser, serverInfo, viewport) {
  const result = makeViewportResult(viewport);
  let environment;
  try {
    environment = await createEnvironment(browser, serverInfo, viewport);
    const { page, telemetry } = environment;

    await assertStaticControlNames(page, result);
    await assertSegmentedControls(page, result);
    await assertBrandKeyboard(page, result);
    await assertCourseCardKeyboard(page, result);
    await assertSyllabusCardKeyboard(page, result);
    await assertModal(page, result);
    await assertTargetSizes(page, result);
    await assertFocusIndicators(page, result);
    await assertDocumentedShortcuts(page, result);

    await step(result, 'Suite attempted no unexpected external network requests', async () => ({
      pass: telemetry.unexpectedExternalAttempts.length === 0,
      evidence: telemetry.unexpectedExternalAttempts.length ? JSON.stringify(telemetry.unexpectedExternalAttempts) : `0 unexpected external attempts; ${telemetry.mockedFontRequests} font request(s) fulfilled locally`
    }));
    await step(result, 'Candidate emitted no page or console errors during the suite', async () => ({
      pass: telemetry.pageErrors.length === 0 && telemetry.consoleErrors.length === 0,
      evidence: JSON.stringify({ pageErrors: telemetry.pageErrors, consoleErrors: telemetry.consoleErrors })
    }));
    result.telemetry = clone(telemetry);
  } catch (error) {
    record(result, 'Viewport harness completed', false, `fatal: ${error && (error.stack || error.message || error)}`);
  } finally {
    if (environment) await environment.context.close();
  }
  result.status = result.failures.length ? 'FAIL' : 'PASS';
  return result;
}

(async () => {
  if (!fs.existsSync(SOURCE_PATH)) throw new Error(`Candidate not found: ${SOURCE_PATH}`);
  if (!fs.existsSync(EXECUTABLE_PATH)) throw new Error(`Chromium executable not found: ${EXECUTABLE_PATH}`);

  const candidateBytes = fs.readFileSync(SOURCE_PATH);
  const sourceSha256Before = sha256(candidateBytes);
  const serverInfo = await startServer(candidateBytes);
  const browser = await chromium.launch({ executablePath: EXECUTABLE_PATH, headless: true, args: ['--no-sandbox'] });
  const results = [];

  try {
    for (const viewport of VIEWPORTS) results.push(await runViewport(browser, serverInfo, viewport));
  } finally {
    await browser.close();
    await new Promise(resolve => serverInfo.server.close(resolve));
  }

  const sourceSha256After = sha256(fs.readFileSync(SOURCE_PATH));
  const sourceUnchanged = sourceSha256Before === sourceSha256After;
  const assertionCount = results.reduce((sum, result) => sum + result.assertions.length, 0);
  const failureCount = results.reduce((sum, result) => sum + result.failures.length, 0);
  const viewportFailures = results.filter(result => result.status === 'FAIL').length;
  const status = failureCount === 0 && sourceUnchanged ? 'PASS' : 'FAIL';
  const exitCode = sourceUnchanged ? (status === 'PASS' ? 0 : 1) : 2;

  const report = {
    status,
    exitCode,
    sourcePath: SOURCE_PATH,
    testPath: TEST_PATH,
    command: COMMAND,
    sourceSha256: sourceSha256Before,
    sourceSha256After,
    sourceUnchangedDuringRun: sourceUnchanged,
    execution: {
      playwrightCore: '/home/alpha_/camofox/node_modules/playwright-core',
      chromiumExecutable: EXECUTABLE_PATH,
      networkPolicy: 'frozen source served on ephemeral 127.0.0.1; Google font requests fulfilled locally; every other external request aborted and counted',
      storagePolicy: 'new isolated context per viewport; localStorage/sessionStorage cleared and populated only with deterministic synthetic values'
    },
    summary: {
      viewports: results.length,
      failedViewports: viewportFailures,
      assertions: assertionCount,
      passedAssertions: assertionCount - failureCount,
      failedAssertions: failureCount
    },
    results
  };

  console.log(JSON.stringify(report, null, 2));
  process.exitCode = exitCode;
})().catch(error => {
  console.error(JSON.stringify({
    status: 'HARNESS_ERROR',
    exitCode: 2,
    sourcePath: SOURCE_PATH,
    testPath: TEST_PATH,
    command: COMMAND,
    error: error && (error.stack || error.message || String(error))
  }, null, 2));
  process.exitCode = 2;
});
