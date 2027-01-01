# 喵注音

貓會伸手幫你按鍵的 Android 注音輸入法。Android 8.0 以上，沒有網路權限，沒有第三方函式庫。

## 安裝

1. 安裝 `release/` 裡的 `MeowZhuyin-版號.apk`（需允許安裝未知來源的 App）。
2. 打開「喵注音」，依序按 1（啟用）和 2（切換）。

## 打字

| 操作 | 結果 |
|---|---|
| `ㄋㄧˇㄏㄠˇ`、`ㄋㄧㄏㄠ`、`ㄋㄏ` | 都能出「你好」，聲調與韻母可省略 |
| 空格 | 一聲；已有聲調時送出第一個候選 |
| 確認 | 送出目前整句 |
| 點候選字 | 可逐段選字，選過的組合會記住 |
| 空格左右滑 | 移動游標 |
| 長按「中/英」 | 切換其他輸入法 |
| 長按刪除 | 連續刪除 |

## 英文選字

切到英文鍵盤打字時，上方會列出建議；點一下就換成那個字並補上空格。

- 補完：`tomor` → tomorrow；大小寫會跟著你打的字。
- 錯字與撇號：`teh` → the、`dont` → don't。只提供建議，不會自動改字。
- 下一個詞：打完一個字加空格後出現（跟著「送出後顯示聯想詞」的設定）。
- 密碼、網址、電子郵件等欄位不顯示。可在 App 的「選字」區塊關閉。

## 音效

在「喵注音」App 的「鍵盤」區塊打開「按鍵音效」（預設關閉），就能選種類和音量（小、中、大），選了會立刻試聽。

| 種類 | 一般按鍵 | 空格 | 刪除 | 確認 |
|---|---|---|---|---|
| 標準 | 系統按鍵聲 | 同左 | 同左 | 同左 |
| 肉球＋喵叫 | 肉球，每 15～25 字插一聲喵 | 大肉球 | 低音肉球 | 長喵 |
| 肉球 | 肉球 | 大肉球 | 低音肉球 | 大肉球 |
| 喵叫 | 短喵 | 顫音喵 | 低音肉球 | 長喵 |

音檔在 `app/src/main/res/raw/`。

## 編譯

- Android Studio：直接開啟此資料夾。
- 命令列（Debian/Ubuntu，不需 Gradle）：`./build.sh`，產生 `MeowZhuyin-版號.apk`
- 測試與動畫預覽（在電腦上跑，不需手機）：`test/run.sh`

`debug.keystore` 是公開的測試金鑰，只供自己安裝；要上架請換成自己的金鑰。

## 程式結構

| 檔案 | 內容 |
|---|---|
| `Cat.java` | 貓的動作、表情與繪製 |
| `KeyboardView.java`、`Key.java` | 版面、觸控、繪製 |
| `Composer.java`、`Lexicon.java`、`UserDict.java` | 整句轉換、詞庫、選字學習 |
| `KeySound.java`、`SoundPack.java` | 按鍵音效的播放與選音 |
| `English.java` | 英文補完、錯字建議與下一個詞 |
| `ImeCore.java` | 按鍵事件到文字 |
| `MeowService.java` | 與 Android 系統的介面 |
| `tools/build_lexicon.py` | 由 McBopomofo 的 `data.txt` 產生詞庫 |
| `tools/build_english.py` | 由 SymSpell 的詞頻表產生英文詞庫 |

## 詞庫授權

詞庫來自 [McBopomofo 小麥注音](https://github.com/openvanilla/McBopomofo)，MIT License，全文在 `app/src/main/assets/LICENSE-McBopomofo.txt`。

英文詞庫來自 [SymSpell](https://github.com/wolfgarbe/SymSpell)（經由 [symspellpy](https://github.com/mammothb/symspellpy)），MIT License，全文在 `app/src/main/assets/LICENSE-SymSpell.txt`。
