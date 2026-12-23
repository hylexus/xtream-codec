import assert from "node:assert/strict";
import { after, before, test } from "node:test";

import { chromium } from "playwright";
import { createServer } from "vite";

let server;
let browser;
let base;

before(async () => {
  server = await createServer({
    server: { host: "127.0.0.1" },
    define: {
      "import.meta.env.VITE_BASE_API_TIMEOUT": JSON.stringify("15000"),
    },
  });
  await server.listen();
  base = server.resolvedUrls.local[0];
  browser = await chromium.launch({
    channel: process.env.JT808_TEST_BROWSER_CHANNEL || undefined,
  });
});

after(async () => {
  await browser?.close();
  await server?.close();
});

const fixedTime = new Date("2026-11-30T14:20:00.000Z");
const session = (number) => ({
  id: `session-${number}`,
  terminalId: String(139123443230 + number),
  protocolType: "TCP",
  protocolVersion: "VERSION_2019",
  creationTime: "2026-11-30 22:19:58.000",
  lastCommunicateTime: "2026-11-30 22:19:58.000",
});

async function fixture(t) {
  const context = await browser.newContext({
    locale: "zh-CN",
    viewport: { width: 1720, height: 980 },
  });
  t.after(() => context.close());

  const queries = [];
  const rows = Array.from({ length: 11 }, (_, index) => session(index + 1));
  await context.route("**/dashboard-api/jt808/**", (route) =>
    route.fulfill({ status: 404, json: {} }),
  );
  await context.route("**/dashboard-api/jt808/server-info", (route) =>
    route.fulfill({ json: { dependencies: {}, java: {}, os: {} } }),
  );
  await context.route("**/dashboard-api/jt808/session/**", (route) => {
    const request = route.request();
    const { pathname, searchParams } = new URL(request.url());

    if (request.method() === "DELETE") {
      const id = decodeURIComponent(pathname.split("/").at(-1));
      const index = rows.findIndex((row) => row.id === id);

      if (index >= 0) rows.splice(index, 1);

      return route.fulfill({ json: { closed: index >= 0 } });
    }

    const query = Object.fromEntries(searchParams);
    queries.push(query);
    const page = Number(query.pageNumber);
    const size = Number(query.pageSize);
    const matches = rows.filter(
      (row) =>
        (!query.keyword || row.id.includes(query.keyword)) &&
        (!query.protocolType || row.protocolType === query.protocolType),
    );

    return route.fulfill({
      json: {
        total: matches.length,
        data: matches.slice((page - 1) * size, page * size),
      },
    });
  });

  const page = await context.newPage();
  page.setDefaultTimeout(5000);

  return { page, queries };
}

async function openSessions(page) {
  await page.goto(new URL("sessions/instruction", base).href);
  await page
    .getByRole("rowheader", { name: "session-1", exact: true })
    .waitFor();
}

async function waitForQuery(
  page,
  action,
  expected,
  endpoint = "/session/instruction-sessions",
) {
  const response = page.waitForResponse((candidate) => {
    const url = new URL(candidate.url());

    return (
      candidate.request().method() === "GET" &&
      url.pathname.endsWith(endpoint) &&
      [...url.searchParams].length === Object.keys(expected).length &&
      Object.entries(expected).every(
        ([key, value]) => url.searchParams.get(key) === value,
      )
    );
  });

  await Promise.all([response, action()]);
}

test("服务配置树的节点名称和图标在切换主题后使用当前前景色", async (t) => {
  const { page } = await fixture(t);

  await page.route("**/dashboard-api/jt808/server-info", (route) =>
    route.fulfill({
      json: {
        dependencies: {},
        java: {},
        os: {},
        jt808ServerConfig: {
          enabled: true,
          features: { requestLogger: { enabled: false } },
        },
      },
    }),
  );
  await page.goto(new URL("configuration", base).href);

  const tree = page.getByRole("tree", { name: "服务配置" });
  const name = tree.getByText("features", { exact: true });
  const icon = tree
    .getByRole("treeitem")
    .filter({ has: page.getByText("features", { exact: true }) })
    .locator("svg.lucide-box");
  const color = (locator) =>
    locator.evaluate((node) => getComputedStyle(node).color);

  await name.waitFor();
  const darkColor = await color(tree);
  assert.equal(await color(name), darkColor);
  assert.equal(await color(icon), darkColor);

  await page.getByLabel("浅色主题", { exact: true }).press("Space");
  await page.locator('html[data-theme="light"]').waitFor();
  const lightColor = await color(tree);
  assert.notEqual(lightColor, darkColor);
  // 节点文字有颜色过渡，等待它跟随新主题后再检查图标。
  await page.waitForFunction(
    ([node, expected]) => getComputedStyle(node).color === expected,
    [await name.elementHandle(), lightColor],
    { timeout: 5000 },
  );
  assert.equal(await color(icon), lightColor);
});

test("会话筛选、刷新和重置使用正确条件，断开末页会话后回退", async (t) => {
  const { page, queries } = await fixture(t);
  await openSessions(page);
  const keyword = page.getByPlaceholder("终端号 / 会话 ID");
  const first = { pageNumber: "1", pageSize: "10" };
  const transport = { ...first, protocolType: "TCP" };
  const filtered = { ...transport, keyword: "session-" };

  await waitForQuery(
    page,
    () => page.getByRole("tab", { name: "TCP", exact: true }).click(),
    transport,
  );
  await waitForQuery(page, () => keyword.fill(" session- "), filtered);

  const lastPage = { ...filtered, pageNumber: "2" };
  await waitForQuery(
    page,
    () => page.getByRole("button", { name: "第 2 页" }).click(),
    lastPage,
  );
  await page
    .getByRole("rowheader", { name: "session-11", exact: true })
    .waitFor();
  await waitForQuery(
    page,
    () => page.getByRole("button", { name: "刷新会话列表" }).click(),
    lastPage,
  );

  await page.getByRole("button", { name: "重置会话筛选" }).click();
  await page
    .getByRole("rowheader", { name: "session-1", exact: true })
    .waitFor();
  assert.equal(await keyword.inputValue(), "");
  // SWR 可复用首次访问的无筛选缓存，再手动刷新核对当前查询。
  await waitForQuery(
    page,
    () => page.getByRole("button", { name: "刷新会话列表" }).click(),
    first,
  );
  assert.deepEqual(queries.at(-1), first);

  const secondSearch = { ...first, keyword: "session" };
  await waitForQuery(page, () => keyword.fill("session"), secondSearch);
  const secondLastPage = { ...secondSearch, pageNumber: "2" };
  await waitForQuery(
    page,
    () => page.getByRole("button", { name: "第 2 页" }).click(),
    secondLastPage,
  );
  await page
    .getByRole("rowheader", { name: "session-11", exact: true })
    .waitFor();
  await page.getByRole("button", { name: "断开会话", exact: true }).click();
  await waitForQuery(
    page,
    () => page.getByRole("button", { name: "确认断开" }).click(),
    secondLastPage,
  );
  await page
    .getByRole("rowheader", { name: "session-1", exact: true })
    .waitFor();
  assert.equal(
    await page
      .getByRole("rowheader", { name: "session-11", exact: true })
      .count(),
    0,
  );
});

for (const type of ["instruction", "attachment"]) {
  test(`${type} 会话默认按创建时间降序，切换排序保留筛选并回到首页`, async (t) => {
    const { page } = await fixture(t);
    const first = { pageNumber: "1", pageSize: "10" };
    const filtered = { ...first, protocolType: "TCP" };
    const header = (name) => page.getByRole("columnheader", { name });
    const click = (target, expected) =>
      waitForQuery(
        page,
        () => target.click(),
        expected,
        `/session/${type}-sessions`,
      );
    const refresh = page.getByRole("button", { name: "刷新会话列表" });
    const next = page.getByRole("button", { name: "第 2 页" });

    await page.goto(new URL(`sessions/${type}`, base).href);
    assert.equal(
      await header("创建时间").getAttribute("aria-sort"),
      "descending",
    );
    assert.equal(
      await page.locator('th[data-allows-sorting="true"]').count(),
      4,
    );
    await click(page.getByRole("tab", { name: "TCP", exact: true }), filtered);
    await click(next, { ...filtered, pageNumber: "2" });

    const sorted = {
      ...filtered,
      sortBy: "lastCommunicateTime",
      sortDirection: "asc",
    };
    await click(header("最后通信"), sorted);
    assert.equal(
      await header("最后通信").getAttribute("aria-sort"),
      "ascending",
    );
    const descending = { ...sorted, sortDirection: "desc" };
    await click(header("最后通信"), descending);
    assert.equal(
      await header("最后通信").getAttribute("aria-sort"),
      "descending",
    );
    const second = { ...descending, pageNumber: "2" };
    await click(next, second);
    await click(refresh, second);

    await page.getByRole("button", { name: "重置会话筛选" }).click();
    await page
      .locator('th[aria-sort="descending"]')
      .getByText("创建时间")
      .waitFor();
    await click(refresh, first);
  });
}

async function mockPagedList(page, endpoint, rows) {
  await page.route(`**/dashboard-api/jt808${endpoint}*`, (route) => {
    const { searchParams } = new URL(route.request().url());
    const pageNumber = Number(searchParams.get("pageNumber"));
    const pageSize = Number(searchParams.get("pageSize"));
    const offset = (pageNumber - 1) * pageSize;

    return route.fulfill({
      json: { total: rows.length, data: rows.slice(offset, offset + pageSize) },
    });
  });
}

test("事件订阅默认按创建时间降序，切换方向后回到首页，翻页和刷新保留方向", async (t) => {
  const { page } = await fixture(t);
  const endpoint = "/event-publisher/subscribers";
  const rows = Array.from({ length: 11 }, (_, index) => ({
    id: `subscriber-${index}`,
    createdAt: "2026-11-30 22:19:58.000",
  }));
  await mockPagedList(page, endpoint, rows);
  await page.goto(new URL("events/subscribers", base).href);

  const header = page.getByRole("columnheader", { name: "创建时间" });
  const createdAt = page
    .getByText("2026年11月30日 22:19:58", { exact: true })
    .first();
  assert.equal(await createdAt.innerText(), "2026年11月30日 22:19:58");
  const nextPage = page.getByRole("button", { name: "第 2 页" });
  const click = (target, query) =>
    waitForQuery(
      page,
      () => target.click(),
      { pageSize: "10", ...query },
      endpoint,
    );

  assert.equal(await header.getAttribute("aria-sort"), "descending");
  await click(nextPage, { pageNumber: "2" });
  await click(header, { pageNumber: "1", sortDirection: "asc" });
  assert.equal(await header.getAttribute("aria-sort"), "ascending");
  const second = { pageNumber: "2", sortDirection: "asc" };
  await click(nextPage, second);
  await click(page.getByRole("button", { name: "刷新订阅列表" }), second);
});

test("编解码器表头显示可排序状态，切换排序保留筛选，浏览器刷新保留排序", async (t) => {
  const { page } = await fixture(t);
  const endpoint = "/codec/codec-metadata";
  const rows = Array.from({ length: 11 }, (_, index) => ({
    key: `test-codec-${index}`,
    rawClassName: "test.Codec",
    isBuiltin: true,
    signedness: "NONE",
    endian: "NONE",
  }));
  await mockPagedList(page, endpoint, rows);
  const first = { pageNumber: "1", pageSize: "10" };
  const defaultSort = { sortBy: "key", sortDirection: "asc" };
  await waitForQuery(
    page,
    () => page.goto(new URL("codec-metadata", base).href),
    { ...first, ...defaultSort },
    endpoint,
  );

  const key = page.getByRole("columnheader", { name: "键" });
  const implementation = page.getByRole("columnheader", { name: "实现类" });
  const source = page.getByRole("columnheader", { name: "来源" });
  const sortIcon = '[data-slot="table-sortable-column-indicator"]';
  const nextPage = page.getByRole("button", { name: "第 2 页" });
  const query = { ...first, key: "test-codec" };
  const click = (target, expected) =>
    waitForQuery(
      page,
      () => target.click(),
      { ...query, ...expected },
      endpoint,
    );
  assert.equal(await key.getAttribute("aria-sort"), "ascending");
  assert.equal(
    await key.locator(sortIcon).getAttribute("data-direction"),
    "ascending",
  );
  assert.equal(await implementation.getAttribute("aria-sort"), "none");
  await implementation.locator(sortIcon).waitFor();
  assert.equal(
    await implementation.locator(sortIcon).getAttribute("data-direction"),
    null,
  );
  assert.equal(await source.locator(sortIcon).count(), 0);
  await waitForQuery(
    page,
    () => page.getByPlaceholder("输入 key").fill("test-codec"),
    { ...query, ...defaultSort },
    endpoint,
  );
  await click(nextPage, { ...defaultSort, pageNumber: "2" });
  await click(key, { sortBy: "key", sortDirection: "desc" });
  assert.equal(await key.getAttribute("aria-sort"), "descending");
  await click(implementation, { sortBy: "rawClassName", sortDirection: "asc" });
  const implementationSort = { sortBy: "rawClassName", sortDirection: "desc" };
  await click(implementation, implementationSort);
  assert.equal(await implementation.getAttribute("aria-sort"), "descending");
  await click(nextPage, { ...implementationSort, pageNumber: "2" });
  await waitForQuery(
    page,
    () => page.reload(),
    { ...first, ...implementationSort },
    endpoint,
  );
  assert.equal(await implementation.getAttribute("aria-sort"), "descending");
  assert.equal(await key.getAttribute("aria-sort"), "none");
});

test("类元数据按类名排序，切换方向保留筛选并在刷新后恢复", async (t) => {
  const { page } = await fixture(t);
  const endpoint = "/codec/bean-metadata";
  const rows = Array.from({ length: 11 }, (_, index) => ({
    rawClass: `test.Class${index}`,
    type: "CLASS",
    constructor: "",
    properties: [],
  }));
  await mockPagedList(page, endpoint, rows);
  const first = { pageNumber: "1", pageSize: "10" };
  await waitForQuery(
    page,
    () => page.goto(new URL("bean-metadata", base).href),
    { ...first, sortDirection: "asc" },
    endpoint,
  );

  const header = page.getByRole("columnheader", { name: "类名" });
  const nextPage = page.getByRole("button", { name: "第 2 页" });
  const query = { ...first, className: "Class", sortDirection: "asc" };
  assert.equal(await header.getAttribute("aria-sort"), "ascending");
  await waitForQuery(
    page,
    () => page.getByPlaceholder("输入类名").fill("Class"),
    query,
    endpoint,
  );
  await waitForQuery(
    page,
    () => nextPage.click(),
    { ...query, pageNumber: "2" },
    endpoint,
  );
  await waitForQuery(
    page,
    () => header.click(),
    { ...query, sortDirection: "desc" },
    endpoint,
  );
  assert.equal(await header.getAttribute("aria-sort"), "descending");
  await waitForQuery(
    page,
    () => page.reload(),
    { ...first, sortDirection: "desc" },
    endpoint,
  );
  assert.equal(await header.getAttribute("aria-sort"), "descending");
});

test("调度器按原始指标排序并用最新采样更新，缺失值始终放在末尾", async (t) => {
  const { page } = await fixture(t);
  await installControlledStreams(page, "/metrics/schedulers");
  await page.goto(new URL("schedulers", base).href);
  await page.waitForFunction(() =>
    window.testStreams.some(({ signal }) => !signal.aborted),
  );

  const send = (samples) =>
    page.evaluate(
      (frames) =>
        window.testStreams
          .findLast(({ signal }) => !signal.aborted)
          .sendSamples(frames),
      samples.map((value) => ({ time: "2026-11-30 22:20:01.000", value })),
    );
  const rowHeaders = page.getByRole("rowheader");
  const expectOrder = async (names) => {
    await rowHeaders.first().getByText(names[0], { exact: true }).waitFor();
    assert.deepEqual(await rowHeaders.allTextContents(), names);
  };
  const pending = page.getByRole("columnheader", { name: "待执行" });
  const average = page.getByRole("columnheader", { name: "平均执行耗时" });
  await send([
    { name: "NoSample" },
    {
      name: "Fast",
      value: { pending: { active: 10 }, completed: { count: 2, total: 0.02 } },
    },
    {
      name: "Slow",
      value: { pending: { active: 2 }, completed: { count: 2, total: 4 } },
    },
  ]);
  await expectOrder(["NoSample", "Fast", "Slow"]);
  await pending
    .locator('[data-slot="table-sortable-column-indicator"]')
    .waitFor();
  await pending.click();
  assert.equal(await pending.getAttribute("aria-sort"), "descending");
  await expectOrder(["Fast", "Slow", "NoSample"]);
  await pending.click();
  await expectOrder(["Slow", "Fast", "NoSample"]);

  await average.click();
  assert.equal(await average.getAttribute("aria-sort"), "descending");
  await expectOrder(["Slow", "Fast", "NoSample"]);
  await send([
    {
      name: "Fast",
      value: { pending: { active: 1 }, completed: { count: 2, total: 6 } },
    },
  ]);
  await expectOrder(["Fast", "Slow", "NoSample"]);
});

test("相对时间在页面重新渲染时保留快照，在刷新后重新计算", async (t) => {
  const { page } = await fixture(t);
  await page.clock.setFixedTime(fixedTime);
  await openSessions(page);
  const row = page.getByRole("row", { name: /\bsession-1\b/ }).first();
  await row.getByText("2秒前", { exact: true }).first().waitFor();

  await page.clock.setFixedTime(new Date(fixedTime.getTime() + 60_000));
  await page.getByRole("button", { name: /^链路监控 ·/ }).click();
  await row.getByText("2秒前", { exact: true }).first().waitFor();
  await page.getByRole("button", { name: "最小化链路监控" }).click();

  await waitForQuery(
    page,
    () => page.getByRole("button", { name: "刷新会话列表" }).click(),
    {
      pageNumber: "1",
      pageSize: "10",
    },
  );
  await row.getByText("1分2秒前", { exact: true }).first().waitFor();
});

async function installControlledStreams(page, streamPath = "/event/link-data") {
  await page.addInitScript((endpoint) => {
    const originalFetch = window.fetch.bind(window);
    const encoder = new TextEncoder();

    window.testStreams = [];
    window.fetch = (input, init) => {
      const url = new URL(input, location.href);

      if (!url.pathname.endsWith(endpoint)) return originalFetch(input, init);

      const stream = new ReadableStream({
        start(controller) {
          window.testStreams.push({
            signal: init.signal,
            terminalId: url.searchParams.get("terminalId"),
            send(labels) {
              const payload = labels
                .map(
                  (label) =>
                    `event: -100\ndata: ${JSON.stringify({ messageDesc: label })}\n\n`,
                )
                .join("");
              controller.enqueue(encoder.encode(payload));
            },
            sendSamples(samples) {
              const payload = samples
                .map((sample) => `data: ${JSON.stringify(sample)}\n\n`)
                .join("");
              controller.enqueue(encoder.encode(payload));
            },
            close: () => controller.close(),
          });
        },
      });

      return Promise.resolve(
        new Response(stream, {
          headers: { "content-type": "text/event-stream" },
        }),
      );
    };
  }, streamPath);
}

test("监控切换连接后屏蔽迟到事件，更新未读数并裁剪历史", async (t) => {
  const { page } = await fixture(t);
  await installControlledStreams(page);
  await openSessions(page);
  const monitor = page.locator("#link-monitor-panel");
  const events = monitor.getByRole("region", { name: "链路事件列表" });
  const openMonitor = (id) =>
    page
      .getByRole("row", { name: new RegExp(`\\bsession-${id}\\b`) })
      .getByRole("button", { name: "链路监控", exact: true })
      .click();

  await openMonitor(1);
  await monitor.getByText("监听中", { exact: true }).waitFor();
  await monitor.getByRole("button", { name: "最小化链路监控" }).click();
  await page.evaluate(() => window.testStreams.at(-1).send(["旧终端事件"]));
  await page.getByRole("button", { name: /1 条新事件/ }).waitFor();

  await openMonitor(2);
  await page.waitForFunction(
    (terminal) =>
      window.testStreams.at(-1)?.terminalId === terminal &&
      window.testStreams.find((stream) => stream.terminalId !== terminal)
        ?.signal.aborted,
    session(2).terminalId,
  );
  await page.evaluate(() => {
    window.testStreams[0].send(["迟到事件"]);
    window.testStreams.at(-1).send(["当前终端事件"]);
  });
  await events.getByText("当前终端事件", { exact: true }).waitFor();
  assert.equal(await events.getByText("迟到事件", { exact: true }).count(), 0);
  assert.equal(
    await events.getByText("旧终端事件", { exact: true }).count(),
    0,
  );

  const limit = monitor.getByLabel("保留条数");
  await limit.fill("999");
  await limit.press("Enter");
  assert.equal(await limit.inputValue(), "500");

  await page.evaluate(() => {
    window.testStreams
      .at(-1)
      .send(Array.from({ length: 501 }, (_, index) => `批量事件 ${index}`));
  });
  await events.getByText("批量事件 500", { exact: true }).waitFor();
  assert.equal(await events.locator("article").count(), 500);
  assert.equal(
    await events.getByText("批量事件 0", { exact: true }).count(),
    0,
  );

  await limit.fill("2");
  await limit.press("Enter");
  await events
    .getByText("批量事件 498", { exact: true })
    .waitFor({ state: "detached" });
  assert.equal(await events.locator("article").count(), 2);

  await monitor.getByRole("button", { name: "最小化链路监控" }).click();
  await page.evaluate(() => window.testStreams.at(-1).send(["后台新事件"]));
  const bell = page.getByRole("button", { name: /1 条新事件/ });
  await bell.click();
  await events.getByText("后台新事件", { exact: true }).waitFor();
  assert.equal(await bell.count(), 0);
});

test("停止正在重连的监控会取消已排定的重试", async (t) => {
  const { page } = await fixture(t);
  await installControlledStreams(page);
  await page.clock.install({ time: fixedTime });
  await openSessions(page);
  const monitor = page.locator("#link-monitor-panel");
  await page
    .getByRole("button", { name: "链路监控", exact: true })
    .first()
    .click();
  await monitor.getByText("监听中", { exact: true }).waitFor();
  const requestCount = await page.evaluate(() => {
    window.testStreams.at(-1).close();

    return window.testStreams.length;
  });

  await monitor.getByText("重连中", { exact: true }).waitFor();
  await monitor.getByRole("button", { name: "停止监听" }).click();
  await monitor.getByText("已停止", { exact: true }).waitFor();
  await page.clock.fastForward(3000);
  assert.equal(
    await page.evaluate(() => window.testStreams.length),
    requestCount,
  );
});

async function openMetrics(page) {
  await installControlledStreams(page, "/metrics/basic");
  await page.addInitScript(() => {
    Object.defineProperty(document, "hidden", {
      writable: true,
      value: true,
    });
  });
  await page.clock.install({ time: fixedTime });
  await page.goto(new URL("dashboard", base).href);
  await page.getByText("指标已暂停", { exact: true }).waitFor();
  await page.evaluate(() => {
    document.hidden = false;
    document.dispatchEvent(new Event("visibilitychange"));
  });
  await page.waitForFunction(() => window.testStreams.length === 1);
}

const sample = (second, live) => ({
  time: `2026-11-30 22:20:0${second}.000`,
  value: { threads: { live } },
});

test("首页指标断流超时后保留采样和历史，重连后继续更新", async (t) => {
  const { page } = await fixture(t);
  await openMetrics(page);
  const trend = page.getByRole("slider", { name: "存活线程采样趋势" });
  const status = page
    .getByRole("status")
    .filter({ hasText: /实时|重连中|采样超时/ });
  const lastSample = page.getByText("最后采样 22:20:01", { exact: true });

  await page.evaluate(
    (samples) => window.testStreams[0].sendSamples(samples),
    [sample(0, 7), sample(1, 8)],
  );
  await status.getByText("实时", { exact: true }).waitFor();
  await lastSample.waitFor();
  await trend.waitFor();
  assert.equal(await trend.getAttribute("max"), "1");

  await page.evaluate(() => window.testStreams[0].close());
  await status.getByText("指标重连中", { exact: true }).waitFor();
  await page.clock.fastForward(15_000);
  await status.getByText("采样超时", { exact: true }).waitFor();
  await status.getByText("显示上次采样", { exact: true }).waitFor();
  await lastSample.waitFor();
  assert.equal(await trend.getAttribute("max"), "1");
  assert.equal(await trend.getAttribute("aria-valuetext"), "22:20:01 · 8");

  await page.waitForFunction(() => window.testStreams.length === 2);
  await page.evaluate(
    (frame) => window.testStreams[1].sendSamples([frame]),
    sample(8, 9),
  );
  await status.getByText("实时", { exact: true }).waitFor();
  await page.getByText("最后采样 22:20:08", { exact: true }).waitFor();
  assert.equal(await trend.getAttribute("max"), "2");
  assert.equal(await trend.getAttribute("aria-valuetext"), "22:20:08 · 9");
  assert.equal(
    await status.getByText("显示上次采样", { exact: true }).count(),
    0,
  );
});

test("首页指标在页面隐藏时中止，恢复可见时只建立一条连接", async (t) => {
  const { page } = await fixture(t);
  await openMetrics(page);
  await page.evaluate(
    (frame) => window.testStreams[0].sendSamples([frame]),
    sample(0, 7),
  );
  await page.getByText("实时", { exact: true }).waitFor();

  await page.evaluate(() => {
    document.hidden = true;
    document.dispatchEvent(new Event("visibilitychange"));
  });
  const paused = page.getByText("指标已暂停", { exact: true });
  await paused.waitFor();
  await page.clock.fastForward(16_000);
  assert.equal(await paused.isVisible(), true);
  assert.deepEqual(
    await page.evaluate(() =>
      window.testStreams.map(({ signal }) => signal.aborted),
    ),
    [true],
  );

  await page.evaluate(() => {
    document.hidden = false;
    document.dispatchEvent(new Event("visibilitychange"));
    document.dispatchEvent(new Event("visibilitychange"));
  });
  await page.waitForFunction(() => window.testStreams.length === 2);
  await page.evaluate(
    (frame) => window.testStreams[1].sendSamples([frame]),
    sample(8, 9),
  );
  await page.getByText("实时", { exact: true }).waitFor();
  await page.getByText("最后采样 22:20:08", { exact: true }).waitFor();
  assert.deepEqual(
    await page.evaluate(() =>
      window.testStreams.map(({ signal }) => signal.aborted),
    ),
    [true, false],
  );
});

test("热力图刷新失败后保留两张图的快照，重试成功后同步更新", async (t) => {
  const { page } = await fixture(t);
  await installControlledStreams(page, "/metrics/basic");
  await page.route("**/dashboard-api/jt808/server-info", (route) =>
    route.fulfill({
      json: {
        dependencies: {},
        java: {},
        os: {},
        dashboardFeatures: { metricsHeatmapEnabled: true },
      },
    }),
  );

  const snapshot = (requestCount, peakOnlineSessions) => ({
    snapshotTime: "2026-11-30T22:20:00+08:00",
    sampleIntervalSeconds: 5,
    buckets: [
      {
        startTime: "2026-11-30T22:00:00+08:00",
        requestCount,
        peakOnlineSessions,
        requestPartial: false,
        sessionPartial: false,
      },
    ],
  });
  const responses = [
    { json: snapshot(123, 45) },
    { status: 500 },
    { json: snapshot(678, 90) },
  ];
  let requests = 0;
  await page.route("**/metrics/heatmap", (route) =>
    route.fulfill(responses[requests++]),
  );

  await page.goto(new URL("dashboard", base).href);
  const heatmaps = page.getByRole("region", { name: "活动热力图" });
  const requestGrid = heatmaps.getByRole("table", { name: "请求数按小时分布" });
  const sessionGrid = heatmaps.getByRole("table", {
    name: "在线会话峰值按小时分布",
  });
  const oldRequests = requestGrid.getByRole("button", { name: /请求数 123$/ });
  const oldSessions = sessionGrid.getByRole("button", {
    name: /在线会话峰值 45$/,
  });
  const refresh = heatmaps.getByRole("button", { name: "刷新热力图" });
  const failure = heatmaps
    .getByRole("status")
    .filter({ hasText: "刷新失败，当前显示上次数据" });
  await oldRequests.waitFor();
  await oldSessions.waitFor();

  await refresh.click();
  await failure.waitFor();
  assert.equal(await oldRequests.isVisible(), true);
  assert.equal(await oldSessions.isVisible(), true);

  await refresh.click();
  await requestGrid.getByRole("button", { name: /请求数 678$/ }).waitFor();
  await sessionGrid.getByRole("button", { name: /在线会话峰值 90$/ }).waitFor();
  await failure.waitFor({ state: "detached" });
  assert.equal(await oldRequests.count(), 0);
  assert.equal(await oldSessions.count(), 0);
  assert.equal(requests, 3);
});

function trackedFrame(
  direction,
  entityClass,
  payloadHex,
  valueSummary,
  diagnostics = [],
) {
  const root = {
    id: "root",
    kind: "ROOT",
    name: "root",
    byteStart: 0,
    byteEnd: payloadHex.length / 2,
    status: diagnostics.length ? "ERROR" : "SUCCESS",
    valueSummary,
    attributes: {},
    diagnostics,
    children: [],
  };

  return {
    rawHexString: payloadHex,
    escapedHexString: payloadHex,
    details: {
      direction,
      entityClass,
      payloadHex,
      root,
      nodes: [root],
      nodeIdsByByteOffset: {},
      diagnostics,
    },
  };
}

test("报文调试保持结果的提交实体和模式，失败后仍可查看上次成功结果", async (t) => {
  const { page } = await fixture(t);
  const classPrefix =
    "io.github.hylexus.xtream.codec.ext.jt808.builtin.messages";
  const decodeClass = `${classPrefix}.request.BuiltinMessage0002`;
  const encodeClass = `${classPrefix}.response.BuiltinMessage8001`;
  const hex = "7e0002400001000000000139123443290000377e";
  const successSummary = "心跳解码成功";
  const failureMessage = "应答结果超出字段取值范围";
  const decodeResponse = Promise.withResolvers();

  await page.route("**/codec/codec-options", (route) =>
    route.fulfill({
      json: {
        defaultTerminalId: "00000000013912344329",
        classMetadata: [
          { targetClass: decodeClass, messageId: 0x0002, desc: "终端心跳" },
          { targetClass: encodeClass, messageId: 0x8001, desc: "平台通用应答" },
        ],
      },
    }),
  );
  await page.route("**/codec/decode-with-entity", async (route) => {
    await decodeResponse.promise;
    return route.fulfill({
      json: {
        single: trackedFrame("DECODE", decodeClass, hex, successSummary),
      },
    });
  });
  await page.route("**/codec/encode-with-entity", (route) =>
    route.fulfill({
      json: [
        trackedFrame("ENCODE", encodeClass, "", "", [
          { level: "ERROR", message: failureMessage },
        ]),
      ],
    }),
  );

  await page.goto(new URL("debug", base).href);
  await page.getByText("终端心跳", { exact: true }).waitFor();
  await page.locator("textarea").fill(hex);
  try {
    const [decode] = await Promise.all([
      page.waitForRequest("**/codec/decode-with-entity"),
      page.getByRole("button", { name: "解码", exact: true }).click(),
    ]);
    assert.equal(decode.method(), "POST");
    assert.deepEqual(decode.postDataJSON(), {
      bodyClass: decodeClass,
      hexString: [hex],
    });

    await page.locator("input").and(page.getByRole("textbox")).click();
    await page
      .getByRole("button", { name: /BuiltinMessage8001 - 0x8001/ })
      .click();
    await page.getByText("平台通用应答", { exact: true }).waitFor();
    await page.getByRole("tab", { name: "编码", exact: true }).click();
    await page.getByRole("tab", { name: "编码", selected: true }).waitFor();
  } finally {
    decodeResponse.resolve();
  }

  const successTitle = page.getByText(
    "解码 · BuiltinMessage0002 - 0x0002 · 终端心跳",
    { exact: true },
  );
  const successTrace = page.getByText(successSummary, { exact: true });
  await successTitle.waitFor();
  await successTrace.waitFor();

  const [encode] = await Promise.all([
    page.waitForRequest("**/codec/encode-with-entity"),
    page.getByRole("button", { name: "编码", exact: true }).click(),
  ]);
  assert.equal(encode.method(), "POST");
  assert.equal(encode.postDataJSON().bodyClass, encodeClass);
  assert.equal(encode.postDataJSON().messageId, 0x8001);

  await page
    .getByRole("alert")
    .getByText("编码失败，详情见本次 Trace。", { exact: true })
    .waitFor();
  await page
    .getByText("本次失败 · 编码 · BuiltinMessage8001 - 0x8001 · 平台通用应答", {
      exact: true,
    })
    .waitFor();
  await page.getByText(failureMessage, { exact: true }).waitFor();
  assert.equal(await successTitle.isVisible(), true);
  assert.equal(await successTrace.isVisible(), true);
});
