package com.eldoria.warlords.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * INTEGRATIONSTEST: Der Content-Pack der 2. AI (content-pack.json in den
 * Test-Ressourcen) wird mit der ECHTEN Engine geladen, gemergt und jedes
 * Szenario / jede Kampagnenmission wird gestartet.
 *
 * Dieser Test läuft auch auf GitHub-Actions – er ist die Qualitätskontrolle
 * für jeden importierten Content-Pack.
 */
class ContentPackIntegrationTest {

    private fun loadExpansion(): ContentPack {
        val raw = javaClass.classLoader.getResourceAsStream("content-pack.json")
            ?.bufferedReader()?.readText()
            ?: error("content-pack.json nicht in den Test-Ressourcen gefunden")
        return GameContent.fromJson(raw).pack
    }

    @Test
    fun `Pack dekodiert und enthaelt die geforderten Volumen`() {
        val pack = loadExpansion()
        assertTrue(pack.factions.size >= 2, "mindestens 2 neue Fraktionen")
        assertTrue(pack.creatures.size >= 10, "Kreaturen der neuen Fraktionen")
        assertTrue(pack.heroes.size >= 12, "Helden")
        assertTrue(pack.scenarios.size >= 2, "Szenarien")
        assertTrue(pack.campaigns.isNotEmpty(), "Kampagnen")
    }

    @Test
    fun `Merge mit Basis-Pack liefert vollstaendige Spielwelt`() {
        val base = GameContent.default()
        val merged = GameContent(ContentPacks.merge(base.pack, loadExpansion()))

        // Basis bleibt erhalten
        assertNotNull(merged.creature("sun_militia"))
        assertNotNull(merged.creature("ash_pitlord"))
        assertEquals(2, base.pack.factions.size + 0)
        assertTrue(merged.factions.size >= 4, "Basis + neue Fraktionen")

        // jede Fraktion ist spielbar: Kern-Gebäude, Behausungen, Helden, Start-Held
        merged.factions.values.forEach { faction ->
            val dwellings = merged.buildingsFor(faction.id).filter { it.creatureId != null }
            assertTrue(dwellings.size >= 5, "Fraktion ${faction.id}: 5 Behausungen erwartet, hat ${dwellings.size}")
            val core = merged.buildingsFor(faction.id).any { it.id.endsWith("_core") }
            assertTrue(core, "Fraktion ${faction.id}: Kern-Gebäude fehlt")
            val heroes = merged.hireableHeroes(faction.id)
            assertTrue(heroes.size >= 1, "Fraktion ${faction.id}: keine mietbaren Helden")
            // Start-Armeen der Helden verweisen auf existierende Kreaturen
            heroes.forEach { hero ->
                hero.startArmy.forEach { stack ->
                    assertNotNull(
                        merged.creature(stack.creatureId),
                        "Held ${hero.id}: Startarmee verweist auf fehlende Kreatur ${stack.creatureId}"
                    )
                }
                // Heldenklasse existiert
                assertTrue(
                    hero.classId.isEmpty() || merged.heroClasses.containsKey(hero.classId),
                    "Held ${hero.id}: Klasse ${hero.classId} fehlt"
                )
            }
        }

        // Behausungen zeigen auf existierende Kreaturen der eigenen Fraktion
        merged.pack.buildings.forEach { b ->
            val cid = b.creatureId ?: return@forEach
            assertNotNull(merged.creature(cid), "Gebäude ${b.id}: Kreatur $cid fehlt")
        }

        // Zauber-/Skill-/Artefakt-Verweise der Helden
        merged.pack.heroes.forEach { hero ->
            hero.startSkills.forEach { skillId ->
                assertTrue(merged.skills.containsKey(skillId), "Held ${hero.id}: Skill $skillId fehlt") }
            hero.startSpells.forEach { spellId ->
                assertTrue(merged.spells.containsKey(spellId), "Held ${hero.id}: Zauber $spellId fehlt") }
        }
    }

    @Test
    fun `Alle Szenarien des erweiterten Packs sind generierbar`() {
        val merged = GameContent(ContentPacks.merge(GameContent.default().pack, loadExpansion()))
        merged.scenarios.values.forEach { scenario ->
            val s = GameEngine.newGame(merged, scenario.id, forcedSeed = 42)
            assertEquals(scenario.mapW, s.mapW, "Szenario ${scenario.id}: Kartenbreite")
            assertEquals(scenario.players.size, s.players.size, "Szenario ${scenario.id}: Spielerzahl")
            assertEquals(scenario.players.size, s.towns.size, "Szenario ${scenario.id}: Städtezahl")
            assertTrue(s.heroes.isNotEmpty(), "Szenario ${scenario.id}: keine Start-Helden")
            // Start-Helden-Definitionen existieren und Armeen sind nicht leer
            scenario.players.forEach { sp ->
                if (sp.heroDefId != null) {
                    assertNotNull(merged.heroDef(sp.heroDefId!!), "Szenario ${scenario.id}: Held ${sp.heroDefId} fehlt")
                    val hero = s.heroes.first { it.defId == sp.heroDefId }
                    assertTrue(hero.army.isNotEmpty, "Szenario ${scenario.id}: Held ${sp.heroDefId} ohne Armee")
                }
            }
        }
    }

    @Test
    fun `Alle Kampagnenmissionen starten und Helden-Uebernahme greift`() {
        val merged = GameContent(ContentPacks.merge(GameContent.default().pack, loadExpansion()))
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
            // Übernahme: ersten Mission gewinnen → Fortschritt → zweite Mission mit Carry
            val s1 = CampaignSystem.startMission(merged, camp.id, 0, emptyList(), forcedSeed = 7)!!
            val won = s1.copy(winner = 0)
            val progress = CampaignSystem.extractProgress(won, merged)
            assertNotNull(progress, "Kampagne ${camp.id}: Fortschritt wurde nicht extrahiert")
            if (camp.missions.size > 1 && progress.heroes.isNotEmpty()) {
                val s2 = CampaignSystem.startMission(merged, camp.id, 1, progress.heroes, forcedSeed = 8)
                assertNotNull(s2, "Kampagne ${camp.id}: Mission 2 startet nicht")
                // Übernahme greift, WENN Mission 2 denselben Helden-Definitionen nutzt
                val nextScenario = merged.scenarios[camp.missions[1].scenarioId]
                val humanHeroDef = nextScenario?.players?.firstOrNull { it.isHuman }?.heroDefId
                val carried = progress.heroes.firstOrNull { it.defId == humanHeroDef }
                if (carried != null) {
                    val hero2 = s2!!.heroes.first { it.defId == carried.defId }
                    assertEquals(carried.level, hero2.level, "Level-Übernahme")
                    assertEquals(carried.xp, hero2.xp, "XP-Übernahme")
                }
                // Fortschritt bleibt in jedem Fall konsistent
                assertTrue(progress.mission == 1)
            }
        }
    }

    @Test
    fun `Neutrale Kreaturen fuer Waechter vorhanden`() {
        val merged = GameContent(ContentPacks.merge(GameContent.default().pack, loadExpansion()))
        val neutrals = merged.neutralCreatures()
        assertTrue(neutrals.size >= 3, "Wächter-Kreaturen erwartet, hat ${neutrals.size}")
        neutrals.forEach { assertTrue(it.factionId == "neutral") }
    }
}
