# Live Supabase Migration Ledger — 2026-09-12

Canlı proje: `bzdtftzdjtjoqhtcqtxb` (`son-harf`).

Bu belge, GitHub kaynak migration'ları ile canlı `supabase_migrations.schema_migrations` geçmişi arasındaki provenance eşlemesini tutar. `apply_migration` ile oluşturulan production version timestamp'leri her zaman kaynak dosya adıyla aynı değildir. Bu nedenle timestamp farkı tek başına migration'ın eksik veya uygulanmamış olduğu anlamına gelmez.

## Güvenlik kuralı

- `docs/live-supabase-history/` yalnız audit snapshot alanıdır; SQL buradan çalıştırılmaz.
- Eski production version'larını `supabase/migrations/` altına körlemesine eklemek yasaktır. Önce güncel fonksiyon tanımı ve daha yeni migration zinciri kontrol edilir.
- Canlı migration geçmişi yeniden yazılmaz ve eski migration replay edilmez.
- Yeni şema değişikliği gerekiyorsa yeni bir ileri migration hazırlanır.
- Audit snapshot'ın tarihsel davranış göstermesi, o davranışın bugün geçerli olduğu anlamına gelmez. Güncel executable migration zinciri ve canlı fonksiyon tanımları runtime source-of-truth'tur.

## 31 Ağustos 2026 admin security production provenance — #345

PR #191'deki authored migration timestamp'leri production'daki gerçek version değerleri değildir. Aşağıdaki üç kayıt doğrudan canlı `supabase_migrations.schema_migrations.statements` gövdelerinden alınmıştır; snapshot gövde MD5'leri production kaydıyla kontrat testinde birebir doğrulanır.

| Canlı version | Canlı ad | Eski #191 authored dosyası | Live statement MD5 | Audit snapshot / durum |
|---|---|---|---|---|
| `20260831161225` | `admin_security_hardening_v3` | `20260831163500_admin_security_hardening_v3.sql` | `4e4936c026dc0b44fa50c8c95543a4a9` | `docs/live-supabase-history/20260831161225_admin_security_hardening_v3.sql` — audit-only. Tarihsel 12 saatlik `find_or_create_word_siege_game_v2` wrapper'ı içerir; güncel Kelime Tahtı matchmaking/lifecycle source-of-truth değildir. |
| `20260831161544` | `owner_son_coin_purchase_fix` | `20260831165000_owner_son_coin_purchase_fix.sql` | `de99c49d4495bce975af9d58f6eff0cc` | `docs/live-supabase-history/20260831161544_owner_son_coin_purchase_fix.sql` — audit-only; owner unlimited Son Coin satın alma yolunun tarihsel provenance kaydıdır. |
| `20260831161852` | `admin_rpc_execute_hardening_v1` | `20260831171500_admin_rpc_execute_hardening_v1.sql` | `cb0a0dc7bba55554e7b9284bed760aad` | `docs/live-supabase-history/20260831161852_admin_rpc_execute_hardening_v1.sql` — audit-only; admin RPC execute yüzeyini public/anon'dan kapatan production hardening kaydıdır. |

Eski #191 branch'i aynı zamanda eski async Word Siege UI/runtime koduna dayanır; bu nedenle topluca merge edilmez. Üç authored SQL dosyası da executable migration olarak geri eklenmez.

12 Eylül 2026 read-only canlı ACL doğrulamasında tüm `admin_*` RPC'leri, `is_admin()` ve `buy_mascot_fruit_v1(text,integer)` için `anon` EXECUTE kapalıdır. Application-facing admin RPC'leri `authenticated`/`service_role` ile sınırlıdır ve server-side admin kontrolü kullanır. Trigger-only `enforce_chat_admin_control_v1()` ve `enforce_new_game_admin_controls_v1()` fonksiyonlarında hem `anon` hem doğrudan `authenticated` EXECUTE kapalıdır; `service_role` erişimi korunur. Bu doğrulama sırasında production'a DDL veya data mutation yapılmamıştır.

## 4 Eylül 2026 Store/VIP production provenance — #344

PR #243'teki authored migration timestamp'leri production'da kullanılan version timestamp'leri değildir. Aşağıdaki sekiz kayıt doğrudan canlı `supabase_migrations.schema_migrations.statements` gövdelerinden alınmıştır. Snapshot gövde MD5'leri production kaydıyla kontrat testinde birebir doğrulanır.

| Canlı version | Canlı ad | Eski #243 authored dosyası | Live statement MD5 | Audit snapshot / durum |
|---|---|---|---|---|
| `20260904083102` | `store_vip_production_hardening` | `20260904090000_store_vip_production_hardening.sql` | `90a87a9481c9313b9cc3760b71fba46f` | `docs/live-supabase-history/20260904083102_store_vip_production_hardening.sql` — audit-only. |
| `20260904083238` | `reward_center_v8` | `20260904091000_reward_center_v8.sql` | `435312e09b3ef3c193f11453aec886e4` | `docs/live-supabase-history/20260904083238_reward_center_v8.sql` — audit-only. Güncel Android Reward Center #346 ile canlı RPC yüzeyine hizalandı. |
| `20260904083258` | `style_trial_direct` | `20260904091500_style_trial_direct.sql` | `85a400fd59d26323ffacc7f31c212395` | `docs/live-supabase-history/20260904083258_style_trial_direct.sql` — audit-only. |
| `20260904083323` | `word_siege_area_score_authority` | `20260904092000_word_siege_area_score_authority.sql` | `840ddd901b45c51eda90302f28d70f76` | `docs/live-supabase-history/20260904083323_word_siege_area_score_authority.sql` — tarihsel 9×9/81-cell preview ve alan skoru dönemi; güncel Kelime Tahtı v8/v9 veya #334 scoring source-of-truth değildir. |
| `20260904083343` | `vip_social_authority` | `20260904092500_vip_social_authority.sql` | `ce8ad8375a3fd0c955d831a7059b509f` | `docs/live-supabase-history/20260904083343_vip_social_authority.sql` — audit-only. |
| `20260904083438` | `vip_match_analysis` | `20260904093000_vip_match_analysis.sql` | `3d3c70b73a8b9feb3bd4fdc0cdefac12` | `docs/live-supabase-history/20260904083438_vip_match_analysis.sql` — audit-only. Güncel ürün kararı: Premium analiz yalnız maç sonrası; eski live/in-match assist geri getirilmez. |
| `20260904083620` | `season_store_tracks` | `20260904093500_season_store_tracks.sql` | `7b32bf574b9f835001bfcbf8a9c812fa` | `docs/live-supabase-history/20260904083620_season_store_tracks.sql` — audit-only; dinamik Season Center successor işi #347. |
| `20260904083637` | `season_style_equip_hardening` | `20260904094000_season_style_equip_hardening.sql` | `ecc32b097486e24a34b46ce927fd872c` | `docs/live-supabase-history/20260904083637_season_style_equip_hardening.sql` — audit-only; daha yeni permanent Style ownership zinciri önceliklidir. |

Aynı eski PR zincirindeki Google Play reconciliation ayrı ele alınmıştır: production `20260904083134_play_entitlement_reconciliation` ↔ güncel executable kaynak `supabase/migrations/20260904083134_play_entitlement_reconciliation.sql` (#339). Eski `20260904090500_play_entitlement_reconciliation.sql` geri getirilmez.

Bu authored dosyaların hiçbiri (`090000`, `090500`, `091000`, `091500`, `092000`, `092500`, `093000`, `093500`, `094000`) executable migration olarak geri eklenmemelidir. Tarihsel içerik yalnız audit alanında gerçek production version adıyla tutulur.

## 6–11 Eylül 2026 production eşlemesi

| Canlı version | Canlı ad | Güncel repo kaynağı / durum |
|---|---|---|
| `20260906110600` | `store_ready_style_catalog` | `supabase/migrations/20260906113000_store_ready_style_catalog.sql` |
| `20260906114237` | `restore_single_verified_theme_catalog` | Audit-only production hotfix snapshot. Güncel katalogda `theme_aurora` kaynak ürünü yok. |
| `20260906132054` | `exact_duel_scoring_action_feedback` | `supabase/migrations/20260906_exact_duel_scoring_action_feedback.sql` |
| `20260906160322` | `core_duel_bot_server_authority_v5` | Audit-only historical bot wrapper snapshot; daha yeni zincir tarafından superseded. |
| `20260906160407` | `core_duel_existing_rpc_bot_autocontinue` | Audit-only historical snapshot. Eski PR #267 bunun farklı timestamp'li kopyasıydı; güncel davranış değildir. |
| `20260906173209` | `store_ready_style_catalog` | Aynı katalog kaynağının production tekrar uygulaması; kaynak `20260906113000_store_ready_style_catalog.sql`. |
| `20260907081246` | `harden_anonymous_rpc_access_20260907` | `supabase/migrations/20260907090000_harden_anonymous_rpc_access.sql` |
| `20260907095809` | `remove_bilbakalim_and_release_bot_submit` | `supabase/migrations/20260907103000_remove_bilbakalim_and_release_bot_submit.sql` |
| `20260907104346` | `remove_bilbakalim_and_release_bot_submit` | Aynı production SQL ikinci kez uygulanmış; güncel kaynak yine `20260907103000_remove_bilbakalim_and_release_bot_submit.sql`. |
| `20260907200345` | `fix_midmatch_quiz_longword_steal` | Audit-only production hotfix snapshot; parçaları sonraki duel zinciri tarafından superseded olsa da geçmiş korunur. |
| `20260908085328` | `dictionary_board_parity_and_default_theme` | `supabase/migrations/20260908114500_dictionary_board_parity_and_default_theme.sql` |
| `20260908102724` | `premier_duel_dictionary_v4` | İlk SECURITY DEFINER production sürümü; hemen sonraki invoker hardening ile superseded. Güncel kaynak `supabase/migrations/20260908_premier_duel_dictionary_v4.sql`. |
| `20260908102820` | `premier_duel_dictionary_v4_invoker_hardening` | Güncel `20260908_premier_duel_dictionary_v4.sql` içinde final SECURITY INVOKER davranışı birleşik halde. |
| `20260908120313` | `permanent_style_ownership` | `supabase/migrations/20260908120313_permanent_style_ownership.sql` — production version ile birebir kayıtlı. |
| `20260908155955` | `unified_pro_boosters_and_turn20` | `supabase/migrations/20260908155955_unified_pro_boosters_and_turn20.sql` — birebir. |
| `20260908163019` | `unified_pro_booster_index_hardening` | `supabase/migrations/20260908163019_unified_pro_booster_index_hardening.sql` — birebir. |
| `20260909062231` | `word_siege_current_territory_score_v5` | `supabase/migrations/20260909090000_word_siege_current_territory_score_v5.sql` |
| `20260909063437` | `revoke_legacy_anon_security_definer` | `supabase/migrations/20260909094500_revoke_legacy_anon_security_definer.sql` |
| `20260909070110` | `word_siege_15x15_server_parity_v6` | `supabase/migrations/20260909101500_word_siege_15x15_server_parity_v6.sql` |
| `20260909123826` | `word_siege_star_4k_board_v7` | `supabase/migrations/20260909145500_word_siege_star_4k_board_v7.sql` |
| `20260909124004` | `restore_premier_fair_play_v1` | `supabase/migrations/20260909113000_restore_premier_fair_play_v1.sql` |
| `20260910071515` | `fix_premier_bot_timeout` | `supabase/migrations/20260910060000_fix_premier_bot_timeout.sql` |
| `20260910074415` | `speed_up_bot_turn_and_resume` | `supabase/migrations/20260910080000_speed_up_bot_turn_and_resume.sql` |
| `20260910102251` | `premier_server_clock` | `supabase/migrations/20260910103000_premier_server_clock.sql` |
| `20260910113149` | `premier_turn_15_seconds` | `supabase/migrations/20260910142500_premier_turn_15_seconds.sql` |
| `20260911150233` | `word_siege_custom_topology_v8` | `supabase/migrations/20260911170000_word_siege_custom_topology_v8.sql` |
| `20260911150315` | `word_siege_custom_topology_v8_private_acl_fix` | ACL hotfix güncel v8 kaynak dosyasına entegre: `revoke all on function private.word_siege_new_board_v1() ...`. |
| `20260911150455` | `word_siege_friend_invites_v9` | `supabase/migrations/20260911173000_word_siege_friend_invites_v9.sql` |
| `20260911151543` | `word_siege_friend_invite_expiry_fix_v9_1` | Expiry fix güncel v9 kaynak dosyasına entegre (`expires_at < now()` → `expired` → `return null`). |
| `20260911183652` | `word_siege_matchmaking_expiry_v1` | `supabase/migrations/20260911190000_word_siege_matchmaking_expiry_v1.sql` |

## 12 Eylül 2026 ileri migration

| Canlı version | Canlı ad | Güncel repo kaynağı / durum |
|---|---|---|
| `20260912090721` | `shop_sale_window_purchase_enforcement` | `supabase/migrations/20260912103000_shop_sale_window_purchase_enforcement.sql` — #350 ile merge edildi ve production'da uygulandı. `purchase_shop_item(text)` katalog satış penceresini server-side zorlar; owner/admin/VIP/bakiye semantiği korunur. |

## #267 kararı

PR #267 (`20260906190500_core_duel_server_authoritative_bot_rpc.sql`) doğrudan merge edilmemelidir.

Neden:

1. Canlı migration geçmişinde `20260906190500` yoktur. Aynı tarihsel işlevin gerçek production sürümleri `20260906160322` ve `20260906160407`'dir.
2. `20260906160407`, `submit_word_v3` içinde bot sırasını senkron auto-continue ediyordu.
3. `20260907095809` ve `20260907104346` bunu bilinçli olarak kaldırdı; güncel `submit_word_v3` yalnız `submit_word_v3_core_v1` çağırır. Böylece kelime doğrulama cevabı bot düşünmesi başlamadan istemciye döner.
4. `claim_turn_timeout` daha sonra `20260910071515_fix_premier_bot_timeout` ile `playing`, `final`, `sudden_death` semantiği, final cezası, bot geçişi ve `final_moves_remaining` davranışı açısından yeniden tanımlandı.
5. PR #267 replay edilirse bu daha yeni production davranışlarının bir kısmını eski sürüme geri götürme riski oluşur.

## Bugünkü doğrulanmış kontratlar

- `submit_word_v3`: server-authoritative core doğrulamasını çağırır; eski senkron bot auto-continue wrapper'ı geri getirilmez.
- `claim_turn_timeout`: `playing`, `final`, `sudden_death` durumlarını destekler; final hamlesini azaltır ve bot eşleşmesi geçişini korur.
- Premier tur süresi 15 saniyedir; trivia/quiz penceresi bundan ayrı tutulur.
- Dictionary V4 fonksiyonlarının bugünkü canlı hali SECURITY INVOKER/default-invoker semantiğindedir ve güncel kaynakla uyumludur.
- Kelime Kuşatması v8 private board constructor doğrudan authenticated client'a açık değildir.
- Kelime Kuşatması v9 süresi dolmuş arkadaş davetini kabul etmez; daveti `expired` olarak kapatır.
- Store satın alma RPC'si yalnız aktif ve mevcut satış penceresindeki ürünleri kabul eder; anon execute kapalıdır.
- Admin RPC execute yüzeyi anon'a kapalıdır; trigger-only admin enforcement fonksiyonları doğrudan authenticated client'a açık değildir.

Son provenance doğrulama tarihi: 12 Eylül 2026. #344 ve #345 provenance auditleri production'a DDL veya data mutation yapmaz. Aynı gün ayrı #343 işi kapsamında uygulanan `20260912090721_shop_sale_window_purchase_enforcement` ileri migration'ı yukarıda ayrıca kayıtlıdır.

## 24 Eylül 2026 — Maskot mağazası

- `20260924090000_mascot_store_v1` production'a MCP ile uygulandı: `store_catalog_enabled_product_guard_v3`, 7 `mascot_*` katalog satırı, `apply_verified_premium_purchase_v1` maskot entitlement eşlemesi ve `get_my_mascots_v1()` (yalnız authenticated).
- `verify-play-purchase` edge function maskot ürünlerini one-time premium ürün olarak tanıyacak şekilde yeniden deploy edildi.
- Sahip hesabına test amaçlı 7 maskot entitlement'ı verildi (`source_id = owner_mascot_test_20260924`); gerektiğinde bu source_id ile geri alınabilir.
- `20260924120000_sonharf_ai_bot_v2` production'a MCP ile uygulandı: `sonharf_letter_openings` (RLS açık, istemciye kapalı) ve `private.sonharf_refresh_letter_openings_v1()`; `bot_take_turn_normal_v1` stratejik kelime seçimi (zor son harf + uzun kelime bonusu), skora göre uyarlanan beceri ve insan benzeri nadir takılma ile güncellendi. Yetkiler öncekiyle aynı (yalnız service_role; erişim `bot_take_turn` üzerinden). Rollback'li canlı testte hamle süresi 1–118 ms.
- `20260924140000_owner_test_accounts_full_access` production'a MCP ile uygulandı (yalnız veri): makalega68@gmail.com ve makalega58@gmail.com için `free_test_purchases`, `is_vip`, kalıcı `pro_lifetime`/`series_game`/`letter_table`/`score_calculator`/7 maskot entitlement'ı (`source_id = owner_full_access_20260924`), 2099'a kadar sezon kartı, tüm `shop_items` envanteri ve 999999 elmas.
- `20260924160000_sonharf_fifteen_second_turns_round_prep` production'a MCP ile uygulandı: tüm odalarda turu 10 sn'ye kırpan eski `game_rooms_bomb_duel_deadline_v1` tetikleyicisi kaldırıldı (Bomb Duel odası yok); her raund 15 sn; yeni raundun (ve ani ölümün) ilk turuna 20 sn hazırlık ekleyen `game_rooms_round_prep_v1` tetikleyicisi eklendi. Rollback'li testte normal tur 15,0 sn, yeni raund ilk turu 35,0 sn.
- `20260924170000_sonharf_bot_balance_v3` production'a MCP ile uygulandı: puanlama kelime başına ~10 olduğundan botun skor dengesi artık kelime cinsinden farkı ölçüyor; normal bot bonus peşinde uzun kelimeler yerine 5-7 harfli günlük kelimeleri seçiyor.


## 23 Aralık 2026 — Taht Arenası

| Canlı version | Canlı ad | Güncel repo kaynağı |
|---|---|---|
| `20261223044921` | `competition_circuit_v1` | `supabase/migrations/20261223044921_competition_circuit_v1.sql` |

Version ve ad canlı `supabase_migrations.schema_migrations` kaydından doğrulandı. Daha önceki authored `20261222230845` dosya adı gerçek version ile eşleştirildi; canlı geçmiş yeniden yazılmadı. Migration tekrar uygulamaya dayanıklı `CREATE IF NOT EXISTS` / `CREATE OR REPLACE` kullanır. Kale aşaması kayıt silmek yerine UPSERT ile başlatılır.

Yedi tablo RLS açık kapalı `tahti_competition` şemasındadır; yedi public RPC katılımcı, süre, sıra ve kulüp üyeliğini denetler. Eski oyun, ekonomi ve satın alma fonksiyonları değiştirilmez. Yeni şema için güvenlik taramasında uyarı bulunmadı; mevcut proje bulguları bu denetimin dışında kalır.

[Arena Server Acceptance 51250385840](https://github.com/makalega68-source/son-harf/actions/runs/51250385840) kaynak `a7abab435dcb362e47f6ba69d97a162d7f6db655` ile ayrı PostgreSQL kurallarını ve üç gerçek anonim Supabase oturumunu başarıyla doğruladı. Akıl Savaşı puanı/gizliliği, eşzamanlı final, kritik saldırı, kale ele geçirme/savunma, karşılıklı rövanş ve üç oyunluk şampiyonluk geçti. Oluşturduğu üç test hesabı mevcut hesap silme hizmetiyle temizlendi. 5’e 5 takım kuralları ayrı test veritabanında doğrulandı; bu kayıt on gerçek cihazla kulüp savaşı oynandığı anlamına gelmez.


### Eşzamanlı hızlı eşleşme — 23 Aralık 2026

- Canlı version: `20261223053939`, ad: `competition_circuit_queue_serialization`; kaynak: `supabase/migrations/20261223053939_competition_circuit_queue_serialization.sql`. Version canlı migration geçmişinden doğrulandı.
- Aynı oyun/dilde boş kuyruğu seçme ve oda açma işlemi ortak işlem kilidiyle sıralanır. Aynı anda gelen oyuncular ayrı odalara dağılmaz. Kulüp kuyruğu seçilen haftalık bölgeyi dikkate alır.
- [İzole PostgreSQL doğrulaması](https://github.com/makalega68-source/son-harf/actions/runs/51257939534): ilk bağlantı odasını açık işlemde tutarken ikinci bağlantı gerçekten eşzamanlı gelir. Akıl Savaşı, Üç Kale ve Ölüm Kalım aynı odaya bağlandı. Farklı kulüp bölgeleri ayrıldı; eski bakiyeler değişmedi. Gerçek oyuncuların açık kuyruğuna test hesabı sokulmadı.
- Bu ileri migration yalnız yeni arenanın oda açma fonksiyonunu değiştirir. Klasik kuyruklara, hesaplara ve satın almalara veri yazmaz.


## 27 Aralık 2026 — Atölye skor doğrulaması

- Canlı migration: `20261227201917_atelier_transcript_score_bounds`; repo kaynağı: `supabase/migrations/20261227190000_atelier_transcript_score_bounds.sql`. Canlı uygulama öncesinde açık günlük/turnuva koşusu bulunmaması için ek koruma kullanıldı. 11 tamamlanmış günlük ve 2 turnuva kaydının tamamı yeni genel puan sınırları içindeydi; önceki sonuçlar yeniden yazılmadı.
- [İzole kabul 52164355228](https://github.com/makalega68-source/son-harf/actions/runs/52164355228) geçti. Turnuva kelimeleri kanonikleştirilir, tekrar/uygunsuz sözlük girdileri ve gerçek kelime/kombo aritmetiği dışındaki puanlar reddedilir. Eski günlük RPC değişmeden 3–7 harf, görev ve kombo aralıklarını denetler. Bu hâlâ tam harf dizisi sunucu ispatı değildir.
- Canlı rollback'li sentetik kimlik kontrolü: şişirilmiş skor ve kombo reddedildi, geçerli aralık mevcut koşu olmadığı için `no_open_run` verdi; yardımcı fonksiyon 0–4 kelime için doğru değerleri üretti. Her iki public RPC anonim kapalı, authenticated açık; private yardımcı anonim ve authenticated kapalı. Güvenlik danışmanı toplamı değişmedi (86 mevcut bulgu). Gerçek kullanıcı verisi yazılmadı. Canlı tam oyunculu turnuva testi ayrı kabul kapısıdır.


## 28 Aralık 2026 — Uyumluluk, kulüp tahtı, kozmetik ve Atölye

Canlı migration geçmişinden doğrulanan ileri migration kayıtları (canlı timestamp, ad):

| Version | Ad |
|---|---|
| `20261228101049` | `restore_archived_theme_equipment` |
| `20261228101100` | `sonharf_timeout_compatibility` |
| `20261228101102` | `sonharf_simultaneous_final_v1` |
| `20261228101104` | `club_throne_v1` |
| `20261228101106` | `retire_individual_throne` |
| `20261228101108` | `club_emblem_v1` |
| `20261228101110` | `club_throne_emblem_snapshots` |
| `20261228122052` | `club_member_management_v1` |
| `20261228122103` | `atelier_personal_weekly_v1` |
| `20261228122105` | `independent_siege_tile_collections` |
| `20261228122107` | `atelier_daily_transcript_v3` |

- Uygulama öncesi 27 profil, 945 envanter, 1.303.374 toplam Son Coin, 1 kulüp/1 üye, 17 günlük Atölye koşusu ve 83 mağaza ürünü; açık Son Harf/Arena karşılaşması yoktu. Sonra profil, bakiye, kulüp/üye ve koşu sayıları aynı; 86 mağaza ürünü ve 951 envanter (mevcut sahip/test grant kuralına göre üç yeni koleksiyon için altı kayıt).
- Gerçek son tarihli 10 sn hazırlık + 10 sn eşzamanlı Son Harf finali iki ayrı sentetik kullanıcı bağlamında canlı RPC ile doğrulandı: gizli kelimeler, yetkisiz erişim, geçersiz kelime, zaman aşımı, doğru kazanan, tekil istatistik.
- 5'e 5 kulüp savaşı on sentetik kimlikle canlı RPC üzerinden doğrulandı: üyelik, roller, arma, on farklı katılımcı, saldırı/savunma, savaşta üye çıkarma engeli, ayrılma/teslim, bölge ve tahta sıralaması.
- Akıl Savaşı: aynı yedi harf, rakibin kelimelerinin gizliliği, ortak kelime sıfır/farklı harf başına 10, tekrar isteği, katılımcı olmayan erişim engeli.
- Mağaza: kesin debit, çift satın alma engeli, arşiv teması ve bağımsız taş görünümü birlikte, varsayılan taşa dönüş, sahiplik ve yetersiz bakiye engeli. Atölye v3: erken bitirme, tekrar, geçersiz kelime, skor şişirme, eski RPC ile bypass engeli, idempotent skor ve özel haftalık rapor.
- Bu kontrollü testler gerçek canlı veritabanında yalnız geçici sentetik kimlikler üzerinde çalıştırıldı; her fixture ve yazım nested transaction rollback ile geri alındı. Bazı testlerde geçici odanın harfleri veya saatleri deterministik sonuç için değiştirildi; gerçek cihazlar arası uçtan uca test değildir.
- Yeni public RPC'ler anonim erişime kapalı; özel resolver istemci erişimine kapalı. Eski sonuçlar ve satın alınmış haklar korunuyor. Atölye v3 kelime ispatı tam rack/task replay değildir.
- Android QA kaynak `30da06c04bbc0c11cf1d63f98a322202ddea3bdc`: [562 birim testi, 9 cihaz kabul testi](https://github.com/makalega68-source/son-harf/actions/runs/52247291659) (hatasız). Pixel 6 / API 35 debug yazılımsal GPU pinch ölçümü 144 frame, median 1134.44 ms, p95 1610.82 ms (önceki percentile tanımı). 60 FPS doğrulanmadı; kare gecikmesi optimizasyonu gerekiyor. 

### Dereceli Atölye turnuvası ve ağ kabulü (28 Aralık devamı)

| Version | Ad | Repo migration |
|---|---|---|
| `20261228124939` | `atelier_ranked_rack_proof_v1` | `20261228018000_atelier_ranked_rack_proof_v1.sql` |
| `20261228124950` | `atelier_ranked_tournament_v2` | `20261228019000_atelier_ranked_tournament_v2.sql` |

- Dereceli rack ve görev dizisi sunucudan deterministik gelir, yedi harf multiplicity, sözlük, tekrar, görev geçişi ve skor sunucuda işlem içinde yeniden oynatılır. Kombolar görsel geri bildirimdir, doğrulanamayan bonus puan değildir. Eski bitmiş koşular ve ayrı legacy sıralaması korunur.
- [İzole SQL kabulü](https://github.com/makalega68-source/son-harf/actions/runs/52297473180) ve [Kotlin/Android derleme kabulü](https://github.com/makalega68-source/son-harf/actions/runs/52297473264) geçti. Canlı rollback fixture testinde tam 460/6 görev skoru, erken/sahte/rack dışı gönderim, eski RPC bypass reddi, tekrarlı XP engeli ve TR/EN/legacy izolasyonu geçti. Canlı gerçek etkinliğin başlangıcı test zamanında pencere kapalı olduğu için bu son kontrollü testte yapılmadı; izole CI başlangıcı kapsadı.
- [Canlı ağ kabulü 52295954085](https://github.com/makalega68-source/son-harf/actions/runs/52295954085) üç bağımsız gerçek Supabase oturumuyla geçti. Yeniden bağlantı, gizlilik, rövanş, kale, kritik saldırı, eşzamanlı final, üç oyunluk seri doğrulandı; üç test hesabı temizlendi. Test sonrası 27 profil, 951 envanter, 1.303.374 bakiye ve 17 günlük kayıt korundu. 10 gerçek cihazla kulüp maçı değildir.
- [Android performans 52295954073](https://github.com/makalega68-source/son-harf/actions/runs/52295954073): 9/9 kabul; aynı emulator koşulunda median 441.67ms, p95 568.71ms, 144 geçerli frame. Öncekine göre ~%61 median iyileşme, fakat 60Hz kare bütçesine giren 0/144. Fiziksel cihaz testi değildir.

- 28 Aralık 16:05 İstanbul: gerçek etkinlik üçüncü aşama kayıt penceresinde canlı rollback testi geçti. İki yeni Türkçe katılımcının aynı değişmez sekiz setlik planı, bağımsız İngilizce planı, yinelenen kayıt ve aşama atlama engeli doğrulandı. Önceki iki aşama test fixture; bütün kimlikler ve plan yazımları geri alındı.
- [İzole on ağ oturumu 52300247581](https://github.com/makalega68-source/son-harf/actions/runs/52300247581) geçti: production arena fonksiyonları disposable PostgREST üzerinden 10 ayrı imzalı JWT, 5+5 takım, on eşzamanlı hamle, tekil retry ve doğru puan, outsider engeli, takım teslimi, bölge/arma/taht sırası. Bu CI hizmeti gerçek hosted Supabase, fiziksel cihaz veya gerçek oyuncu hesabı değildir; canlı rollback ve 3 gerçek Supabase oturumlu testin tamamlayıcısıdır.


### Dört haftalık kulüp ligi ve Android kabulü (28 Aralık devamı)

| Version | Ad | Repo migration |
|---|---|---|
| `20261228132200` | `club_season_v1` | `20261228162000_club_season_v1.sql` |

- [İzole sezon SQL kabulü](https://github.com/makalega68-source/son-harf/actions/runs/52303325116) geçti: dört haftalık galibiyetler, yalnız ödüllü kulüp savaşı, bölge eşitlik bozucu, boş ve berabere sezon, şampiyon snapshot, yetki sınırları. Canlı migration eklenti olarak uygulandı; canlı üye bağlamında sezon okuma ve anonim/istemci yazma engeli rollback içinde doğrulandı; yeni gerçek savaş oluşturulmadı.
- [Android cihaz kabulü 52303325149](https://github.com/makalega68-source/son-harf/actions/runs/52303325149): 567 birim testi, 11 gerçek emulator instrumentation testi, sıfır hata. Akıl Savaşı AI 60 saniye, tekrarlanan harf seçme/çıkarma ve sonuç; iki tema üzerinde mağaza taşlarının gerçek maçta görünümü; kulüp harita geçişi, tema ve final testleri. Son 144 kare ölçümü median 835.012ms p95 987.920ms, 0/144 60Hz bütçesinde. Önceki 415.90ms median ölçümü tekrarlanmadı, yazılımsal GPU ortam skoru değişken; fiziksel Android cihazda 60 FPS henüz doğrulanmadı.

## 28 Aralık 2026 — özel arena raporu ve Unicode eşitliği

- Canlı version `20261228180621`, ad `tahti_personal_weekly_v1`: `supabase/migrations/20261228175000_tahti_personal_weekly_v1.sql`. Beş arena formatının yalnız giriş yapmış kullanıcının, seçili dilde, son 7 ve önceki 7 günde tamamlanmış gerçek-rakip sonuçlarını sunucu saatiyle hesaplayan salt okunur rapor. [İzole SQL kabul 52353755342](https://github.com/makalega68-source/son-harf/actions/runs/52353755342) geçti: iki dönem sınırı, beraberlik, dil ayrımı, iptal/tek taraf/bekleme kaydı dışlama, başka hesap gizliliği ve anon erişim engeli. Canlı rollback'li okuma testi ve ACL doğrulandı. Kulüp kişisel katılımı kulüp ligi puanı değildir.
- Canlı version `20261228181341`, ad `dictionary_nfc_parity_v1`: `supabase/migrations/20261228182000_dictionary_nfc_parity_v1.sql`. [İzole SQL kabul 52355447661](https://github.com/makalega68-source/son-harf/actions/runs/52355447661) geçti. Mevcut 61.742 Türkçe ve 79.063 İngilizce aktif oyun kelimesinin yeni normalleştirmeyle hiçbiri değişmedi; uygulama öncesi üç canlı oyun kuyruğunda bekleyen/oynanan oda yoktu. Canlı kabul: ayrıştırılmış çilek, görünmez karakterli kalem ve ICE geçerli; İngilizce İCE geçersiz karakter olarak reddedildi. Sözlük kaynakları ve içeriği, skorlar ve hesaplar değişmedi.

### 28 Aralık — Android kuşatma malzemesi ve performans kontrolü
[Android cihaz QA 52352858087](https://github.com/makalega68-source/son-harf/actions/runs/52352858087) geçti: 572 birim testi (0 failure/error, 2 dış kaynak koşulu bu akışta skipped; 52352277326 ve 52352277447 ayrı akışlarda geçti), 12 gerçek Android emülatör instrumentation testi. Yedi tema final/acil skor, tekrarlanan harfler, Atölye 60 sn AI tamamlanması, yeni mekanik pres, altı gerçek premium taş/tahta kombinasyonu, siyah/ceviz/klasik pinç ve seçim kontrolü. Yerleşme sonrası altı taş ekranı görsel olarak incelendi.
Yazılımsal GPU ölçümünde klasik 144 kare p50 579,12 ms / p95 729,19 ms; siyah 70 kare p50 543,27 ms / p95 695,36 ms; ceviz 70 kare p50 619,01 ms / p95 663,99 ms. Önceki klasik örneği p50 835,01 ms idi; farklı CI çalıştırmaları değişken. Hiçbir ölçüm 60 Hz hedefini doğrulamıyor. Sonraki optimizasyon raster cache'i sadece görünür soket durumuna bağlar, ownership değişimlerinde aynı rasteri korur ve cached board üzerinde ikinci RenderNode oluşturmaz. Fiziksel düşük donanım FPS testi halen açık, bu emülatör rakamları gerçek telefona genellenmez.
