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

Existing live code counts five moves per side, which one player can satisfy. The candidate in `supabase/pending/circuit_club_participation.sql` requires five distinct players per side. Contribution before an intentional or accidental departure still counts. Previous war results and earned entitlements are unchanged. The isolated PostgreSQL acceptance test must pass *before* production application. This is not a claim of live deployment. After safe deployment, the Turkish and English result/help copy must match the new participation rule.

## Verification discipline

All live reward/economy claims need server evidence and idempotency tests. Android acceptance, device performance, final signing identity and source licence clearance are separate release gates. No interim APK is a delivery.
