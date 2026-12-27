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

## Expanded discovery sample (27 December 2026)

22 distinct Android titles screened from their public Play listings, selected for scale or relevance to Kelime Tahtı. This is a comparative desk audit, not a claim that all 22 APKs were installed or that retention, DAU, revenue or individual reviews represent their entire player bases. The [third-party cumulative-install tracker](https://appsxray.com/most-downloaded/game-word) places WOW, Wordscapes and CodyCross at the top on the checked date (~490M, 133M, 119M respectively); Google Play itself reports 100M+ bands for these titles. Daily rankings vary by country and revenue metrics are separate. No third-party art, audio, layouts, word databases or levels are copied.

| Title and source | Public design signal | Original Kelime Tahtı decision |
| --- | --- | --- |
| [Word Search Explorer](https://play.google.com/store/apps/details?hl=en_US&id=in.playsimple.wordsearch) | Destination progress; shorter recurring puzzles | Short optional daily sessions, no interruption of a timed match. |
| [Word Search Quest](https://play.google.com/store/apps/details?hl=tr&id=com.blackout.word) | Difficulty progression and discovery rewards | Difficulty labels and learning goals; no compulsory reward ads. |
| [Word Search (Bluetile)](https://play.google.com/store/apps/details?gl=us&hl=en&id=com.playvalve.wsjourney) | Travel context and offline puzzles | Keep offline practice accessible; lightweight presentation. |
| [Word Connect](https://play.google.com/store/apps/details/Word_Connect?hl=tr&id=com.wordgame.words.connect) | Simple touch input and themed events | Emphasize readable input and reliable reward history. |
| [Word Cookies](https://play.google.com/store/apps/details?gl=US&hl=en&id=com.bitmango.go.wordcookies&pli=1) | Thematic tactile letter input; advertised non-forced interstitials | Develop our own wood press; keep voluntary reward placement. |
| [Word Collect](https://play.google.com/store/apps/details?hl=&id=com.platinumplayer.word.addict) | Long level progression, bonus words and offline word puzzles | Meaningful personal milestones rather than inflated reward counters. |
| [4 Pics 1 Word](https://play.google.com/store/apps/details?hl=tr&id=de.lotum.whatsinthefoto.us) | Daily clue and sharing with friends | Optional learning clues outside competitive play. |
| [Stop](https://play.google.com/store/apps/details?id=com.fanatee.stop) | Social category challenges | Consider original category-based club challenges only after core stability. |
| [Word Surf](https://play.google.com/store/apps/details?gl=us&hl=en&id=com.marulgames.wordsurf) | Continuous themed word discovery | Short practice sessions and clear progression. |
| [Zen Word](https://play.google.com/store/apps/details?gl=us&hl=en&id=kidultlovin.word.zen) | Untimed offline relaxation; daily rewards | Distinct relaxed practice and timed competitive modes. |
| [Word Link](https://play.google.com/store/apps/details?gl=US&hl=en&id=com.word.puzzle.game.connect) | Simple gesture; hints | Plain instructions; preserve earned progress and accurate previews. |
| [Ruzzle](https://play.google.com/store/apps/details?hl=tr&id=se.maginteractive.rumble.free) | Fast rivalry and timed word finding | Fast rematch; visible deadline and reconnection handling. |
| [Word Wars](https://play.google.com/store/apps/details?hl=tr&id=com.littleengine.wordpal) | Parallel games and weekly competition | Prioritize current turns and reliable weekly standing. |
| [Wordfeud](https://play.google.com/store/apps/details?hl=tr&id=com.hbwares.wordfeud.free) | Multiple ongoing games, friends and random rivals | Asynchronous Siege inbox and deadline clarity. |
| [Words With Friends 2](https://play.google.com/store/apps/details?gl=GB&hl=en&id=com.zynga.words3) | Friend play and matching; previous purchase recognition | Preserve legacy entitlements and avoid hidden paid advantage. |
| [Kelimelik](https://play.google.com/store/apps/details?hl=tr&id=com.he2apps.kelimelik) | Fast/slow board play and concurrent games | Maintain large readable board and both time modes; no paid strength. |
| [Words of Wonders](https://play.google.com/store/apps/details?hl=en&id=com.fugo.wow) | Travel-themed progression with hand-sized puzzles | Original language learning and themed discoveries, not their level layout. |
| [Wordscapes](https://play.google.com/store/apps/details?hl=&id=com.peoplefun.wordcross) | Relaxing presentation and anagram puzzles; team tournaments | Readable themes; meaningful contributions; retain casual play. |
| [CodyCross](https://play.google.com/store/apps/details?gl=US&hl=en&id=com.fanatee.cody) | Mascot-led themed crosswords and varying difficulty | Original Obi reacts to meaningful events; word definitions after play. |
| [Scrabble GO](https://play.google.com/store/apps/details?hl=tr&id=com.pieyel.scrabble) | Fast skill-matched contests and weekly standings | Distinct modes, clear earned rewards and unambiguous ranked rules. |
| [Word Chums](https://play.google.com/store/apps/details?hl=en&id=com.peoplefun.wordchums) | Expressive custom characters and AI/social play | Preserve original mascot identity and cosmetic-only personalization. |
| [Word Blitz](https://play.google.com/store/apps/details?id=com.lotum.wordblitz) | Timed rivals and daily national competition | Equal clocks; server arbitration; educational post-match summaries. |

### Review signals and release gates

Individual public reviews from the Word Search Explorer, Word Connect, Word Surf and Ruzzle pages linked above mention disruptive advertising; Word Link reviews include reports of lost progress after reconnecting and a mismatch between advertised and actual gameplay. These are reported experiences, not independently reproduced bugs or statistically representative samples. Prior Wordscapes feedback also identified delayed rewards. Accordingly:

- Never show a full-screen advert during a timed round, turn submission, final or reconnection. Rewarded advertising must be user-initiated, consent-gated and completed by verified server acknowledgement, with no competitive advantage.
- Preserve previous purchases and earned results; retry must be idempotent, and app restart must retain account-linked state.
- Store previews must depict the actual equipped objects. No fake price countdown, paid strength, misleading progress or fictional matchmaking opponent.
- Use independent, accessible, persistent settings for music, effects and haptics; use actual device tests rather than assuming visual labels imply accessibility. The 7-theme audio-control test now passes (run 52164093587); the same workflow still failed final keyboard interaction. That failure remains a separate release gate.
- Compare the 10-second final and 60-second duel against identical server deadlines, and test accepted, expired, disconnected, duplicate and unauthorized submissions. The best competitor signal is a fast, clear, fair replay loop, not copied visuals.
