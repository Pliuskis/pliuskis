package lt.setkus.pliuskis.data.carecard

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.CareCardNetworkException
import lt.setkus.pliuskis.core.carecard.CareCardUnavailableException

private const val OLD_VERSION = "1-aaaaaaaaaaaa"
private const val NEW_VERSION = "2-bbbbbbbbbbbb"

private suspend fun CareCardRig.keepOldCard() {
    backend.answer = { CardAnswer(200, monsteraBody(version = OLD_VERSION)) }
    repository.check(MONSTERA_ID)
    backend.requests.clear()
    nowMillis = 5_000L
}

class Story2CareCardCopiesTest :
    FunSpec({
        test("testStory2_aNewCardIsKeptWithItsVersionAndTime") {
            runTest {
                val rig = CareCardRig()
                rig.repository.kept(MONSTERA_ID).shouldBeNull()

                val checked = rig.repository.check(MONSTERA_ID)

                checked.checkedAtMillis shouldBe 1_000L
                rig.reopened().read(MONSTERA_ID)?.card shouldBe checked.card
                rig.reopened().read(MONSTERA_ID)?.checkedAtMillis shouldBe 1_000L
                rig.backend.requests
                    .single()
                    .headers
                    .contains("If-None-Match") shouldBe false
            }
        }

        test("testStory2_anUnchangedCardOnlyGetsANewTime") {
            runTest {
                val rig = CareCardRig()
                rig.keepOldCard()
                rig.backend.answer = { CardAnswer(304) }

                val checked = rig.repository.check(MONSTERA_ID)

                rig.backend.requests
                    .single()
                    .headers["If-None-Match"] shouldBe "\"$OLD_VERSION\""
                checked.card.version shouldBe OLD_VERSION
                checked.checkedAtMillis shouldBe 5_000L
                rig.reopened().read(MONSTERA_ID)?.checkedAtMillis shouldBe 5_000L
                rig.reopened().read(MONSTERA_ID)?.body shouldBe monsteraBody(version = OLD_VERSION)
            }
        }

        test("testStory2_aChangedCardReplacesTheCopy") {
            runTest {
                val folder = MemoryCopyFolder()
                val rig = CareCardRig(folder = folder)
                rig.keepOldCard()
                rig.backend.answer = { CardAnswer(200, monsteraBody(version = NEW_VERSION, cats = "safe")) }

                rig.repository
                    .check(MONSTERA_ID)
                    .card.version shouldBe NEW_VERSION

                rig.repository
                    .kept(MONSTERA_ID)
                    ?.card
                    ?.version shouldBe NEW_VERSION
                folder.files.size shouldBe 1
            }
        }

        test("testStory2_aFailureLeavesTheCopyAndItsTime") {
            runTest {
                val rig = CareCardRig()
                rig.keepOldCard()

                rig.backend.answer = { CardAnswer(503) }
                shouldThrow<CareCardUnavailableException> { rig.repository.check(MONSTERA_ID) }
                rig.backend.answer = { throw IOException("No connection (test)") }
                shouldThrow<CareCardNetworkException> { rig.repository.check(MONSTERA_ID) }

                rig.repository
                    .kept(MONSTERA_ID)
                    ?.card
                    ?.version shouldBe OLD_VERSION
                rig.repository.kept(MONSTERA_ID)?.checkedAtMillis shouldBe 1_000L
            }
        }

        test("testStory2_aFailureWithoutACopyKeepsNothing") {
            runTest {
                val folder = MemoryCopyFolder()
                val rig = CareCardRig(backend = FakeCareCardBackend { CardAnswer(503) }, folder = folder)

                shouldThrow<CareCardUnavailableException> { rig.repository.check(MONSTERA_ID) }

                folder.files.size shouldBe 0
            }
        }

        test("testStory2_aGeneralCardIsKeptUntilASourcedOneArrives") {
            runTest {
                val rig = CareCardRig(backend = FakeCareCardBackend { CardAnswer(200, generalBody(MONSTERA_ID)) })

                rig.repository.check(MONSTERA_ID)
                rig.repository
                    .kept(MONSTERA_ID)
                    ?.card
                    ?.advice shouldBe CareAdvice.GENERAL
                rig.backend.answer = { CardAnswer(200, monsteraBody()) }
                rig.repository.check(MONSTERA_ID)

                rig.repository
                    .kept(MONSTERA_ID)
                    ?.card
                    ?.advice shouldBe CareAdvice.SPECIES
            }
        }

        test("testStory2_aDamagedCopyCountsAsNoCopyAndIsReplaced") {
            runTest {
                val folder = MemoryCopyFolder()
                val rig = CareCardRig(folder = folder)
                rig.keepOldCard()
                folder.files.keys
                    .toList()
                    .forEach { folder.files[it] = "not a copy" }

                rig.repository.kept(MONSTERA_ID).shouldBeNull()
                rig.repository.check(MONSTERA_ID)

                rig.backend.requests
                    .single()
                    .headers
                    .contains("If-None-Match") shouldBe false
                rig.repository
                    .kept(MONSTERA_ID)
                    ?.card
                    ?.version shouldBe OLD_VERSION
            }
        }

        test("testStory2_aCopyOfAnotherPlantCountsAsNoCopy") {
            runTest {
                val folder = MemoryCopyFolder()
                val rig = CareCardRig(folder = folder)
                rig.keepOldCard()
                val other = rig.copies
                other.keep("ficus-lyrata", generalBody("ficus-lyrata"), 1L, other.clearings())
                val foreign = folder.files.values.first { it.contains("ficus-lyrata") }
                folder.files.keys
                    .toList()
                    .forEach { folder.files[it] = foreign }

                rig.repository.kept(MONSTERA_ID).shouldBeNull()
            }
        }

        test("testStory2_aCardIsShownWhenItsCopyCannotBeWritten") {
            runTest {
                val folder =
                    object : MemoryCopyFolder() {
                        override fun write(
                            name: String,
                            text: String,
                        ) = throw IOException("Disk full (test)")
                    }

                CareCardRig(folder = folder)
                    .repository
                    .check(MONSTERA_ID)
                    .card.speciesId shouldBe MONSTERA_ID
            }
        }

        test("testStory2_aCardIsAskedWhenItsCopyCannotBeRead") {
            runTest {
                val folder =
                    object : MemoryCopyFolder() {
                        override fun read(name: String): String = throw IOException("Broken disk (test)")
                    }
                val rig = CareCardRig(folder = folder)

                rig.repository.kept(MONSTERA_ID).shouldBeNull()
                rig.repository
                    .check(MONSTERA_ID)
                    .card.speciesId shouldBe MONSTERA_ID
            }
        }
    })
