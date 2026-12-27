# HoMM5-Gameplay-Analyse – Grundlage für „Warlords of Eldoria"

## 1. Die Ebenen des Spiels

Heroes of Might and Magic 5 läuft auf **drei ineinandergreifenden Ebenen**:

| Ebene | Zyklus | Kernentscheidungen |
|---|---|---|
| **Abenteuerkarte** | 1 Tag = 1 Zug pro Spieler | Wohin bewegen? Was erobern? Was aufsammeln? |
| **Wirtschaft/Stadt** | 1 Gebäude/Tag, Wachstum pro Woche | Bauen vs. Sparen, Kreaturen kaufen, Helden rekrutieren |
| **Taktikschlacht** | Initiative-Reihenfolge | Zielwahl, Warten/Verteidigen, Zaubereinsatz, Moral/Glück |

Das Zeitsystem **Tag → Woche → Monat** verbindet alle Ebenen:
- **Tag**: Einkommen, 1 Gebäudebau pro Stadt, Bewegungspunkte der Helden
- **Woche (7 Tage)**: Kreaturenwachstum in allen Behausungen
- **Monat (4 Wochen)**: Spezielle Ereignisse (Wachstumsboni, Population)

## 2. Die sechs Kernschleifen

1. **Erkunden**: Nebel des Krieges, Helden enthüllen Karte (Sichtweite), finden Rohstoffhaufen, Truhen, Artefakte, Minen, bewachte Schätze.
2. **Erobern**: Minen sichern das Wocheneinkommen (7 Ressourcen: Gold, Holz, Erz, Quecksilber, Schwefel, Kristall, Edelsteine). Rohstoffknappheit erzwingt Prioritäten bei Gebäuden und Armeen.
3. **Aufbauen**: Städte haben einen Gebäudebaum (Behausungen Tier 1–7, Rathaus-Upgrades, Magiergilde, Taverne, Festung). **Limit: 1 Gebäude pro Tag** → Timing ist Strategie.
4. **Rekrutieren**: Helden max. 7 Stacks à Kreaturtyp. Armee = Kombination aus Tieren, Upgrades und Mengen. Helden mieten in der Taverne.
5. **Kämpfen**: Hexfeld-Schlachtfeld, **Initiative-Reihenfolge** (statt Speed-Runden), Stacks greifen an, einmalige Vergeltung pro Runde, Schützen mit begrenzter Munition, Flieger ignorieren Zonengrenzen, Moral (Extrazug/Handlungsausfall) und Glück (Doppelschaden).
6. **Entwickeln**: Helden steigen per XP auf. Primärattribute (Angriff, Verteidigung, Zauberkraft, Wissen) + Sekundärskills (Logistik, Vermögen, Offense …). Zauber aus der Magiergilde, Mana = Wissen × 10.

## 3. Formeln (HoMM5-Kern, für unsere Engine vereinfacht)

- **Schaden**: `mult = 1 ± 0.05 pro Punkt Atk-vs-Def-Differenz` (geclampt), `dmg = Würfelwurf(min..max) × Stackgröße × mult`
- **Verluste**: `neueAnzahl = ceil(restHP / hp)` – Schaden „frisst" sich durch den Stack
- **XP**: ~ `20 XP pro Tier pro getöteter Kreatur`; Levelcurve quadratisch
- **Bewegung**: ~1500 Punkte/Tag, Terrainkosten 75–300 pro Hex
- **Siege**: Gegner-Städte + Helden vernichten ODER Szenario-Ziel

## 4. Was „HoMM-Gefühl" ausmacht (müssen wir kopieren)

- **Papier-zu-Eis-Progression**: Woche 1 Kundschafter-Gefechte → Woche 4+ Armee-Zusammenstöße mit Helden-Entscheidung
- **Wachstumsdilemma**: Behausung X bauen (mehr Truppen nächste Woche) vs. Held stärken (jetzt konkurrieren)
- **Ini-Ordnung im Kampf**: Wer zuerst handelt, gewinnt oft – „Warten" als Taktik-Option
- **Fog of War + bewachte Hotspots**: „Sehe den Berg voll Gold, aber da stehen 30 Oger" → Risiko/Erfolgschance abwägen

## 5. Was wir für Mobile/neu umbauen (nicht kopieren)

| HoMM5 | Warlords of Eldoria | Grund |
|---|---|---|
| 7 Fraktionen × 7 Tier | Start 2 Fraktionen × 5 Tier, data-driven auf 6×7 erweiterbar | Content-Packs |
| 7 Stacks pro Armee | **6 Stacks** | Touchscreen |
| 15×11 Schlachtfeld | **11×9** | Handy-Format |
| 7 Ressourcen | **6** (Gold, Holz, Erz, Kristall, Edelsteine, Äther) | Übersicht |
| Simultan-Turniere, komplexe Skills | deterministische Tag-Schleife, kompakte Skills | Performance/KI |
| Held als „Zauber + Statistik"-Einheit | identisch übernommen! | Herzstück |

## 6. Design-Pfeiler für den Nachfolger

1. **Engine = reines Kotlin** (`:core`), UI = Compose (`:app`), Content = JSON-Packs
2. Alles Content (Fraktionen, Kreaturen, Helden, Zauber, Skills, Artefakte, Gebäude, Szenarien, Kampagnen) ist **austauschbar**, ohne Recompile
3. Kämpfe spielbar ODER per Autorechner lösen
4. KI-Spieler: bewertet Erreichbarkeiten, Eroberungen, Armee-Verhältnisse
