import sys, re, json, base64, gzip, os
H, out, idx = sys.argv[1], sys.argv[2], sys.argv[3]
line = next(l for l in open(H, encoding='utf-8') if l.startswith('window.TAFSIR_GZ='))
obj, _ = json.JSONDecoder().raw_decode(line[len('window.TAFSIR_GZ='):])
src = open(idx, encoding='utf-8').read()
ay = [int(x) for x in re.findall(r'\d+', re.search(r'val AYAHS: IntArray = intArrayOf\((.*?)\)', src, re.S).group(1))]
assert len(ay) == 114 and sorted(map(int, obj)) == list(range(1, 115))
os.makedirs(out, exist_ok=True)
tot = empty = nl = runs = 0; size = raw = 0; tags = 0
for s in range(1, 115):
    b = base64.b64decode(obj[str(s)]); t = gzip.decompress(b); a = json.loads(t)
    assert len(a) == ay[s-1] and all(isinstance(x, str) for x in a), (s, len(a), ay[s-1])
    tot += len(a); empty += sum(not x.strip() for x in a); nl += sum('\n' in x for x in a)
    runs += sum(bool(re.search(r'  |\t|\r', x)) for x in a); size += len(b); raw += len(t); tags += sum(bool(re.search(r'<[a-z/]', x)) for x in a)
    open(f'{out}/{s}.bin', 'wb').write(b)
print('ayahs', tot, 'empty', empty, 'with newline', nl, 'multi-space', runs, 'html tags', tags, 'gz bytes', size, 'raw', raw)
longest = max(len(x) for s in range(1,115) for x in json.loads(gzip.decompress(open(f'{out}/{s}.bin','rb').read())))
print('longest', longest)
