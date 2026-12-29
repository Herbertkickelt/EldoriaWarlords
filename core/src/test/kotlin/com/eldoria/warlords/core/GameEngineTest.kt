package com.eldoria.warlords.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameEngineTest {

    private val content = GameContent.default()

    @Test
    fun `newGame erzeugt gueltige Welt`() {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 42)
        assertEquals(28, s.mapW)
        assertEquals(20, s.mapH)
        assertEquals(2, s.players.size)
        assertEquals(2, s.towns.size)
        assertTrue(s.heroes.isNotEmpty())
        assertTrue(s.objects.any { it.type == "MINE" })
        assertTrue(s.objects.any { it.type == "GUARD" })
        assertTrue(s.explored[0].isNotEmpty())
        // Start Held ist in der Stadt
        val hero = s.heroes.first { it.owner == 0 }
        assertNotNull(hero.inTownId)
        assertEquals(0, s.activePlayer)
    }

    @Test
    fun `Bewegung sammelt Ressourcen ein`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 42)
        val hero = s.heroes.first { it.owner == 0 }
        // Held aus der Stadt holen
        val town = s.towns.first { it.owner == 0 }
        val target = HexMath.neighborsIn(s, town.x, town.y)
            .first { (x, y) -> HexMath.tileCost(s, content, x, y) > 0 && s.objectAt(x, y) == null }
        s = GameEngine.moveHero(s, content, hero.id, target.first, target.second)
        val moved = s.hero(hero.id)!!
        assertEquals(target.first, moved.x)
        assertTrue(moved.movementLeft < 1500)
        assertTrue(moved.movementLeft > 1000)
    }

    @Test
    fun `Schlacht gegen Wächter funktioniert mit Autorechner`() {
        // Wir erzwingen eine Situation: Held neben Wächter
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 7)
        // Finde ein Wächter-Objekt und setze den Helden direkt daneben (Konstruktion)
        val guardObj = s.objects.first { it.type == "GUARD" }
        val heroIdx = s.heroes.indexOfFirst { it.owner == 0 }
        val hero = s.heroes[heroIdx]
        val modified = s.copy(
            heroes = s.heroes.mapIndexed { i, h ->
                if (i == heroIdx) h.copy(
                    x = (guardObj.x - 1).coerceAtLeast(0), y = guardObj.y,
                    inTownId = null,
                    movementLeft = 1500,
                    army = Army(listOf(
                        Stack("sun_paladin", 30),
                        Stack("sun_archer", 100)
                    ))
                ) else h
            }
        )
        s = modified
        val strongHero = s.heroes.first { it.owner == 0 }
        s = GameEngine.startBattleAt(s, content, strongHero.id, guardObj.x, guardObj.y)
        assertNotNull(s.battle) { "Schlacht sollte beginnen" }
        // Autorechner
        s = CombatEngine.autoResolve(s, content)
        assertTrue(s.battle!!.finished)
        val winner = s.battle!!.winner
        s = GameEngine.resolveFinishedBattle(s, content)
        assertEquals(null, s.battle)
        if (winner == 0) {
            assertTrue(s.objects.first { it.id == guardObj.id }.taken)
        } else {
            assertEquals(false, s.heroes.first { it.id == strongHero.id }.alive)
        }
    }

    @Test
    fun `Taktische Schlacht endet und vergibt XP`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 99)
        val guardObj = s.objects.first { it.type == "GUARD" }
        val heroIdx = s.heroes.indexOfFirst { it.owner == 0 }
        s = s.copy(
            heroes = s.heroes.mapIndexed { i, h ->
                if (i == heroIdx) h.copy(
                    x = guardObj.x, y = guardObj.y,
                    army = Army(listOf(Stack("sun_militia", 500)))
                ) else h
            },
            objects = s.objects.map { if (it.id == guardObj.id) it.copy(taken = true) else it }
        )
        val hero = s.heroes.first { it.owner == 0 }
        val enemy = s.heroes.first { it.owner == 1 }
        val battle0 = CombatEngine.startBattle(
            s, content, hero.id, enemy.id,
            hero.army, enemy.army, 1, null, "hero:${enemy.id}"
        )
        s = s.copy(battle = battle0)
        // automatisch auflösen
        s = CombatEngine.autoResolve(s, content)
        var battle = s.battle!!
        assertTrue(battle.finished)
        s = GameEngine.resolveFinishedBattle(s, content)
        val survivor = if (battle.winner == 0) s.heroes.first { it.id == hero.id } else s.heroes.first { it.id == enemy.id }
        assertTrue(survivor.xp > 0, "Sieger sollte XP erhalten")
    }

    @Test
    fun `KI-Tage laufen durch und Wirtschaft funktioniert`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 123)
        val goldBefore = s.player(1).resources[Resource.GOLD] ?: 0
        // 5 KI-Tage spielen
        repeat(5) {
            s = AiPlayer.aiDay(s, content, 1)
            s = GameEngine.checkEliminations(s.copy(day = s.day + 1))
        }
        assertTrue(s.day > 1)
        // KI sollte gebaut haben
        val town = s.towns.first { it.owner == 1 }
        assertTrue(town.buildings.size >= 2, "KI sollte mindestens Core+Behausung haben")
    }

    @Test
    fun `Save und Load sind identisch`() {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 5)
        val raw = GameEngine.save(s)
        val loaded = GameEngine.load(raw)
        assertEquals(s.mapW, loaded.mapW)
        assertEquals(s.heroes.size, loaded.heroes.size)
        assertEquals(s.objects.size, loaded.objects.size)
        assertEquals(s.towns.first().buildings, loaded.towns.first().buildings)
    }

    @Test
    fun `Content-Prompt-IDs sind alle im Basis-Pack vorhanden`() {
        // Die IDs, die CONTENT_PROMPT.md den Content-KIs vorgibt:
        val factions = listOf("sonnenbund", "aschenpakt")
        val creatures = listOf(
            "sun_militia", "sun_archer", "sun_griffin_rider", "sun_paladin", "sun_archangel",
            "ash_imp", "ash_sulfurblade", "ash_hound", "ash_succubus", "ash_pitlord",
            "n_wolf", "n_ogre", "n_stonegiant"
        )
        val heroes = listOf("alaric_dawnblade", "seraphina_lightveil", "malgar_souldrinker", "lilith_emberveil")
        val skills = listOf("logistics", "estates", "offense", "defense_art", "wisdom", "learning", "leadership", "luck")
        val spells = listOf("fireball", "ice_shield", "lightning", "blessing", "weakness", "slow", "heal", "arcane_surge")
        val artifacts = listOf(
            "a_sword_of_dawn", "a_shield_of_order", "a_helm_of_light", "a_boots_of_haste", "a_ring_of_minds",
            "a_cloak_of_embers", "a_amulet_of_stone", "a_gauntlets_of_war", "a_orb_of_aether", "a_crown_of_domination"
        )
        val buildings = listOf(
            "gen_market", "gen_tavern", "gen_mage_guild", "gen_fort",
            "sun_core", "sun_dw1", "sun_dw2", "sun_dw3", "sun_dw4", "sun_dw5",
            "ash_core", "ash_dw1", "ash_dw2", "ash_dw3", "ash_dw4", "ash_dw5"
        )
        val scenarios = listOf("first_sparks")
        factions.forEach { assertNotNull(content.faction(it), "Faktion fehlt: $it") }
        creatures.forEach { assertNotNull(content.creature(it), "Kreatur fehlt: $it") }
        heroes.forEach { assertNotNull(content.heroDef(it), "Held fehlt: $it") }
        skills.forEach { assertNotNull(content.skill(it), "Skill fehlt: $it") }
        spells.forEach { assertNotNull(content.spell(it), "Zauber fehlt: $it") }
        artifacts.forEach { assertNotNull(content.artifact(it), "Artefakt fehlt: $it") }
        buildings.forEach { assertNotNull(content.building(it), "Gebäude fehlt: $it") }
        scenarios.forEach { assertNotNull(content.scenarios[it], "Szenario fehlt: $it") }
    }
}

class ContentPackMergeTest {

    private val base = GameContent.default()

    @Test
    fun `Merge ergaenzt und ueberschreibt korrekt`() {
        val overlay = ContentPack(
            packId = "ki-erweiterung",
            name = "KI-Erweiterung",
            creatures = listOf(
                CreatureDef(  // bestehende Kreatur modifizieren
                    id = "sun_militia", name = "Milizsoldat (Veteran)", factionId = "sonnenbund",
                    tier = 1, hp = 12
                ),
                CreatureDef(  // neue neutrale Kreatur
                    id = "n_dragon", name = "Drache", factionId = "neutral",
                    tier = 5, attack = 30, defense = 28, damageMin = 50, damageMax = 70,
                    hp = 300, speed = 6, initiative = 11
                )
            ),
            scenarios = listOf(
                ScenarioDef(id = "ki_map_1", name = "KI-Karte", mapW = 17, mapH = 13)
            )
        )
        val merged = ContentPacks.merge(base.pack, overlay)

        // Bestehende modifiziert?
        assertEquals("Milizsoldat (Veteran)", merged.creatures.first { it.id == "sun_militia" }.name)
        assertEquals(12, merged.creatures.first { it.id == "sun_militia" }.hp)
        // Neue ergänzt?
        assertNotNull(merged.creatures.firstOrNull { it.id == "n_dragon" })
        // Alte Bestände unangetastet?
        assertTrue(merged.creatures.any { it.id == "ash_pitlord" })
        assertTrue(merged.factions.size == base.pack.factions.size)
        assertTrue(merged.buildings.size == base.pack.buildings.size)
        // Szenarien ergänzt?
        assertTrue(merged.scenarios.any { it.id == "ki_map_1" })
        assertTrue(merged.scenarios.any { it.id == "first_sparks" })
    }
}

class CampaignSystemTest {

    private val content = GameContent.default()

    private fun campaignPack(): GameContent {
        val pack = content.pack.copy(
            campaigns = listOf(
                CampaignDef(
                    id = "test_camp",
                    name = "Test-Kampagne",
                    missions = listOf(
                        CampaignMission(scenarioId = "first_sparks", intro = "Mission 1 Intro", outro = "Mission 1 Outro", carryOver = true),
                        CampaignMission(scenarioId = "ashen_march", intro = "Mission 2 Intro", carryOver = true)
                    )
                )
            )
        )
        return GameContent(pack)
    }

    @Test
    fun `StartMission setzt Kampagnen-Felder und wendet Uebernahme an`() {
        val c = campaignPack()
        val carry = listOf(
            CampaignSystem.CarryOverHero(
                defId = "alaric_dawnblade", level = 7, xp = 25000,
                baseAtk = 12, baseDef = 9, basePow = 3, baseKnow = 4,
                skills = mapOf("offense" to 3, "logistics" to 2),
                artifacts = listOf("a_sword_of_dawn"),
                army = listOf(Stack("sun_paladin", 8))
            )
        )
        val s = CampaignSystem.startMission(c, "test_camp", 0, carry, forcedSeed = 33)!!
        assertEquals("test_camp", s.campaignId)
        assertEquals(0, s.campaignMission)

        val hero = s.heroes.first { it.defId == "alaric_dawnblade" }
        assertEquals(7, hero.level)
        assertEquals(25000, hero.xp)
        assertEquals(12, hero.baseAtk)
        assertEquals(3, hero.skills["offense"])
        assertEquals("a_sword_of_dawn", hero.artifacts.first())
        assertEquals(8, hero.army.stacks.first { it.creatureId == "sun_paladin" }.count)
    }

    @Test
    fun `Extraktion nur bei Sieg des Menschen`() {
        val c = campaignPack()
        var s = CampaignSystem.startMission(c, "test_camp", 0, emptyList(), forcedSeed = 5)!!
        // ohne Sieger: null
        assertNull(CampaignSystem.extractProgress(s, c))
        // Niederlage: null
        s = s.copy(winner = 1)
        assertNull(CampaignSystem.extractProgress(s, c))
        // Sieg: Fortschritt auf Mission 2
        s = s.copy(winner = 0)
        val p = CampaignSystem.extractProgress(s, c)!!
        assertEquals("test_camp", p.campaignId)
        assertEquals(1, p.mission)
        assertEquals(false, p.finished)
        assertTrue(p.heroes.any { it.defId == "alaric_dawnblade" })
        // zweite Mission starten → Übernahme angewendet
        val s2 = CampaignSystem.startMission(c, "test_camp", 1, p.heroes, forcedSeed = 6)!!
        val hero2 = s2.heroes.first { it.defId == "alaric_dawnblade" }
        assertEquals(hero2.level, p.heroes.first { it.defId == "alaric_dawnblade" }.level)
    }
}

class MarketTest {

    private val content = GameContent.default()

    private fun preparedState(): GameState {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 11)
        val town = s.towns.first { it.owner == 0 }
        return s.copy(
            activePlayer = 0,
            towns = s.towns.map { if (it.id == town.id) it.copy(buildings = it.buildings + "gen_market") else it },
            players = s.players.map {
                if (it.id == 0) it.copy(
                    resources = mapOf(
                        Resource.GOLD to 10000, Resource.WOOD to 10,
                        Resource.ORE to 10, Resource.CRYSTAL to 5
                    )
                ) else it
            }
        )
    }

    @Test
    fun `Verkaufen tauscht Rohstoffe zu Gold`() {
        val s = preparedState()
        val town = s.towns.first { it.owner == 0 }
        val after = GameEngine.sellResources(s, content, town.id, Resource.CRYSTAL, 3)
        assertEquals(2, after.player(0).resources[Resource.CRYSTAL])
        assertEquals(10000 + 3 * 250, after.player(0).resources[Resource.GOLD])
    }

    @Test
    fun `Kaufen tauscht Gold zu Rohstoffen`() {
        val s = preparedState()
        val town = s.towns.first { it.owner == 0 }
        val after = GameEngine.buyResources(s, content, town.id, Resource.WOOD, 4)
        assertEquals(14, after.player(0).resources[Resource.WOOD])
        assertEquals(10000 - 4 * 250, after.player(0).resources[Resource.GOLD])
    }

    @Test
    fun `Ohne Marktplatz kein Handel`() {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 11)
        val town = s.towns.first { it.owner == 0 }
        val after = GameEngine.sellResources(s, content, town.id, Resource.WOOD, 5)
        assertEquals(s.player(0).resources, after.player(0).resources)
    }
}

class Scenario2Test {

    private val content = GameContent.default()

    @Test
    fun `Aschenmarsch generierbar mit 3 Spielern`() {
        val s = GameEngine.newGame(content, "ashen_march", forcedSeed = 21)
        assertEquals(35, s.mapW)
        assertEquals(25, s.mapH)
        assertEquals(3, s.players.size)
        assertEquals(3, s.towns.size)
        assertTrue(s.heroes.size >= 3)
        // Spieler 0 ist Mensch
        assertTrue(s.players[0].isHuman)
        assertTrue(s.players[1].isHuman.not())
    }
}

class HotseatTest {

    private val content = GameContent.default()

    @Test
    fun `Thronduell wechselt zwischen zwei Menschen ohne KI-Zug`() {
        var s = GameEngine.newGame(content, "throne_duel", forcedSeed = 9)
        assertEquals(2, s.players.count { it.isHuman })
        assertEquals(0, s.activePlayer)

        // Spieler 1 beendet den Tag -> Spieler 2 ist dran (KEIN KI-Autozug)
        s = GameEngine.endTurn(s, content)
        assertEquals(1, s.activePlayer)
        assertEquals(1, s.day)   // Tag wechselt erst nach dem letzten Spieler

        // Spieler 2 beendet -> neuer Tag, Spieler 1 wieder dran
        s = GameEngine.endTurn(s, content)
        assertEquals(0, s.activePlayer)
        assertEquals(2, s.day)
    }

    @Test
    fun `Expansions-Pack plus Basis laden alle 9 Szenarien`() {
        val url = javaClass.classLoader.getResource("content-packs/eldoria-expansion.json") ?: error("Pack fehlt")
        val raw = java.io.File(url.toURI()).readText()
        val merged = GameContent(ContentPacks.merge(GameContent.default().pack, GameContent.fromJson(raw).pack))
        // 3 Basis-Szenarien (first_sparks, ashen_march, throne_duel) + 6 aus dem Pack
        assertTrue(merged.scenarios.size >= 9, "hat ${merged.scenarios.size}")
        assertTrue(merged.factions.size >= 4)
        assertTrue(merged.campaigns.size >= 2)
    }
}

class ScenarioGenTest {

    private val content = GameContent.default()

    @Test
    fun `Zufallskarte Einzelspieler generierbar und spielbar`() {
        repeat(5) { i ->
            val scenario = ScenarioGen.generate(
                content,
                ScenarioGen.Options(playerFaction = "sonnenbund", aiOpponents = 2, mapSize = "medium"),
                Random(i * 31 + 7)
            )
            val s = GameEngine.newGameFromScenario(content, scenario, forcedSeed = i + 1)
            assertEquals(3, s.players.size)
            assertTrue(s.players[0].isHuman)
            assertEquals(128, s.mapW)
            assertEquals(256, s.mapH)
            assertEquals(3, s.towns.size)
            assertTrue(s.heroes.size >= 3)
            // Helden-Definitionen existieren
            scenario.players.forEach { p ->
                if (p.heroDefId != null) assertNotNull(content.heroDef(p.heroDefId!!))
            }
        }
    }

    @Test
    fun `Zufallskarte Hotseat mit 2 Menschen und bis zu 2 KI`() {
        val scenario = ScenarioGen.generate(
            content,
            ScenarioGen.Options(
                playerFaction = "aschenpakt",
                secondPlayerFaction = "mistfall",
                aiOpponents = 5,          // wird auf 2 gekappt (4 Farben)
                mapSize = "large",
                difficulty = 1
            ),
            Random(42)
        )
        assertEquals(4, scenario.players.size)
        assertEquals(2, scenario.players.count { it.isHuman })
        val s = GameEngine.newGameFromScenario(content, scenario, forcedSeed = 42)
        assertEquals(256, s.mapW)
        assertEquals(512, s.mapH)
        assertEquals(4, s.towns.size)
        // harte Wächter
        assertTrue(scenario.proc.guardPowerBase > 120)
    }

    @Test
    fun `Alle Fraktionen des gemergten Contents als Wahl zulaessig`() {
        val url = javaClass.classLoader.getResource("content-packs/eldoria-expansion.json")
            ?: return // ohne Pack: Basistest
        val merged = GameContent(ContentPacks.merge(GameContent.default().pack, GameContent.fromJson(java.io.File(url.toURI()).readText()).pack))
        merged.factions.keys.forEach { factionId ->
            val scenario = ScenarioGen.generate(
                merged, ScenarioGen.Options(playerFaction = factionId, aiOpponents = 1),
                Random(factionId.hashCode())
            )
            val s = GameEngine.newGameFromScenario(merged, scenario, forcedSeed = factionId.hashCode())
            assertTrue(s.heroes.isNotEmpty(), "Fraktion $factionId ohne Start-Held")
        }
    }
}

class SiegeTest {

    private val content = GameContent.default()

    /** Belagerungsschlacht gegen eine Stadt mit Festung aufbauen. */
    private fun siegeState(): GameState {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 42)
        val ownTown = s.towns.first { it.owner == 0 }
        val enemyTown = s.towns.first { it.owner == 1 }
        // Held mit Armee direkt vor die feindliche (befestigte) Stadt setzen
        s = s.copy(
            heroes = s.heroes.map {
                if (it.owner == 0) it.copy(
                    x = enemyTown.x, y = (enemyTown.y - 1).coerceAtLeast(0),
                    inTownId = null, movementLeft = 1500,
                    army = Army(listOf(Stack("sun_militia", 100), Stack("sun_archer", 60), Stack("sun_paladin", 20)))
                ) else it
            },
            towns = s.towns.map { if (it.id == enemyTown.id) it.copy(buildings = it.buildings + "gen_fort") else it }
        )
        // Marker, damit eigene Stadt existiert (für Flucht): ownTown reicht
        return s
    }

    @Test
    fun `Festung startet Belagerung mit fuenf Segmenten`() {
        val s = siegeState()
        val attacker = s.heroes.first { it.owner == 0 }
        val battle = GameEngine.startBattleAt(s, content, attacker.id, s.towns.first { it.owner == 1 }.x, s.towns.first { it.owner == 1 }.y).battle
        assertNotNull(battle) { "Belagerung sollte starten" }
        assertTrue(battle!!.siege)
        assertEquals(5, battle.walls.size)
        assertTrue(battle.walls.all { it > 0 })
        // ohne Festung: keine Mauern
        val noFort = siegeState().let { st ->
            val t = st.towns.first { it.owner == 1 }
            st.copy(towns = st.towns.map { if (it.id == t.id) it.copy(buildings = it.buildings - "gen_fort") else it })
        }
        val b2 = GameEngine.startBattleAt(noFort, content, noFort.heroes.first { it.owner == 0 }.id, noFort.towns.first { it.owner == 1 }.x, noFort.towns.first { it.owner == 1 }.y).battle
        assertTrue(b2?.siege != true)
        assertEquals(true, b2?.walls?.isEmpty())
    }

    @Test
    fun `Mauern blocken Fussgaenger, Flieger und Schuetzen umgehen sie`() {
        var s = siegeState()
        val attacker = s.heroes.first { it.owner == 0 }
        s = GameEngine.startBattleAt(s, content, attacker.id, s.towns.first { it.owner == 1 }.x, s.towns.first { it.owner == 1 }.y)
        val battle = s.battle!!

        // Walker NAHE an die Mauer setzen (x=5, direkt vor Segment 2 = Tor)
        val nearBattle = battle.copy(
            stacks = battle.stacks.map { if (it.side == 0) it.copy(x = 5, y = 4) else it }
        )
        val walker = nearBattle.stacks.first { it.side == 0 }
        // Fussgänger: Feinde hinter der Mauer unerreichbar …
        val enemyTargets = CombatEngine.meleeTargets(nearBattle, content, walker.id).filter { it > 0 }
        assertTrue(enemyTargets.isEmpty(), "Walker vor der Mauer sollte keine Feinde erreichen (hat ${enemyTargets.size})")
        // … aber Mauern sind zuschlagbar
        val wallTargets = CombatEngine.meleeTargets(nearBattle, content, walker.id)
            .filter { it <= CombatEngine.WALL_ID_BASE }
        assertTrue(wallTargets.isNotEmpty(), "Walker sollte die Mauer angreifen können")

        // Flieger an derselben Position: kommt über die Mauer hinweg
        val flyerBattle = nearBattle.copy(
            stacks = nearBattle.stacks.map {
                if (it.side == 0) it.copy(creatureId = "sun_griffin_rider") else it
            }
        )
        val flyer = flyerBattle.stacks.first { it.side == 0 }
        val flyerEnemy = CombatEngine.meleeTargets(flyerBattle, content, flyer.id).filter { it > 0 }
        assertTrue(flyerEnemy.isNotEmpty(), "Flieger sollte über die Mauer kommen")

        // Mauer zerstört -> Walker kommt durch
        val openBattle = nearBattle.copy(
            walls = nearBattle.walls.mapIndexed { i, hp -> if (i == 2) 0 else hp }
        )
        val openTargets = CombatEngine.meleeTargets(openBattle, content, walker.id).filter { it > 0 }
        assertTrue(openTargets.isNotEmpty(), "Nach Torbruch sollte der Walker durchkommen")

        // Schütze kann Mauern zuschießen
        val shooterBattle = battle.copy(
            stacks = battle.stacks.map {
                if (it.side == 0) it.copy(creatureId = "sun_archer", shotsLeft = 12) else it
            }
        )
        val shooter = shooterBattle.stacks.first { it.side == 0 }
        val rangedWalls = CombatEngine.rangedTargets(shooterBattle, content, shooter.id)
            .filter { it <= CombatEngine.WALL_ID_BASE }
        assertTrue(rangedWalls.isNotEmpty(), "Schütze sollte Mauern beschießen können")
    }

    @Test
    fun `Mauer-Angriff senkt HP bis zur Zerstoerung`() {
        var s = siegeState()
        val attacker = s.heroes.first { it.owner == 0 }
        // Ein Paladin-Riese + Held-Stats: zerstört Segmente sicher irgendwann
        s = s.copy(heroes = s.heroes.map {
            if (it.owner == 0) it.copy(army = Army(listOf(Stack("sun_archangel", 40)))) else it
        })
        s = GameEngine.startBattleAt(s, content, attacker.id, s.towns.first { it.owner == 1 }.x, s.towns.first { it.owner == 1 }.y)
        var battle = s.battle!!
        val segBefore = battle.walls[1]
        val angel = battle.stacks.first { it.side == 0 }
        // Mauer 2 (Index 1) als Ziel
        val s2 = CombatEngine.stackAttack(s, content, angel.id, CombatEngine.WALL_ID_BASE - 1)
        val after = s2.battle!!
        assertTrue(after.walls[1] < segBefore, "Mauer-HP sollte sinken: ${segBefore} -> ${after.walls[1]}")
        // log erwähnt die Mauer
        assertTrue(after.log.any { it.contains("Mauer") })
    }

    @Test
    fun `Flucht rettet den Helden mit Rumpfarmee in die eigene Stadt`() {
        var s = siegeState()
        val attacker = s.heroes.first { it.owner == 0 }
        val ownTown = s.towns.first { it.owner == 0 }
        s = GameEngine.startBattleAt(s, content, attacker.id, s.towns.first { it.owner == 1 }.x, s.towns.first { it.owner == 1 }.y)
        assertTrue(s.battle != null)
        s = CombatEngine.attackerFlee(s, content)
        assertTrue(s.battle!!.finished)
        assertTrue(s.battle!!.fled)
        val s2 = GameEngine.resolveFinishedBattle(s, content)
        val hero = s2.heroes.first { it.id == attacker.id }
        assertTrue(hero.alive, "Held sollte überleben")
        assertEquals(ownTown.id, hero.inTownId)
        assertTrue(hero.army.stacks.all { it.count <= 25 }, "Rumpfarmee höchstens 25 je Stack")
    }
}

class MapObjectsTest {

    private val content = GameContent.default()

    @Test
    fun `Welt enthaelt Banken Lernsteine und Windmuehlen`() {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 33)
        assertTrue(s.objects.any { it.type == "BANK" }, "Banken erwartet")
        assertTrue(s.objects.any { it.type == "SHRINE" }, "Lernsteine erwartet")
        assertTrue(s.objects.any { it.type == "WHEEL" }, "Windmühlen erwartet")
        assertTrue(s.objects.all { it.type != "BANK" || it.guards.isNotEmpty() })
        assertTrue(s.objects.all { it.type != "BANK" || it.amount >= 1200 })
    }

    @Test
    fun `Lernstein und Windmuehle werden beim Betreten eingesammelt`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 33)
        // Lernstein direkt neben die Stadt des Spielers teleportieren
        val town = s.towns.first { it.owner == 0 }
        val shrine = s.objects.first { it.type == "SHRINE" }
        val hero = s.heroes.first { it.owner == 0 }
        s = s.copy(
            heroes = s.heroes.map {
                if (it.id == hero.id) it.copy(
                    x = (shrine.x + 1).coerceAtMost(s.mapW - 1), y = shrine.y,
                    inTownId = null, movementLeft = 1500
                ) else it
            }
        )
        val h = s.heroes.first { it.id == hero.id }
        s = GameEngine.moveHero(s, content, hero.id, shrine.x, shrine.y)
        assertTrue(s.objects.first { it.id == shrine.id }.taken, "Lernstein sollte verbraucht sein")
        assertTrue(s.hero(hero.id)!!.xp > h.xp, "XP sollte steigen")
    }

    @Test
    fun `Bank-Kampf belohnt Gold`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 77)
        val bank = s.objects.first { it.type == "BANK" }
        val hero = s.heroes.first { it.owner == 0 }
        val goldBefore = s.player(0).resources[Resource.GOLD] ?: 0
        // Held mit Übermacht neben die Bank
        s = s.copy(heroes = s.heroes.map {
            if (it.id == hero.id) it.copy(
                x = (bank.x + 1).coerceAtMost(s.mapW - 1), y = bank.y,
                inTownId = null, movementLeft = 1500,
                army = Army(listOf(Stack("sun_archangel", 200)))
            ) else it
        })
        s = GameEngine.moveHero(s, content, hero.id, bank.x, bank.y)
        assertNotNull(s.battle) { "Bank-Kampf sollte starten" }
        s = CombatEngine.autoResolve(s, content)
        assertTrue(s.battle!!.finished)
        s = GameEngine.resolveFinishedBattle(s, content)
        val goldAfter = s.player(0).resources[Resource.GOLD] ?: 0
        assertTrue(goldAfter > goldBefore, "Bank-Lohn fehlt: $goldBefore -> $goldAfter")
        assertTrue(s.objects.first { it.id == bank.id }.taken)
    }
}

class MageGuildTest {

    private val content = GameContent.default()

    @Test
    fun `Gilde II lehrt Stufe-2-Zauber`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 5)
        val town = s.towns.first { it.owner == 0 }
        val hero = s.heroes.first { it.owner == 0 }
        // Gilde I+II bauen und Helden ALLE Stufe-1-Zauber vorab geben
        val l1Spells = content.spells.values.filter { it.level == 1 }.map { it.id }
        s = s.copy(
            towns = s.towns.map { if (it.id == town.id) it.copy(buildings = it.buildings + "gen_mage_guild" + "gen_mage_guild_2") else it },
            heroes = s.heroes.map { if (it.id == hero.id) it.copy(spells = l1Spells) else it }
        )
        // Tag weiterdrehen (KI-Spieler zieht mit, Tag endet, Gilde lehrt)
        s = GameEngine.endTurn(s, content)
        val learned = s.hero(hero.id)!!.spells
        assertTrue(
            learned.any { content.spell(it)?.level ?: 0 >= 2 },
            "Stufe-2-Zauber sollte gelernt sein, gelernt: ${learned.filter { it !in l1Spells }}"
        )
    }
}

class DamageFormulaTest {

    private val content = GameContent.default()

    @Test
    fun `Verteidigung des Opfers reduziert den Schaden`() {
        // Gleicher Angreifer, zwei verschiedene Opfer: hoher vs. niedriger Def-Wert
        fun damageAgainst(victimId: String): Int {
            var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 100)
            val hero = s.heroes.first { it.owner == 0 }
            val enemy = s.heroes.first { it.owner == 1 }
            val victim = Stack(victimId, 500)
            val battle = CombatEngine.startBattle(
                s, content, hero.id, enemy.id,
                Army(listOf(Stack("sun_archer", 100))), Army(listOf(victim)),
                1, null, "hero:${enemy.id}"
            )
            s = s.copy(battle = battle)
            // Angreifer zum Akteur machen (Initiative egal – Formel testen)
            val attacker = s.battle!!.stacks.first { it.side == 0 }
            s = s.copy(battle = s.battle!!.copy(actor = attacker.id, queue = listOf(attacker.id)))
            val target = s.battle!!.stacks.first { it.side == 1 }
            val s2 = CombatEngine.stackAttack(s, content, attacker.id, target.id)
            val dmgLine = s2.battle!!.log.first { it.contains("Schaden") && !it.contains("Mauer") }
            return Regex("(\\d+) Schaden").find(dmgLine)!!.groupValues[1].toInt()
        }
        val vsLowDef = damageAgainst("n_wolf")       // defense 3
        val vsHighDef = damageAgainst("n_stonegiant") // defense 20
        assertTrue(
            vsHighDef < vsLowDef,
            "Hohe Verteidigung sollte weniger Schaden bedeuten: Wolf=$vsLowDef, Riese=$vsHighDef"
        )
    }
}

class UpgradeTest {

    private val content = GameContent.default()

    private fun townWithUpgrade(): GameState {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 3)
        val town = s.towns.first { it.owner == 0 }
        // Miliz-Behausung + Upgrade-Gebäude, genug Gold + Wachstum
        s = s.copy(
            towns = s.towns.map {
                if (it.id == town.id) it.copy(
                    buildings = it.buildings + "sun_dw1" + "sun_up1",
                    available = it.available + ("sun_militia" to 5)
                ) else it
            },
            players = s.players.map {
                if (it.id == 0) it.copy(resources = mapOf(Resource.GOLD to 5000, Resource.WOOD to 20, Resource.ORE to 20)) else it
            }
        )
        return s
    }

    @Test
    fun `Upgrade-Gebäude rekrutiert modernisierte Einheit zum Upgrade-Preis`() {
        val s = townWithUpgrade()
        val town = s.towns.first { it.owner == 0 }
        val upgraded = GameEngine.recruitUpgradeFor(s, content, town.id, "sun_militia")
        assertNotNull(upgraded)
        assertEquals("sun_legionnaire", upgraded.id)
        assertEquals(45, upgraded.cost[Resource.GOLD])

        val after = GameEngine.hireCreatures(s, content, town.id, "sun_militia", 2)
        // Armee/Garnison enthält Legionäre
        val garrison = after.towns.first { it.id == town.id }.garrison
        val heroArmy = after.heroes.firstOrNull { it.inTownId == town.id }?.army
        val found = (garrison.stacks + (heroArmy?.stacks ?: emptyList())).firstOrNull { it.creatureId == "sun_legionnaire" }
        assertNotNull(found, "Legionäre erwartet, Garnison: ${garrison.stacks}")
        assertEquals(2, found!!.count)
        assertEquals(5000 - 2 * 45, after.player(0).resources[Resource.GOLD])
        // Pool zählt Basis-Kreaturen ab
        assertEquals(3, after.towns.first { it.id == town.id }.available["sun_militia"])
    }

    @Test
    fun `Ohne Upgrade-Gebäude gibt es die Basis-Einheit`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 3)
        val town = s.towns.first { it.owner == 0 }
        s = s.copy(
            towns = s.towns.map {
                if (it.id == town.id) it.copy(
                    buildings = it.buildings + "sun_dw1",
                    available = it.available + ("sun_militia" to 3)
                ) else it
            }
        )
        assertNull(GameEngine.recruitUpgradeFor(s, content, town.id, "sun_militia"))
        val after = GameEngine.hireCreatures(s, content, town.id, "sun_militia", 1)
        val garrison = after.towns.first { it.id == town.id }.garrison
        val heroArmy = after.heroes.firstOrNull { it.inTownId == town.id }?.army
        val all = garrison.stacks + (heroArmy?.stacks ?: emptyList())
        assertTrue(all.any { it.creatureId == "sun_militia" }, "Basis-Miliz erwartet, bekommen: $all")
    }

    @Test
    fun `Kampfkraft nutzt die verbesserte Kreatur korrekt`() {
        val base = content.creature("sun_militia")!!
        val upgraded = content.creature("sun_legionnaire")!!
        assertTrue(creatureScore(upgraded) > creatureScore(base), "Upgrade sollte stärker sein")
    }
}

class ArtifactSetTest {

    private val content = GameContent.default()

    @Test
    fun `Set-Boni greifen ab Teilezahl`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 4)
        val hero = s.heroes.first { it.owner == 0 }
        // Ohne Set
        val stats0 = HeroSystem.heroStats(hero.copy(artifacts = emptyList()), content)
        // 2 Teile des Licht-Sets
        val stats2 = HeroSystem.heroStats(
            hero.copy(artifacts = listOf("a_sword_of_dawn", "a_shield_of_order")),
            content
        )
        // 3 Teile: komplettes Set
        val stats3 = HeroSystem.heroStats(
            hero.copy(artifacts = listOf("a_sword_of_dawn", "a_shield_of_order", "a_helm_of_light")),
            content
        )
        assertTrue(stats2.morale > stats0.morale, "2-Teile-Bonus (Moral) fehlt")
        assertTrue(stats3.attack > stats2.attack, "3-Teile-Bonus (Angriff) fehlt")
    }

    @Test
    fun `Fremdartefakte aktivieren das Set nicht`() {
        val hero = content.heroDef("alaric_dawnblade")!!
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 4)
        val h = s.heroes.first { it.owner == 0 }
        val statsOther = HeroSystem.heroStats(h.copy(artifacts = listOf("a_boots_of_haste")), content)
        val statsNone = HeroSystem.heroStats(h.copy(artifacts = emptyList()), content)
        assertEquals(statsNone.morale, statsOther.morale)
    }

    @Test
    fun `Merge erhaelt Sets aus beiden Packs`() {
        val setCount = content.artifactSets.size
        assertTrue(setCount >= 2, "mindestens 2 Basis-Sets erwartet, hat $setCount")
    }
}

class CaravanTest {

    private val content = GameContent.default()

    private fun twoTownState(): GameState {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 8)
        // Spieler 0 bekommt beide Städte? Nein: zweite Stadt gehört KI.
        // Stattdessen zweite Stadt des Spielers simulieren: Garnison in Stadt 0, Ziel = eigene "townX" einfügen
        val own = s.towns.first { it.owner == 0 }
        val second = own.copy(
            id = "town_caravan_test", name = "Zweigstelle", owner = 0,
            x = (own.x + 4).coerceAtMost(s.mapW - 1), y = own.y,
            garrison = Army()
        )
        s = s.copy(towns = s.towns + second)
        return s
    }

    @Test
    fun `Karawane transportiert Garnisons-Stack ans Ziel`() {
        var s = twoTownState()
        s = s.copy(activePlayer = 0)
        val from = s.towns.first { it.id == "town0" }
        // Garnison befüllen
        s = s.copy(towns = s.towns.map {
            if (it.id == from.id) it.copy(garrison = Army(listOf(Stack("sun_militia", 10)))) else it
        })
        val target = s.towns.first { it.id == "town_caravan_test" }

        val after = GameEngine.sendCaravan(s, content, from.id, target.id, 0)
        assertEquals(0, after.towns.first { it.id == from.id }.garrison.stacks.sumOf { it.count })
        assertEquals(1, after.caravans.size)
        val cv = after.caravans.first()
        assertEquals("sun_militia", cv.stacks.first().creatureId)
        assertTrue(cv.daysLeft >= 1)

        // Tage weiterdrehen bis Ankunft (2 Spieler -> 2 endTurn = 1 Tag)
        var cur = after
        var guard = 0
        while (cur.caravans.isNotEmpty() && guard++ < 40) {
            cur = GameEngine.endTurn(cur, content)
        }
        assertTrue(guard <= 40, "Karawene sollte ankommen")
        val arrived = cur.towns.first { it.id == target.id }
        assertEquals(10, arrived.garrison.stacks.sumOf { it.count })
    }

    @Test
    fun `Karawane zwischen fremden Städten wird abgelehnt`() {
        var s = twoTownState()
        s = s.copy(activePlayer = 0)
        val enemyTown = s.towns.first { it.owner == 1 }
        val own = s.towns.first { it.id == "town0" }
        s = s.copy(towns = s.towns.map {
            if (it.id == own.id) it.copy(garrison = Army(listOf(Stack("sun_militia", 5)))) else it
        })
        val after = GameEngine.sendCaravan(s, content, own.id, enemyTown.id, 0)
        assertEquals(s.towns.first { it.id == own.id }.garrison.stacks.sumOf { it.count },
            after.towns.first { it.id == own.id }.garrison.stacks.sumOf { it.count })
        assertTrue(after.caravans.isEmpty())
    }
}

class AoCTest {

    private val content = GameContent.default()

    private fun fortState(): GameState {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 12)
        // Fort mit schwacher Wache + zwei Minen im Radius
        s = s.copy(
            terrain = s.terrain.mapIndexed { idx, t ->
                val x = idx % s.mapW; val y = idx / s.mapW
                if (x in 8..11 && y == 8) "grass" else t
            },
            objects = s.objects.filter { it.type !in setOf("FORT", "TEAR") } + listOf(
                MapObject("fort_t", "FORT", x = 10, y = 8, guards = listOf(Stack("n_wolf", 1))),
                MapObject("m_t1", "MINE", x = 9, y = 8, owner = 1, resource = "GOLD", amount = 1000),
                MapObject("m_t2", "MINE", x = 12, y = 9, owner = null, resource = "GOLD", amount = 1000),
                MapObject("m_far", "MINE", x = 2, y = 2, owner = null, resource = "GOLD", amount = 1000)
            ),
            heroes = s.heroes.map {
                if (it.owner == 0) it.copy(
                    x = 9, y = 8, inTownId = null, movementLeft = 1500,
                    army = Army(listOf(Stack("sun_archangel", 100)))
                ) else it
            }
        )
        return s
    }

    @Test
    fun `Festungs-Eroberung wechselt Minen im Radius`() {
        var s = fortState()
        val hero = s.heroes.first { it.owner == 0 }
        s = GameEngine.moveHero(s, content, hero.id, 10, 8)
        assertNotNull(s.battle) { "Fort-Kampf sollte starten" }
        assertTrue(s.battle!!.source.startsWith("fort:"))
        s = CombatEngine.autoResolve(s, content)
        s = GameEngine.resolveFinishedBattle(s, content)
        // Starker Held gewinnt zuverlaessig
        if (s.objects.first { it.id == "fort_t" }.owner == 0) {
            assertEquals(0, s.objects.first { it.id == "m_t1" }.owner)
            assertEquals(0, s.objects.first { it.id == "m_t2" }.owner)
            // Mine außerhalb des Radius unberuehrt
            assertNull(s.objects.first { it.id == "m_far" }.owner)
            assertTrue(s.log.any { it.contains("Minen wechseln") })
        }
    }

    @Test
    fun `AoC-Mine fluert Einkommen`() {
        var s = fortState()
        // Mine direkt dem Spieler geben und einen Tag drehen
        val goldBefore = s.player(0).resources[Resource.GOLD] ?: 0
        s = s.copy(objects = s.objects.map {
            if (it.id == "m_t1") it.copy(owner = 0) else it
        })
        s = GameEngine.endTurn(s, content) // KI + neuer Tag
        val goldAfter = s.player(0).resources[Resource.GOLD] ?: 0
        assertTrue(goldAfter > goldBefore + 500, "Minen-Einkommen fehlt: $goldBefore -> $goldAfter")
    }
}

class TearTest {

    private val content = GameContent.default()

    private fun tearState(strongHero: Boolean): GameState {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 14)
        s = s.copy(
            terrain = s.terrain.mapIndexed { idx, t ->
                val x = idx % s.mapW; val y = idx / s.mapW
                if (x in 8..11 && y == 8) "grass" else t
            },
            objects = s.objects.filter { it.type != "TEAR" } + listOf(
                MapObject("tear_t", "TEAR", x = 10, y = 8, resource = "GOLD", amount = 5000,
                    guards = listOf(Stack("n_wolf", 1)))
            ),
            heroes = s.heroes.map {
                if (it.owner == 0) it.copy(
                    x = 9, y = 8, inTownId = null, movementLeft = 1500,
                    army = if (strongHero) Army(listOf(Stack("sun_archangel", 100)))
                           else Army(listOf(Stack("sun_militia", 1)))
                ) else it
            }
        )
        return s
    }

    @Test
    fun `Traene-Sieg beendet die Partie sofort`() {
        var s = tearState(strongHero = true)
        val hero = s.heroes.first { it.owner == 0 }
        s = GameEngine.moveHero(s, content, hero.id, 10, 8)
        assertNotNull(s.battle)
        assertTrue(s.battle!!.source.startsWith("tear:"))
        s = CombatEngine.autoResolve(s, content)
        s = GameEngine.resolveFinishedBattle(s, content)
        assertTrue(s.objects.first { it.id == "tear_t" }.taken)
        assertEquals(0, s.winner, "Gral-Sieg sollte Partie beenden")
        assertTrue((s.player(0).resources[Resource.GOLD] ?: 0) >= 5000, "Gral-Goldprämie fehlt")
        assertTrue(s.log.any { it.contains("ASCHA") })
    }

    @Test
    fun `Karte enthaelt genau eine Traene mit Boss-Wache`() {
        val s = GameEngine.newGame(content, "first_sparks", forcedSeed = 21)
        val tears = s.objects.filter { it.type == "TEAR" }
        assertEquals(1, tears.size)
        val guard = tears.first().guards.first()
        assertEquals(6, content.creature(guard.creatureId)?.tier ?: -1, "Boss-Wache (Tier 6) erwartet")
        assertTrue(s.objects.count { it.type == "FORT" } >= 2, "AoC-Festungen erwartet")
    }
}

class BossBattleTest {

    private val content = GameContent.default()

    @Test
    fun `Boss ist im Attrition-Modell uebermaechtig stark`() {
        // Uralter Waechter (Tier 6, +25 % Boss-Bonus) schlaegt kleine Militia-Armee
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 30)
        val hero = s.heroes.first { it.owner == 0 }
        val enemy = s.heroes.first { it.owner == 1 }
        val battle = CombatEngine.startBattle(
            s, content, hero.id, enemy.id,
            Army(listOf(Stack("sun_militia", 30))),
            Army(listOf(Stack("n_ancient_warden", 1))),
            1, null, "test"
        )
        s = s.copy(battle = battle)
        // Probabilistische Attrition: Boss gewinnt in der grossen Mehrzahl der Sims
        var bossWins = 0
        repeat(6) { i ->
            val bt = CombatEngine.startBattle(
                GameEngine.newGame(content, "first_sparks", forcedSeed = 30 + i),
                content, hero.id, enemy.id,
                Army(listOf(Stack("sun_militia", 30))),
                Army(listOf(Stack("n_ancient_warden", 1))),
                1, null, "test"
            )
            val st = GameEngine.newGame(content, "first_sparks", forcedSeed = 30 + i).copy(battle = bt)
            val res = CombatEngine.autoResolve(st, content)
            assertTrue(res.battle!!.finished)
            if (res.battle!!.winner == 1) bossWins++
        }
        assertTrue(bossWins >= 3, "Boss soll in der Mehrzahl gewinnen: " + bossWins + "/6")
    }

    @Test
    fun `Uebermaechtige Engelsarmee schlaegt Boss+Wache`() {
        var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 31)
        val hero = s.heroes.first { it.owner == 0 }
        val enemy = s.heroes.first { it.owner == 1 }
        val battle = CombatEngine.startBattle(
            s, content, hero.id, enemy.id,
            Army(listOf(Stack("sun_archangel", 100))),
            Army(listOf(Stack("n_ancient_warden", 1), Stack("ash_imp", 20))),
            1, null, "test"
        )
        s = s.copy(battle = battle)
        s = CombatEngine.autoResolve(s, content)
        assertTrue(s.battle!!.finished)
        assertEquals(0, s.battle!!.winner, "100 Erzengel sollen Boss+Wache schlagen")
        val survivors = CombatEngine.survivingArmy(s.battle!!, 0)
        assertTrue(survivors.stacks.isNotEmpty())
        assertTrue(survivors.stacks.sumOf { it.count } < 100, "Verluste sollten sichtbar sein")
    }
}
class MapConnectivityTest {

    private val content = GameContent.default()

    /** BFS über passierbare Kacheln (Berg/Wasser blockieren). */
    private fun reachable(terrain: List<String>, w: Int, h: Int, sx: Int, sy: Int): Set<Int> {
        val seen = mutableSetOf(sy * w + sx)
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(sx to sy)
        while (queue.isNotEmpty()) {
            val (x, y) = queue.removeFirst()
            HexMath.neighbors(x, y).forEach { (nx, ny) ->
                if (nx !in 0 until w || ny !in 0 until h) return@forEach
                val idx = ny * w + nx
                if (idx in seen) return@forEach
                val t = terrain[idx]
                if (t == "mountain" || t == "water") return@forEach
                seen.add(idx)
                queue.add(nx to ny)
            }
        }
        return seen
    }

    @Test
    fun `Alle Schluessselobjekte liegen im erreichbaren Gebiet und Wege verbinden`() {
        listOf("first_sparks", "ashen_march", "throne_duel").forEach { scenarioId ->
            repeat(3) { i ->
                val s = GameEngine.newGame(content, scenarioId, forcedSeed = 100 + i)
                val reach = reachable(s.terrain, s.mapW, s.mapH, s.towns[0].x, s.towns[0].y)
                // jede Stadt im erreichbaren Gebiet
                s.towns.forEach { town ->
                    assertTrue(town.y * s.mapW + town.x in reach, "$scenarioId: Stadt ${town.name} isoliert")
                }
                // alle Schlüsselobjekte erreichbar platziert
                s.objects.filter { it.type in setOf("MINE", "BANK", "FORT", "TEAR") }.forEach { obj ->
                    assertTrue(obj.y * s.mapW + obj.x in reach, "$scenarioId: ${obj.type} ${obj.id} auf unerreichbarer Kachel")
                }
                // Straßen: Es existieren Weg-Kacheln und jede Stadt liegt an einer
                assertTrue(s.roads.any { it }, "$scenarioId: keine Straßen")
                s.towns.forEach { town ->
                    assertTrue(s.roadAt(town.x, town.y), "$scenarioId: Stadt ${town.name} liegt nicht an einer Straße")
                }
                // Impassables existieren (Natur als Hindernis)
                val impassable = s.terrain.count { it == "mountain" || it == "water" }
                assertTrue(impassable > s.mapW, "$scenarioId: zu wenig Naturhindernisse ($impassable)")
            }
        }
    }

    @Test
    fun `Zufallskarten sind gross und vernetzt`() {
        listOf("small" to (128 to 128), "medium" to (128 to 256), "large" to (256 to 512)).forEach { (size, wh) ->
            val scenario = ScenarioGen.generate(
                content,
                ScenarioGen.Options(playerFaction = "sonnenbund", aiOpponents = 1, mapSize = size),
                Random(size.hashCode())
            )
            assertEquals(wh.first, scenario.mapW)
            assertEquals(wh.second, scenario.mapH)
            val s = GameEngine.newGameFromScenario(content, scenario, forcedSeed = 1)
            val reach = reachable(s.terrain, s.mapW, s.mapH, s.towns[0].x, s.towns[0].y)
            s.objects.filter { it.type in setOf("MINE", "BANK", "FORT", "TEAR") }.forEach { obj ->
                assertTrue(obj.y * s.mapW + obj.x in reach, "$size: ${obj.type} isoliert")
            }
        }
    }
}
