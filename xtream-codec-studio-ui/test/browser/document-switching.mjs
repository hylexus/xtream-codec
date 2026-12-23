import assert from 'node:assert/strict';
import { test } from 'node:test';

const { chromium } = await import(process.env.STUDIO_PLAYWRIGHT_MODULE || 'playwright');
const base = process.env.STUDIO_UI_URL || 'http://127.0.0.1:5173';

test('切换报文保留编辑器与未完成 JSON，切回可视化前校验并应用结构', async () => {
  const browser = await chromium.launch({ channel: 'chrome', headless: true });
  try {
    const page = await browser.newPage();
    page.setDefaultTimeout(8000);
    await page.route('**/api/v1/**', (route) =>
      route.fulfill({
        json: route.request().url().endsWith('/workspace') ? { revision: 0, entries: [] } : [],
      }),
    );
    await page.goto(base);
    const first = '位字段与嵌套集合';
    const second = '文本与字节序';
    const button = (name) => page.getByRole('button', { name, exact: true });
    const editor = page.locator('.document-host:not([hidden])');
    const structureTab = (name) => editor.getByRole('tab', { name, exact: true });
    const source = editor.getByLabel('结构定义 JSON', { exact: true });
    const selectTab = (name) => page.locator('.document-tab-label').filter({ hasText: name }).click();
    await button('示例协议').click();
    await button(first).click();
    await structureTab('DSL JSON').click();

    const incomplete = '{"schemaVersion":';
    await source.fill(incomplete);
    await source.evaluate((element) => element.setAttribute('data-test-editor', 'first'));
    await button(second).click();
    await editor.getByText('流水号', { exact: true }).waitFor();
    await selectTab(first);
    assert.equal(await source.innerText(), incomplete);
    assert.equal(await source.getAttribute('data-test-editor'), 'first');
    await structureTab('可视化').click();
    await editor.getByRole('alert').waitFor();
    assert.equal(await source.innerText(), incomplete);

    await source.fill('{"schemaVersion":1,"fields":[{"id":"renamed","type":"u8"}]}');
    await structureTab('可视化').click();
    await editor.getByText('renamed', { exact: true }).waitFor();
    await editor.getByRole('alert').waitFor({ state: 'hidden' });
    await structureTab('DSL JSON').click();
    assert.deepEqual(JSON.parse(await source.innerText()).fields, [{ id: 'renamed', type: 'u8' }]);
  } finally {
    await browser.close();
  }
});
