// Runs the HTML topic module in node (stubs for the browser parts) and prints a plain-text summary for a few queries,
// so the Kotlin SxTopics output can be compared by eye. Usage: node tools/topics_expected.js qibla_master_prototype3.html "সুদ" "নামাজ"
const fs = require("fs");
const [,, html, ...qs] = process.argv;
const L = fs.readFileSync(html, "utf8").split("\n");
const find = (re, from = 0) => { for (let i = from; i < L.length; i++) if (re.test(L[i])) return i; return -1; };
const a0 = find(/^window\.AHKAM = \[/), p0 = find(/^window\.PURPOSE=/), f0 = find(/^window\.FINE=/);
let a1 = -1; for (let i = a0 + 1; i < p0; i++) if (/^\];?\s*$/.test(L[i])) a1 = i;
const m0 = find(/^\(function \(\) \{\s*$/, a1), mod0 = find(/^\(function \(\) \{\s*$/, find(/MODULE topic-search/));
const end = find(/window\.TOPICSX = \{ html: html \};/);
const window = { requestIdleCallback: null };
const dig = "০১২৩৪৫৬৭৮৯";
const code = [
  L.slice(a0, a1 + 1).join("\n"), L[p0], L[f0],
  "(window.AHKAM||[]).forEach(function(t){t.items=t.v.map(function(e){var m=e.match(/^(\\d+):(\\d+)(?:-(\\d+))?\\|(.*)$/),s=+m[1],a=+m[2],b=m[3]?+m[3]:a;return{s:s,a:a,b:b,note:m[4]};});});",
  L.slice(mod0, end + 1).join("\n") + "\n})();",
].join("\n");
const q = JSON.parse(fs.readFileSync("app/src/main/assets/quran.json", "utf8"));
const names = fs.readFileSync("app/src/main/java/com/islamic/sangi/logic/QuranIndex.kt", "utf8");
const fn = new Function("window", "document", "setTimeout", "SURAH_EN", "sbn", "bnD", "esc", "CHEV", code);
const SURAH_EN = Array.from({ length: 114 }, (_, i) => "S" + (i + 1));
window.QURAN_DATA = q;
fn(window, { getElementById: () => null }, () => {}, SURAH_EN, (x) => x, (n) => String(n).replace(/\d/g, (d) => dig[d]), (x) => x, "");
for (const x of qs) {
  const h = window.TOPICSX.html(x);
  console.log("== " + x);
  console.log(h.replace(/<button[^>]*data-tsug="([^"]*)"[^>]*>[^<]*<\/button>/g, "[$1]").replace(/<div class="item[^>]*data-s="(\d+)" data-a="(\d+)"[^>]*>.*?<\/div><span class="arrow">.*?<\/span><\/div>/g, "  ayah $1:$2\n").replace(/<[^>]+>/g, " ").replace(/ +/g, " "));
}
