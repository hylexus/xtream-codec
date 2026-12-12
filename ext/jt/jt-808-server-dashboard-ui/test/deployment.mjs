import assert from "node:assert/strict";
import { once } from "node:events";
import { Socket } from "node:net";
import { setTimeout as delay } from "node:timers/promises";

import { chromium } from "playwright";

const origin = new URL(process.argv[2]);
const heatmapEnabled = JSON.parse(process.argv[3]);
const instructionPort = Number(process.argv[4]);
assert.equal(typeof heatmapEnabled, "boolean");
assert.ok(Number.isInteger(instructionPort) && instructionPort > 0);
const path = "/dashboard-ui/sessions/instruction";
const api = "/dashboard-api/jt808/v1/";
const sessionsPath = `${api}session/instruction-sessions`;
const heatmapPath = `${api}metrics/heatmap`;
const hasPath = (expected) => (entry) =>
  new URL(entry.url()).pathname === expected;
const browser = await chromium.launch({
  channel: process.env.JT808_TEST_BROWSER_CHANNEL || undefined,
  timeout: 10000,
});

async function waitForValue(description, read) {
  const deadline = performance.now() + 5000;

  do {
    const value = await read();

    if (value) return value;
    await delay(50);
  } while (performance.now() < deadline);
  assert.fail(`等待超时：${description}`);
}

async function pageData(page, path) {
  const response = await page.request.get(new URL(path, origin).href, {
    timeout: 5000,
  });

  assert.ok(response.ok(), `${path} 返回 HTTP ${response.status()}`);
  return (await response.json()).data;
}

async function connectTerminal(socket) {
  socket.connect(instructionPort, "127.0.0.1");
  await once(socket, "connect");
  socket.resume();
}

async function verifyLinkMonitor(page) {
  const targetId = "00000000013912344329";
  const otherId = "00000000013912344330";
  const initialHeartbeat = "7e0002400001000000000139123443290000377e";
  const targetHeartbeat = "7e0002400001000000000139123443290001367e";
  const otherHeartbeat = "7e00024000010000000001391234433000002e7e";
  const target = new Socket();
  const other = new Socket();
  const waitForSession = (terminalId) =>
    waitForValue(`终端 ${terminalId} 上线`, async () =>
      (await pageData(page, sessionsPath)).find(
        (session) => session.terminalId === terminalId,
      ),
    );
  const subscribers = () => pageData(page, `${api}event-publisher/subscribers`);

  try {
    await connectTerminal(target);
    target.write(Buffer.from(initialHeartbeat, "hex"));
    await waitForSession(targetId);
    await page.getByRole("button", { name: "刷新会话列表" }).click();
    await page
      .getByRole("row")
      .filter({ hasText: targetId })
      .getByRole("button", { name: "链路监控", exact: true })
      .click();
    const subscriber = await waitForValue("链路监控订阅已登记", async () =>
      (await subscribers()).find(
        ({ metadata }) => metadata.source === "DashboardApi",
      ),
    );

    await connectTerminal(other);
    other.write(Buffer.from(otherHeartbeat, "hex"));
    await waitForSession(otherId);
    const newest = await pageData(page, `${sessionsPath}?pageSize=1`);
    assert.equal(newest[0].terminalId, otherId);
    const sorted = await pageData(
      page,
      `${sessionsPath}?sortBy=terminalId&sortDirection=asc&pageSize=1`,
    );
    assert.deepEqual(
      sorted.map((row) => row.terminalId),
      [targetId],
    );
    target.write(Buffer.from(targetHeartbeat, "hex"));

    const monitor = page.locator("#link-monitor-panel");
    const events = monitor.getByRole("region", { name: "链路事件列表" });
    const received = events.locator("article").filter({
      has: page.getByText("收到请求", { exact: true }),
    });

    await received
      .getByText(targetHeartbeat.slice(2, -2), { exact: true })
      .waitFor();
    assert.equal(
      await received.getByText("0x0002", { exact: true }).count(),
      1,
    );
    assert.equal(await received.count(), 1, "链路监控仅应显示目标终端的请求");

    await monitor.getByRole("button", { name: "停止监听" }).click();
    await monitor.getByText("已停止", { exact: true }).waitFor();
    await waitForValue("服务端移除已停止的链路监控订阅", async () => {
      if (!(await subscribers()).some(({ id }) => id === subscriber.id)) {
        return true;
      }
      // Servlet 在下次尝试写入 SSE 时可以感知客户端已断开。
      target.write(Buffer.from(targetHeartbeat, "hex"));
      return false;
    });
  } finally {
    target.destroy();
    other.destroy();
  }
}

try {
  const page = await browser.newPage({ locale: "zh-CN" });

  page.setDefaultTimeout(5000);
  page.setDefaultNavigationTimeout(10000);

  for (const navigate of [
    () => page.goto(new URL(path, origin).href),
    () => page.reload(),
  ]) {
    const [serverInfo, sessions, script, entry] = await Promise.all([
      page.waitForResponse(hasPath(`${api}server-info`)),
      page.waitForResponse(hasPath(sessionsPath)),
      page.waitForResponse((response) =>
        /^\/dashboard-ui\/assets\/instruction-[^/]+\.js$/.test(
          new URL(response.url()).pathname,
        ),
      ),
      navigate(),
    ]);

    assert.equal(new URL(page.url()).pathname, path);
    assert.equal(entry?.status(), 200);
    assert.match(entry.headers()["content-type"], /text\/html/);
    assert.ok(script.ok(), `会话页脚本返回 HTTP ${script.status()}`);
    assert.match(script.headers()["content-type"], /javascript/);
    assert.ok(serverInfo.ok(), `server-info 返回 HTTP ${serverInfo.status()}`);
    assert.ok(sessions.ok(), `会话 API 返回 HTTP ${sessions.status()}`);
    assert.equal(
      (await serverInfo.json()).dashboardFeatures.notice.title,
      "控制台部署回归",
    );
    assert.equal((await sessions.json()).total, 0);
    await page.getByText("控制台部署回归", { exact: true }).waitFor();
    await page.getByText("暂无会话", { exact: true }).waitFor();
  }

  // 每种 Web 部署验证一次链路监控。
  if (!heatmapEnabled) await verifyLinkMonitor(page);

  const matchesHeatmap = hasPath(heatmapPath);
  let heatmapRequests = 0;
  page.on("request", (request) => {
    if (matchesHeatmap(request)) heatmapRequests++;
  });
  const [serverInfo, history] = await Promise.all([
    page.waitForResponse(hasPath(`${api}server-info`)),
    heatmapEnabled ? page.waitForResponse(matchesHeatmap) : undefined,
    page.goto(new URL("/dashboard-ui/dashboard", origin).href),
  ]);
  assert.ok(serverInfo.ok(), `server-info 返回 HTTP ${serverInfo.status()}`);
  assert.equal(
    (await serverInfo.json()).dashboardFeatures.metricsHeatmapEnabled,
    heatmapEnabled,
  );
  await page.getByRole("region", { name: "图表", exact: true }).waitFor();

  const heatmaps = page.getByRole("region", { name: "活动热力图" });
  if (history) {
    assert.ok(history.ok(), `热力图 API 返回 HTTP ${history.status()}`);
    assert.equal((await history.json()).buckets.length, 168);
    for (const label of ["请求数按小时分布", "在线会话峰值按小时分布"]) {
      const table = heatmaps.getByRole("table", { name: label, exact: true });

      await table.waitFor();
      assert.equal(await table.getByRole("button").count(), 168);
    }
  } else {
    const response = await page.request.get(new URL(heatmapPath, origin).href);

    assert.equal(response.status(), 404);
    assert.equal(await heatmaps.count(), 0);
    assert.equal(heatmapRequests, 0);
  }
} finally {
  await browser.close();
}
