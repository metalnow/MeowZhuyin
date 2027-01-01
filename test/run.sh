#!/bin/bash
# 在電腦上跑引擎測試與鍵盤模擬（需要 JDK、ffmpeg、Noto Sans CJK）
set -e
cd "$(dirname "$0")/.."; J=app/src/main/java/tw/meow/zhuyin; O=/tmp/meowtest; rm -rf $O; mkdir -p $O/cls
javac -nowarn -encoding UTF-8 -d $O/cls $J/{Zhuyin,Lexicon,UserDict,Composer,Theme,Cat,Key,KeyboardView,ImeCore,SoundPack,English}.java $(find test -name '*.java')
java -Dstdout.encoding=UTF-8 -cp $O/cls tw.meow.zhuyin.EngineTest app/src/main/assets/lexicon.bin | grep -v '^ok' || true
java -Dstdout.encoding=UTF-8 -cp $O/cls tw.meow.zhuyin.Sim app/src/main/assets/lexicon.bin $O
