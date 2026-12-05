// রিডার-টুলবার: শেষ রং মনে রাখা ও বাছাই-করা অংশের কপি (pure অংশ)।
import test from "node:test";
import assert from "node:assert/strict";
import { COLORS, pickColor, selectedText } from "../src/legacy/readerCore.js";

test("pickColor: বৈধ রং থাকে, অচেনা/খালি হলে প্রথম রং", () => {
  assert.equal(pickColor(COLORS[2]), COLORS[2]);
  assert.equal(pickColor("#000000"), COLORS[0]);
  assert.equal(pickColor(null), COLORS[0]);
  assert.equal(pickColor(undefined), COLORS[0]);
});

test("selectedText: ঠিক অংশ কাটে, শিরোনাম-চিহ্ন বাদ", () => {
  const t = "প্রথম লাইন\n▌ শিরোনাম\nশেষ";
  assert.equal(selectedText(t, { s: 0, e: 5 }), "প্রথম");
  assert.equal(selectedText(t, { s: 11, e: t.length }), "শিরোনাম\nশেষ");
});

test("selectedText: সিলেকশন বা লেখা না থাকলে খালি", () => {
  assert.equal(selectedText("abc", null), "");
  assert.equal(selectedText(null, { s: 0, e: 1 }), "");
});
