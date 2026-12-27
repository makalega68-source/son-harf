# Kelime Tahtı — benchmark and implementation decisions

Research checked 2026-12-27. These are public mechanics and player feedback themes, not copies of competitor interfaces or assets.

| Public reference | Retention pattern | Kelime Tahtı decision |
| --- | --- | --- |
| [Words With Friends](https://apps.apple.com/us/app/words-with-friends-word-game/id1196764367) | Friend challenges, short puzzles and solo play | Preserve easy friend challenges; offer independent skill practice and daily words. |
| [Wordscapes competitions](https://peoplefun.helpshift.com/hc/en/6-wordscapes/faq/287-what-is-the-team-tournament-and-how-is-it-different-from-the-regular-wordscapes-tournaments/) | Team and individual progress at the same time | Club contribution must be measurable and earned through real participation; club battles use distinct contributors. |
| [Wordfeud](https://play.google.com/store/apps/details?id=com.hbwares.wordfeud.free) | Ongoing games, friends, random rivals and legible bonus tiles | Preserve asynchronous Siege and fast variants; prioritize tile and board readability. |
| [Kelimelik](https://play.google.com/store/apps/details?id=com.he2apps.kelimelik) | Slow and fast turn modes, parallel games, premium options | Preserve all existing entitlements; improve clear mode navigation and cosmetic previews without competitive paid power. |

The Wordscapes [App Store feedback](https://apps.apple.com/us/app/wordscapes-word-game/id1207472156) includes complaints about ads interrupting play and reward delivery. Treat ad and reward completion as reliability work, not an invitation to copy their economy. Never interrupt active timed matches with ads, never charge for PvP strength, and use actual server status rather than fictional offers or rewards.

## Club contribution acceptance

Existing live code counts five moves per side, which one player can satisfy. The deployed migration `20261227131311_circuit_distinct_club_participation.sql` requires five distinct players per side. Contribution before an intentional or accidental departure still counts. Previous war results and earned entitlements are unchanged. Isolated PostgreSQL run 52113664864 passed before application. The migration was applied with a no-active-club-match guard, and a read-only live function check verified the distinct-contributor rule and lack of direct anon/authenticated execute permission. A full live ten-account test and Android text validation remain separate gates.

## Verification discipline

All live reward/economy claims need server evidence and idempotency tests. Android acceptance, device performance, final signing identity and source licence clearance are separate release gates. No interim APK is a delivery.

## Siege opening distribution

Android run 52113137154 demonstrated a real all-consonant seven-tile opening in local AI practice. Both practice and new server matches now use the same symmetric opening constraints: 2–5 vowels and at least one ordinary two-letter word pattern. The canonical letter multiset is unchanged; existing stored bags, normal refills, exchanges and player scores are untouched. Isolated PostgreSQL run 52122494725 passed 2,000 deals and a deliberately forced bounded fallback. Deployed migration 20261227142711 was verified with 100 live newly generated bags per language (200/200 valid, 98 tiles each, no player records written). Kotlin and Android verification remain separate gates.
