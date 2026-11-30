"""Adds the English translation and tafsir to the app assets (never hand-edit the outputs: rerun this).

usage: python3 tools/import_english.py <en.sahih.txt (Tanzil)> <abridged-explanation-of-the-quran.json> <app/src/main/assets>
  quran.json:            [arabic, bengali] -> [arabic, bengali, english]
  tafsir_en/<surah>.bin: gzip of a JSON array, one string per ayah (same format as tafsir/<surah>.bin).
A tafsir passage that covers several ayahs is repeated under each of them.
"""
import sys, re, json, gzip, os

src_tr, src_tf, assets = sys.argv[1:4]
with open(f'{assets}/quran.json', encoding='utf-8') as f:
    quran = json.load(f)
keys = [(s, a) for s, rows in enumerate(quran, 1) for a in range(1, len(rows) + 1)]
assert len(quran) == 114 and len(keys) == 6236

tr = {}
with open(src_tr, encoding='utf-8-sig') as f:
    for line in f:
        p = line.rstrip('\r\n').split('|', 2)
        if len(p) == 3 and p[0].isdigit():
            k = (int(p[0]), int(p[1]))
            assert k not in tr and p[2].strip(), k
            tr[k] = p[2]
assert set(tr) == set(keys)

with open(src_tf, encoding='utf-8') as f:
    tf = json.load(f)
assert set(tf) == {f'{s}:{a}' for s, a in keys}

def tafsir(k):
    v = tf[k]
    if isinstance(v, str):  # points to the first ayah of its group
        assert k in tf[v]['ayah_keys'], k
        v = tf[v]
    t = re.sub(r'</?p>', '\n', v['text'])
    t = '\n'.join(x for x in (re.sub(r'[ \t]+', ' ', l).strip() for l in t.split('\n')) if x)
    assert t and not re.search(r'<[a-z/]', t), k
    return t

for s, a in keys:
    row = quran[s - 1][a - 1]
    quran[s - 1][a - 1] = row[:2] + [tr[s, a]]
with open(f'{assets}/quran.json', 'w', encoding='utf-8', newline='') as f:
    json.dump(quran, f, ensure_ascii=False, separators=(',', ':'))

os.makedirs(f'{assets}/tafsir_en', exist_ok=True)
for s, rows in enumerate(quran, 1):
    a = [tafsir(f'{s}:{n}') for n in range(1, len(rows) + 1)]
    raw = json.dumps(a, ensure_ascii=False, separators=(',', ':')).encode()
    with open(f'{assets}/tafsir_en/{s}.bin', 'wb') as f:
        f.write(gzip.compress(raw, 9, mtime=0))
print('ok: 6236 translations, 114 tafsir files')
