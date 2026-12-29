'use strict';
const test = require('node:test');
const assert = require('node:assert');
const { createServer, buildSystem, buildMessages } = require('./server');

test('الرسائل تبدأ وتنتهي بالمستخدم', () => {
  const m = buildMessages([{ role: 'assistant', text: 'أهلا' }, { role: 'user', text: 'أ' }, { role: 'user', text: 'ب' }]);
  assert.deepStrictEqual(m, [{ role: 'user', content: 'أ\nب' }]);
  assert.strictEqual(buildMessages([{ role: 'assistant', text: 'x' }]), null);
});

test('تعليمات النظام فيها منع الحرق وتنظيف البيانات', () => {
  const s = buildSystem({ name: '<x>\nنور', tone: 99, library: [{ title: 'عمل', lastChapter: 'الفصل 3' }] });
  assert.match(s, /منع الحرق/);
  assert.match(s, /الفصل 3/);
  assert.ok(!s.includes('<x>'));
});

test('المصادقة والرد وحد الطلبات', async () => {
  let sentKey;
  const fake = async (_url, opts) => {
    sentKey = opts.headers['x-api-key'];
    return { ok: true, json: async () => ({ content: [{ type: 'thinking' }, { type: 'text', text: 'مرحبا [emotion:JOY]' }] }) };
  };
  const server = createServer({ APP_TOKEN: 't', ANTHROPIC_API_KEY: 'secret', RATE_PER_MINUTE: 2 }, fake);
  await new Promise((r) => server.listen(0, r));
  const url = `http://127.0.0.1:${server.address().port}/v1/chat`;
  const call = (token) => fetch(url, { method: 'POST', headers: { 'x-app-token': token }, body: JSON.stringify({ messages: [{ role: 'user', text: 'هلا' }] }) });

  assert.strictEqual((await call('wrong')).status, 401);
  const ok = await call('t');
  const text = await ok.text();
  assert.match(text, /مرحبا/);
  assert.ok(!text.includes('secret'));
  assert.strictEqual(sentKey, 'secret');
  await call('t');
  assert.strictEqual((await call('t')).status, 429);
  server.close();
});
