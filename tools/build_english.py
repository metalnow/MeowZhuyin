#!/usr/bin/env python3
"""SymSpell 詞頻表  ->  assets/english.bin (big endian)

用法：build_english.py frequency_dictionary_en_82_765.txt frequency_bigramdictionary_en_243_342.txt english.bin
兩個輸入檔都在 PyPI 的 symspellpy 套件裡。

  int   magic, wordCount, blobBytes, followCount
  byte  len[word]; short score[word]  (log10 * 1000)
  byte  follows[word]                 (每個詞的後續詞數)
  byte  blob[blobBytes]               (ASCII，依「小寫、去撇號」排序)
  int   follow[followCount]           (後續詞的編號，依詞頻排序)
"""
import math, re, struct, sys
MIN, FOLLOW = 20000, 8
COMMON = "don't I'm it's can't that's you're didn't I'll I've doesn't isn't we're let's won't there's what's".split()
OTHER = ("he's she's they're wasn't wouldn't couldn't shouldn't haven't hasn't hadn't aren't weren't ain't you'll we'll they'll "
         "he'll she'll it'll I'd you'd he'd she'd we'd they'd you've we've they've who's where's how's here's o'clock").split()
PROPER = ("Monday Tuesday Wednesday Thursday Friday Saturday Sunday January February April June July August September October "
          "November December Taiwan Taipei China Japan Korea Singapore America Europe Asia Africa Australia Canada England France "
          "Germany Italy Spain India London Paris Tokyo English Chinese Japanese Korean American British French German Spanish "
          "Christmas Google YouTube Facebook Instagram Android iPhone iPad Netflix Microsoft Apple").split()
CHAT = {"lol": 2e7, "omg": 2e7, "btw": 2e7, "haha": 2e7, "thx": 1e7, "ok": 3e8, "wifi": 2e7, "emoji": 5e6, "selfie": 5e6, "app": 1e8,
        "apps": 5e7, "hashtag": 3e6, "livestream": 1e6, "smartphone": 1e7, "covid": 5e6}
# 不主動建議的字眼；使用者自己打不受影響
BLOCK = re.compile(r"^(mother)?fuck|^cunt|^nigg(er|a)|^fag(got)?s?$|cocksuck|^(bull)?shit|^bitch|^whor(e|es|ing)$|^sluts?$|^porn|^cum(s|shots?)?$|^(tits|titties|dildos?|blowjobs?|pussy|pussies|cocks?)$")
key = lambda w: w.lower().replace("'", "")
words = {}
for line in open(sys.argv[1], encoding="utf-8-sig"):
    w, n = line.split(); n = int(n)
    if re.fullmatch("[a-z]+", w) and n >= MIN and (len(w) > 1 or w in "ai") and not BLOCK.search(w): words[w] = n
for w, n in CHAT.items(): words[w] = max(n, words.get(w, 0))
for w in COMMON: words[w] = 2e8
for w in OTHER: words[w] = 3e7
for w in PROPER + ["I"]:
    n = words.pop(w.lower(), 5e6)
    words[w] = n * (0.3 if w == "Apple" else 1)
words["apple"] = words.pop("Apple")
order = sorted(words, key=lambda w: (key(w), w)); idx = {w: i for i, w in enumerate(order)}
low = {w.lower(): i for w, i in idx.items()}
pairs = {}
for line in open(sys.argv[2], encoding="utf-8-sig"):
    a, b, n = line.split()
    if a in low and b in low: pairs.setdefault(low[a], []).append((-int(n), low[b]))
fol = [[b for _, b in sorted(pairs.get(i, []))[:FOLLOW]] for i in range(len(order))]
blob = "".join(order).encode("ascii"); flat = [b for f in fol for b in f]
with open(sys.argv[3], "wb") as o:
    o.write(struct.pack(">4i", 0x43415445, len(order), len(blob), len(flat)))
    o.write(bytes(len(w) for w in order))
    o.write(struct.pack(">%dh" % len(order), *[round(math.log10(words[w]) * 1000) for w in order]))
    o.write(bytes(len(f) for f in fol)); o.write(blob)
    o.write(struct.pack(">%di" % len(flat), *flat))
print("words", len(order), "follows", len(flat))
