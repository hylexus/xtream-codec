import assert from "node:assert/strict";
import test from "node:test";

import {
  formatNumber,
  formatServerTime,
  parseServerTime,
} from "../src/i18n/format.ts";
import { resolveLocale } from "../src/i18n/locale.ts";
import en from "../src/i18n/locales/en.json" with { type: "json" };
import cn from "../src/i18n/locales/zh-CN.json" with { type: "json" };
import hk from "../src/i18n/locales/zh-HK.json" with { type: "json" };
import tw from "../src/i18n/locales/zh-TW.json" with { type: "json" };

const placeholders = (message) =>
  Array.from(
    message.matchAll(/\{\{\s*([\w.]+)\s*\}\}/g),
    ([, name]) => name,
  ).sort();

for (const [locale, messages, formatted] of [
  ["zh-CN", cn, "-1234,5678.25"],
  ["zh-TW", tw, "-12,345,678.25"],
  ["zh-HK", hk, "-12,345,678.25"],
  ["en", en, "-12,345,678.25"],
]) {
  test(`${locale} 的词条和插值完整`, () => {
    assert.deepEqual(Object.keys(messages).sort(), Object.keys(cn).sort());
    for (const [key, value] of Object.entries(messages)) {
      assert.ok(value.trim(), key);
      assert.deepEqual(placeholders(value), placeholders(cn[key]), key);
    }
  });

  test(`${locale} 格式化数字并保留正负号和小数`, () => {
    assert.equal(formatNumber(locale, -12345678.25), formatted);
    assert.equal(formatNumber(locale, null), "—");
    assert.equal(formatNumber(locale, Number.POSITIVE_INFINITY), "—");
  });
}

test("浏览器语言按顺序匹配并保留港台地区", () => {
  assert.equal(resolveLocale(["invalid_tag", "fr-FR", "zh-Hant-HK"]), "zh-HK");
  assert.equal(resolveLocale(["zh-Hant", "en-US"]), "zh-TW");
  assert.equal(resolveLocale(["zh-Hant-TW"]), "zh-TW");
  assert.equal(resolveLocale(["en-GB", "zh-CN"]), "en");
  assert.equal(resolveLocale(["fr-FR"]), "zh-CN");
});

test("无时区的服务端时间按东八区解析，显式时区优先", () => {
  const timestamp = Date.UTC(2026, 10, 30, 14, 20, 59, 125);

  assert.equal(parseServerTime("2026-11-30 22:20:59.125"), timestamp);
  assert.equal(parseServerTime("2026-11-30T14:20:59.125Z"), timestamp);
  assert.equal(parseServerTime("2026-11-30T09:20:59.125-05:00"), timestamp);
  assert.equal(
    formatServerTime("en", "2026-11-30T14:20:59.125Z", {
      hour: "2-digit",
      minute: "2-digit",
      hourCycle: "h23",
    }),
    "22:20",
  );
  assert.equal(formatServerTime("zh-CN", "invalid time"), "invalid time");
});
