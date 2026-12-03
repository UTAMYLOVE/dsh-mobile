# 霧城 (Fog City) merge — work order

Read `ARCHITECTURE.md` and `SPEC.md` first; every rule there still holds (public repo: no personal data; UI strings in
Traditional Chinese without Latin letters; numbers computed by code; `:core` pure Kotlin; tests with invented data only;
Gradle `--no-daemon`). This file adds one feature, **the city**, plus a few look changes. Work in small commits on branch
`wucheng-merge`. Keep CI green after every commit.

## Why

The owner's bookkeeping game 霧城 and 小雨娛樂 become one app. The city does **not** grow one building per expense (the owner
found that boring). The city mirrors how well he is doing as a trainee, and his real savings let it expand:

```
weekly result → prosperity → daily tax (coins) → decorate home / city
savings progress → land plots unlocked → the city grows
```

Rules are never loosened by the city: it is a reward, never a way to buy off a violation or skip an item.

## 1. Look (do this first, small and safe)

Assets are already in the repo:

| file | use |
|---|---|
| `android/app/src/main/res/drawable-nodpi/xiaokui_portrait.png` | 小葵's new face (round, transparent outside the circle) |
| `android/app/src/main/res/drawable-nodpi/xiaokui_full.jpg` | 小葵 full body (city page, level-up ceremony) |
| `android/app/src/main/res/drawable-nodpi/city_day.jpg` | city 06:00–16:59 |
| `android/app/src/main/res/drawable-nodpi/city_dusk.jpg` | city 17:00–18:59 and 05:00–05:59 |
| `android/app/src/main/res/drawable-nodpi/city_night.jpg` | city 19:00–04:59 |
| `android/app/src/main/res/drawable-nodpi/launcher_art.png` | new launcher art (miniature city at night) |

1. `XiaokuiAvatar` (ui/theme/Avatar.kt): draw `xiaokui_portrait` clipped to a circle inside the existing sticker frame
   (outline + hard offset shadow stay). Keep `drawXiaokui()` for places that need a pure vector (notification icon etc.).
2. Launcher icon: adaptive icon foreground = `launcher_art` scaled to fill the 108dp canvas (art inside the 72dp safe zone
   is fine to crop a little), background a solid night colour `#232046`. Keep the monochrome layer (simple city outline).
   The app name stays 「小雨娛樂」.
3. Style stays 「小卡手帳」 everywhere (cream dotted paper, plum outlines, hard shadow, lavender/pink/mint stickers). A night
   palette is only used on the home screen between 19:00 and 05:59: paper `#1F1830`, dots `#3A2F52`, text `#F6F0FF`,
   stickers keep their pastel fills with plum text, shadow `#0E0A18`. Add it as tokens in `Tokens.kt`, switched by the
   injected `Clock`, never the system clock.

## 2. Home: the city window

Between the header and the sticker row add one card: **霧城窗**.

- Rounded 22dp, 3dp plum outline, 4dp hard shadow, height ≈ 200dp, image = the city picture for the current local time
  (crop centre, `ContentScale.Crop`).
- Top-left pill: 「霧城 · 白天 / 傍晚 / 深夜」. Bottom-right white tag: 「繁榮度」 + percent from `CityState`.
- Tap → city page. Folds away with the stickers (same toggle). `testTag("cityWindow")`.
- The conversation still scrolls under it; on small screens the window shrinks to 140dp before anything else is hidden.

## 3. `:core` package `city`

All pure, recomputed from entries like everything else.

```kotlin
data class CityState(
    val prosperity: Int,        // 0..100
    val coins: Int,             // spendable tax
    val plots: Int,             // land plots owned
    val nextPlotAt: Int?,       // savings amount needed for the next plot, null when not set up
    val home: List<DecorItem>,  // what he placed in his home
    val festival: Festival?,    // today's festival, if any
)
```

- **Prosperity**: starts at 50. At each weekly judgement (`stage` week pass check) set it from the week's completion:
  `prosperity = clamp(round(completionPct), 0, 100)`, then minus 10 per violation that week, then plus 10 if the week passed.
  Before the first judgement it stays 50.
- **Tax**: once per logical day, at rollover, add `prosperity / 10` coins (integer). Written as a `CITY_TAX` entry so it is
  idempotent (one per day; rollover can run many times).
- **Plots**: plot *n* (n ≥ 2) unlocks when total savings ≥ `rules.city.plotStep * (n - 1)`. Savings = sum of the money entries
  the money feature already marks as savings. `plotStep` is a new `CityRule` field, blank (0) by default → plots feature
  "not set up" (one plot only, 小葵 may tell him to fill it in 設定).
- **Decor**: a fixed catalogue in code (`DecorCatalog`): 20 items, each `id`, `name` (Traditional Chinese), `price` coins,
  `kind` (家具, 窗簾, 燈, 植物, 城市). Buying writes a `CITY_BUY` entry; refuse when coins are short (code, not the model).
- **Festival**: on the day a stage passes or a level rises, `Festival(kind = LEVEL_UP | WEEK_PASS)` for that logical day.
- New entry kinds go in `Kinds.kt` by adding only (`CITY_TAX`, `CITY_BUY`). New `Rules` field: `city: CityRule = CityRule()`
  with `plotStep: Int = 0`. Bump nothing else.
- Feature: add `CITY(0, "霧城")` (open from the start, like money). It is never scheduled or chased: it creates no plan items.

## 4. Agent tools

Add two tools (gated by `CITY`, both pure reads/writes through code):

- `city_status` → facts: prosperity, coins, plots, next plot amount, today's festival, owned decor names.
- `city_buy(item_id)` → validates and writes `CITY_BUY`; returns the new coin balance or the reason it failed.

Persona note for 小葵 (add to the persona prompt, keep her voice): she may mention the city as encouragement after a good day
or when he asks; she never uses it as a threat, never says the city will be lost, and never offers coins in exchange for
skipping or reducing anything.

## 5. City page

New page `CityPage` (opened from the window or by 小葵's card `Tap.Open("city")`):

- Top: the full city picture for the time of day, then prosperity bar, coins, plots 「土地 N 塊」, next plot line.
- 「我的家」 section: owned decor as stickers; 「商店」 grid of the catalogue with price; tap → confirm sheet → `city_buy`.
- On a festival day: a banner 「今天霧城辦慶典」 with 小葵 full body (`xiaokui_full`).
- Same 小卡手帳 style; night palette at night.

## 6. Tests

- `:core`: `CityTest` (prosperity rules, tax once per day, plot unlocks, refusal when coins are short, festival day),
  extend `Sim14Test` so the city never creates plan items and tax appears once per day.
- `:app`: Robolectric screenshot of home with the city window (day and night clocks) and of `CityPage`, saved with the
  existing `-Pdshm.shots` mechanism.
- Run: `cd android && ./gradlew :core:test :app:testDebugUnitTest :app:verifyNoTelemetry --no-daemon`.

## 7. Not now

3D / free camera, buying a specific building or floor, gacha, idle animation, Unity. Later versions; leave no stubs for them.

## Report

When done, write a short report in Traditional Chinese (no code) at the end of this file under 「完成報告」: what changed,
which tests were added, anything you could not do.

## 完成報告

### 已完成的改動
- **外觀與夜間色盤**：小葵頭像改為圓形裁切的人像並保留原本的貼紙外框與硬陰影，同時保留純向量繪製供通知等處使用；桌面圖示改為夜晚迷你城市前景搭配深夜底色與簡潔城市輪廓單色圖層，應用程式名稱維持「小雨娛樂」；新增夜間色盤並依注入的時鐘在晚間七點至清晨六點前切換首頁與霧城頁的底紙、點點、文字與陰影顏色。
- **首頁霧城窗**：在首頁標頭與貼紙列之間加入霧城窗卡片，依當地時段顯示白天、傍晚或深夜城市畫面，左上角標示時段、右下角顯示繁榮度百分比，點擊可進入霧城頁，並與貼紙列共用同一組收合開關；小螢幕時自動縮減高度避免遮擋對話。
- **核心霧城規則與每日稅收**：在純核心模組新增霧城狀態與二十件繁體中文佈置商品目錄（涵蓋家具、窗簾、燈、植物、城市五大類）；繁榮度初始為五十，每週結算依完成率、違規扣分與過關加分更新；每日結算寫入一次冪等稅收金幣；土地塊數依規章設定的每塊地存款門檻與累計記帳淨存款（收入減去生活與娛樂支出，最低為零）計算，未設定時維持一塊地並由情境提醒小葵請練習生到設定中的公司規章填寫；階段過關或練習生升等當天自動觸發慶典狀態。
- **小葵工具與人設**：新增查詢霧城狀態與購買佈置品兩個工具，並開放卡片開啟霧城頁；在小葵人設加入霧城指引，允許在表現好的一天或被問起時當作鼓勵提及，絕不用於威脅或交換減量。
- **霧城頁與接線**：完成霧城頁，包含時段城市大圖、慶典日橫幅與小葵全身像、繁榮度進度條、金幣與土地資訊、我的家已擁有佈置貼紙，以及商店清單與購買確認彈窗，並完整接線至應用程式與示範資料。

### 新增的測試
- 核心模組新增霧城規則單元測試（繁榮度計算、每日稅收冪等性、存款解鎖土地與未設定狀態、金幣不足與重複購買拒絕、過關與升等慶典日）。
- 擴充十四天模擬測試，驗證霧城不會產生任何計畫項目，且每日稅收每天恰好記錄一次。
- 新增霧城工具與人設單元測試，驗證查詢、購買、開啟霧城頁卡片與人設指引。
- 應用程式模組新增霧城頁與首頁霧城窗介面測試，以及白天與夜晚首頁霧城窗、霧城頁的截圖測試。

### 本機未能執行的項目
- 本機未安裝開發套件，因此本機僅執行核心模組單元測試並確認全部通過；應用程式模組的編譯、單元測試、截圖產出與無遙測檢查需待推送後由遠端持續整合檢查。
- 本機尚未登入遠端儲存庫推送憑證，非互動推送因缺少帳號密碼而中止，所有分段提交已完整保存在本機霧城合併分支，待補上憑證後即可直接推送。
