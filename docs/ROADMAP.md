# Eldoria Warlords – Feature-Vergleich & Roadmap

> Stand: v0.5.0 · Referenz: HoMM 5 (2006) + *Hammers of Fate* (2006) +
> *Tribes of the East* (2007) + HoMM 6 (2011)

## 1. Vergleich mit den Referenztiteln

| Feature | HoMM 5 Basis | HoF | TotE | HoMM 6 | **Eldoria (v0.5)** |
|---|---|---|---|---|---|
| Fraktionen | 6 | +1 (Zwerge) | +1 (Orks) | 5–7 | **6 (8 mit Erw. III)** |
| Kreaturen-Tiers | 7 + Upgrade | – | **2 Upgrades je Einheit** | 3–4, Core/Elite/Champion | **5 (6 für Boss-Neutrale), kein Upgrade-Pfad** |
| Ressourcen | 7 | 7 | 7 | **4** | **6** (bewusst) |
| Städte | Baumbaum, 1 Gebäude/Tag | – | – | vereinfacht | ✅ + Marktplatz, Garnison, Heldenlimit |
| Kreaturen-Rekrutierung | wöchentliches Wachstum | – | – | **feste Pools, sofort** | ✅ wöchentlich (+Festungs-Bonus) |
| Heldensystem | 4 Primär-Stats, Skill-Rad (24 Skills, Fähigkeiten, Rassen-Ultimate) | – | – | Skill-Webs, Dynastie-Talente | ✅ einfach: 4 Stats + Skill-Wahl je Level (16 Skills) |
| Magie | 5 Schulen, Gilde St. 1–5, Zauberspruch-Slots | – | – | Schulen frei | ✅ 24 Zauber, Gilde lehrt L1–2, Heldenzauber 1/Runde |
| Taktikschlacht | Initiative-Leiste, ATB, Vergeltung, Moral/Glück | – | – | vereinfacht | ✅ Initiative-Queue, Vergeltung, Moral/Glück, Warten/Verteidigen, Flieger/Schützen, **Autorechner** |
| Belagerung | Mauern, Tor, Türme, Katapult | – | – | vereinfacht | ❌ (nur Festungs-Verteidigungsbonus) |
| Artefakte | Slots, Sets | Sets | **Artefakt-Sets mit Boni** | Sets, Dynastie-Waffen | ✅ 36–48 Stück, Raritäten, ❌ keine Sets |
| Helden-Flucht/Ergebung | ✅ | – | – | ✅ | ❌ (Held stirbt) |
| Abenteuerobjekte | Minen, Behausungen, **Banken**, Lernsteine, Windmühlen | – | – | AoC-Festungen | ✅ Minen/Haufen/Truhen/Artefakte/Wächter, ❌ Banken/Lernsteine/Behausungen |
| **Caravans** (Truppen-Transport zwischen Städten) | ❌ | ✅ | ✅ | ❌ | ❌ |
| **Alternate Upgrades** | ❌ | ❌ | ✅ | ❌ | ❌ (Feld `upgradesTo` existiert in Engine+Schema!) |
| **Area of Control** (Festung erobert Region) | ❌ | ❌ | ❌ | ✅ | ❌ |
| **Tear of Asha / Gral** | Kampagne | – | ✅ baubar | – | ❌ |
| **Boss-Battles** | ❌ | ❌ | ❌ | ✅ | ❌ (Tier-6-Bosse in Erw. III als Data) |
| **Dynastie-System** (Meta-Progression) | ❌ | ❌ | ❌ | ✅ (Waffen, Talente, Siegel) | ❌ (Kampagnen-Carryover als Mini-Vorform) |
| Tränen/Blut-Reputation | ❌ | ❌ | ❌ | ✅ | ❌ |
| Zufallskarten | RMG | – | – | ✅ | ✅ **(ScenarioGen: Fraktion × Größe × Gegner × Schwierigkeit)** |
| Kampagnen + Held-Übernahme | ✅ | ✅ | ✅ | ✅ + Dynastie | ✅ (4–7 Kampagnen, Carry-Over) |
| Hotseat | ✅ | – | **simultane Züge** | ✅ | ✅ (Spielerwechsel-Dialog) |
| Netzwerk-MP | LAN | ✅ simultan | ✅ | ✅ Conflux (tot) | ❌ (Orion-Codebasis für UDP vorhanden!) |
| Map-Editor | ✅ | ✅ | ✅ | ✅ | ❌ (Szenario-JSON = „Text-Editor") |
| Content-Maschine | Handarbeit | Handarbeit | Handarbeit | Handarbeit | ✅ **Content-KI + Austausch zur Laufzeit** |

## 2. Was Eldoria heute schon BESSER macht

1. **Content-Pipeline**: Fraktionen/Missionen per AI-Prompt erzeugen, live importieren, automatisch engine-getestet (CI) – das hatte keines der Vorbilder
2. **Mobile-first**: 6 Stacks, 11×9-Feld, Autorechner, Touch-Bedienung
3. **Deterministische Engine** (reines Kotlin, seeded RNG) + Auto-Save
4. **Zufallskarte mit Fraktionswahl** sofort spielbar

## 3. Roadmap

> Reihenfolge = Spielwert pro Aufwand. Jede Phase = eine Version + CI-Release.

### 🔥 M1 – v0.6 „Kampf um Tiefe" (Schlachten & Objekte)
- **Belagerungen**: Mauern ( HP je Segment), Tor, 2 Verteidigungstürme als Schützen-Stacks, Sturmleiter/Flieger ignorieren Mauern → nutzt bestehendes `fort_def` weiter
- **Helden-Flucht**: bei verlorener Schlacht → Rückzug in eigene Stadt mit Rumpfarmee statt Tod (Regel: 1× pro Kampf, KI nutzt es auch)
- **Kreaturen-Banken**: Objekt „Bank" (z. B. Drachenhort) mit fixer starker Garnison → großer Gold/Artefakt-Lohn, einmalig
- **Lernsteine/Windmühlen**: einmalige EP/Ressourcen-Objekte (billig, hoher Spielwert)
- **Magiergilden-Stufen 2–4** lehren höhere Zauber (Gebäude-Upgrades `gen_mage_guild_2/3/4`)
- *Tests: Belagerungs-Setup, Flucht-Regel, Bank-Auflösung*

### ⚔️ M2 – v0.7 „Stämme" (Armeen-Tiefe)
- **Alternate Upgrades** (TotE-Kernidee): `upgradesTo` ist bereits in Engine+Content-Schema! Behausungs-Upgrade-Gebäude (`*_up`), Kreatur-Tausch Stadt↔Armee mit Aufpreis
- **Artefakt-Sets**: `setContent` im Pack (Liste von IDs + Bonus-Effekte bei 2/4/voll) + Anzeige im Heldenschirm
- **Caravans** (HoF-Kernidee): Garnison-Truppen reisen pro Tag zwischen eigenen Städten (sichtbarer Karawanen-Held auf der Karte)
- **Skill-Fähigkeiten**: pro Skill 2 wählbare Effekte je Stufe (Skill-Rad-Lite)
- *Content: Erweiterung IV über Content-KI (Sets + Upgrade-Definitionen für alle 8 Fraktionen)*

### 👑 M3 – v0.8 „Herrschaft" (Strategie-Ebene)
- **Area of Control** (H6): Festungs-Objekte erobern Minen im Radius – Verteidigung wird belohnt, Fronten entstehen
- **Tear of Asha** (TotE): legendäres Bauwerk als optionales Siegesziel + extreme Boni – Karten mit „Gral-Jagd"-Regel
- **Boss-Battles**: Bosse (Tier 6) mit Skript-Fähigkeiten (Rundeneffekte: Flächenschaden, Beschörung, Regeneration) – 1 Sonderaktion pro Runde
- **KI 2.0**: Armeen bündeln vor Angriff, Karawanen-Raid, AoC-Priorisierung, Belagerungs-Timing
- *Content: Boss-Kampagne „Der Splitterfürst" (Content-KI, Bosse einsetzbar)*

### 🏛 M4 – v0.9 „Dynastie" (Meta & Multiplayer)
- **Dynastie-System** (H6): persistenter Profil-Speicher – Dynastie-Waffen (XP auf Turnieren), Talente (kleine permanente Boni), Statistiken/Siege, Titel
- **Tränen/Blut**: Ausrichtung nach Spielstil (Zaubern vs. Nahkampf) – schaltet jeweils 2 Talente frei
- **Online-MP**: UDP-DirectPlay (Blaupause: Stellar-Orion-Netzcode im selben Termux-Setup!) – Hotseat bleibt
- *Datenmodell: Dynastie-JSON (erweiterbar, kein Recompile)*

### 🚀 M5 – v1.0 „Release"
- **Map-Editor**: In-App-Editor für Szenario-JSON (Terrain malen, Objekte setzen, Spieler/Fraktionen) + Export/Import/Teilen
- **Kampagnen-Editor**: Missionsketten mit Übernahme-Regeln per UI
- **Tutorial-Mission** + erste 20 Minuten Begleitung
- **Sound & Musik** (Orion hat NativeSoundEngine als Blaupause), Animationen (Angriffs-Wipe, Zauber-Glow)
- **Balancing-Pass** über alle 8 Fraktionen (Autosim: 1000 Kämpfe je Matchup als Test)
- Performance (große Karten 25×17 flüssig), Aufräumen, Doku

### 🤖 Laufend: Content-KI
- **Erweiterung III läuft jetzt** (2 neue Fraktionen, 3 Kampagnen, Bosse, T6-Neutrale)
- Danach: IV (Sets/Upgrades), V (AoC-/Gral-Karten), saisonale Pack-Wellen
- Qualitätskette: `start-content-ai.sh` → JSON-Validierung → Integrationstests → APK (CI) – vollautomatisch

## 4. Bewusste Abweichungen von den Vorbildern

| Vorbild | Eldoria | Grund |
|---|---|---|
| 7 Ressourcen (H5) / 4 (H6) | **6** | Handy-Übersicht |
| 7 Tier + Upgrades ab Tag 1 | **5 Tier, Upgrades erst M2** | Content-Kosten, Progression-Pacing |
| fixes Gral nur Kampagne (H5) | baubar (M3) | Mehspieler-Replaywert |
| Conflux-Online (H6, tot) | P2P-UDP (M4) | kein Server nötig |
