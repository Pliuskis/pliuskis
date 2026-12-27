package lt.setkus.pliuskis.core.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.carecard.SafetyLevel.SAFE
import lt.setkus.pliuskis.core.carecard.SafetyLevel.TOXIC
import lt.setkus.pliuskis.core.carecard.SafetyLevel.UNKNOWN

private val EXPECTED =
    listOf(
        Triple(SAFE, SAFE, UNKNOWN) to SafetySummary.SAFE_FOR_PETS,
        Triple(SAFE, SAFE, SAFE) to SafetySummary.SAFE,
        Triple(UNKNOWN, UNKNOWN, UNKNOWN) to SafetySummary.UNKNOWN,
        Triple(SAFE, UNKNOWN, SAFE) to SafetySummary.UNKNOWN,
        Triple(UNKNOWN, SAFE, SAFE) to SafetySummary.UNKNOWN,
        Triple(TOXIC, TOXIC, TOXIC) to SafetySummary.TOXIC,
        Triple(UNKNOWN, UNKNOWN, TOXIC) to SafetySummary.TOXIC,
        Triple(SAFE, SAFE, TOXIC) to SafetySummary.TOXIC,
        Triple(TOXIC, UNKNOWN, SAFE) to SafetySummary.TOXIC,
        Triple(SAFE, TOXIC, SAFE) to SafetySummary.TOXIC,
    )

class Story1CareSafetySummaryTest :
    FunSpec({
        EXPECTED.forEach { (levels, summary) ->
            test("testStory1_${levels}Gives$summary") {
                val (cats, dogs, children) = levels
                val safety = CareSafety(cats, dogs, children, SafetyScope.SPECIES, source = null)

                safety.summary shouldBe summary
                listOf(safety.cats, safety.dogs, safety.children) shouldBe listOf(cats, dogs, children)
            }
        }
    })
