# ⚔️ Eldoria Warlords 1.0 — „Gold-Edition"

> Der HoMM5-Nachfolger für Android: 8 Fraktionen, 21 Szenarien, 7 Kampagnen,
> Hex-3D-Karten bis 41×29, Belagerungen, Boss-Battles, Dynastie, Hotseat,
> Autosim-verifiziertes Balancing (alle 28 Matchups im 30–70 %-Band),
> Content-KI-Pipeline, DE/EN, Sound & generative Musik — in EINER APK.

# ⚔️ Eldoria Warlords

Rundenbasiertes Fantasy-Strategiespiel für Android nach dem Gameplay-Konzept von
**Heroes of Might and Magic 5** – komplett neu aufgebaut als natives APK
(Kotlin + Jetpack Compose).

## Gameplay (implementiert)

| System | Umfang |
|---|---|
| **Abenteuerkarte** | Hex-Karte mit Nebel des Krieges, Terrain-Kosten, Straßen, Pan/Zoom |
| **Objekte** | Minen (6 Typen), Rohstoffhaufen, Truhen (Gold+EP), Artefakte, Wächter-Armeen |
| **Wirtschaft** | 6 Ressourcen, Tageseinkommen aus Städten/Minen/Skills, Wochenzuwachs |
| **Städte** | 1 Gebäude/Tag, Gebäudebaum mit Voraussetzungen, Behausungen T1–T5, Garnison, Tavernen-Helden |
| **Helden** | 4 Attribute, Level-Ups mit Skill-Wahl, 8 Skills, 10 Artefakte, Zauber & Mana |
| **Taktikschlacht** | Hexfeld 11×9, Initiative-Reihenfolge, Vergeltung, Moral/Glück, Warten/Verteidigen, Heldenzauber, **Autorechner**, Kampfkraft-Vergleich |
| **KI-Spieler** | baut, kauft, erober, greift bei Übermacht an, verteidigt Städte |
| **Content-Packs** | JSON-Import direkt in der App (Dateiauswahl) + automatische Zusammenführung mit dem Basis-Pack |
| **Kampagnen** | Missionsfolgen mit Intro/Outro und **Held-Übernahme** (Level, XP, Skills, Artefakte, Armee) |
| **Marktplatz** | Gold ⇄ Rohstoffe handeln (benötigt Marktplatz-Gebäude) |
| **Szenarien** | 2 Karten: „Erste Funken“ (2 Spieler) und „Aschenmarsch“ (3 Spieler) |
| **Persistenz** | Auto-Save als JSON (identisch zum Content-Format) + Kampagnen-Fortschritt |

## Architektur

```
:core   – reines Kotlin (JVM): komplette Spiellogik, serialisierbarer GameState,
          Content-Loader (JSON-Packs) – 100 % testbar ohne Android
:app    – Compose-UI: Karte, Stadt, Held, Schlacht – native APK
```

**Alles Inhalt ist data-driven** (`ContentPack` JSON): Fraktionen, Kreaturen,
Helden, Zauber, Skills, Artefakte, Gebäude, Szenarien, Kampagnen.
Die zweite KI erweitert den Content anhand von **`CONTENT_PROMPT.md`** –
ohne Recompile, ohne Code-Änderung.

## Werkzeuge

### 2. AI starten (Content-Erzeugung)
```bash
bash start-content-ai.sh              # Projekt → Download kopieren + 2. AI (pi/glm) starten
bash start-content-ai.sh --copy-only  # nur kopieren
bash start-content-ai.sh --clipboard  # Prompt in Zwischenablage + Web-AI
bash start-content-ai.sh --validate   # content-pack.json prüfen
PI_MODEL=glm-5.3-flash bash start-content-ai.sh   # anderes Modell
```
Zielordner: `Download/EldoriaWarlords` (komplettes Projekt, APK, Prompt, Ergebnisse).
Die fertige `content-pack.json` wird direkt in der App importiert (📥 auf dem Titelbild).

### Erster Expansions-Pack (von der 2. AI erzeugt)
`content-packs/eldoria-expansion.json` – 2 neue Fraktionen (Nebelfall, Dornenwacht),
16 Kreaturen, 20 Helden, 6 Szenarien, 2 Kampagnen. Von der Engine getestet
(`ContentPackIntegrationTest`, läuft auch auf GitHub-Actions mit).

## Bauen (Termux)

```bash
cd ~/projects/eldoria
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
termux-open app/build/outputs/apk/debug/app-debug.apk   # Installation
```

Voraussetzungen (auf diesem Gerät vorhanden): OpenJDK 21, Termux-Pakete
`aapt2`/`apksigner` (ARM-Builds!), Android SDK (`~/android-sdk`),
Gradle 9.3.1 (gecached) + AGP 9.1.1 + Kotlin 2.4.21.

## Tests

```bash
./gradlew :core:test    # 7 Tests: Welt, Bewegung, Kampf, XP, KI, Save/Load, Content-IDs
```

## Nächste Schritte

1. Content-KI mit `CONTENT_PROMPT.md` losschicken → JSON → **direkt in der App importieren** (📥 Button auf dem Titelbildschirm, keine Neuinstallation!)
2. Belagerungen (Stadt-Mauern), Held-Flucht
3. Multiplayer (Hotseat) und weitere Kampagnen-Mechaniken (Zwischenmissionen, Bonusziele)
