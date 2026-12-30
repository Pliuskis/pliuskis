package lt.setkus.pliuskis.core.presentation.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareDeep
import lt.setkus.pliuskis.core.carecard.CareDetail
import lt.setkus.pliuskis.core.carecard.PlantSymptom

private fun cardWith(
    detail: CareDetail = CareDetail(null, null, null, null, null),
    deep: CareDeep = CareDeep(null, null, null, null),
): CareCard = card("1-a").copy(detail = detail, deep = deep)

private fun humiditySummary(text: String): String? =
    careRows(cardWith(detail = CareDetail(text, null, null, null, null)))
        .deeper
        .first { it.kind == CareRowKind.HUMIDITY }
        .summary

class Story1CareRowsTest :
    FunSpec({
        test("testStory1_theDeeperListHoldsFiveRowsInOrder") {
            val rows = careRows(cardWith())

            rows.deeper.map { it.kind } shouldBe
                listOf(
                    CareRowKind.HUMIDITY,
                    CareRowKind.TEMPERATURE,
                    CareRowKind.FEEDING,
                    CareRowKind.REPOTTING,
                    CareRowKind.SOIL,
                )
            rows.deeper.map { it.list }.toSet() shouldBe setOf(CareRowList.DEEPER)
        }

        test("testStory1_theWhenNeededListHoldsFourRowsInOrder") {
            val rows = careRows(cardWith())

            rows.whenNeeded.map { it.kind } shouldBe
                listOf(
                    CareRowKind.SEASONS,
                    CareRowKind.SYMPTOMS,
                    CareRowKind.PROPAGATION,
                    CareRowKind.SIZE,
                )
            rows.whenNeeded.map { it.list }.toSet() shouldBe setOf(CareRowList.WHEN_NEEDED)
        }

        test("testStory1_theListsAreTheSameForEveryKindOfCard") {
            val sourced =
                cardWith(
                    detail = CareDetail("a", "b", "c", "d", "e"),
                    deep = CareDeep("f", listOf(PlantSymptom("Pale leaves", "Move it.")), "h", "i"),
                )

            careRows(sourced).deeper.size shouldBe 5
            careRows(sourced).whenNeeded.size shouldBe 4
            careRows(cardWith()).deeper.map { it.kind } shouldBe careRows(sourced).deeper.map { it.kind }
            careRows(cardWith()).whenNeeded.map { it.kind } shouldBe careRows(sourced).whenNeeded.map { it.kind }
        }

        test("testStory1_aTextRowIsSourcedWithTheFirstSentenceAndTheWholeText") {
            val text = "Feed once a month in spring and summer. Use half strength."
            val row =
                careRows(cardWith(detail = CareDetail(null, null, text, null, null)))
                    .deeper
                    .first { it.kind == CareRowKind.FEEDING }

            row.sourced shouldBe true
            row.summary shouldBe "Feed once a month in spring and summer."
            row.text shouldBe text
            row.pairs shouldBe null
        }

        test("testStory1_everyTextFieldFeedsItsOwnRow") {
            val rows =
                careRows(
                    cardWith(
                        detail = CareDetail("humidity.", "temperature.", "feeding.", "repotting.", "soil."),
                        deep = CareDeep("seasons.", null, "propagation.", "size."),
                    ),
                )

            (rows.deeper + rows.whenNeeded)
                .filter { it.kind != CareRowKind.SYMPTOMS }
                .associate { it.kind to it.text } shouldBe
                mapOf(
                    CareRowKind.HUMIDITY to "humidity.",
                    CareRowKind.TEMPERATURE to "temperature.",
                    CareRowKind.FEEDING to "feeding.",
                    CareRowKind.REPOTTING to "repotting.",
                    CareRowKind.SOIL to "soil.",
                    CareRowKind.SEASONS to "seasons.",
                    CareRowKind.PROPAGATION to "propagation.",
                    CareRowKind.SIZE to "size.",
                )
        }

        test("testStory1_aMarkNotFollowedByASpaceAndACapitalDoesNotEndTheSentence") {
            humiditySummary("Likes humid air, e.g. a bathroom") shouldBe "Likes humid air, e.g. a bathroom"
        }

        test("testStory1_anExclamationMarkEndsTheSentenceAndSpacesAreTrimmed") {
            humiditySummary("  Mist it on dry days!  Not in winter.") shouldBe "Mist it on dry days!"
        }

        test("testStory1_aLineBreakAfterTheMarkEndsTheSentence") {
            humiditySummary("Water when dry.\nNot in winter.") shouldBe "Water when dry."
        }

        test("testStory1_aTextWithoutAMarkIsItsOwnSummary") {
            humiditySummary("Keep it warm") shouldBe "Keep it warm"
        }

        test("testStory1_aQuestionMarkEndsTheSentence") {
            humiditySummary("Is the air dry? Mist it.") shouldBe "Is the air dry?"
        }

        test("testStory1_aMarkFollowedByALowerCaseLetterDoesNotEndTheSentence") {
            humiditySummary("Keep it at 20. then watch it") shouldBe "Keep it at 20. then watch it"
        }

        test("testStory1_aMarkFollowedByTheEndOfTheTextKeepsTheWholeText") {
            humiditySummary("Mist it on dry days.") shouldBe "Mist it on dry days."
        }

        test("testStory1_theFullTextKeepsLineBreaksAndSpacesAsItCame") {
            val text = "  Water when dry.\nNot in winter.  "
            val row =
                careRows(cardWith(detail = CareDetail(text, null, null, null, null)))
                    .deeper
                    .first { it.kind == CareRowKind.HUMIDITY }

            row.text shouldBe text
        }

        test("testStory1_theSymptomsSummaryJoinsTheSymptomsInTheCardsOrder") {
            val pairs =
                listOf(
                    PlantSymptom("Yellow leaves", "Water less."),
                    PlantSymptom("Brown tips", "Mist it."),
                    PlantSymptom("Drooping", "Water now."),
                )
            val row =
                careRows(cardWith(deep = CareDeep(null, pairs, null, null)))
                    .whenNeeded
                    .first { it.kind == CareRowKind.SYMPTOMS }

            row.sourced shouldBe true
            row.summary shouldBe "Yellow leaves, Brown tips, Drooping"
            row.pairs shouldBe pairs
            row.text shouldBe null
        }

        test("testStory1_aSingleSymptomIsItsOwnSummary") {
            val pairs = listOf(PlantSymptom("Pale leaves", "Move it closer to a window."))
            val row =
                careRows(cardWith(deep = CareDeep(null, pairs, null, null)))
                    .whenNeeded
                    .first { it.kind == CareRowKind.SYMPTOMS }

            row.summary shouldBe "Pale leaves"
            row.pairs shouldBe pairs
        }

        test("testStory1_aCardWithNoAdviceHasNineRowsThatAreNotSourced") {
            val rows = careRows(cardWith())

            (rows.deeper + rows.whenNeeded).size shouldBe 9
            (rows.deeper + rows.whenNeeded).forEach { row ->
                row.sourced shouldBe false
                row.summary shouldBe null
                row.text shouldBe null
                row.pairs shouldBe null
            }
        }

        test("testStory1_eachRowDecidesOnItsOwnWhetherItIsSourced") {
            val rows = careRows(cardWith(detail = CareDetail("Mist it. Daily.", null, null, null, null)))

            rows.deeper.first { it.kind == CareRowKind.HUMIDITY }.sourced shouldBe true
            rows.deeper.first { it.kind == CareRowKind.TEMPERATURE }.sourced shouldBe false
            rows.deeper.first { it.kind == CareRowKind.TEMPERATURE }.summary shouldBe null
        }

        test("testStory1_sourcedSymptomsLeaveTheTextRowsOfTheDeepFieldsUnsourced") {
            val rows = careRows(cardWith(deep = CareDeep(null, listOf(PlantSymptom("Pale", "Move it.")), null, null)))

            rows.whenNeeded.first { it.kind == CareRowKind.SEASONS }.sourced shouldBe false
            rows.whenNeeded.first { it.kind == CareRowKind.SYMPTOMS }.sourced shouldBe true
        }
    })
