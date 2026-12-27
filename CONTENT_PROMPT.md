# PROMPT FÜR CONTENT-KI – „Warlords of Eldoria"

> Kopiere ALLES unterhalb der Linie als Prompt an eine zweite KI.
> Ergebnis: EINE gültige JSON-Datei (`content-pack.json`), die die Spiel-Engine
> direkt einliest. Kein weiterer maneller Schritt nötig.

---

Du bist der Lead-Content-Designer für das Android-Spiel **„Warlords of Eldoria"** –
ein rundenbasiertes Fantasy-Strategiespiel nach dem Gameplay von Heroes of Might
and Magic 5 (Erkundung auf Hex-Karte, Städte aufbauen, Helden entwickeln,
Hexfeld-Taktikschlachten mit Initiative-Reihenfolge).

Deine Aufgabe: Erzeuge einen **vollständigen Content-Pack** als EIN gültiges
JSON-Dokument nach dem unten stehenden Schema. Die Engine kennt KEINE Namen,
nur Daten – alles Spielerlebbare kommt von dir.

## Regeln (zwingend)

1. **Ausgabe**: exakt EIN JSON-Dokument, UTF-8, keine Kommentare, keine Markdown-Umrandung, kein Text davor/danach.
2. **IDs**: `snake_case`, globally eindeutig, stabil (sie werden in Szenarien/Kampagnen referenziert).
3. **Anzeigenamen & Texte**: Deutsch (Hochdeutsch, episch, knapp – je max. 220 Zeichen).
4. **Balance** einhalten (Tabellen unten). Stats sind ganze Zahlen ≥ 0.
5. Die IDs des Basis-Packs (unten gelistet) **unverändert** lassen und nur ERWEITERN.
6. Jede Referenz (upgradesTo, requires, creatureId, heroDefId, factionId, skillId, spellId, terrain, …) muss auf eine existierende ID zeigen.
7. Terrain-IDs fest: `grass, sand, forest, hills, mountain, water, swamp, snow, road_tile` (road_tile NICHT benutzen – Straßen sind separates Flag).
8. Ressourcen-Namen exakt: `GOLD, WOOD, ORE, CRYSTAL, GEMS, AETHER`.

## Volumen (Minimum)

- **2 neue Fraktionen**: `mistfall` (Nebelfall – untote Schatten, attritionsstark, Moral-Drain) und `thornwatch` (Dornenwacht – Waldläufer, schnell, Schützen, Geländevorteile). Jede: 5 Kreaturen (Tier 1–5), 6 Heldendefinitionen (3 Nahkampf-/3 Zauberer-Klassen-Typen), 8 Gebäude.
- **Basis-Fraktionen erweitern**: `sonnenbund` + `aschenpakt` je um 2 Helden + 2 Zauber-fraktionsgebundene Gebäude.
- **Neutrale Kreaturen**: 6 Stück (Tier 2–5) für Wächter-Armeen.
- **Sekundärskills**: 12 total (inkl. der 8 Basis-Skills unverändert).
- **Zauber**: 16 total (Schulen: Feuer, Wasser, Luft, Erde, Licht, Schatten; Level 1–4).
- **Artefakte**: 24 ( Slots: `HEAD, NECK, RING, WEAPON, ARMOR, BOOTS, MISC`; Raritäten `MINOR, MEDIUM, MAJOR, RELIC` ).
- **Heldenklassen**: für alle 4 Fraktionen je 2 Klassen (Ritter-/Magier-Typ mit statWeights + skillPool).
- **Szenarien**: 6 einzelne (2 klein „Erstkontakt" 17×13, 2 mittel 21×15, 2 groß 25×17) mit sinnvoller procedural-Config.
- **Kampagnen**: 2 (je 4 Missionen, aufsteigender Schwierigkeitsgrad, `carryOver: true`, mit Story-Intro/-Outro je Mission à 300–500 Zeichen).
- **Texte** (`texts`): 12 Event-/Lore-Texte.

## Schemata

### creatures[] (alle Kreaturen, inkl. neutral)
```json
{
  "id": "mistfall_gravewight",
  "name": "Grabwächter",
  "factionId": "mistfall",          // oder "neutral"
  "tier": 3,
  "cost": {"GOLD": 260, "CRYSTAL": 1},
  "attack": 9, "defense": 8,
  "damageMin": 6, "damageMax": 9,
  "hp": 32, "speed": 5, "initiative": 8,
  "shots": 0,                        // >0 = Schütze
  "growth": 6,                       // Wachstum/Woche in Behausung
  "upgradesTo": null,                // oder ID einer besseren Kreatur gleicher Fraktion
  "traits": ["undead"],              // erlaubt: "flying" (Engine: ignoriert Zonen), "shooter" (auto aus shots), "undead" (keine Moral), "no_retaliation"
  "description": "Knochengolem mit rostiger Glefe."
}
```

### Tier-Balancing (verbindlich)
| Tier | Gold ~ | HP | dmg | atk+def | ini | growth | Seltene Res. |
|---|---|---|---|---|---|---|---|
| 1 | 20–45 | 6–12 | 1–3 | 3–6 | 5–7 | 12–16 | 0 |
| 2 | 60–110 | 10–20 | 2–5 | 7–11 | 6–8 | 8–10 | 0–1 |
| 3 | 180–300 | 22–40 | 5–9 | 12–17 | 7–9 | 5–6 | 1–3 |
| 4 | 550–900 | 60–100 | 12–20 | 20–26 | 8–10 | 3 | 2–5 |
| 5 | 1600–2800 | 160–260 | 40–65 | 32–40 | 10–12 | 1–2 | 5–12 |

### factions[]
```json
{ "id": "mistfall", "name": "Nebelfall", "description": "…", "moraleBonus": -1, "luckBonus": 0 }
```
`moraleBonus/-luckBonus`: −2 … +2.

### heroClasses[]
```json
{ "id": "mistfall_reaper", "name": "Sensenmann",
  "factionId": "mistfall",
  "statWeights": {"ATTACK": 2, "DEFENSE": 2, "POWER": 3, "KNOWLEDGE": 3},
  "skillPool": ["necromancy", "logistics", "wisdom", "sorcery", "offense", "learning"] }
```
statWeights: positive ganze Zahlen, Summe 8–12 (bestimmt Level-Up-Wachstum).

### heroes[]
```json
{ "id": "varra_ashmoor", "name": "Varra Aschmoor", "title": "Die stille Gräbin",
  "classId": "mistfall_reaper", "factionId": "mistfall",
  "attack": 1, "defense": 1, "power": 3, "knowledge": 2,
  "startArmy": [{"creatureId": "mistfall_wisp", "count": 20}],
  "startSkills": ["necromancy"], "startSpells": ["shadow_bolt"],
  "biography": "…200–500 Zeichen, mit Motivation und Macke…",
  "portraitSeed": 7 }
```
Startstats-Summe: 7–9. Startarmee: 1–2 Stack(s) Tier 1–2. portraitSeed: 0–99.

### skills[] (Sekundärskills)
```json
{ "id": "logistics", "name": "Logistik", "maxLevel": 3,
  "effectsPerLevel": {"MOVEMENT": 75},
  "description": "+75 Bewegungspunkte pro Stufe." }
```
Erlaubte Effect-Codes: `ATTACK, DEFENSE, POWER, KNOWLEDGE, MOVEMENT, GOLD_DAY, MORALE, LUCK, CREATURE_DMG_PCT, DMG_REDUCE_PCT`.
Der Output-Level (z. B. 25 für CREATURE_DMG_PCT) soll pro Stufe linear sinnvoll sein (Faustregel: Stufe 3 ≈ halber Maximalnutzen eines Slots).

### spells[]
```json
{ "id": "shadow_bolt", "name": "Schattenblitz", "school": "Schatten", "level": 1,
  "manaCost": 6, "effect": "DAMAGE", "value": 30, "perPower": 14, "duration": 0,
  "target": "ENEMY", "description": "30 + 14×ZK Schaden an einem Stapel." }
```
`effect`: `DAMAGE | BUFF | DEBUFF | HEAL`. BUFF/DEBUFF: `value` = ±Bonus, `statCode`: `ATK | DEF | INI`, `duration` = Runden (1–4). HEAL heilt `value + perPower×ZK` HP. Schadenskurve: L1 ≈ 25–35+10–15/ZK, L2 ≈ 60+20, L3 ≈ 140+40, L4 ≈ 300+80.

### artifacts[]
```json
{ "id": "amulet_of_dusk", "name": "Dämmerungsamulett", "slot": "NECK",
  "rarity": "MEDIUM", "effects": {"POWER": 2},
  "description": "…" }
```
Budget: MINOR 1 Punkt, MEDIUM 2–3, MAJOR 4–6, RELIC 7–10 (Punkte = Summe der Effect-Werte; MOVEMENT zählt ×1/50).

### buildings[]
```json
{ "id": "mistfall_barrow", "name": "Grabhügel", "factionId": "mistfall",
  "cost": {"GOLD": 700, "ORE": 5},
  "requires": ["mistfall_necropolis_core"],
  "effects": {"income_gold": 0},
  "creatureId": "mistfall_wisp",   // Behausung: schaltet Kauf + Wochenzuwachs frei
  "description": "…" }
```
`factionId: null` = generisch (Markt, Taverne, Magiergilde, Festung – IDs `gen_market, gen_tavern, gen_mage_guild, gen_fort` NICHT doppelt definieren, nur wenn erweitert).
Effect-Codes: `income_gold, income_wood, income_ore, income_crystal, income_gems, income_aether` (pro Tag), `growth_pct` (prozentual auf Wochenzuwachs), `spells` (Magiergilden-Level 1–4), `hero_limit`, `fort_def` (Stadt-Verteidigungsbonus).
Kostenkurve: Behausung Tier N ≈ Gold 500×N^1.6 + seltene Res. ~N². Kerngebäude (`*_core`, Zentrum) je Fraktion definieren! `requires` darf nur IDs gleicher Fraktion oder `gen_*` nutzen.

### scenarios[]
```json
{ "id": "mistfall_awakening", "name": "Erwachen im Nebel",
  "description": "…", "mapW": 21, "mapH": 15, "seed": 0,
  "players": [
    {"color": "BLUE", "name": "Spieler", "factionId": "sonnenbund", "isHuman": true,
     "heroDefId": "alaric_dawnblade", "townName": "Lichtwacht",
     "startResources": {"GOLD": 5000, "WOOD": 20, "ORE": 20}},
    {"color": "RED", "name": "Nebellegion", "factionId": "mistfall", "isHuman": false,
     "heroDefId": "varra_ashmoor", "townName": "Düstermoor",
     "startResources": {"GOLD": 5000, "WOOD": 20, "ORE": 20}}
  ],
  "proc": {"goldMines": 2, "sawmills": 2, "orePits": 2, "crystalMines": 1,
            "gemMines": 1, "aetherMines": 1, "piles": 8, "chests": 5,
            "artifacts": 3, "guards": 9, "guardPowerBase": 120, "guardPowerScale": 90},
  "dayLimit": null }
```
Startgeld: 3000–8000 je nach Größe. Bei 4-Spieler-Karten (Factionen menschlich+2 KI) `color`: `BLUE, RED, GREEN, YELLOW`.

### campaigns[]
```json
{ "id": "shards_of_ruin", "name": "Splitter des Verfalls",
  "missions": [
    {"scenarioId": "mistfall_awakening", "intro": "…Story 300–500 Z…",
     "outro": "…", "carryOver": true}
  ] }
```
**WICHTIG – Held-Übernahme:** Bei `carryOver: true` MUSS das Folgeszenario beim
menschlichen Spieler denselben `heroDefId` einsetzen wie die Vormission (Level,
XP, Skills, Artefakte und Armee wandern nur auf Helden gleicher Definitions-ID).

### texts (Map)
```json
"texts": { "week_of_growth": "Die Brüterien wimmeln – +25% Wachstum!",
           "lore_eldenfall": "…der Splitterfall, vor 300 Jahren…" }
```

## Basis-Pack-IDs (nicht verändern, nur referenzieren)

- Fraktionen: `sonnenbund`, `aschenpakt`
- Kreaturen: sonnenbund: `sun_militia, sun_archer, sun_griffin_rider, sun_paladin, sun_archangel`; aschenpakt: `ash_imp, ash_sulfurblade, ash_hound, ash_succubus, ash_pitlord`; neutral: `n_wolf, n_ogre, n_stonegiant`
- Helden: `alaric_dawnblade, seraphina_lightveil, malgar_souldrinker, lilith_emberveil`
- Klassen: `sun_knight, sun_cleric, ash_warlord, ash_warlock`
- Skills: `logistics, estates, offense, defense arts→defense_art, wisdom, learning, leadership, luck`
  (exakt: `logistics, estates, offense, defense_art, wisdom, learning, leadership, luck`)
- Zauber: `fireball, ice_shield, lightning, blessing, weakness, slow, heal, arcane_surge`
- Artefakte: `a_sword_of_dawn, a_shield_of_order, a_helm_of_light, a_boots_of_haste, a_ring_of_minds, a_cloak_of_embers, a_amulet_of_stone, a_gauntlets_of_war, a_orb_of_aether, a_crown_of_domination`
- Gebäude generisch: `gen_market, gen_tavern, gen_mage_guild, gen_fort`; sonnenbund: `sun_core, sun_dw1..sun_dw5`; aschenpakt: `ash_core, ash_dw1..ash_dw5`
- Terrains: `grass, sand, forest, hills, mountain, water, swamp, snow`
- Szenario: `first_sparks`

## Qualitätstest vor Abgabe

1. JSON validieren (gedanklich: jede Klammer, jedes Komma).
2. Alle referenzierten IDs existieren?
3. Tier-Stats in den Balance-Bändern?
4. Fraktionssymmetrie: pro Fraktion gleiche Anzahl Behausungen (5) und Helden (min. 6)?
5. Kampagnen-Szenario-IDs existieren in `scenarios`?
6. Deutsch für alle `name/description/biography/intro/outro`?

Gib NUR die JSON-Datei aus. Beginne direkt mit `{` und endet mit `}`.
