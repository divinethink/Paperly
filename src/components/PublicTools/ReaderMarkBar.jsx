// ReaderMarkBar.jsx — রিডার ও তাফসিরের একই মার্ক-টুলবার (শুধু আইকন, লেখা নেই)।
// [● রং ▾] | [হাইলাইট] [আন্ডারলাইন] | [কপি]   — লেখা বাছলে
// [মুছুন] [বন্ধ]                                — আগের মার্কে ট্যাপ করলে
// মার্কের ডেটা-গঠন অপরিবর্তিত (hl + ৪ রং, ul)। শুধু UI। React global।

import { COLORS, pickColor } from "../../legacy/readerCore.js";

const { useState, useRef, useEffect } = React;
const h = React.createElement;

function lsGet(k) { try { return window.localStorage.getItem(k); } catch (e) { return null; } }
function lsSet(k, v) { try { window.localStorage.setItem(k, String(v)); } catch (e) { /* ignore */ } }

// শেষ বাছাই-করা হাইলাইট-রং ডিভাইসে মনে থাকে।
export function useMarkColor() {
  const [c, setC] = useState(() => pickColor(lsGet("rdColor")));
  const set = (v) => { const x = pickColor(v); setC(x); lsSet("rdColor", x); };
  return [c, set];
}

export async function copyText(str) {
  try { await navigator.clipboard.writeText(str); return true; } catch (e) {
    try {
      const ta = document.createElement("textarea");
      ta.value = str; ta.style.position = "fixed"; ta.style.opacity = "0";
      document.body.appendChild(ta); ta.select();
      const ok = document.execCommand("copy");
      document.body.removeChild(ta);
      return ok;
    } catch (e2) { return false; }
  }
}

export function useCopyFlash() {
  const [flash, setFlash] = useState("");
  const tRef = useRef(null);
  useEffect(() => () => clearTimeout(tRef.current), []);
  const copy = async (str) => {
    const ok = await copyText(str);
    setFlash(ok ? "কপি হয়েছে" : "কপি করা যায়নি");
    clearTimeout(tRef.current);
    tRef.current = setTimeout(() => setFlash(""), 1200);
  };
  return [flash, copy];
}

const line = (kids, size) => h("svg", { width: size || 24, height: size || 24, viewBox: "0 0 24 24", fill: "none", stroke: "currentColor", strokeWidth: 2, strokeLinecap: "round", strokeLinejoin: "round", "aria-hidden": "true", focusable: "false" }, kids);
const IconHl = (color) => h("svg", { width: 28, height: 28, viewBox: "0 0 24 24", "aria-hidden": "true", focusable: "false" },
  h("rect", { x: 2, y: 3, width: 20, height: 18, rx: 4, fill: color, stroke: "#8a8a6a", strokeWidth: 1 }),
  h("text", { x: 12, y: 17, textAnchor: "middle", fontSize: 14, fontWeight: 700, fill: "#1F2D2A", fontFamily: "sans-serif" }, "A"));
const IconUl = () => h("svg", { width: 28, height: 28, viewBox: "0 0 24 24", "aria-hidden": "true", focusable: "false" },
  h("text", { x: 12, y: 15, textAnchor: "middle", fontSize: 15, fontWeight: 700, fill: "currentColor", fontFamily: "sans-serif" }, "A"),
  h("line", { x1: 5, y1: 20, x2: 19, y2: 20, stroke: "currentColor", strokeWidth: 2.2, strokeLinecap: "round" }));
const IconCopy = () => line([h("rect", { key: 1, x: 9, y: 9, width: 11, height: 11, rx: 2 }), h("path", { key: 2, d: "M5 15V6a2 2 0 0 1 2-2h9" })]);
const IconTrash = () => line([h("path", { key: 1, d: "M4 7h16" }), h("path", { key: 2, d: "M10 11v6M14 11v6" }), h("path", { key: 3, d: "M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12" }), h("path", { key: 4, d: "M9 7V4h6v3" })]);
const IconClose = () => line([h("path", { key: 1, d: "M6 6l12 12M18 6L6 18" })]);
const IconChev = (up) => line([h("path", { key: 1, d: up ? "M6 15l6-6 6 6" : "M6 9l6 6 6-6" })], 12);

// mode: "select" (লেখা বাছা) | "active" (আগের মার্কে ট্যাপ)
export function MarkBar({ fg, mode, color, onColor, onHighlight, onUnderline, onCopy, onRemove, onCancel, flash }) {
  const [pick, setPick] = useState(false);
  useEffect(() => { if (mode !== "select") setPick(false); }, [mode]);
  const keep = (e) => e.preventDefault(); // বাটনে চাপলে সিলেকশন হারাবে না
  const base = { minHeight: 44, minWidth: 44, display: "flex", alignItems: "center", justifyContent: "center", borderRadius: 12, border: "none", background: "transparent", color: fg, cursor: "pointer", padding: 0 };
  const sep = h("span", { "aria-hidden": "true", style: { width: 1, height: 26, background: "rgba(128,128,128,0.4)", margin: "0 4px" } });
  const wrap = { display: "flex", gap: 2, alignItems: "center", justifyContent: "center" };

  if (mode === "active") {
    return h("div", { style: wrap },
      h("button", { type: "button", onClick: onRemove, "aria-label": "এই মার্ক মুছুন", style: { ...base, color: "#C0392B" } }, IconTrash()),
      sep,
      h("button", { type: "button", onClick: onCancel, "aria-label": "বন্ধ করুন", style: base }, IconClose()));
  }

  return h("div", null,
    flash && h("div", { role: "status", style: { textAlign: "center", fontSize: 12, opacity: 0.8, marginBottom: 2 } }, flash),
    pick && h("div", { style: { display: "flex", gap: 14, justifyContent: "center", padding: "4px 0 8px" } },
      COLORS.map((c) => h("button", {
        key: c, type: "button", onPointerDown: keep, "aria-label": "রং বাছুন", "aria-pressed": c === color,
        onClick: () => { onColor(c); setPick(false); },
        style: { width: 38, height: 38, borderRadius: "50%", background: c, cursor: "pointer", border: c === color ? "3px solid " + fg : "1px solid #888", padding: 0 },
      }))),
    h("div", { style: wrap },
      h("button", { type: "button", onPointerDown: keep, onClick: () => setPick((o) => !o), "aria-label": "রং বাছুন", "aria-expanded": pick, style: { ...base, gap: 2, minWidth: 56 } },
        h("span", { style: { width: 22, height: 22, borderRadius: "50%", background: color, border: "1px solid #888", display: "inline-block" } }),
        IconChev(pick)),
      sep,
      h("button", { type: "button", onPointerDown: keep, onClick: onHighlight, "aria-label": "হাইলাইট", style: base }, IconHl(color)),
      h("button", { type: "button", onPointerDown: keep, onClick: onUnderline, "aria-label": "আন্ডারলাইন", style: base }, IconUl()),
      sep,
      h("button", { type: "button", onPointerDown: keep, onClick: onCopy, "aria-label": "কপি", style: base }, IconCopy())));
}
