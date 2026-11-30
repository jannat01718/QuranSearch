# Color tokens (Palette)

Every `Color(0x........)` that screens had hard-coded is now a named constant in `ui/theme/Color.kt` → `object Palette`.

- **159 distinct literals → 146 tokens.** 13 near-identical shades (every channel within 3/255) were merged; the other literals are genuinely different colors, they are now named and in one place.
- 237 uses in 23 files replaced; **0 hard-coded `Color(0x…)` left outside Color.kt**.
- Palette colors are fixed (same in light and dark). Theme colors stay in `AppColors` / `AppTheme.colors`.
- Name = family + lightness 0-100 (`Green24`); `A12` = 12 % alpha; suffix `_a`/`_b` = same name, different hue.
- "= LightX / DarkX" marks tokens whose value equals an existing theme token. Behavior is unchanged; switch one to `AppTheme.colors.x` only if that color should follow the theme (Dark* tokens differ in dark mode).

| Token | Value | Uses | Merged from | Equals theme token |
|---|---|---:|---|---|
| `WhiteA0` | #FFFFFF @0% | 3 |  |  |
| `WhiteA6` | #FFFFFF @6% | 2 |  |  |
| `WhiteA8` | #FFFFFF @8% | 4 | #FFFFFF@12 |  |
| `WhiteA10` | #FFFFFF @10% | 1 |  |  |
| `WhiteA16` | #FFFFFF @16% | 2 | #FFFFFF@26 | DarkRule |
| `WhiteA18` | #FFFFFF @18% | 2 |  |  |
| `WhiteA20` | #FFFFFF @20% | 1 |  |  |
| `WhiteA22` | #FFFFFF @22% | 1 |  |  |
| `WhiteA24` | #FFFFFF @24% | 2 |  |  |
| `WhiteA26` | #FFFFFF @26% | 1 |  |  |
| `WhiteA28` | #FFFFFF @28% | 1 |  |  |
| `WhiteA30` | #FFFFFF @30% | 1 |  |  |
| `WhiteA35` | #FFFFFF @35% | 1 |  |  |
| `WhiteA50` | #FFFFFF @50% | 1 |  |  |
| `WhiteA55` | #FFFFFF @55% | 2 |  |  |
| `WhiteA60` | #FFFFFF @60% | 2 |  |  |
| `WhiteA70` | #FFFFFF @70% | 1 |  |  |
| `WhiteA74` | #FFFFFF @74% | 1 |  |  |
| `WhiteA78` | #FFFFFF @78% | 1 |  |  |
| `WhiteA82` | #FFFFFF @82% | 1 |  |  |
| `WhiteA88` | #FFFFFF @88% | 2 |  |  |
| `WhiteA90` | #FFFFFF @90% | 1 |  |  |
| `WhiteA92` | #FFFFFF @92% | 1 |  |  |
| `White` | #FFFFFF | 1 |  | LightWhite |
| `BlackA0` | #000000 @0% | 2 |  |  |
| `BlackA7` | #000000 @7% | 1 |  |  |
| `BlackA25` | #000000 @25% | 1 |  |  |
| `BlackA28` | #000000 @28% | 1 |  |  |
| `BlackA35` | #000000 @35% | 1 |  |  |
| `BlackA50` | #000000 @50% | 1 |  |  |
| `Neutral87` | #DDDDDD | 2 |  |  |
| `Neutral40` | #5F6B62 | 1 |  |  |
| `Neutral22` | #343A39 | 1 |  |  |
| `Red78` | #FF9A8F | 1 |  |  |
| `Red71` | #FF8A6A | 1 |  |  |
| `Red64A40` | #FF6A45 @40% | 2 |  |  |
| `Red58` | #D9534F | 2 |  |  |
| `Red58_a` | #D9604F | 1 |  |  |
| `Red46` | #C0392B | 1 |  |  |
| `Red41` | #B3261E | 1 |  |  |
| `Gold96` | #FAF8EE | 2 | #FBF9F0 |  |
| `Gold92` | #F2F1E3 | 1 |  |  |
| `Gold91` | #FFF6CF | 1 |  |  |
| `Gold87_a` | #F1E6CC | 1 |  |  |
| `Gold87` | #FFF3BD | 2 |  |  |
| `Gold85` | #FFF0B0 | 1 |  |  |
| `Gold82` | #FBEAA8 | 2 |  |  |
| `Gold81` | #FFF3A0 | 1 |  |  |
| `Gold77A0` | #FFE28A @0% | 1 |  |  |
| `Gold77A10` | #FFE28A @10% | 1 |  |  |
| `Gold77A28` | #FFE28A @28% | 1 |  |  |
| `Gold77A30` | #FFE28A @30% | 2 |  |  |
| `Gold77A40` | #FFE28A @40% | 1 |  |  |
| `Gold77` | #FFE28A | 4 | #FFE08A, #FFE58A | LightGoldSoft |
| `Gold75` | #F6DC8A | 2 |  | LightPlGoldHi |
| `Gold74` | #FFE27A | 4 |  |  |
| `Gold67` | #C9B78D | 1 |  |  |
| `Gold67A0` | #F0CD64 @0% | 2 |  |  |
| `Gold67A85` | #F0CD64 @85% | 1 |  |  |
| `Gold64` | #E9C65B | 2 |  |  |
| `Gold63` | #E6E85A | 1 |  |  |
| `Gold63_a` | #F4C84E | 1 |  |  |
| `Gold62A0` | #F0C64E @0% | 1 |  |  |
| `Gold62A16` | #F0C64E @16% | 1 |  |  |
| `Gold62A25` | #F0C64E @25% | 2 |  |  |
| `Gold62A40` | #F0C64E @40% | 2 |  |  |
| `Gold62A50` | #F0C64E @50% | 1 |  |  |
| `Gold62A60` | #F0C64E @60% | 1 |  |  |
| `Gold62A75` | #F0C64E @75% | 3 |  |  |
| `Gold62A80` | #F0C64E @80% | 1 |  |  |
| `Gold62_a` | #E7C457 | 1 |  |  |
| `Gold62` | #F0C64E | 3 | #F2C94C | LightGold |
| `Gold61_a` | #E0BB59 | 1 |  |  |
| `Gold61A30` | #E3BD55 @30% | 1 |  |  |
| `Gold61` | #E3BD55 | 2 |  | LightPlGold |
| `Gold59` | #E0B64D | 1 |  |  |
| `Gold56` | #E3B23C | 3 |  |  |
| `Gold53` | #E0A92F | 1 |  |  |
| `Gold49` | #C89A32 | 1 |  |  |
| `Gold45_a` | #B8962E | 1 |  |  |
| `Gold45` | #B98A2A | 3 |  | LightPlGoldLo |
| `Gold40` | #B98A12 | 1 |  |  |
| `Gold37` | #A87A14 | 1 |  |  |
| `Gold35A16` | #786438 @16% | 1 |  |  |
| `Gold35A20` | #786438 @20% | 1 |  |  |
| `Gold35A28` | #786438 @28% | 1 |  |  |
| `Gold13` | #3B2A06 | 3 |  |  |
| `Lime89` | #E8ECD9 | 1 |  |  |
| `Lime88` | #E3E9D6 | 1 |  |  |
| `Lime85` | #D8E8C7 | 1 |  |  |
| `Lime58` | #C9E04A | 1 |  |  |
| `Green94` | #E9F6EE | 1 |  |  |
| `Green93` | #E3F7E6 | 5 |  |  |
| `Green93_a` | #E6FFD9 | 1 |  |  |
| `Green89` | #D6EEE0 | 1 |  |  |
| `Green83A55` | #B4FFAA @55% | 2 |  |  |
| `Green83` | #CFD8D2 | 1 |  |  |
| `Green75A85` | #96E6A0 @85% | 1 |  |  |
| `Green73A60` | #8CE68C @60% | 2 |  |  |
| `Green72` | #8DE08F | 1 |  |  |
| `Green67A45` | #78DC82 @45% | 1 |  |  |
| `Green62` | #9BE05A | 1 |  |  |
| `Green55A22` | #3CDC5A @22% | 1 |  |  |
| `Green39` | #2F9A58 | 1 |  |  |
| `Green36` | #12A838 | 3 |  |  |
| `Green36_a` | #1E9A4A | 1 |  |  |
| `Green31` | #06992A | 2 |  |  |
| `Green31_a` | #128A42 | 2 | #14893F |  |
| `Green30A7` | #1F7A4A @7% | 4 |  |  |
| `Green30` | #128540 | 1 |  |  |
| `Green29` | #0B8A2E | 1 |  |  |
| `Green28` | #078A26 | 3 |  |  |
| `Green28_a` | #21704F | 1 |  |  |
| `Green27` | #1F6A4B | 1 |  |  |
| `Green25` | #087A4C | 2 |  |  |
| `Green23_a` | #0D6A30 | 1 |  |  |
| `Green23` | #0B6A37 | 1 |  |  |
| `Green22A8` | #046A18 @8% | 1 |  |  |
| `Green22A35` | #046A18 @35% | 2 |  |  |
| `Green22A38` | #046A18 @38% | 2 |  |  |
| `Green22` | #036B19 | 2 |  |  |
| `Green21` | #17563E | 2 |  |  |
| `Green20` | #0A5D2C | 6 | #0A5A2B, #0A5B2A, #0B5A2A |  |
| `Green20A12` | #02641C @12% | 1 |  |  |
| `Green20A18` | #02641C @18% | 3 |  |  |
| `Green20A18_a` | #0B5A20 @18% | 1 |  |  |
| `Green20_b` | #0B5A20 | 1 |  |  |
| `Green20_a` | #04601A | 3 |  |  |
| `Green19A30` | #085A28 @30% | 3 |  |  |
| `Green19` | #00623D | 2 |  |  |
| `Green18` | #0B5230 | 1 |  |  |
| `Green17A30` | #085028 @30% | 1 |  |  |
| `Green17A25` | #055028 @25% | 4 |  |  |
| `Green16` | #034D15 | 1 |  |  |
| `Green14A28` | #06432B @28% | 2 |  |  |
| `Green14` | #0B3D1C | 2 |  |  |
| `Green14_a` | #0D3A2A | 2 |  |  |
| `Green12` | #0B3326 | 2 |  |  |
| `Green9` | #022B0D | 2 | #03280F |  |
| `Green9A12` | #042819 @12% | 6 |  |  |
| `Green8` | #002808 | 3 | #00280A |  |
| `Green7A55` | #041E0F @55% | 2 |  |  |
| `Teal14` | #202827 | 1 |  |  |
| `Teal10` | #151D1B | 1 |  |  |
| `Teal8` | #111A18 | 2 | #111A19 |  |
| `Teal5` | #080F0E | 1 |  |  |
