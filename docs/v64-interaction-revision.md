# v64 — interaction and presentation revision

## Implemented
- Atölye mind phase (local AI and live rooms) uses the same seven-tile composer. The selected word is above its rack. Any selected position can be removed; identical letters consume separate rack copies. Keyboard remains available for unrestricted Son Harf and castle phases.
- Kuşatma uses shallow pearl sockets, soft grey separators and an upright, symmetric tile pose on its existing pale maple frame. A two-slice small-tile display list reduces work during board motion. Event sparks are bounded to eight particles and one short timeline.
- Son Harf server/reconnect clocks and existing booster responses also decode their verified scalar JSON objects, retaining entitlement counts and millisecond deadlines.
- Live Arena and club-war RPCs decode their verified server `jsonb` object responses directly. Regression cases use the real SDK result wrapper and retain players, deadlines, accepted moves and war-map data.
- Son Harf shares canonical spelling normalization, catches malformed/overlong input locally, and verifies the author and normalized word before acknowledging a timed-out submission as accepted. Room counters alone no longer confirm delivery.
- Home has direct entry points for the existing club backend (directory, create/join, roster, chat, missions and challenges), cosmetic catalogue and PRO benefits. No new currency or paid gameplay advantage.

## Word policy
He2 Apps' public App Store description identifies TDK Güncel Türkçe Sözlük as its reference; a public developer reply mentions country/capital exceptions. We preserve our own canonical TDK-headword gateway, normalize Turkish I and circumflex spelling consistently, and do not extract another game's private dictionary or promise identical acceptance. Server RPCs remain authoritative for online play. No dictionary rows, player data or existing matches are rewritten.
Source: https://apps.apple.com/ch/app/kelimelik/id563803371?platform=ipad

## Commercial direction
The current release improves discovery of existing purchasable cosmetics and the ad-free PRO offer. Follow-up catalogue proposals: coordinated board/Obi/profile collections with an actual combined price; club crest cosmetics; seasonal earned display trophies alongside optional cosmetic variants. Preview owned assets and exact current prices before checkout. Avoid artificial countdowns or invented discounts. Retention and collection completion should be measured before adding new paid SKUs; no unimplemented bundle is advertised in-app.
Reference: Wordscapes' official help describes visible profile collections and seasonal crowns: https://peoplefun.helpshift.com/hc/en/6-wordscapes/faq/300-what-is-my-player-profile-and-where-can-i-find-it/

## Validation
Native checks cover rack-only input, removal, rebuilding a word, duplicate rejection, real 60-second AI results, live fixture submission, board placement and classic mode regression. Unit regressions cover duplicate rack copies, arbitrary removal and canonical/local Son Harf rejection. Android build, physical-phone performance and actual authenticated multi-device club activity must be reported separately; do not infer them from fixture screenshots.
