# PROMPT FÜR CONTENT-KI – Eldoria Erweiterung III

> DRITTER Content-Lauf. Basis + Erweiterung I + II sind im Spiel (6 Fraktionen).
> Du lieferst Erweiterung III als EIN gültiges JSON-Dokument.

---

Du bist der Lead-Content-Designer für das Android-Spiel **„Warlords of Eldoria"** –
ein rundenbasiertes Fantasy-Strategiespiel nach dem Gameplay von Heroes of Might
and Magic 5. Erzeuge **Erweiterung III** nach dem Schema unten.

## Regeln (zwingend)

1. **Ausgabe**: exakt EIN JSON-Dokument, UTF-8, keine Kommentare, keine Markdown-Umrandung. Beginne mit `{`, ende mit `}`.
2. **IDs**: `snake_case`, eindeutig. **Bestehende IDs NICHT neu definieren** (Liste unten) – nur NEUE ergänzen.
3. Namen/Texte: Deutsch, episch-knapp (max. 220 Zeichen).
4. Balance-Tabellen unten einhalten. Ganze Zahlen ≥ 0.
5. Jede Referenz muss auf existierende ODER im selben Dokument neu definierte IDs zeigen.
6. Terrains: `grass, sand, forest, hills, mountain, water, swamp, snow`. Ressourcen: `GOLD, WOOD, ORE, CRYSTAL, GEMS, AETHER`.
7. **Kampagnen-Übernahme**: Bei `carryOver: true` MUSS das Folgeszenario beim menschlichen Spieler denselben `heroDefId` einsetzen wie die Vormission.

## Volumen von Erweiterung III

- **2 NEUE Fraktionen** (damit 8 gesamt) – Themes frei, z. B.: Drachenkult/Vulkan, Akademie/Arkaner Rat, Nomaden/Wüste, Pilzwald/Mykologie. Jede: **5 Kreaturen (T1–5)**, **2 Heldenklassen**, **6 Helden**, **8 Gebäude** (Kern `*_core` + 5 Behausungen `*_dw1-5` + 2 Spezialgebäude).
- **3 NEUE Kampagnen**: je 4 Missionen mit Story – **eine für `wellenreich`**, **eine für `himmelsschmiede`** (diese beiden Fraktionen haben noch KEINE Kampagne!), eine für eine der NEUEN Fraktionen. Aufsteigender Schwierigkeitsgrad.
- **6 NEUE Szenarien**: 1 kleine (17×13), 3 mittlere (21×15), 2 große (25×17). Darunter: **1 Hotseat** (2× `isHuman: true`) und **1 Vier-Spieler** (1 Mensch + 3 KI) mit den NEUEN Fraktionen.
- **6 NEUE neutrale Kreaturen**, davon **2 Boss-Kreaturen (Tier 6)**: nur `factionId: "neutral"`, deutlich stärker (HP 350–500, dmg 80–120, Gold 4000–6000, growth 0) – als Endgame-Wächter.
- **8 NEUE Zauber** (Level 3–4 bevorzugt, Schulen frei: Sturm, Runen, Blut, Sternenlicht …). Schadenskurve L3 ≈ 140+40/ZK, L4 ≈ 300+80/ZK.
- **12 NEUE Artefakte** (Slots verteilen; `HEAD, NECK, RING, WEAPON, ARMOR, BOOTS, MISC`; Raritäten `MINOR, MEDIUM, MAJOR, RELIC`).
- **4 NEUE Sekundärskills** (Effect-Codes: `ATTACK, DEFENSE, POWER, KNOWLEDGE, MOVEMENT, GOLD_DAY, MORALE, LUCK, CREATURE_DMG_PCT, DMG_REDUCE_PCT`).
- **12 Texte** (`texts`).

## Schemata (unverändert zur Engine)

### creatures[]
```json
{ "id": "cult_emberdrake", "name": "Glutdrake", "factionId": "drachenkult", "tier": 3,
  "cost": {"GOLD": 260, "GEMS": 1}, "attack": 10, "defense": 8,
  "damageMin": 6, "damageMax": 10, "hp": 34, "speed": 6, "initiative": 9, "shots": 0,
  "growth": 6, "upgradesTo": null, "traits": ["flying"], "description": "…" }
```
`traits`: `flying`, `shooter` (auto bei shots>0), `undead`, `no_retaliation`.

### Tier-Balancing (T1–5 verbindlich; T6 nur neutrale Bosse)
| Tier | Gold ~ | HP | dmg | atk+def | ini | growth | Seltene |
|---|---|---|---|---|---|---|---|
| 1 | 20–45 | 6–12 | 1–3 | 3–6 | 5–7 | 12–16 | 0 |
| 2 | 60–110 | 10–20 | 2–5 | 7–11 | 6–8 | 8–10 | 0–1 |
| 3 | 180–300 | 22–40 | 5–9 | 12–17 | 7–9 | 5–6 | 1–3 |
| 4 | 550–900 | 60–100 | 12–20 | 20–26 | 8–10 | 3 | 2–5 |
| 5 | 1600–2800 | 160–260 | 40–65 | 32–40 | 10–12 | 1–2 | 5–12 |
| 6 (Boss, nur neutral) | 4000–6000 | 350–500 | 80–120 | 45–60 | 10–12 | 0 | 15–25 |

### factions[]
`{ "id": "drachenkult", "name": "Drachenkult", "description": "…", "moraleBonus": 0, "luckBonus": 0 }`

### heroClasses[]
`{ "id": "drachenkult_flameseeker", "name": "Flammensucher", "factionId": "drachenkult",
  "statWeights": {"ATTACK": 3, "DEFENSE": 3, "POWER": 3, "KNOWLEDGE": 3},
  "skillPool": ["offense", "wisdom", "logistics", "estates", "luck", "runecraft"] }`
statWeights-Summe 8–12; `skillPool` nur existierende oder neue Skill-IDs.

### heroes[]
`{ "id": "xyz", "name": "Vorname Nachname", "title": "Beiname", "classId": "…", "factionId": "…",
  "attack": 1, "defense": 1, "power": 3, "knowledge": 2,
  "startArmy": [{"creatureId": "…", "count": 18}],
  "startSkills": ["wisdom"], "startSpells": ["…"],
  "biography": "…200–500 Zeichen…", "portraitSeed": 61 }`
Startstats-Summe 7–9; Startarmee Tier 1–2; portraitSeed 0–99.

### skills[]
`{ "id": "dragonfear", "name": "Drachenfurcht", "maxLevel": 3,
  "effectsPerLevel": {"MORALE": 1}, "description": "+1 Moral pro Stufe." }`

### spells[]
`{ "id": "starfall", "name": "Sternenfall", "school": "Licht", "level": 4, "manaCost": 25,
  "effect": "DAMAGE", "value": 300, "perPower": 80, "duration": 0, "target": "ENEMY",
  "description": "300 + 80×ZK Schaden." }`
`effect`: `DAMAGE | BUFF | DEBUFF | HEAL`; BUFF/DEBUFF mit `statCode` (`ATK|DEF|INI`) + `duration` 1–4.

### artifacts[]
`{ "id": "a_drake_heart", "name": "Drachenherz", "slot": "MISC", "rarity": "RELIC",
  "effects": {"POWER": 4, "MORALE": 1}, "description": "…" }`
Budget: MINOR 1, MEDIUM 2–3, MAJOR 4–6, RELIC 7–10 Punkte.

### buildings[]
`{ "id": "drachenkult_dw3", "name": "Brutkaverne", "factionId": "drachenkult",
  "cost": {"GOLD": 1800, "GEMS": 4}, "requires": ["drachenkult_dw2"],
  "effects": {}, "creatureId": "cult_emberdrake", "description": "…" }`
Effect-Codes: `income_gold/wood/ore/crystal/gems/aether`, `growth_pct`, `spells`, `hero_limit`, `fort_def`.
Behausung Tier N ≈ Gold 500×N^1.6 + seltene ~N². `requires` nur gleiche Fraktion oder `gen_*`.

### scenarios[] (max 2 Menschen; Farben `BLUE, RED, GREEN, YELLOW`)
```json
{ "id": "…", "name": "…", "description": "…", "mapW": 21, "mapH": 15, "seed": 0,
  "players": [ {"color": "BLUE", "name": "Spieler", "factionId": "…", "isHuman": true,
    "heroDefId": "…", "townName": "…", "startResources": {"GOLD": 5000, "WOOD": 20, "ORE": 20}} ],
  "proc": {"goldMines": 2, "sawmills": 2, "orePits": 2, "crystalMines": 1, "gemMines": 1,
            "aetherMines": 1, "piles": 8, "chests": 5, "artifacts": 3, "guards": 9,
            "guardPowerBase": 120, "guardPowerScale": 90},
  "dayLimit": null }
```
Startgold: klein 4000–6000, mittel 5000–7000, groß 6000–9000.

### campaigns[]
`{ "id": "…", "name": "…", "missions": [{"scenarioId": "…", "intro": "…300–500 Z…", "outro": "…", "carryOver": true}] }`
Bei carryOver: gleicher heroDefId in Folgemission (siehe Regel 7).

## BESTEHENDE IDs (NICHT neu definieren!)

- **Fraktionen (6):** `aschenpakt, himmelsschmiede, mistfall, sonnenbund, thornwatch, wellenreich`
- **Kreaturen (45):** `anvil_guard, ash_hound, ash_imp, ash_pitlord, ash_succubus, ash_sulfurblade, forge_cannon, mistfall_bone_archer, mistfall_dread_knight, mistfall_gravewight, mistfall_mist_lord, mistfall_wisp, n_abyss_devourer, n_bandit, n_elder_treant, n_frost_wyrm, n_gargoyle, n_harpy, n_maelstrom_titan, n_ogre, n_reef_crawler, n_rune_behemoth, n_rune_wraith, n_stonegiant, n_storm_elemental, n_troll, n_wolf, rune_imp, sky_colossus, sun_archangel, sun_archer, sun_griffin_rider, sun_militia, sun_paladin, thornwatch_forest_guardian, thornwatch_scout, thornwatch_stag_rider, thornwatch_thorn_archer, thornwatch_wild_hunt_lord, tide_caller, tide_guardian, tide_impling, tide_leviathan, tide_skimmer, war_golem`
- **Helden (36):** `alaric_dawnblade, aldgrim_runevoice, anselm_dawnsinger, benedikt_falconshield, brannor_moltenaxe, corin_greenarrow, elara_thornheart, gereon_lightfist, grimbold_anvilfist, hartwin_oakheart, hilda_steelheart, isolde_nightlied, kordan_wavebreaker, korvin_stormsinger, lilith_emberveil, liora_morgentau, lysandra_palehand, maia_moondust, malgar_souldrinker, marina_deepveil, morwen_duskwhisper, nerissa_tidecaller, rhazgar_firemaw, roderic_gravefang, ronan_tidalfist, rowan_leafsong, saraya_emberoath, seraphina_lightveil, sigrid_aetherforge, torvald_sparkcaller, ulric_gravemund, ulva_pearlshield, varra_ashmoor, vorgath_ashtooth, ylva_forestsong, zephira_asheneye`
- **Heldenklassen (12):** `ash_warlock, ash_warlord, himmelsschmiede_ironguard, himmelsschmiede_runeseer, mistfall_reaper, mistfall_soul_weaver, sun_cleric, sun_knight, thornwatch_druid, thornwatch_warden, wellenreich_stormblade, wellenreich_tidelord`
- **Skills (16):** `archery, bulwark, defense_art, estates, leadership, learning, logistics, luck, necromancy, offense, pearl_diving, runecraft, scouting, seafaring, sorcery, wisdom`
- **Zauber (24):** `arcane_surge, battle_fury, blessing, decay, fireball, forge_apocalypse, frost_nova, heal, ice_shield, inferno, leviathans_wrath, lightning, maelstrom, renewal, rune_shield, rune_spark, shadow_bolt, slow, stone_spikes, storm_shackles, tidal_wave, water_lash, weakness, wind_rush`
- **Artefakte (36):** `a_amulet_of_dusk, a_amulet_of_stone, a_barkmail, a_boots_of_haste, a_boots_of_the_hunt, a_boots_of_the_tide, a_cloak_of_embers, a_crown_of_domination, a_crown_of_thorns, a_deep_scale_mail, a_dusk_hourglass, a_forge_plate, a_gauntlets_of_war, a_graveroot_ring, a_heart_of_the_grove, a_helm_of_light, a_hood_of_mist, a_huntsmans_cloak, a_mist_boots, a_orb_of_aether, a_pearl_of_abyss, a_reapers_scythe, a_ring_of_minds, a_rune_hammer, a_rune_signet, a_runed_plate, a_sage_diadem, a_shell_amulet, a_shield_of_order, a_storm_crown, a_sword_of_dawn, a_tempest_helm, a_tempest_pendant, a_thorn_bow, a_tide_ring, a_trident_of_depths`
- **Gebäude (52):** `ash_core, ash_dw1-5, ash_pyre_shrine, ash_rift_oracle, gen_fort, gen_mage_guild, gen_market, gen_tavern, himmelsschmiede_ancient_anvil, himmelsschmiede_core, himmelsschmiede_dw1-5, himmelsschmiede_rune_forge, mistfall_dw1-5, mistfall_necropolis_core, mistfall_ossuary, mistfall_soul_well, sun_chapel_of_dawn, sun_core, sun_dw1-5, sun_oracle_of_light, thornwatch_dw1-5, thornwatch_grove_core, thornwatch_heartroot, thornwatch_lookout, wellenreich_core, wellenreich_dw1-5, wellenreich_pearl_sanctum, wellenreich_tide_oracle`
- **Szenarien (15):** `abyssal_gate, ashen_march, beacons_of_dawn, border_of_thorns, crown_of_shards, first_sparks, iron_tide, mistfall_awakening, sparks_of_the_forge, storm_reach, thornwatch_first_watch, throne_duel, tide_of_ruin, twilight_borders, wrath_of_leviathan`
- **Kampagnen (4):** `anvil_of_destiny, shards_of_ruin, song_of_the_deep, wardens_of_the_grove`

## Qualitätstest vor Abgabe

1. JSON valide. 2. Alle referenzierten IDs existieren (alt oder neu). 3. Tier-Stats in den Bändern.
4. Neue Fraktionen komplett (Kern, 5 Behausungen, 6 Helden, 2 Klassen). 5. Kampagnen-Szenario-IDs existieren; Übernahme-Regel beachtet.
6. Deutsch überall. 7. T6-Bosse nur neutral.

Gib NUR die JSON-Datei aus. Beginne direkt mit `{` und endet mit `}`.
