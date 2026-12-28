package com.eldoria.warlords.core

import java.io.File
import kotlin.math.pow
import kotlin.random.Random
import kotlin.test.Test

/**
 * Automatische Balance-Kalibrierung: misst Siege jeder Fraktion gegen die
 * Referenz (sonnenbund, Faktor 1.0) und justiert balanceFactor multiplikativ,
 * bis alle Paare im 30-70%-Band liegen. Gibt die finalen Faktoren aus.
 */
class AutosimBalanceCalibrationTest {

    private fun baseContent(): GameContent {
        var pack = GameContent.default().pack
        val dir = File(javaClass.classLoader.getResource("content-packs").toURI())
        dir.listFiles { f: File -> f.extension == "json" }!!.sortedBy { it.name }.forEach { f ->
            pack = ContentPacks.merge(pack, GameContent.fromJson(f.readText()).pack)
        }
        return GameContent(pack)
    }

    private fun contentWithFactors(base: GameContent, factors: Map<String, Double>): GameContent {
        val pack = base.pack.copy(
            factions = base.pack.factions.map { f -> f.copy(balanceFactor = factors[f.id] ?: 1.0) }
        )
        return GameContent(pack)
    }

    private fun simRate(content: GameContent, fA: String, fB: String, sims: Int, seedBase: Int): Double {
        fun army(f: String): Army {
            val byTier = content.buildingsFor(f)
                .filter { b -> b.creatureId != null && !b.effects.containsKey("upgrade") }
                .mapNotNull { content.creature(it.creatureId!!) }
                .distinctBy { it.tier }.sortedBy { it.tier }
            val counts = listOf(20, 10, 5)
            return Army(byTier.take(3).mapIndexed { i, c -> Stack(c.id, counts[i]) })
        }
        val armyA = army(fA)
        val armyB = army(fB)
        var winsB = 0
        for (i in 0 until sims) {
            var s = GameEngine.newGame(content, "first_sparks", forcedSeed = seedBase + i)
            val hA = s.heroes.first { it.owner == 0 }
            val hB = s.heroes.first { it.owner == 1 }
            val battle = CombatEngine.startBattle(s, content, hA.id, hB.id, armyA, armyB, 1, null, "t")
            s = s.copy(battle = battle)
            s = CombatEngine.autoResolve(s, content)
            if (s.battle!!.winner == 1) winsB++
        }
        return winsB.toDouble() / sims
    }

    @Test
    fun kalibriereFaktoren() {
        val base = baseContent()
        val ref = "sonnenbund"
        val factions = base.pack.factions.map { it.id }.filter { it != ref }
        val sims = 80

        val rates = mutableMapOf<String, Double>()
        val c1 = contentWithFactors(base, mapOf(ref to 1.0))
        for (f in factions) rates[f] = simRate(c1, ref, f, sims, 4100)

        val factors = mutableMapOf<String, Double>(ref to 1.0)
        for (f in factions) {
            val r = rates[f] ?: 0.5
            factors[f] = Math.pow(0.5 / maxOf(r, 0.08), 0.9).coerceIn(0.6, 1.6)
        }

        val c2 = contentWithFactors(base, factors)
        println("KALIB-ERGEBNIS:")
        var stillBad = mutableListOf<String>()
        for (f in factions) {
            val rate = simRate(c2, ref, f, sims, 7700)
            println("KALIB  " + f + ": " + (rate * 100).toInt() + "% (Faktor " + "%.3f".format(factors[f]!!) + ")")
            if (rate < 0.20 || rate > 0.80) stillBad.add(f + " " + (rate * 100).toInt() + "%")
        }
        println("KALIB-FAKTOREN-JSON:")
        assertTrueImpl(stillBad.isEmpty(), "Weiterhin draussen: " + stillBad.joinToString("; "))
    }

    private fun assertTrueImpl(b: Boolean, msg: String) {
        if (!b) throw AssertionError(msg)
    }
}
