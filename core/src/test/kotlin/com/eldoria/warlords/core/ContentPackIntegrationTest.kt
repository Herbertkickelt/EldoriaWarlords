package com.eldoria.warlords.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * INTEGRATIONSTEST: ALLE Content-Packs (alle JSON-Dateien unter
 * resources/content-packs/ – Erweiterung I, II …) werden mit der ECHTEN Engine
 * geladen, gemergt und jedes Szenario / jede Kampagnenmission wird gestartet.
 *
 * Läuft auch auf GitHub-Actions – die Qualitätskontrolle für jeden
 * importierten Content-Pack.
 */
class ContentPackIntegrationTest {

    private fun packFiles(): List<File> {
        val url = javaClass.classLoader.getResource("content-packs")
            ?: error("Test-Ressourcen-Verzeichnis 'content-packs' fehlt")
        val files = File(url.toURI()).listFiles { f -> f.extension == "json" }
            ?: error("Keine JSON-Packs in content-packs/")
        assertTrue(files.isNotEmpty(), "mindestens ein Content-Pack erwartet")
        return files.sortedBy { it.name }
    }

    private fun mergedContent(): GameContent {
        var pack = GameContent.default().pack
        packFiles().forEach { f ->
            pack = ContentPacks.merge(pack, GameContent.fromJson(f.readText()).pack)
        }
        return GameContent(pack)
    }

    @Test
    fun `Jeder Pack dekodiert und enthaelt Mindestvolumen`() {
        packFiles().forEach { file ->
            val pack = GameContent.fromJson(file.readText()).pack
            assertTrue(pack.factions.size >= 2, "${file.name}: mindestens 2 Fraktionen")
            assertTrue(pack.creatures.size >= 10, "${file.name}: Kreaturen")
            assertTrue(pack.heroes.size >= 12, "${file.name}: Helden")
            assertTrue(pack.scenarios.size >= 2, "${file.name}: Szenarien")
        }
    }

    @Test
    fun `Merge aller Packs liefert vollstaendige Spielwelt`() {
        val base = GameContent.default()
        val merged = mergedContent()

        // Basis bleibt erhalten
        assertNotNull(merged.creature("sun_militia"))
        assertNotNull(merged.creature("ash_pitlord"))
        val expectedFactions = base.pack.factions.size + packFiles().sumOf { 2 }
        assertTrue(
            merged.factions.size >= expectedFactions,
            "erwartet >= $expectedFactions Fraktionen, hat ${merged.factions.size}"
        )

        // jede Fraktion ist spielbar: Kern, 5 Behausungen, Helden
        merged.factions.values.forEach { faction ->
            val dwellings = merged.buildingsFor(faction.id).filter { it.creatureId != null }
            assertTrue(
                dwellings.size >= 5,
                "Fraktion ${faction.id}: 5 Behausungen erwartet, hat ${dwellings.size}"
            )
            assertTrue(
                merged.buildingsFor(faction.id).any { it.id.endsWith("_core") },
                "Fraktion ${faction.id}: Kern-Gebäude fehlt"
            )
            val heroes = merged.hireableHeroes(faction.id)
            assertTrue(heroes.size >= 1, "Fraktion ${faction.id}: keine mietbaren Helden")
            heroes.forEach { hero ->
                hero.startArmy.forEach { stack ->
                    assertNotNull(
                        merged.creature(stack.creatureId),
                        "Held ${hero.id}: Startarmee verweist auf fehlende Kreatur ${stack.creatureId}"
                    )
                }
                assertTrue(
                    hero.classId.isEmpty() || merged.heroClasses.containsKey(hero.classId),
                    "Held ${hero.id}: Klasse ${hero.classId} fehlt"
                )
            }
        }

        // Behausungen zeigen auf existierende Kreaturen
        merged.pack.buildings.forEach { b ->
            val cid = b.creatureId ?: return@forEach
            assertNotNull(merged.creature(cid), "Gebäude ${b.id}: Kreatur $cid fehlt")
        }

        // Skill-/Zauber-Verweise der Helden
        merged.pack.heroes.forEach { hero ->
            hero.startSkills.forEach { skillId ->
                assertTrue(merged.skills.containsKey(skillId), "Held ${hero.id}: Skill $skillId fehlt")
            }
            hero.startSpells.forEach { spellId ->
                assertTrue(merged.spells.containsKey(spellId), "Held ${hero.id}: Zauber $spellId fehlt")
            }
        }
    }

    @Test
    fun `Alle Szenarien aller Packs sind generierbar`() {
        val merged = mergedContent()
        merged.scenarios.values.forEach { scenario ->
            val s = GameEngine.newGame(merged, scenario.id, forcedSeed = 42)
            assertEquals(scenario.mapW, s.mapW, "Szenario ${scenario.id}: Kartenbreite")
            assertEquals(scenario.players.size, s.players.size, "Szenario ${scenario.id}: Spielerzahl")
            assertEquals(scenario.players.size, s.towns.size, "Szenario ${scenario.id}: Städtezahl")
            assertTrue(s.heroes.isNotEmpty(), "Szenario ${scenario.id}: keine Start-Helden")
            scenario.players.forEach { sp ->
                if (sp.heroDefId != null) {
                    assertNotNull(
                        merged.heroDef(sp.heroDefId!!),
                        "Szenario ${scenario.id}: Held ${sp.heroDefId} fehlt"
                    )
                    val hero = s.heroes.first { it.defId == sp.heroDefId }
                    assertTrue(hero.army.isNotEmpty, "Szenario ${scenario.id}: Held ${sp.heroDefId} ohne Armee")
                }
            }
        }
    }

    @Test
    fun `Alle Kampagnenmissionen starten und Uebernahme greift`() {
        val merged = mergedContent()
        merged.campaigns.values.forEach { camp ->
            assertTrue(camp.missions.isNotEmpty(), "Kampagne ${camp.id}: keine Missionen")
            camp.missions.forEachIndexed { idx, mission ->
                assertNotNull(
                    merged.scenarios[mission.scenarioId],
                    "Kampagne ${camp.id} Mission $idx: Szenario ${mission.scenarioId} fehlt"
                )
                val s = CampaignSystem.startMission(merged, camp.id, idx, emptyList(), forcedSeed = 7)
                assertNotNull(s, "Kampagne ${camp.id} Mission $idx startet nicht")
                assertEquals(camp.id, s.campaignId)
            }
            // Übernahme: erste Mission gewinnen -> Fortschritt -> zweite Mission
            val s1 = CampaignSystem.startMission(merged, camp.id, 0, emptyList(), forcedSeed = 7)!!
            val won = s1.copy(winner = 0)
            val progress = CampaignSystem.extractProgress(won, merged)
            assertNotNull(progress, "Kampagne ${camp.id}: Fortschritt wurde nicht extrahiert")
            if (camp.missions.size > 1 && progress.heroes.isNotEmpty()) {
                val s2 = CampaignSystem.startMission(merged, camp.id, 1, progress.heroes, forcedSeed = 8)
                assertNotNull(s2, "Kampagne ${camp.id}: Mission 2 startet nicht")
                val nextScenario = merged.scenarios[camp.missions[1].scenarioId]
                val humanHeroDef = nextScenario?.players?.firstOrNull { it.isHuman }?.heroDefId
                val carried = progress.heroes.firstOrNull { it.defId == humanHeroDef }
                if (carried != null) {
                    val hero2 = s2!!.heroes.first { it.defId == carried.defId }
                    assertEquals(carried.level, hero2.level, "Level-Übernahme")
                    assertEquals(carried.xp, hero2.xp, "XP-Übernahme")
                }
                assertTrue(progress.mission == 1)
            }
        }
    }

    @Test
    fun `Neutrale Wächter-Kreaturen vorhanden`() {
        val merged = mergedContent()
        val neutrals = merged.neutralCreatures()
        assertTrue(neutrals.size >= 3, "Wächter-Kreaturen erwartet, hat ${neutrals.size}")
        neutrals.forEach { assertTrue(it.factionId == "neutral") }
    }
}
