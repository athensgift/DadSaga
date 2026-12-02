package app.dadsaga.presentation.shared

import app.dadsaga.domain.ChildAge
import app.dadsaga.heroart.ChildStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** How a child is drawn (ADR-0097 §3), named as iOS's suite "CompanionStage" in `CompanionTests.swift`. */
class CompanionTests {
    @Test
    fun `given an age in months, when choosing how the child is drawn, then the stage follows the age bands`() {
        val expected =
            listOf(
                0 to CompanionStage.BABY,
                11 to CompanionStage.BABY,
                12 to CompanionStage.TODDLER,
                35 to CompanionStage.TODDLER,
                36 to CompanionStage.PRESCHOOLER,
                71 to CompanionStage.PRESCHOOLER,
                72 to CompanionStage.KID,
                150 to CompanionStage.KID,
            )
        for ((months, stage) in expected) {
            assertEquals(stage, CompanionStage.of(ChildAge.Months(months)), "$months months")
        }
    }

    @Test
    fun `given a child not born yet, when choosing how they are drawn, then it is the mark for a child on the way`() {
        assertEquals(CompanionStage.ON_THE_WAY, CompanionStage.of(ChildAge.BeforeBirth))
        assertNull(CompanionStage.ON_THE_WAY.childStage)
    }

    @Test
    fun `given each born stage, when drawn, then it is the figure of the same name`() {
        assertEquals(
            ChildStage.entries.toList(),
            CompanionStage.entries.mapNotNull { it.childStage },
        )
        for (stage in CompanionStage.entries.drop(1)) {
            assertEquals(stage.name, stage.childStage?.name)
        }
    }
}
