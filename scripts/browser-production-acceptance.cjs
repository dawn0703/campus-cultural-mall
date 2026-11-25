'use strict';

const fs = require('fs');
const assert = require('node:assert/strict');
const { chromium } = require(process.env.PLAYWRIGHT_MODULE);

const cfg = JSON.parse(fs.readFileSync(process.env.MALL_E2E_CONFIG, 'utf8'));
const baseUrl = cfg.baseUrl.replace(/\/$/, '');
const checks = [];
const pageErrors = [];

function record(name, passed) {
  checks.push({ name, passed: !!passed });
  console.log('[check] ' + name + ' -> ' + (passed ? 'PASS' : 'FAIL'));
}

function stage(msg) {
  console.log('[stage] ' + msg);
}

function sleep(ms) {
  return new Promise((r) => setTimeout(r, ms));
}

async function apiRequest(page, path, options) {
  return page.evaluate(async ({ p, o }) => {
    try {
      const res = await window.mallApi.request(p, o || {});
      return { status: 200, body: res };
    } catch (err) {
      return { status: err && err.status != null ? err.status : 0, code: err && err.code ? err.code : null, message: err && err.message ? err.message : 'error' };
    }
  }, { p: path, o: options || {} });
}

async function ensureApi(page) {
  await page.waitForFunction(() => !!window.mallApi, null, { timeout: 20000 });
}

async function login(page, account, expectPath) {
  await page.goto(baseUrl + '/login', { waitUntil: 'domcontentloaded' });
  await page.waitForSelector('#username', { timeout: 20000 });
  await page.fill('#username', account.username);
  await page.fill('#password', account.password);
  await Promise.all([
    page.waitForURL(new RegExp(expectPath.replace(/\//g, '\\/')), { timeout: 20000 }),
    page.click('#login-form button[type="submit"]')
  ]);
  await ensureApi(page);
}

async function main() {
  const browser = await chromium.launch({ headless: true, executablePath: process.env.CHROME_PATH });
  const contexts = [];
  let orderNo = null;
  let finalStatus = null;
  let pickupCode = null;
  let runError = null;

  try {
    const mkCtx = async () => {
      const ctx = await browser.newContext({ viewport: { width: 1280, height: 900 } });
      contexts.push(ctx);
      const page = await ctx.newPage();
      page.on('pageerror', (e) => { pageErrors.push(e && e.message ? e.message : 'pageerror'); });
      return page;
    };

    // ---------- MEMBER ----------
    stage('member login');
    const memberPage = await mkCtx();
    await login(memberPage, cfg.member, '/products');
    record('member-login', true);

    stage('product detail');
    await memberPage.goto(baseUrl + '/products/' + cfg.productId, { waitUntil: 'domcontentloaded' });
    await ensureApi(memberPage);
    await memberPage.waitForSelector('#add-favorite', { timeout: 20000 });

    // duplicate id regression check
    const dupIds = await memberPage.evaluate(() => {
      const seen = {};
      const dups = [];
      document.querySelectorAll('[id]').forEach((n) => {
        if (seen[n.id]) { if (dups.indexOf(n.id) < 0) dups.push(n.id); }
        seen[n.id] = true;
      });
      return dups;
    });
    record('no-duplicate-ids-product-detail', dupIds.length === 0);

    stage('favorite');
    await memberPage.click('#add-favorite');
    await memberPage.waitForFunction(() => {
      const b = document.getElementById('add-favorite');
      return b && b.textContent.trim() === '已收藏';
    }, null, { timeout: 20000 });
    const favText = await memberPage.textContent('#add-favorite');
    record('favorite-button-text', favText.trim() === '已收藏');

    stage('add to cart');
    await memberPage.selectOption('#sku-select', String(cfg.skuId));
    await memberPage.fill('#sku-quantity', '2');
    await Promise.all([
      memberPage.waitForURL(/\/cart/, { timeout: 20000 }),
      memberPage.click('#add-to-cart')
    ]);
    await ensureApi(memberPage);
    const cart = await apiRequest(memberPage, '/api/v1/cart', { method: 'GET' });
    assert.equal(cart.status, 200, 'cart fetch failed');
    const cartItems = Array.isArray(cart.body) ? cart.body : (cart.body && cart.body.items) || [];
    const targetItem = cartItems.find((i) => Number(i.skuId) === Number(cfg.skuId) || Number(i.id) === Number(cfg.skuId));
    const qtyOk = cartItems.some((i) => Number(i.quantity) === 2);
    record('cart-quantity-2', qtyOk);

    stage('checkout');
    await memberPage.goto(baseUrl + '/checkout', { waitUntil: 'domcontentloaded' });
    await ensureApi(memberPage);
    await memberPage.waitForSelector('#cart-list input[type="checkbox"]', { timeout: 20000 });
    await memberPage.check('#cart-list input[type="checkbox"]');
    await memberPage.fill('#contactName', '课程测试同学');
    await memberPage.fill('#contactPhone', '13800000000');

    // choose point
    await memberPage.waitForFunction(() => {
      const s = document.getElementById('pickup-point');
      return s && s.options.length > 1;
    }, null, { timeout: 20000 });
    await memberPage.selectOption('#pickup-point', String(cfg.pointId));

    // set date
    await memberPage.fill('#pickup-date', cfg.slotDate);
    await memberPage.dispatchEvent('#pickup-date', 'change');

    // wait slot enabled and select
    await memberPage.waitForFunction(() => {
      const s = document.getElementById('slotId');
      return s && !s.disabled && s.options.length > 1;
    }, null, { timeout: 20000 });
    await memberPage.selectOption('#slotId', String(cfg.slotId));

    await memberPage.waitForFunction(() => {
      const b = document.getElementById('submit-btn');
      return b && !b.disabled;
    }, null, { timeout: 20000 });

    stage('submit order');
    await Promise.all([
      memberPage.waitForURL(/\/orders\/[^/]+$/, { timeout: 20000 }),
      memberPage.click('#submit-btn')
    ]);
    const url = memberPage.url();
    const m = url.match(/\/orders\/([^/?#]+)/);
    orderNo = m ? decodeURIComponent(m[1]) : null;
    assert.ok(orderNo, 'orderNo not captured');
    record('order-created', !!orderNo);
    const idsOnOrder=await memberPage.locator('[id]').evaluateAll(nodes=>nodes.map(n=>n.id));
    record('no-duplicate-ids-order-detail',new Set(idsOnOrder).size===idsOnOrder.length);

    await ensureApi(memberPage);
    await memberPage.waitForSelector('#pickup-code', { timeout: 20000 });
    await memberPage.waitForFunction(() => {
      const c = document.getElementById('pickup-code');
      return c && c.textContent.trim().length === 12;
    }, null, { timeout: 20000 });
    pickupCode = (await memberPage.textContent('#pickup-code')).trim();
    record('pickup-code-12', pickupCode.length === 12);

    await memberPage.waitForFunction(() => {
      const s = document.getElementById('order-status');
      return s && s.textContent.trim().length > 0;
    }, null, { timeout: 20000 });

    const orderDetail = await apiRequest(memberPage, '/api/v1/orders/' + encodeURIComponent(orderNo), { method: 'GET' });
    assert.equal(orderDetail.status, 200, 'order detail fetch failed');
    const amount = orderDetail.body && orderDetail.body.order ? orderDetail.body.order.totalAmount : null;
    record('order-amount-25', String(amount) === '25.00' || String(amount) === '25.0' || Number(amount) === 25);

    // ---------- OTHER MEMBER ----------
    stage('other member login');
    const otherPage = await mkCtx();
    await login(otherPage, cfg.other, '/products');
    const otherGet = await apiRequest(otherPage, '/api/v1/orders/' + encodeURIComponent(orderNo), { method: 'GET' });
    record('other-member-order-404', otherGet.status === 404);

    const otherAdmin = await apiRequest(otherPage, '/api/v1/admin/orders?page=1&size=20', { method: 'GET' });
    record('member-admin-403', otherAdmin.status === 403);

    // ---------- ADMIN ----------
    stage('admin login');
    const adminPage = await mkCtx();
    await login(adminPage, cfg.admin, '/admin');
    await adminPage.goto(baseUrl + '/admin/orders', { waitUntil: 'domcontentloaded' });
    await ensureApi(adminPage);
    await adminPage.waitForSelector('#orders li', { timeout: 20000 });

    stage('admin confirm ready');
    const liHandle = await adminPage.evaluateHandle((no) => {
      const items = Array.from(document.querySelectorAll('#orders li'));
      return items.find((li) => li.textContent.indexOf(no) >= 0) || null;
    }, orderNo);
    const liEl = liHandle.asElement();
    assert.ok(liEl, 'order li not found in admin list');
    const readyBtn = await liEl.evaluateHandle((li) => {
      const btns = Array.from(li.querySelectorAll('button'));
      return btns.find((b) => b.textContent.trim() === '确认备货') || null;
    });
    const readyEl = readyBtn.asElement();
    assert.ok(readyEl, 'ready button not found');
    await readyEl.click();
    await adminPage.waitForFunction((no) => {
      const items = Array.from(document.querySelectorAll('#orders li'));
      const li = items.find((x) => x.textContent.indexOf(no) >= 0);
      if (!li) { return false; }
      const btns = Array.from(li.querySelectorAll('button'));
      return !btns.some((b) => b.textContent.trim() === '确认备货');
    }, orderNo, { timeout: 20000 });
    record('admin-ready-updated', true);

    // ---------- STAFF (other point) ----------
    stage('staff login');
    const staffPage = await mkCtx();
    await login(staffPage, cfg.staff, '/admin');
    await staffPage.goto(baseUrl + '/admin/orders', { waitUntil: 'domcontentloaded' });
    await ensureApi(staffPage);
    await staffPage.waitForSelector('#orders', { state: 'attached', timeout: 20000 });
    const staffData = await apiRequest(staffPage,'/api/v1/admin/orders?page=1&size=20',{method:'GET'});
    assert.equal(staffData.status,200);
    assert.ok(!staffData.body.items.some(x=>x.orderNo===orderNo));
    const staffListText = await staffPage.evaluate(() => document.getElementById('orders').textContent || '');
    record('staff-list-excludes-order', staffListText.indexOf(orderNo) < 0);

    const staffReady = await apiRequest(staffPage, '/api/v1/admin/orders/' + encodeURIComponent(orderNo) + '/ready', { method: 'POST' });
    record('staff-ready-403', staffReady.status === 403);

    const staffPickup = await apiRequest(staffPage, '/api/v1/admin/pickup/verify', { method: 'POST', body: { pickupCode: pickupCode, confirmPaid: true } });
    record('staff-pickup-403', staffPickup.status === 403);

    // ---------- ADMIN VERIFY ----------
    stage('admin verify page');
    await adminPage.goto(baseUrl + '/admin/verify', { waitUntil: 'domcontentloaded' });
    await ensureApi(adminPage);
    await adminPage.waitForSelector('#verify', { timeout: 20000 });
    await adminPage.fill('#verify input[name="code"]', pickupCode);
    await adminPage.check('#verify input[name="paid"]');

    // before start -> expect 409
    const preVerify = await apiRequest(adminPage, '/api/v1/admin/pickup/verify', { method: 'POST', body: { pickupCode: pickupCode, confirmPaid: true } });
    record('verify-before-start-409', preVerify.status === 409);

    // wait until startsAt (max 60s)
    stage('waiting for slot start');
    const startsAtMs = new Date(cfg.startsAt).getTime();
    const waitDeadline = Date.now() + 60000;
    while (Date.now() < startsAtMs && Date.now() < waitDeadline) {
      const remain = Math.min(startsAtMs - Date.now(), waitDeadline - Date.now());
      console.log('[wait] slot start in ' + Math.max(0, Math.ceil(remain / 1000)) + 's');
      await sleep(Math.min(5000, Math.max(500, remain)));
    }
    if (Date.now() < startsAtMs) {
      console.log('[wait] deadline reached before startsAt');
    }

    stage('submit verify form');
    await adminPage.click('#verify button');
    await adminPage.waitForFunction(() => {
      const m = document.getElementById('message');
      return m && m.textContent.indexOf('COMPLETED') >= 0;
    }, null, { timeout: 20000 });
    record('verify-completed-message', true);

    // duplicate verify via API expect 200
    const dupVerify = await apiRequest(adminPage, '/api/v1/admin/pickup/verify', { method: 'POST', body: { pickupCode: pickupCode, confirmPaid: true } });
    record('duplicate-verify-200', dupVerify.status === 200);

    // member reload order detail -> status 已完成
    stage('member reload order');
    await memberPage.goto(baseUrl + '/orders/' + encodeURIComponent(orderNo), { waitUntil: 'domcontentloaded' });
    await ensureApi(memberPage);
    await memberPage.waitForFunction(() => {
      const s = document.getElementById('order-status');
      return s && s.textContent.trim().length > 0;
    }, null, { timeout: 20000 });
    finalStatus = (await memberPage.textContent('#order-status')).trim();
    record('member-status-completed', finalStatus === '已完成');

    // events count via API
    const finalDetail = await apiRequest(memberPage, '/api/v1/orders/' + encodeURIComponent(orderNo), { method: 'GET' });
    assert.equal(finalDetail.status, 200, 'final detail fetch failed');
    const events = (finalDetail.body && finalDetail.body.events) || [];
    const collectEvents = events.filter((e) => e && e.eventType === 'COLLECT');
    record('exactly-one-collect-event', collectEvents.length === 1);

    const finalOrderStatus = finalDetail.body && finalDetail.body.order ? finalDetail.body.order.status : null;
    record('api-order-status-completed', finalOrderStatus === 'COMPLETED');

  } catch (err) {
    runError = err;
    console.log('[error] ' + (err && err.message ? err.message : String(err)));
  } finally {
    try {
      if (pageErrors.length > 0) {
        record('no-page-errors', false);
        console.log('[pageerror] count=' + pageErrors.length);
      } else {
        record('no-page-errors', true);
      }
    } catch (e) { /* ignore */ }

    const result = {
      checks,
      orderNo: orderNo || null,
      finalStatus: finalStatus || null,
      productId: cfg.productId,
      skuId: cfg.skuId,
      error: runError ? (runError.message || 'error') : null
    };
    try {
      fs.writeFileSync(process.env.MALL_E2E_RESULT, JSON.stringify(result, null, 2));
    } catch (e) {
      console.log('[error] failed to write result file');
    }

    for (const ctx of contexts) {
      try { await ctx.close(); } catch (e) { /* ignore */ }
    }
    try { await browser.close(); } catch (e) { /* ignore */ }
  }

  const failed = checks.filter((c) => !c.passed);
  if (runError || failed.length > 0) {
    process.exitCode = 1;
  }
}

main().catch((err) => {
  console.log('[fatal] ' + (err && err.message ? err.message : String(err)));
  process.exitCode = 1;
});
