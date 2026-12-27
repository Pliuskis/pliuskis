package lt.setkus.pliuskis.data.carecard

import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareDeep
import lt.setkus.pliuskis.core.carecard.CareDetail
import lt.setkus.pliuskis.core.carecard.CareGlance
import lt.setkus.pliuskis.core.carecard.CareSafety
import lt.setkus.pliuskis.core.carecard.CareSource
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.EaseAdvice
import lt.setkus.pliuskis.core.carecard.EaseLevel
import lt.setkus.pliuskis.core.carecard.PlantSymptom
import lt.setkus.pliuskis.core.carecard.SafetyLevel
import lt.setkus.pliuskis.core.carecard.SafetyScope
import lt.setkus.pliuskis.core.carecard.SafetySource
import lt.setkus.pliuskis.core.carecard.SafetySummary
import lt.setkus.pliuskis.core.carecard.WaterAdvice
import lt.setkus.pliuskis.core.carecard.WaterDays

private val DAYS = WaterDays(summer = DayRange(7, 10), winter = DayRange(14, 21))

private val MONSTERA_CARD =
    CareCard(
        speciesId = "monstera-deliciosa",
        version = "3-aaaaaaaaaaaa",
        advice = CareAdvice.SPECIES,
        cardId = "monstera-deliciosa",
        latinName = "Monstera deliciosa",
        draftedByAi = true,
        commonNames = listOf("Monstera", "Swiss cheese plant"),
        safety =
            CareSafety(
                cats = SafetyLevel.TOXIC,
                dogs = SafetyLevel.TOXIC,
                children = SafetyLevel.UNKNOWN,
                appliesTo = SafetyScope.SPECIES,
                source = SafetySource("Monstera", "NC State Extension", "https://example.invalid/tox", "2026-12-18"),
            ),
        glance =
            CareGlance(
                whatItIs = "A climbing plant with split leaves.",
                water = WaterAdvice("Water when the top 3 cm are dry.", 3, DAYS),
                placement = "Bright light, no midday sun.",
                ease = EaseAdvice(EaseLevel.EASY, "Forgives a missed watering."),
            ),
        detail =
            CareDetail(
                humidity = "Likes humid air.",
                temperature = "Keep above 15 °C.",
                feeding = "Feed once a month.",
                repotting = "Repot every 2 years.",
                soil = "Airy mix.",
            ),
        deep =
            CareDeep(
                seasons = "Water less in winter.",
                symptoms =
                    listOf(
                        PlantSymptom("Yellow leaves", "Water less."),
                        PlantSymptom("Brown tips", "Mist the air."),
                    ),
                propagation = "Root a stem cutting.",
                size = "Up to 2 m.",
            ),
        sources =
            listOf(
                CareSource("Monstera deliciosa", "Example Garden", "https://example.invalid/a"),
                CareSource("Split leaves", "Example Extension", "https://example.invalid/b"),
            ),
    )

private fun waterOf(water: String): WaterAdvice? = decodeCareCard(monsteraBody(water = water)).glance.water

private val UNREADABLE =
    mapOf(
        "NoPlant" to monsteraBody().replace("\"speciesId\"", "\"other\""),
        "NoVersion" to monsteraBody().replace("\"version\"", "\"other\""),
        "EmptyVersion" to monsteraBody(version = ""),
        "NoToxicity" to monsteraBody().replace("\"toxicity\"", "\"other\""),
        "OtherAdvice" to monsteraBody().replace("\"advice\": \"species\"", "\"advice\": \"other\""),
        "NotJson" to "<html>Service Unavailable</html>",
        "Empty" to "",
    )

class Story1CareCardReadingTest :
    FunSpec({
        test("testStory1_everyFieldOfASourcedCardIsRead") {
            decodeCareCard(monsteraBody()) shouldBe MONSTERA_CARD
        }

        test("testStory1_aGeneralCardHasNoAdviceInAnyField") {
            val card = decodeCareCard(generalBody("zamia-furfuracea"))

            card shouldBe
                CareCard(
                    speciesId = "zamia-furfuracea",
                    version = "0-bbbbbbbbbbbb",
                    advice = CareAdvice.GENERAL,
                    cardId = null,
                    latinName = null,
                    draftedByAi = false,
                    commonNames = emptyList(),
                    safety =
                        CareSafety(
                            SafetyLevel.UNKNOWN,
                            SafetyLevel.UNKNOWN,
                            SafetyLevel.UNKNOWN,
                            SafetyScope.NONE,
                            source = null,
                        ),
                    glance = CareGlance(null, null, null, null),
                    detail = CareDetail(null, null, null, null, null),
                    deep = CareDeep(null, null, null, null),
                    sources = emptyList(),
                )
            card.safety.summary shouldBe SafetySummary.UNKNOWN
        }

        test("testStory1_aGenusCardNamesTheGenus") {
            val card =
                decodeCareCard(
                    monsteraBody()
                        .replace("\"advice\": \"species\"", "\"advice\": \"genus\"")
                        .replace("\"appliesTo\": \"species\"", "\"appliesTo\": \"genus\""),
                )

            card.advice shouldBe CareAdvice.GENUS
            card.safety.appliesTo shouldBe SafetyScope.GENUS
        }

        test("testStory1_waterIsReadWithAndWithoutDepthAndDays") {
            val days = """"days":{"summer":{"min":7,"max":10},"winter":{"min":14,"max":21}}"""

            waterOf("""{"status":"sourced","text":"W","checkDepthCm":3,$days}""") shouldBe WaterAdvice("W", 3, DAYS)
            waterOf("""{"status":"sourced","text":"W","checkDepthCm":3}""") shouldBe WaterAdvice("W", 3, null)
            waterOf("""{"status":"sourced","text":"W",$days}""") shouldBe WaterAdvice("W", null, DAYS)
            waterOf("""{"status":"sourced","text":"W"}""") shouldBe WaterAdvice("W", null, null)
        }

        test("testStory1_anUnknownKeyIsIgnored") {
            decodeCareCard(monsteraBody().replaceFirst("{", "{\"newKey\": {\"a\": [1]},")) shouldBe MONSTERA_CARD
        }

        test("testStory1_anUnknownStatusOrEaseLevelGivesNoAdviceForThatField") {
            val card =
                decodeCareCard(
                    monsteraBody(
                        whatItIs = """{"status":"later","text":"Not yet."}""",
                        ease = """{"status":"sourced","level":"extreme","text":"Hard."}""",
                    ),
                )

            card.glance.whatItIs.shouldBeNull()
            card.glance.ease.shouldBeNull()
            card.glance.placement shouldBe "Bright light, no midday sun."
        }

        test("testStory1_anUnknownOrMissingSafetyValueIsUnknownAndNeverSafe") {
            decodeCareCard(monsteraBody(cats = "mild")).safety.cats shouldBe SafetyLevel.UNKNOWN
            decodeCareCard(monsteraBody().replace("\"dogs\"", "\"cows\"")).safety.dogs shouldBe SafetyLevel.UNKNOWN
        }

        UNREADABLE.forEach { (name, body) ->
            test("testStory1_anUnreadableAnswerIsAFailure$name") {
                shouldThrowAny { decodeCareCard(body) }
            }
        }
    })
