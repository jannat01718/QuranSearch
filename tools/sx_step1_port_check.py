import json, re, unicodedata
exp = json.load(open('expected.json', encoding='utf-8'))
data = json.load(open('/home/claude/kt/app/src/main/assets/quran.json', encoding='utf-8'))
kt = open('SxData.kt', encoding='utf-8').read()
def unesc(s): return re.sub(r'\\u([0-9A-Fa-f]{4})', lambda m: chr(int(m.group(1), 16)), s)
def kmap(name):
    body = re.search(r'val %s: Map<Char, Char> = mapOf\((.*?)\n    \)' % name, kt, re.S).group(1)
    return {unesc(a): unesc(b) for a, b in re.findall(r"'((?:[^'\\]|\\u[0-9A-F]{4})+)' to '((?:[^'\\]|\\u[0-9A-F]{4})+)'", body)}
AM, BM, LM = kmap('AM'), kmap('BM'), kmap('LM')
print('maps', len(AM), len(BM), len(LM))
idx = open('/home/claude/kt/app/src/main/java/com/islamic/sangi/logic/QuranIndex.kt', encoding='utf-8').read()
def kt_list(name):
    m = re.search(r'val %s: List<String> = listOf\((.*?)\n    \)' % name, idx, re.S)
    return [unesc(x) for x in re.findall(r'"((?:[^"\\]|\\.)*)"', m.group(1))]
EN, AR, BN = kt_list('EN'), kt_list('AR'), kt_list('BN')
AYAHS = [len(s) for s in data]
JUZ = [(1,1),(2,142),(2,253),(3,93),(4,24),(4,148),(5,82),(6,111),(7,88),(8,41),(9,93),(11,6),(12,53),(15,1),(17,1),(18,75),(21,1),(23,1),(25,21),(27,56),(29,46),(33,31),(36,28),(39,32),(41,47),(46,1),(51,31),(58,1),(67,1),(78,1)]

# ---- mirror of the Kotlin (QuranText + SxText) ----
WS = '[ \\t\\n\\x0b\\f\\r\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]'
SPACE = re.compile(WS); SPACES = re.compile(WS + '+')
def bnQ(t):
    t = unicodedata.normalize('NFC', t)
    t = re.sub('[\u09E6-\u09EF]', lambda m: str(ord(m.group()) - 0x09E6), t)
    t = re.sub('[\u0660-\u0669]', lambda m: str(ord(m.group()) - 0x0660), t)
    t = re.sub('[\u06F0-\u06F9]', lambda m: str(ord(m.group()) - 0x06F0), t)
    return t.lower()
def normLat(t): return re.sub("['\u2019\u02BB\u02BF`\\-\\s]", '', t.lower())  # Kotlin dropForLat uses Java \\s
def normAr(t):
    t = re.sub('[\u064B-\u065F\u0670\u0640\u06D6-\u06ED\uFEFF]', '', t)
    t = re.sub('[\u0671\u0622\u0623\u0625]', '\u0627', t)
    return t.replace('\u0629', '\u0647').replace('\u0649', '\u064A')
def fb0(t):
    t = unicodedata.normalize('NFC', t)
    t = re.sub('[\u200C\u200D]', '', t)
    for a, b in [('\u09A1\u09BC', '\u09B0'), ('\u09A2\u09BC', '\u09A2'), ('\u09AF\u09BC', '\u09AF'), ('\u09BC', '')]: t = t.replace(a, b)
    t = re.sub('[\u0981\u0983]', '', t)
    for a, b in [('\u09C0', '\u09BF'), ('\u09C2', '\u09C1'), ('\u0988', '\u0987'), ('\u098A', '\u0989'), ('\u09A3', '\u09A8')]: t = t.replace(a, b)
    t = re.sub('[\u09B6\u09B7]', '\u09B8', t)
    t = t.replace('\u09CE', '\u09A4').replace('\u09CD\u09AC', '')
    return re.sub('\u09CD(?=' + WS + '|\\Z)', '', t)
def fb(t):
    t = fb0(bnQ(t))
    t = re.sub('[\u0964,;:!?()\\[\\]"\u201C\u201D\u2018\u2019\'\\-\u2013\u2014\u2022\u00B7]', ' ', t)
    return SPACES.sub(' ', t).strip(' ')
def fbn(t): return SPACE.sub('', fb(t))
def skAr(t): return ''.join(AM[c] for c in normAr(t) if c in AM)
def skBn(t): return ''.join(BM[c] for c in unicodedata.normalize('NFC', fb0(t)) if c in BM)
def skLat(t):
    s = t.lower()
    for a, b in [('kh','k'),('sh','s'),('th','t'),('dh','d'),('gh','g'),('ph','b'),('ch','j')]: s = s.replace(a, b)
    s = re.sub('[^a-z]', '', s)
    return ''.join(LM[c] for c in s if c in LM)
def cz(x): return re.sub(r'(.)\1+', r'\1', x)
def qsk(t): return cz(skBn(t) if re.search('[\u0980-\u09FF]', t) else skLat(t))
ARTICLE = re.compile('^(\u0986\u09B2|\u0986\u09A8|\u0986\u09B0|\u0986\u09B8|\u0986\u09A4|\u0986\u09A6|\u0986\u09AF|\u0986\u09B8|al|an|ar|as|at|ad|az|ash|\u0627\u0644)')
def snk():
    out = []
    for i in range(114):
        n, bn0 = EN[i], BN[i]
        k = []
        for x in [fbn(bn0), normLat(n), SPACE.sub('', normAr(AR[i]))]:
            if not x: continue
            k.append(x); y = ARTICLE.sub('', x, count=1)
            if y and y != x: k.append(y)
        sv = []
        for c in [skBn(bn0), skLat(n)]:
            x = cz(c)
            if x:
                sv.append(x)
                if len(x) > 3: sv.append(x[1:])
        out.append((k, sv))
    return out
SNK = snk()
def find(t):
    f, l, a, q = fbn(t), normLat(t), SPACE.sub('', normAr(t)), qsk(t)
    if not f and not l and not a: return []
    r = []
    for i, (k, sk) in enumerate(SNK):
        by = any((f in x) or (l in x) or (a and a in x) for x in k)
        so = len(q) >= 3 and any(x.startswith(q) for x in sk)
        if by or so: r.append(i)
    return r
def resolve(t):
    f, l, a, q = fbn(t), normLat(t), SPACE.sub('', normAr(t)), qsk(t)
    if not f and not l and not a: return -1
    ex, st = [], []
    for i, (k, sk) in enumerate(SNK):
        if any(x == f or x == l or x == a for x in k): ex.append(i)
        elif any((f and x.startswith(f)) or (l and x.startswith(l)) or (a and x.startswith(a)) for x in k): st.append(i)
    if len(ex) == 1: return ex[0]
    if not ex and len(st) == 1: return st[0]
    if not ex and not st and len(q) >= 2:
        sx = [i for i, (k, sk) in enumerate(SNK) if q in sk]
        if len(sx) == 1: return sx[0]
    return -1
def esc(x): return x.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;').replace('"', '&quot;')
def splitkeep(raw):
    out, cur = [], 0
    for m in SPACES.finditer(raw):
        out.append(raw[cur:m.start()]); out.append(m.group()); cur = m.end()
    out.append(raw[cur:]); return out
def hl(raw, toks):
    w = splitkeep(raw); first = -1; marked = [False] * len(w)
    for k, x in enumerate(w):
        if SPACES.sub('', x) == '': continue
        f = fb(x); hit = any(t and t in f for t in toks)
        if hit and first < 0: first = k
        marked[k] = hit
    if first < 0: first = 0
    a, b = max(0, first - 16), min(len(w), first + 44)
    s = ''.join('<mark>' + esc(w[i]) + '</mark>' if marked[i] else esc(w[i]) for i in range(a, b))
    return ('… ' if a > 0 else '') + s + (' …' if b < len(w) else '')
def juz_surahs(j):
    a = JUZ[j][0]
    e = (JUZ[j+1][0] - 1 if JUZ[j+1][1] == 1 else JUZ[j+1][0]) if j < 29 else 114
    return [i - 1 for i in range(a, e + 1)]
off = [0]
for n in AYAHS: off.append(off[-1] + n)
def rng(s, a1, a2):
    last = min(a2 if a2 else a1, AYAHS[s-1])   # Kotlin: a2 ?: a1 ; HTML: a2 || a1 (0 -> a1)
    r = []; x = a1
    while x <= last and len(r) < 60: r.append(off[s-1] + x - 1); x += 1
    return r

bad = {}
def cmp(name, got, want):
    n = sum(1 for g, w in zip(got, want) if g != w)
    if n: bad[name] = n; i = next(i for i, (g, w) in enumerate(zip(got, want)) if g != w); print('MISMATCH', name, i, repr(exp['texts'][i]) if name in ('fb','fbn','skAr','skBn','skLat','qsk','cz','find','resolve') else '', repr(got[i])[:120], repr(want[i])[:120])
    return n
T = exp['texts']
cmp('fb', [fb(x) for x in T], exp['fb']); cmp('fbn', [fbn(x) for x in T], exp['fbn'])
cmp('skAr', [skAr(x) for x in T], exp['skAr']); cmp('skBn', [skBn(x) for x in T], exp['skBn']); cmp('skLat', [skLat(x) for x in T], exp['skLat'])
cmp('qsk', [qsk(x) for x in T], exp['qsk']); cmp('cz', [cz(skLat(x)) for x in T], exp['cz'])
cmp('find', [find(x) for x in T], exp['find']); cmp('resolve', [resolve(x) for x in T], exp['resolve'])
flat = [a for s in data for a in s]
cmp('idx.ar', [re.sub(WS + '+', ' ', normAr(a[0])) for a in flat], exp['ar'])
cmp('idx.bf', [fb(a[1]) for a in flat], exp['bf'])
cmp('idx.sk', [skAr(a[0]) for a in flat], exp['sk'])
cmp('snk', [{'k': k, 'sk': sk} for k, sk in SNK], exp['snk'])
cmp('juz', [juz_surahs(j) for j in range(30)], exp['juz'])
cmp('range', [rng(c['a'][0], c['a'][1], c['a'][2]) for c in exp['range']], [c['r'] for c in exp['range']])
cmp('hl', [hl(c['raw'], c['toks']) for c in exp['hl_cases']], exp['hl'])
print('n texts', len(T), '| ayahs', len(flat), '| hl cases', len(exp['hl_cases']))
print('find non-empty', sum(1 for x in exp['find'] if x), '| resolve hits', sum(1 for x in exp['resolve'] if x >= 0), '| hl with marks', sum(1 for x in exp['hl'] if '<mark>' in x), '| hl cut', sum(1 for x in exp['hl'] if x.startswith('… ') or x.endswith(' …')))
print('RESULT', 'ALL MATCH' if not bad else bad)
