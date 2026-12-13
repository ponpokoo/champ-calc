package com.pokechamp.calc.ui.calc

import com.pokechamp.calc.data.master.DirectoryOverrideMasterDataSource
import com.pokechamp.calc.data.master.MasterDataRepository
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Temporary JVM replay harness. See docs/voice-correction-experiment.md. */
class VoiceLabReplayTest {
    @Test
    fun compareParsedConditions() = runBlocking {
        val root = listOf(File("."), File("..")).first { File(it, "app/src/main/assets/data").isDirectory }
        val results = File(root, "build/voice-lab/results")
        val catalog = MasterDataRepository(DirectoryOverrideMasterDataSource(File(root, "app/src/main/assets/data"))).load()
        val state = CalcUiState(isLoading = false, catalog = catalog, isVoiceInputSheetOpen = true)
        val counts = sortedMapOf<String, Int>()
        File(results, "outcomes.tsv").bufferedWriter().use { log ->
            File(results, "commands.tsv").forEachLine { line ->
                val fields = line.split('\t')
                val (group, input, expected) = fields
                val gold = if (expected == "-") null else state.parseVoice(expected)
                val baseline = state.chooseVoiceCommand(listOf(state.parseVoice(input)))
                val methods = listOf("current", "kana", "reading", "guard", "edit", "compact")
                check(methods.size == fields.size - 2)
                for ((method, candidate) in methods.zip(listOf(input) + fields.drop(3))) {
                    val useOriginal = baseline.autoApply || input == candidate
                    val decision = if (useOriginal) baseline else state.chooseVoiceCommand(listOf(state.parseVoice(candidate)))
                    val command = decision.best
                    val result = when {
                        !decision.autoApply -> "hold"
                        gold == null || command == null -> "wrong"
                        command.attackerSpecies == gold.attackerSpecies &&
                            command.defenderSpecies == gold.defenderSpecies && command.move == gold.move &&
                            command.attack == gold.attack && command.defense == gold.defense &&
                            command.attackerActualStats == gold.attackerActualStats &&
                            command.defenderActualStats == gold.defenderActualStats &&
                            command.defenderHpPercent == gold.defenderHpPercent && command.field == gold.field -> "correct"
                        else -> "wrong"
                    }
                    val key = "$group\t$method\t$result"
                    counts[key] = (counts[key] ?: 0) + 1
                    log.appendLine("$key\t$input\t$expected\t${if (useOriginal) input else candidate}\t${command?.toSummaryJa()}")
                }
            }
        }
        check(counts.isNotEmpty())
        File(results, "counts.tsv").writeText(counts.map { "${it.key}\t${it.value}" }.joinToString("\n"))
    }
}
