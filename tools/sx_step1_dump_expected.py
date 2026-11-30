import json, re, sys
from playwright.sync_api import sync_playwright
data = json.load(open('/home/claude/kt/app/src/main/assets/quran.json', encoding='utf-8'))
idx = open('/home/claude/kt/app/src/main/java/com/islamic/sangi/logic/QuranIndex.kt', encoding='utf-8').read()
def kt_list(name):
    m = re.search(r'val %s: List<String> = listOf\((.*?)\n    \)' % name, idx, re.S)
    return re.findall(r'"((?:[^"\\]|\\.)*)"', m.group(1))
EN, AR, BN = kt_list('EN'), kt_list('AR'), kt_list('BN')
assert len(EN) == len(AR) == len(BN) == 114

# query corpus
qs = set()
for i in range(114):
    for nm in (EN[i], AR[i], BN[i]):
        qs.add(nm); qs.add(nm.lower()); qs.add(nm.replace(' ', '').replace('-', ''))
        for k in range(1, min(len(nm), 7) + 1): qs.add(nm[:k]); qs.add(nm[k:] if k < len(nm) else nm)
extra = ['baqara', 'bakara', 'baqarah', 'yasin', 'ya sin', 'yaseen', 'rahman', 'ar rahman', 'ar-rahman', 'ikhlas', 'ইখলাস', 'ফাতিহা', 'ফাতেহা',
 'বাকারা', 'বাকারাহ', 'ইয়াসিন', 'ইয়াছিন', 'ইউসুফ', 'ইউসূফ', 'মরিয়ম', 'মারইয়াম', 'আল মুলক', 'মুলক', 'কাহফ', 'কাহাফ', 'নূর', 'নুর', 'নিসা', 'নিছা',
 'আন নাস', 'নাস', 'ফালাক', 'কাফিরুন', 'কাউসার', 'কওসার', 'সাজদা', 'সিজদাহ', 'al', 'an', 'ال', 'الر', 'سورة', 'surah', 'সূরা', '১', '2', 'x', "'", '-', ' ', '', 'ড়', 'ঢ়', 'য়', 'ং', 'ঁ',
 'আল', 'আন নূর', 'an nur', 'an-nur', "ma'idah", 'maidah', 'maida', 'imran', 'ali imran', 'আলে ইমরান', 'ইমরান', 'tawba', 'taubah', 'তাওবা', 'তওবা', 'আনআম', 'আনফাল',
 'কাফ', 'qaf', 'ছোয়াদ', 'সাদ', 'sad', 'ya-sin', 'tā hā', 'taha', 'ত্ব-হা', 'তোয়াহা', 'ক্বাফ', 'ক্বদর', 'কদর', 'qadr', 'fil', 'ফীল', 'ফিল', 'ماعون', 'الإخلاص', 'اخلاص', 'الاخلاص', 'يس', 'ياسين', 'كهف', 'الكهف', 'رحمن', 'الرحمن',
 'ইউনুস', 'ইব্রাহীম', 'ইবরাহীম', 'ibrahim', 'ibraheem', 'hud', 'হুদ', 'হূদ', 'নূহ', 'nuh', 'luqman', 'লোকমান', 'লুকমান', 'ফুসসিলাত', 'ফুস্সিলাত', 'sajdah', 'আসসাজদাহ', 'মুহাম্মদ', 'muhammad', 'ফাতহ', 'fath', 'ফাত্হ']
qs.update(extra)
# whitespace / zwj / nukta variants
qs.update(['আল\u200cবাকারা', 'বাকা\u09b0\u09bcা', 'ইয়া\u09af\u09bcা', 'আয়াত', 'আ\u09af\u09bc', 'ইয়াসীন', 'ইয়াসিন ', ' ইয়াসিন', 'ইয়াসিন\u00a0', 'Al\u00a0Baqarah', 'AL-BAQARAH', "Al-Ma\u2019idah", 'আন\u2011নূর', 'ফা\u09cd', 'কা\u09cd ফ', 'ক্ব', 'ড়ঢ়য়'])
qs = sorted(qs)

# word corpus for text-key functions: Quran words (Arabic + Bengali)
import random
random.seed(7)
words = set()
flat = [a for s in data for a in s]
for a in random.sample(flat, 400):
    for w in a[0].split()[:6]: words.add(w)
    for w in a[1].split()[:8]: words.add(w)
words = sorted(words)
texts = qs + words + [a[0] for a in random.sample(flat, 150)] + [a[1] for a in random.sample(flat, 150)]

with sync_playwright() as p:
    b = p.chromium.launch(); pg = b.new_page()
    errs = []
    pg.on('pageerror', lambda e: errs.append(str(e)))
    pg.goto('file:///home/claude/work/patched.html'); pg.wait_for_function('window.SX && window.SX.__t && window.QURAN_DATA', timeout=60000)
    res = pg.evaluate('''(texts) => {
      const t = SX.__t, o = {};
      o.sbn = SURAH_EN.map(x => sbn(x));
      const B = t.build();
      o.ar = B.ar; o.bf = B.bf; o.sk = B.sk; o.n = B.n;
      o.snk = t.snk().map(k => ({k: Array.from(k), sk: k.sk}));
      o.fb = texts.map(x => t.fb(x)); o.fbn = texts.map(x => t.fbn(x));
      o.skAr = texts.map(x => t.skAr(x)); o.skBn = texts.map(x => t.skBn(x)); o.skLat = texts.map(x => t.skLat(x));
      o.qsk = texts.map(x => t.qsk(x)); o.cz = texts.map(x => t.cz(t.skLat(x)));
      o.find = texts.map(x => t.findSurahs(x)); o.resolve = texts.map(x => t.resolve(x));
      o.juz = Array.from({length: 30}, (_, j) => t.juzSurahs(j));
      o.range = [[1,1,7],[2,255,null],[2,280,300],[2,1,100],[114,1,6],[36,5,5],[3,1,0],[9,127,200]].map(a => ({a, r: t.rangeList(a[0], a[1], a[2])}));
      return o;
    }''', texts)
    # hl corpus: ayah + tokens
    hl_cases = []
    for si in (0, 1, 2, 11, 35, 54, 112):
        for ai in (0, 3, 40):
            if ai < len(data[si]):
                bn = data[si][ai][1]
                ws = [w for w in bn.split() if w][:6]
                hl_cases.append({'raw': bn, 'toks': [ws[1] if len(ws) > 1 else ''][:1]})
                hl_cases.append({'raw': bn, 'toks': [ws[-1], 'zz']})
                hl_cases.append({'raw': bn, 'toks': ['']})
    hl_cases += [{'raw': '  a b  ', 'toks': ['a']}, {'raw': '', 'toks': ['a']}, {'raw': 'x\u00a0y\u3000z', 'toks': ['y']}]
    hlr = pg.evaluate('''(cs) => cs.map(c => { const t = SX.__t; const h = t.hl(c.raw, c.toks); return h; })''', hl_cases)
    res['hl'] = hlr; res['hl_cases'] = hl_cases; res['texts'] = texts; res['errs'] = errs
    b.close()
json.dump(res, open('expected.json', 'w', encoding='utf-8'), ensure_ascii=False)
print('dumped', len(texts), 'texts; sbn null:', sum(1 for x in res['sbn'] if x is None), '; BN equal sbn:', all(res['sbn'][i] == BN[i] for i in range(114)), '; errs', errs[:2])
