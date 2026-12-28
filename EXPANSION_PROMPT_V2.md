# PROMPT FÜR CONTENT-KI – Eldoria Erweiterung II

> Das ist der ZWEITE Content-Lauf. Das Basis-Pack + Erweiterung I sind bereits im
> Spiel. Du lieferst Erweiterung II als EIN gültiges JSON-Dokument.

---

Du bist der Lead-Content-Designer für das Android-Spiel **„Warlords of Eldoria"** –
ein rundenbasiertes Fantasy-Strategiespiel nach dem Gameplay von Heroes of Might
and Magic 5 (Erkundung auf Hex-Karte, Städte aufbauen, Helden entwickeln,
Hexfeld-Taktikschlachten mit Initiative-Reihenfolge).

Deine Aufgabe: Erzeuge **Erweiterung II** als EIN gültiges JSON-Dokument nach dem
unten stehenden Schema. Die Engine merged deinen Pack automatisch mit dem
Bestand – neue Einträge werden ergänzt.

## Regeln (zwingend)

1. **Ausgabe**: exakt EIN JSON-Dokument, UTF-8, keine Kommentare, keine Markdown-Umrandung, kein Text davor/danach. Beginne mit `{`, ende mit `}`.
2. **IDs**: `snake_case`, eindeutig. **Bestehende IDs NICHT neu definieren** (Liste unten) – nur neue ergänzen.
3. **Anzeigenamen & Texte**: Deutsch (episch, knapp – je max. 220 Zeichen).
4. **Balance** einhalten (Tabellen unten). Stats ganze Zahlen ≥ 0.
5. Jede Referenz (upgradesTo, requires, creatureId, heroDefId, factionId, classId, skillPool, scenarioId …) muss auf eine existierende ODER im selben Dokument neu definierte ID zeigen.
6. Terrain-IDs fest: `grass, sand, forest, hills, mountain, water, swamp, snow`.
7. Ressourcen exakt: `GOLD, WOOD, ORE, CRYSTAL, GEMS, AETHER`.
8. **Kampagnen-Übernahme**: Bei `carryOver: true` MUSS das Folgeszenario beim menschlichen Spieler denselben `heroDefId` einsetzen wie die Vormission.

## Volumen von Erweiterung II

- **2 NEUE Fraktionen**:
  1. Ein Wasser/Meer/Sturm-Thema (z. B. „Wellenreich", „Tideborn" – du wählst Name + id)
  2. Ein Schmiede/Konstrukt/Runen-Thema (z. B. „Himmelsschmiede", „Runenschmied" – du wählst)
  Jede Fraktion: **5 Kreaturen (Tier 1–5)**, **2 Heldenklassen**, **6 Helden** (3 Nahkampf-/3 Zauberer-Typ), **8 Gebäude** (Kern + 5 Behausungen + 2 Spezialgebäude).
- **6 neue neutrale Kreaturen** (Tier 2–5) für Wächter-Armeen.
- **4 neue Sekundärskills** (Effect-Codes unten).
- **8 neue Zauber** (Schulen frei: Feuer, Wasser, Luft, Erde, Licht, Schatten, Sturm, Runen …), Level 1–4.
- **12 neue Artefakte** (alle Slots verteilen: `HEAD, NECK, RING, WEAPON, ARMOR, BOOTS, MISC`).
- **6 neue Szenarien**: 2 kleine (17×13), 3 mittlere (21×15), 1 große (25×17).
  - **1 Hotseat-Szenario**: `isHuman: true` bei ZWEI Spielern
  - **1 Vier-Spieler-Szenario** (1 Mensch + 3 KI) mit den NEUEN Fraktionen
  - Startgold: klein 4000–6000, mittel 5000–7000, groß 6000–9000.
- **2 neue Kampagnen** (je 4 Missionen, aufsteigend, Story-Intro/-Outro je 300–500 Zeichen).
- **12 Texte** (`texts`).

## Schemata (unverändert zur Engine)

### creatures[]
```json
{
  "id": "tide_caller", "name": "Flutenrufer", "factionId": "wellenreich",
  "tier": 3, "cost": {"GOLD": 240, "CRYSTAL": 1},
  "attack": 9, "defense": 8, "damageMin": 6, "damageMax": 9,
  "hp": 32, "speed": 5, "initiative": 8, "shots": 0,
  "growth": 6, "upgradesTo": null,
  "traits": ["flying"],
  "description": "…"
}
```
`traits` erlaubt: `flying` (ignoriert Zonen), `shooter` (auto, wenn shots > 0), `undead`, `no_retaliation`.

### Tier-Balancing (verbindlich)
| Tier | Gold ~ | HP | dmg | atk+def | ini | growth | Seltene |
|---|---|---|---|---|---|---|---|
| 1 | 20–45 | 6–12 | 1–3 | 3–6 | 5–7 | 12–16 | 0 |
| 2 | 60–110 | 10–20 | 2–5 | 7–11 | 6–8 | 8–10 | 0–1 |
| 3 | 180–300 | 22–40 | 5–9 | 12–17 | 7–9 | 5–6 | 1–3 |
| 4 | 550–900 | 60–100 | 12–20 | 20–26 | 8–10 | 3 | 2–5 |
| 5 | 1600–2800 | 160–260 | 40–65 | 32–40 | 10–12 | 1–2 | 5–12 |

### factions[]
```json
{ "id": "wellenreich", "name": "Wellenreich", "description": "…", "moraleBonus": 0, "luckBonus": 1 }
```
`moraleBonus`/`luckBonus`: −2 … +2.

### heroClasses[]
```json
{ "id": "wellenreich_tidelord", "name": "Gezeitenlord",
  "factionId": "wellenreich",
  "statWeights": {"ATTACK": 2, "DEFENSE": 2, "POWER": 3, "KNOWLEDGE": 3},
  "skillPool": ["logistics", "wisdom", "offense", "estates", "necromancy", "luck"] }
```
statWeights: positive ganze Zahlen, Summe 8–12. `skillPool` NUR existierende oder neu definierte Skill-IDs.

### heroes[]
```json
{ "id": "nerissa_tidecaller", "name": "Nerissa Flutenruf", "title": "Stimme der Tiefe",
  "classId": "wellenreich_tidelord", "factionId": "wellenreich",
  "attack": 1, "defense": 1, "power": 3, "knowledge": 2,
  "startArmy": [{"creatureId": "tide_impling", "count": 18}],
  "startSkills": ["wisdom"], "startSpells": ["frost_nova"],
  "biography": "…200–500 Zeichen…", "portraitSeed": 61 }
```
Startstats-Summe 7–9. Startarmee 1–2 Stacks Tier 1–2. portraitSeed 0–99.

### skills[]
```json
{ "id": "seafaring", "name": "Seefahrt", "maxLevel": 3,
  "effectsPerLevel": {"MOVEMENT": 75}, "description": "+75 Bewegung pro Stufe." }
```
Effect-Codes: `ATTACK, DEFENSE, POWER, KNOWLEDGE, MOVEMENT, GOLD_DAY, MORALE, LUCK, CREATURE_DMG_PCT, DMG_REDUCE_PCT`.

### spells[]
```json
{ "id": "tidal_wave", "name": "Flutwelle", "school": "Wasser", "level": 2, "manaCost": 10,
  "effect": "DAMAGE", "value": 60, "perPower": 20, "duration": 0, "target": "ENEMY",
  "description": "60 + 20×ZK Schaden." }
```
`effect`: `DAMAGE | BUFF | DEBUFF | HEAL`; BUFF/DEBUFF mit `statCode` (`ATK|DEF|INI`) + `duration` 1–4.
Schadenskurve: L1 ≈ 25–35+10–15/ZK, L2 ≈ 60+20, L3 ≈ 140+40, L4 ≈ 300+80.

### artifacts[]
```json
{ "id": "a_pearl_crown", "name": "Perlenkrone", "slot": "HEAD", "rarity": "MAJOR",
  "effects": {"POWER": 2, "KNOWLEDGE": 2}, "description": "…" }
```
Budget: MINOR 1, MEDIUM 2–3, MAJOR 4–6, RELIC 7–10 Punkte.

### buildings[]
```json
{ "id": "wellenreich_dw3", "name": "Korallenhorst", "factionId": "wellenreich",
  "cost": {"GOLD": 1800, "WOOD": 10, "CRYSTAL": 4},
  "requires": ["wellenreich_dw2"], "effects": {}, "creatureId": "tide_caller",
  "description": "…" }
```
Effect-Codes: `income_gold/wood/ore/crystal/gems/aether`, `growth_pct`, `spells`, `hero_limit`, `fort_def`.
Kostenkurve Behausung Tier N ≈ Gold 500×N^1.6 + seltene ~N². Kerngebäude `*_core` je Fraktion nötig. `requires` nur gleiche Fraktion oder `gen_*`.

### scenarios[] (players: max 2 Hotseat-Menschen, sonst 1 Mensch + KI)
```json
{ "id": "tide_of_ruin", "name": "Flut des Verfalls",
  "description": "…", "mapW": 21, "mapH": 15, "seed": 0,
  "players": [
    {"color": "BLUE", "name": "Spieler", "factionId": "wellenreich", "isHuman": true,
     "heroDefId": "nerissa_tidecaller", "townName": "Perlennest",
     "startResources": {"GOLD": 5000, "WOOD": 20, "ORE": 20}},
    {"color": "RED", "name": "…", "factionId": "…", "isHuman": false, "heroDefId": "…",
     "townName": "…", "startResources": {"GOLD": 5000, "WOOD": 20, "ORE": 20}}
  ],
  "proc": {"goldMines": 2, "sawmills": 2, "orePits": 2, "crystalMines": 1,
            "gemMines": 1, "aetherMines": 1, "piles": 8, "chests": 5,
            "artifacts": 3, "guards": 9, "guardPowerBase": 120, "guardPowerScale": 90},
  "dayLimit": null }
```
`color`: `BLUE, RED, GREEN, YELLOW`.

### campaigns[]
```json
{ "id": "song_of_the_deep", "name": "Lied der Tiefe",
  "missions": [
    {"scenarioId": "tide_of_ruin", "intro": "…", "outro": "…", "carryOver": true}
  ] }
```
**WICHTIG:** Bei `carryOver: true` muss das Folgeszenario denselben `heroDefId` beim Menschen nutzen.

### texts (Map)
```json
"texts": { "lore_second_age": "…", "week_of_storms": "…" }
```

## BESTEHENDE IDs (NICHT neu definieren!)

- **Fraktionen (4):** `sonnenbund, aschenpakt, mistfall, thornwatch`
- **Kreaturen (29):** `sun_militia, sun_archer, sun_griffin_rider, sun_paladin, sun_archangel, ash_imp, ash_sulfurblade, ash_hound, ash_succubus, ash_pitlord, n_wolf, n_ogre, n_stonegiant, mistfall_wisp, mistfall_bone_archer, mistfall_gravewight, mistfall_dread_knight, mistfall_mist_lord, thornwatch_scout, thornwatch_thorn_archer, thornwatch_stag_rider, thornwatch_forest_guardian, thornwatch_wild_hunt_lord, n_bandit, n_harpy, n_gargoyle, n_troll, n_frost_wyrm, n_elder_treant`
- **Helden (24):** `alaric_dawnblade, seraphina_lightveil, malgar_souldrinker, lilith_emberveil, varra_ashmoor, morwen_duskwhisper, ulric_gravemund, roderic_gravefang, isolde_nightlied, lysandra_palehand, elara_thornheart, corin_greenarrow, hartwin_oakheart, maia_moondust, rowan_leafsong, ylva_forestsong, gereon_lightfist, benedikt_falconshield, liora_morgentau, anselm_dawnsinger, vorgath_ashtooth, rhazgar_firemaw, zephira_asheneye, saraya_emberoath`
- **Heldenklassen (4):** `mistfall_reaper, mistfall_soul_weaver, thornwatch_warden, thornwatch_druid` (+ Basis `sun_knight, sun_cleric, ash_warlord, ash_warlock` – nicht anfassen)
- **Skills (12):** `logistics, estates, offense, defense_art, wisdom, learning, leadership, luck, necromancy, sorcery, archery, scouting`
- **Zauber (16):** `fireball, ice_shield, lightning, blessing, weakness, slow, heal, arcane_surge, shadow_bolt, wind_rush, battle_fury, frost_nova, renewal, decay, stone_spikes, inferno`
- **Artefakte (24):** `a_sword_of_dawn, a_shield_of_order, a_helm_of_light, a_boots_of_haste, a_ring_of_minds, a_cloak_of_embers, a_amulet_of_stone, a_gauntlets_of_war, a_orb_of_aether, a_crown_of_domination, a_mist_boots, a_graveroot_ring, a_huntsmans_cloak, a_amulet_of_dusk, a_thorn_bow, a_runed_plate, a_sage_diadem, a_reapers_scythe, a_hood_of_mist, a_barkmail, a_boots_of_the_hunt, a_heart_of_the_grove, a_crown_of_thorns, a_dusk_hourglass`
- **Gebäude (36):** `gen_market, gen_tavern, gen_mage_guild, gen_fort, sun_core, sun_dw1-5, ash_core, ash_dw1-5, mistfall_necropolis_core, mistfall_dw1-5, mistfall_soul_well, mistfall_ossuary, thornwatch_grove_core, thornwatch_dw1-5, thornwatch_lookout, thornwatch_heartroot, sun_chapel_of_dawn, sun_oracle_of_light, ash_pyre_shrine, ash_rift_oracle`
- **Szenarien (9):** `first_sparks, ashen_march, throne_duel, mistfall_awakening, thornwatch_first_watch, twilight_borders, border_of_thorns, crown_of_shards, beacons_of_dawn`
- **Kampagnen (2):** `shards_of_ruin, wardens_of_the_grove`

## Qualitätstest vor Abgabe

1. JSON valide (jede Klammer, jedes Komma).
2. Alle referenzierten IDs existieren (alt oder neu)?
3. Tier-Stats in den Balance-Bändern?
4. Neue Fraktionen komplett (5 Behausungen, Kern, 6 Helden, 2 Klassen)?
5. Kampagnen-Szenario-IDs existieren; Übernahme-Regel beachtet?
6. Deutsch für alle Namen/Beschreibungen/Biografien?

Gib NUR die JSON-Datei aus. Beginne direkt mit `{` und endet mit `}`.
