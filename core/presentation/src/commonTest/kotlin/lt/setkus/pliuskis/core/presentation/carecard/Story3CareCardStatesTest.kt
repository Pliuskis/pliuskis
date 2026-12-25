package lt.setkus.pliuskis.core.presentation.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.SafetyLevel
import lt.setkus.pliuskis.core.carecard.SafetySummary
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState.Content
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState.Error
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState.Loading

private val OLD = card("1-a")
private val NEW = card("2-b")

class Story3CareCardStatesTest :
    FunSpec({
        test("testStory3_withoutACopyTheCardFollowsLoading") {
            runCareCardTest { harness ->
                harness.open()
                harness.answer(NEW)

                harness.states shouldBe listOf(Loading, Content(NEW, CardFreshness.CURRENT, CHECK_TIME))
            }
        }

        test("testStory3_anUnchangedCopyIsShownFirstAndThenConfirmed") {
            runCareCardTest(copy = OLD) { harness ->
                harness.open()
                harness.states.last() shouldBe Content(OLD, CardFreshness.CHECKING, COPY_TIME)
                harness.answer(OLD)

                harness.states shouldBe
                    listOf(
                        Loading,
                        Content(OLD, CardFreshness.CHECKING, COPY_TIME),
                        Content(OLD, CardFreshness.CURRENT, CHECK_TIME),
                    )
            }
        }

        test("testStory3_aPlantThatBecameToxicReplacesTheCopyOnTheScreen") {
            runCareCardTest(copy = OLD) { harness ->
                val toxic = card("1-c", cats = SafetyLevel.TOXIC)
                OLD.safety.summary shouldBe SafetySummary.SAFE_FOR_PETS
                harness.open()
                harness.answer(toxic)

                harness.states.last() shouldBe Content(toxic, CardFreshness.CURRENT, CHECK_TIME)
                toxic.safety.summary shouldBe SafetySummary.TOXIC
            }
        }

        test("testStory3_offlineTheCopyStaysWithItsTimeAndNothingIsAsked") {
            runCareCardTest(copy = OLD, online = false) { harness ->
                harness.open()

                harness.states.last() shouldBe Content(OLD, CardFreshness.OFFLINE, COPY_TIME)
                harness.cards.requests.size shouldBe 0
            }
        }

        test("testStory3_offlineWithoutACopyIsAnOfflineError") {
            runCareCardTest(online = false) { harness ->
                harness.open()

                harness.states.last() shouldBe Error(CareCardError.OFFLINE)
                harness.cards.requests.size shouldBe 0
            }
        }

        test("testStory3_aConnectionLostDuringTheRequestLooksLikeOffline") {
            runCareCardTest(copy = OLD) { harness ->
                harness.open()
                harness.fail(noConnection())

                harness.states.last() shouldBe Content(OLD, CardFreshness.OFFLINE, COPY_TIME)
            }
            runCareCardTest { harness ->
                harness.open()
                harness.fail(noConnection())

                harness.states.last() shouldBe Error(CareCardError.OFFLINE)
            }
        }

        test("testStory3_aBackendFailureIsNotCalledOffline") {
            runCareCardTest(copy = OLD) { harness ->
                harness.open()
                harness.fail(backendFailure())

                harness.states.last() shouldBe Content(OLD, CardFreshness.NOT_CHECKED, COPY_TIME)
            }
            runCareCardTest { harness ->
                harness.open()
                harness.fail(backendFailure())

                harness.states.last() shouldBe Error(CareCardError.FAILED)
            }
        }

        test("testStory3_genusAndGeneralCardsAreContent") {
            val genus = card("1-g", advice = CareAdvice.GENUS, latinName = "Goeppertia")
            val general = card("0-n", advice = CareAdvice.GENERAL, latinName = null, cats = SafetyLevel.UNKNOWN)
            listOf(genus, general).forEach { served ->
                runCareCardTest { harness ->
                    harness.open()
                    harness.answer(served)

                    harness.states.last() shouldBe Content(served, CardFreshness.CURRENT, CHECK_TIME)
                }
            }
        }

        test("testStory3_theConfirmedNamesStayWithTheViewModel") {
            runCareCardTest { harness -> harness.open().target shouldBe TARGET }
        }
    })
