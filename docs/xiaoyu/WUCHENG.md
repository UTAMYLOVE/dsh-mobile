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
