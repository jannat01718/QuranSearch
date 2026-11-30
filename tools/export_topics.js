// Step 10c-1: exports AHKAM, PURPOSE, FINE (+ AL, MAP, QALIAS of the topic module) from the HTML into assets/topics.json.
// Usage: node tools/export_topics.js qibla_master_prototype3.html app/src/main/assets/topics.json
const fs = require("fs");
const [,, html, out] = process.argv;
const L = fs.readFileSync(html, "utf8").split("\n");
const find = (re, from = 0) => { for (let i = from; i < L.length; i++) if (re.test(L[i])) return i; return -1; };
const window = {};
const a0 = find(/^window\.AHKAM = \[/);
const p0 = find(/^window\.PURPOSE=/);
const f0 = find(/^window\.FINE=/);
// AHKAM ends at the line before the comment block that starts the PURPOSE data section
let a1 = find(/^\/\* =+\s*$/, a0 + 1); // first big comment after AHKAM start
let cand = [];
for (let i = a0 + 1; i < p0; i++) if (/^\];?\s*$/.test(L[i])) cand.push(i);
a1 = cand[cand.length - 1];
new Function("window", L.slice(a0, a1 + 1).join("\n"))(window);
new Function("window", L[p0])(window);
new Function("window", L[f0])(window);
const t0 = find(/^\s*var AL = \{/);
const t1 = find(/^\s*\};\s*$/, t0);
const m0 = find(/^\s*var MAP = /, t1);
const q0 = find(/^\s*var QALIAS = /, m0);
const grab = (lines, name) => new Function(lines.join("\n").replace(/^\s*var /, "var ") + "; return " + name + ";")();
const AL = grab(L.slice(t0, t1 + 1), "AL");
const MAP = grab([L[m0]], "MAP");
const QALIAS = grab([L[q0]], "QALIAS");
const lit = (re, name) => { const m = re.exec(L.join("\n")); if (!m) throw new Error("missing " + name); return JSON.parse(m[1]); };
const STOP = lit(/var STOP = ("(?:[^"\\]|\\.)*")/, "STOP");
const SUF = lit(/var SUF = (\[[^\]]*\])/, "SUF");
const GEN = lit(/var TOP = null, GEN = (\[[^\]]*\])/, "GEN");
const o = { stop: STOP, suf: SUF, gen: GEN, ahkam: window.AHKAM, purpose: window.PURPOSE, fine: window.FINE, al: AL, map: MAP, qalias: QALIAS };
fs.writeFileSync(out, JSON.stringify(o));
console.log("ahkam", o.ahkam.length, "purpose.n", o.purpose.n.length, "purpose.d", o.purpose.d.length,
  "fine.n", o.fine.n.length, "fine.d", Object.keys(o.fine.d).length, "al", Object.keys(AL).length, "map", Object.keys(MAP).length, "qalias", Object.keys(QALIAS).length);
console.log("ahkam[0] keys", Object.keys(o.ahkam[0]), "item0", JSON.stringify(o.ahkam[0].items && o.ahkam[0].items[0]));
console.log("fine keys", Object.keys(o.fine), "al sample", JSON.stringify(Object.entries(o.fine.al || {})[0]));
