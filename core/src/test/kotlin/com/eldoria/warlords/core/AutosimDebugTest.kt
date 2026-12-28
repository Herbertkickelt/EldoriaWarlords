package com.eldoria.warlords.core

import java.io.File
import kotlin.test.Test

class AutosimDebugTest {
    @Test
    fun kraefte() {
        var pack = GameContent.default().pack
        val dir = File(javaClass.classLoader.getResource("content-packs").toURI())
        dir.listFiles { f: File -> f.extension == "json" }!!.sortedBy { it.name }.forEach { f ->
            pack = ContentPacks.merge(pack, GameContent.fromJson(f.readText()).pack)
        }
        val content = GameContent(pack)
        for (i in 0 until 3) {
            var s = GameEngine.newGame(content, "first_sparks", forcedSeed = 1000 + i)
            val hA = s.heroes.first { it.owner == 0 }
            val hB = s.heroes.first { it.owner == 1 }
            val battle = CombatEngine.startBattle(
                s, content, hA.id, hB.id,
                Army(listOf(Stack("sun_militia", 20), Stack("sun_archer", 10), Stack("sun_griffin_rider", 5))),
                Army(listOf(Stack("thornwatch_scout", 20), Stack("thornwatch_thorn_archer", 10), Stack("thornwatch_stag_rider", 5))),
                1, null, "t"
            )
            s = s.copy(battle = battle)
            s = CombatEngine.autoResolve(s, content)
            println("K" + i + " " + (s.battle!!.log.lastOrNull() ?: "?"))
        }
    }
}
