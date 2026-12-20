package com.pokechamp.calc.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceInputGuideCatalogTest {

    @Test
    fun allSectionsExistInEnumOrderWithoutEmptyBlocks() {
        val sections = VoiceInputGuideCatalog.sections
        assertEquals(VoiceGuideSectionId.entries, sections.map { it.id })
        assertTrue(VoiceInputGuideCatalog.intro.headline.isNotBlank())
        assertTrue(VoiceInputGuideCatalog.intro.firstExample.isNotBlank())
        assertEquals(3, VoiceInputGuideCatalog.intro.steps.size)
        sections.forEach { section ->
            assertTrue("Section ${section.id} must have blocks", section.blocks.isNotEmpty())
        }
    }

    @Test
    fun coversExpectedStatsItemsAbilitiesMovesAndFaqCounts() {
        val sectionsById = VoiceInputGuideCatalog.sections.associateBy { it.id }

        val statsGrid = sectionsById.getValue(VoiceGuideSectionId.STATS)
            .blocks.filterIsInstance<VoiceGuideBlock.StatReadingGrid>()
            .single()
        val statSymbols = statsGrid.pairs.flatMap { listOf(it.first.symbol, it.second.symbol) }.toSet()
        assertEquals(setOf("H", "A", "B", "C", "D", "S"), statSymbols)

        val itemTable = sectionsById.getValue(VoiceGuideSectionId.ITEMS)
            .blocks.filterIsInstance<VoiceGuideBlock.TwoColumnTable>()
            .single()
        assertEquals(11, itemTable.rows.size)

        val abilityChips = sectionsById.getValue(VoiceGuideSectionId.ABILITIES)
            .blocks.filterIsInstance<VoiceGuideBlock.ChipGroup>()
            .single()
        assertEquals(8, abilityChips.items.size)

        val moveChipGroups = sectionsById.getValue(VoiceGuideSectionId.MOVES)
            .blocks.filterIsInstance<VoiceGuideBlock.ChipGroup>()
        assertEquals(2, moveChipGroups.size)
        assertEquals(5, moveChipGroups[0].items.size)
        assertEquals(13, moveChipGroups[1].items.size)

        val faqList = sectionsById.getValue(VoiceGuideSectionId.TROUBLESHOOTING)
            .blocks.filterIsInstance<VoiceGuideBlock.FaqList>()
            .single()
        assertEquals(3, faqList.items.size)
        faqList.items.forEach { faq ->
            assertTrue(faq.question.isNotBlank())
            assertTrue(faq.answer.isNotBlank())
        }
    }
}
