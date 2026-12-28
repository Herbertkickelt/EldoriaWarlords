package com.eldoria.warlords.core

import java.io.File
import kotlin.test.Test

class AutosimDebugTest {
    @Test
    fun mikro() {
        var pack = GameContent.default().pack
        val dir = File(javaClass.classLoader.getResource("content-packs").toURI())
        dir.listFiles { f: File -> f.extension == "json" }!!.sortedBy { it.name }.forEach { f ->
            pack = ContentPacks.merge(pack, GameContent.fromJson(f.readText()).pack)
        }
        val content = GameContent(pack)
        fun army(f: String): Army {
            val byTier = content.buildingsFor(f)
                .filter { b -> b.creatureId != null && !b.effects.containsKey("upgrade") }
                .mapNotNull { content.creature(it.creatureId!!) }
                .distinctBy { it.tier }.sortedBy { it.tier }
            val counts = listOf(20, 10, 5)
            return Army(byTier.take(3).mapIndexed { i, c -> Stack(c.id, counts[i]) })
        }
        val aA = army("arkanturn")
        val aS = army("sonnenbund")
        println("A_ARMY=" + aA.stacks.joinToString { it.creatureId + "x" + it.count } + " P=" + aA.totalPower(content))
        println("S_ARMY=" + aS.stacks.joinToString { it.creatureId + "x" + it.count } + " P=" + aS.totalPower(content))
        for (i in 0 until 3) {
            var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 1000 + i)
            val hA = s.heroes.first { it.owner == 0 }
            val hB = s.heroes.first { it.owner == 1 }
            val battle = CombatEngine.startBattle(s, content, hA.id, hB.id, aA, aS, 1, null, "t")
            s = s.copy(battle = battle)
            s = CombatEngine.autoResolve(s, content)
            println("SIM" + i + " " + (s.battle!!.log.lastOrNull() ?: "?") + " winner=" + s.battle!!.winner)
        }
    }
}
