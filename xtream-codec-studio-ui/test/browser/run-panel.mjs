import assert from 'node:assert/strict';
import { test } from 'node:test';

const { chromium } = await import(process.env.STUDIO_PLAYWRIGHT_MODULE || 'playwright');
const base = process.env.STUDIO_UI_URL || 'http://127.0.0.1:5173';

test('运行面板按报文保留展开与最大化，后台回包和关闭标签不影响其他报文', async () => {
  const browser = await chromium.launch({ channel: 'chrome', headless: true });
  const { promise: codecGate, resolve: finishRun } = Promise.withResolvers();
  try {
    const page = await browser.newPage({ viewport: { width: 1440, height: 1000 } });
    page.setDefaultTimeout(8000);
    await page.route('**/api/v1/**', async (route) => {
      const path = new URL(route.request().url()).pathname;
      if (path.endsWith('/codec')) {
        await codecGate;
        return route.fulfill({
          json: {
            success: true,
            hex: 'b10702011234025678',
            values: null,
            consumedBytes: 9,
            consumedBits: 72,
            remainingHex: '',
            checksums: [],
            trace: { root: null, nodes: [], diagnostics: [], nodeIdsByByteOffset: {} },
          },
        });
      }
      return route.fulfill({
        json: path.endsWith('/workspace') ? { revision: 0, entries: [] } : [],
      });
    });
    await page.goto(base);
    const first = '位字段与嵌套集合';
    const second = '文本与字节序';
    const button = (name) => page.getByRole('button', { name, exact: true });
    const tools = page.getByRole('group', { name: '工具窗口', exact: true });
    const directory = tools.getByRole('button', { name: '报文目录', exact: true });
    const examples = tools.getByRole('button', { name: '示例协议', exact: true });
    const examplePanel = page.getByRole('complementary', { name: '示例协议', exact: true });
    const selectTab = (name) => page.locator('.document-tab-label').filter({ hasText: name }).click();
    const toggle = tools.getByRole('button', { name: '运行面板', exact: true });
    const panel = page.getByRole('region', { name: '运行面板', exact: true });

    await page.getByRole('complementary', { name: '工作区导航', exact: true }).waitFor();
    await examples.click();
    await examplePanel.getByText('3 + 5 bit · 长度回填 · struct · array', { exact: true }).waitFor();
    assert.equal(await directory.getAttribute('aria-expanded'), 'false');
    const examplesBounds = await examples.boundingBox();
    const runBounds = await toggle.boundingBox();
    assert.ok(examplesBounds && runBounds && runBounds.y > examplesBounds.y + 500);
    await examples.click();
    await examplePanel.waitFor({ state: 'hidden' });
    await directory.click();
    assert.equal(await directory.getAttribute('aria-expanded'), 'true');
    await examples.click();
    await button(first).click();
    await toggle.click();
    await button('最大化运行面板').click();
    await button(second).click();
    assert.equal(await toggle.getAttribute('aria-pressed'), 'false');
    assert.equal(await panel.isVisible(), false);

    await toggle.click();
    await button('最大化运行面板').waitFor();
    await selectTab(first);
    await button('还原运行面板').waitFor();
    await button('折叠运行面板').click();
    await selectTab(second);
    await button('最大化运行面板').waitFor();
    await button('折叠运行面板').click();

    await selectTab(first);
    assert.equal(await panel.isVisible(), false);
    await button('编码为 HEX').click();
    await panel.getByText('正在执行…', { exact: true }).waitFor();
    await toggle.locator('.run-tool-status[data-pending="true"]').waitFor();
    await selectTab(second);
    assert.equal(await panel.isVisible(), false);
    assert.equal(await toggle.locator('.run-tool-status').count(), 0);
    finishRun();
    await selectTab(first);
    await panel.getByText('执行成功', { exact: true }).waitFor();
    await selectTab(second);
    assert.equal(await panel.isVisible(), false);
    await toggle.click();
    assert.equal(await panel.getByText('执行成功', { exact: true }).isVisible(), false);
    await selectTab(first);
    await button(`关闭 ${first}`).click();
    await button('放弃并关闭').click();
    assert.equal(await panel.isVisible(), false);
    await selectTab(second);
    await button('最大化运行面板').waitFor();
    await button(first).click();
    assert.equal(await panel.isVisible(), false);

    await page.setViewportSize({ width: 390, height: 844 });
    const mobileToggle = page.locator('.document-toolbar').getByRole('button', { name: '运行面板' });
    await mobileToggle.waitFor();
    assert.equal(await toggle.count(), 0);
    await directory.click();
    assert.equal(await directory.getAttribute('aria-expanded'), 'true');
    await examples.click();
    await examplePanel.waitFor();
    await button(second).click();
    await examplePanel.waitFor({ state: 'hidden' });
    await mobileToggle.click();
    await panel.waitFor();
  } finally {
    finishRun();
    await browser.close();
  }
});
