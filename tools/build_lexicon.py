#!/usr/bin/env python3
"""McBopomofo data.txt  ->  assets/lexicon.bin (BFS trie, big endian)

  int magic, nodeCount, wordCount, charCount
  short code[node], childCount[node], wordCount[node]
  byte  len[word]; short score[word]   (log10 * 1000)
  char  text[charCount]
"""
import struct, sys
INI = "ㄅㄆㄇㄈㄉㄊㄋㄌㄍㄎㄏㄐㄑㄒㄓㄔㄕㄖㄗㄘㄙ"; MED = "ㄧㄨㄩ"
FIN = "ㄚㄛㄜㄝㄞㄟㄠㄡㄢㄣㄤㄥㄦ"; TON = "ˉˊˇˋ˙"
def enc(s):
    i = m = f = 0; t = 1; last = 0
    for c in s:
        for slot, tab in enumerate((INI, MED, FIN, TON), 1):
            if c in tab: break
        else: return None
        if slot <= last: return None
        last = slot; v = tab.index(c) + 1
        if slot == 1: i = v
        elif slot == 2: m = v
        elif slot == 3: f = v
        else: t = v
    return ((i * 4 + m) * 14 + f) * 6 + t
# 原始詞頻偏新聞語料，把日常聊天用語往前拉一點
CHAT = set("你好 謝謝 沒關係 不好意思 對不起 早安 晚安 好的 可以 沒問題 等一下 知道 我們 他們 你們 "
           "什麼 怎麼 為什麼 哈哈 哈哈哈 再見 掰掰 辛苦了 真的 不會 不行 不知道 沒有 喜歡 吃飯 "
           "在哪裡 到了 收到 了解 今天 明天 昨天 現在 晚點 台灣 加油 恭喜 生日快樂 新年快樂".split())
root = [{}, []]; skipped = 0
for line in open(sys.argv[1], encoding="utf-8"):
    if line[0] in "#_": continue
    r, w, sc = line.split()
    codes = [enc(s) for s in r.split("-")]
    if None in codes or "MACRO" in w: skipped += 1; continue
    n = root
    for c in codes: n = n[0].setdefault(c, [{}, []])
    n[1].append((w, float(sc) + (1.0 if w in CHAT else 0)))
q = [(0, root)]; k = 0
while k < len(q):
    for c, ch in sorted(q[k][1][0].items()): q.append((c, ch))
    k += 1
words = []; codes = []; cc = []; wc = []
for c, n in q:
    seen = {}
    for w, s in n[1]: seen[w] = max(s, seen.get(w, -99))
    ws = sorted(seen.items(), key=lambda x: -x[1])
    codes.append(c); cc.append(len(n[0])); wc.append(len(ws)); words += ws
txt = [w.encode("utf-16-be") for w, _ in words]
blob = b"".join(txt)
with open(sys.argv[2], "wb") as o:
    o.write(struct.pack(">4i", 0x43415431, len(q), len(words), len(blob) // 2))
    for a in (codes, cc, wc): o.write(struct.pack(">%dh" % len(a), *a))
    o.write(bytes(len(t) // 2 for t in txt))
    o.write(struct.pack(">%dh" % len(words), *[max(-32000, round(s * 1000)) for _, s in words]))
    o.write(blob)
print("nodes", len(q), "words", len(words), "skipped", skipped)
