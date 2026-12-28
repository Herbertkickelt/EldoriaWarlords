#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

# ============================================================
#  start-content-ai.sh – Eldoria Warlords
#
#  Startet die 2. AI (Content-Erzeugung) und kopiert das
#  komplette Projekt in den Standard-Download-Ordner.
#
#  Aufruf:
#    bash start-content-ai.sh                # Projekt kopieren + 2. AI starten
#    bash start-content-ai.sh --copy-only    # nur Projekt kopieren
#    bash start-content-ai.sh --clipboard    # Prompt in Zwischenablage + Web-AI
#    bash start-content-ai.sh --validate     # vorhandene content-pack.json prüfen
#    PI_MODEL=glm-5.3 bash start-content-ai.sh        # anderes Modell
#    PROMPT_FILE=EXPANSION_PROMPT_V2.md bash start-content-ai.sh   # anderer Prompt
#    PACK_OUT=expansion-2.json bash start-content-ai.sh            # anderer Ausgabename
# ============================================================

PROJECT_DIR="$HOME/projects/eldoria"
DEST="/storage/emulated/0/Download/EldoriaWarlords"
PI_MODEL="${PI_MODEL:-glm-5.3-flash}"
PROMPT_FILE="${PROMPT_FILE:-CONTENT_PROMPT.md}"
PACK_OUT="${PACK_OUT:-content-pack.json}"

hr() { echo "──────────────────────────────────────────────"; }

# ------------------------------------------------------------
#  1) Projekt in den Download-Ordner kopieren
# ------------------------------------------------------------
copy_project() {
    hr
    echo "📦 Kopiere Projekt nach: $DEST"
    mkdir -p "$DEST"

    [ -d "$PROJECT_DIR" ] || { echo "FEHLER: Projekt nicht gefunden: $PROJECT_DIR"; exit 1; }
    cd "$PROJECT_DIR"

    # ALLES kopieren – außer Build-Caches (gerätespezifisch, riesig, nutzlos dort)
    tar \
        --exclude='./build' --exclude='./.gradle' \
        --exclude='./app/build' --exclude='./core/build' \
        --exclude='./app/.gradle' --exclude='./core/.gradle' \
        -cf - . | (cd "$DEST" && tar -xf -)

    # fertige APK zusätzlich direkt hinein (falls vorhanden)
    if [ -f app/build/outputs/apk/debug/app-debug.apk ]; then
        cp app/build/outputs/apk/debug/app-debug.apk "$DEST/eldoria-debug.apk" 2>/dev/null || true
        [ -f app/build/outputs/apk/release/app-release.apk ] && \
            cp app/build/outputs/apk/release/app-release.apk "$DEST/eldoria-release.apk" 2>/dev/null || true
    fi

    echo "✓ Kopiert: $(find "$DEST" -type f | wc -l) Dateien · $(du -sh "$DEST" | cut -f1) gesamt"
    echo "  (Quelle: $PROJECT_DIR)"
}

# ------------------------------------------------------------
#  2) Die 2. AI starten (pi im Print-Modus)
# ------------------------------------------------------------
run_ai() {
    hr
    echo "🤖 Starte 2. AI (Modell: $PI_MODEL) – das dauert einige Minuten …"
    cd "$DEST"
    [ -f "$PROMPT_FILE" ] || { echo "FEHLER: $PROMPT_FILE fehlt in $DEST"; exit 1; }

    # alte Ergebnisse weg (damit klar ist, was NEU erzeugt wurde)
    [ -f "$PACK_OUT" ] && mv -f "$PACK_OUT" "content-pack.alt.json"

    pi --print --model "$PI_MODEL" \
        "Du bist die Content-KI für das Android-Spiel 'Warlords of Eldoria'. Führe die Aufgabe im angehängten Prompt EXAKT aus. Wichtig: Gib ausschließlich das eine JSON-Dokument aus – kein Erklärungstext, keine Markdown-Einfassung, beginne direkt mit '{' und ende mit '}'." \
        "@$PROMPT_FILE" \
        > "$DEST/pack-raw.txt" 2> "$DEST/pack-err.log" || {
            echo "✗ AI-Lauf fehlgeschlagen – Fehlerprotokoll: $DEST/pack-err.log"
            echo "  Tipp: bash start-content-ai.sh --clipboard (Web-AI statt pi)"
            exit 1
        }

    # Fall A: die AI hat als Agent direkt content-pack.json geschrieben
    if [ -s "$DEST/$PACK_OUT" ]; then
        echo "✓ Die AI hat $PACK_OUT als Datei erzeugt."
        validate_file "$DEST/$PACK_OUT" "$DEST/$PACK_OUT" && import_hint
    # Fall B: die AI hat das JSON auf stdout ausgegeben
    elif [ -s "$DEST/pack-raw.txt" ]; then
        validate_file "$DEST/pack-raw.txt" "$DEST/$PACK_OUT" && import_hint
    else
        echo "✗ Die AI hat nichts erzeugt (weder Datei noch Ausgabe)."
        echo "  Tipp: bash start-content-ai.sh --clipboard"
        exit 1
    fi
}

# ------------------------------------------------------------
#  3) Ausgabe prüfen, bereinigen, speichern
# ------------------------------------------------------------
validate_file() {
    local INPUT="$1" OUTPUT="$2"
    hr
    echo "🔍 Prüfe und bereinige AI-Ausgabe …"
    node -e '
        const fs = require("fs");
        const [input, output] = process.argv.slice(1);
        let raw = fs.readFileSync(input, "utf8").trim();

        // Markdown-Zäune entfernen, Prosa davor/danach abschneiden
        const fence = raw.match(/```(?:json)?\s*([\s\S]*?)```/);
        if (fence) raw = fence[1].trim();
        if (!raw.startsWith("{")) {
            const a = raw.indexOf("{"), b = raw.lastIndexOf("}");
            if (a >= 0 && b > a) raw = raw.slice(a, b + 1);
        }
        if (!raw.startsWith("{")) {
            console.error("✗ KEIN JSON – die Antwort beginnt nicht mit '{'");
            process.exit(1);
        }

        let pack;
        try { pack = JSON.parse(raw); }
        catch (e) { console.error("✗ JSON-SYNTAXFEHLER: " + e.message); process.exit(1); }

        // Struktur- und Referenz-Check (Warnungen, kein Abbruch)
        const warnings = [];
        const ids = (arr, key) => new Set((arr || []).map(x => x[key || "id"]).filter(Boolean));
        const creatures = ids(pack.creatures);
        const factions = ids(pack.factions);
        const scenarios = ids(pack.scenarios);
        (pack.creatures || []).forEach(c => {
            if (c.upgradesTo && !creatures.has(c.upgradesTo))
                warnings.push("Kreatur-Upgrade fehlt: " + c.upgradesTo);
        });
        (pack.scenarios || []).forEach(s => {
            (s.players || []).forEach(p => {
                if (!factions.has(p.factionId))
                    warnings.push("Szenario-Fraktion fehlt: " + p.factionId);
            });
        });
        (pack.campaigns || []).forEach(c => {
            (c.missions || []).forEach(m => {
                if (!scenarios.has(m.scenarioId))
                    warnings.push("Kampagnen-Szenario fehlt: " + m.scenarioId);
            });
        });

        const cnt = x => Array.isArray(x) ? x.length : 0;
        fs.writeFileSync(output, JSON.stringify(pack, null, 2));
        console.log("✓ GÜLTIGES JSON gespeichert → " + output);
        console.log("  Pack: " + (pack.packId || "?") +
            " | Fraktionen: " + cnt(pack.factions) +
            " | Kreaturen: " + cnt(pack.creatures) +
            " | Heldenklassen: " + cnt(pack.heroClasses) +
            " | Helden: " + cnt(pack.heroes) +
            " | Skills: " + cnt(pack.skills) +
            " | Zauber: " + cnt(pack.spells) +
            " | Artefakte: " + cnt(pack.artifacts) +
            " | Gebäude: " + cnt(pack.buildings) +
            " | Szenarien: " + cnt(pack.scenarios) +
            " | Kampagnen: " + cnt(pack.campaigns));
        if (warnings.length) {
            console.log("⚠ HINWEISE (" + warnings.length + "):");
            warnings.slice(0, 10).forEach(w => console.log("   - " + w));
        }
    ' "$INPUT" "$OUTPUT" || {
            echo "✗ Ungültige Ausgabe – rohe AI-Antwort: $INPUT"
            echo "  Nachbessern und dann: bash start-content-ai.sh --validate"
            exit 1
        }
}

import_hint() {
    hr
    echo "🎉 content-pack.json liegt bereit in: $DEST"
    echo ""
    echo "▶ IMPORT IN DIE APP:"
    echo "   1. Eldoria Warlords starten"
    echo "   2. Titelbild → '📥 Content-Pack importieren'"
    echo "   3. Download/EldoriaWarlords/content-pack.json auswählen"
    echo "   4. Fertig – Fraktionen, Helden & Missionen sind im Spiel!"
}

# ------------------------------------------------------------
#  4) Zwischenablage-Modus (Web-AI statt pi)
# ------------------------------------------------------------
clipboard_mode() {
    hr
    echo "📋 Prompt in die Zwischenablage legen + Web-AI öffnen …"
    termux-clipboard-set < "$PROJECT_DIR/$PROMPT_FILE"
    termux-open-url "https://chat.z.ai"
    echo "✓ Prompt liegt in der Zwischenablage (Strg/Ctrl+V im Chat)."
    echo "→ Die JSON-Antwort als $PACK_OUT in $DEST speichern,"
    echo "  danach prüfen mit: bash start-content-ai.sh --validate"
}

# ------------------------------------------------------------
#  Aufruf
# ------------------------------------------------------------
case "${1:-}" in
    --copy-only)
        copy_project
        ;;
    --clipboard)
        copy_project
        clipboard_mode
        ;;
    --validate)
        cd "$DEST" 2>/dev/null || { echo "FEHLER: $DEST existiert nicht"; exit 1; }
        [ -f "$PACK_OUT" ] || { echo "FEHLER: $DEST/$PACK_OUT nicht gefunden"; exit 1; }
        validate_file "$DEST/$PACK_OUT" "$DEST/$PACK_OUT" && import_hint
        ;;
    *)
        copy_project
        run_ai
        ;;
esac

hr
echo "✅ Fertig."
