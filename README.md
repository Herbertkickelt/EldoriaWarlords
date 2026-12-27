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
| **Taktikschlacht** | Hexfeld 11×9, Initiative-Reihenfolge, Vergeltung, Moral/Glück, Warten/Verteidigen, Heldenzauber, **Autorechner** |
| **KI-Spieler** | baut, kauft, erober, greift bei Übermacht an, verteidigt Städte |
| **Persistenz** | Auto-Save als JSON (identisch zum Content-Format) |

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

1. Content-KI mit `CONTENT_PROMPT.md` losschicken → `content-pack.json`
2. `GameContent.fromJson(...)` statt `default()` laden (Loader existiert)
3. Kampagnen-Spielstand (Held-Übernahme zwischen Missionen)
4. Belagerungen (Stadt-Mauern), Held-Flucht, Marktplatz-Handel
