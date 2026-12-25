package lt.setkus.pliuskis.core.plantsearch

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest

private val MONSTERAS = listOf("monstera-deliciosa", "monstera-adansonii", "rhaphidophora-tetrasperma")

class Story1PlantSearchMatchingTest :
    FunSpec({
        val fixture = FakePlantCatalogue(fixturePlants())

        test("testStory1_queriesBelowTwoLettersOrDigitsGiveNoSuggestions") {
            runTest {
                searchedIds(fixture, "m").shouldBeEmpty()
                searchedIds(fixture, "").shouldBeEmpty()
                searchedIds(fixture, "   ").shouldBeEmpty()
                searchedIds(fixture, "--").shouldBeEmpty()
            }
        }

        test("testStory1_twoLetterQueryOrdersByMatchPlaceThenAlphabet") {
            runTest {
                val expected =
                    listOf(
                        "monstera-deliciosa",
                        "dracaena-trifasciata",
                        "monstera-adansonii",
                        "rhaphidophora-tetrasperma",
                    )

                searchedIds(fixture, "  MO ") shouldBe expected
                searchedIds(fixture, "mo") shouldBe expected
            }
        }

        test("testStory1_monstQueryFindsTheThreeMonsteras") {
            runTest {
                searchedIds(fixture, "monst") shouldBe MONSTERAS
            }
        }

        test("testStory1_swappedLettersStillFindTheMonsteras") {
            runTest {
                searchedIds(fixture, "monstrea") shouldBe MONSTERAS
            }
        }

        test("testStory1_caseAndAccentsAreIgnored") {
            runTest {
                searchedIds(fixture, "monstera") shouldBe MONSTERAS
                searchedIds(fixture, "MONSTÉRA") shouldBe MONSTERAS
            }
        }

        test("testStory1_commonOtherAndLatinNamesAllFindThePlant") {
            runTest {
                searchedIds(fixture, "swiss cheese") shouldBe listOf("monstera-deliciosa", "monstera-adansonii")
                searchedIds(fixture, "cheese plant") shouldBe listOf("monstera-deliciosa")
                searchedIds(fixture, "thai constellation") shouldBe listOf("monstera-deliciosa")
                searchedIds(fixture, "deliciosa") shouldBe listOf("monstera-deliciosa")
                searchedIds(fixture, "sansevieria") shouldBe listOf("dracaena-trifasciata")
                searchedIds(fixture, "mother in law") shouldBe listOf("dracaena-trifasciata")
                searchedIds(fixture, "devils ivy") shouldBe listOf("epipremnum-aureum")
                searchedIds(fixture, "fiddle leaf") shouldBe listOf("ficus-lyrata")
                searchedIds(fixture, "zz") shouldBe listOf("zamioculcas-zamiifolia")
            }
        }

        test("testStory1_typosFollowTheEditLimitOfTheQueryLength") {
            runTest {
                searchedIds(fixture, "fikus") shouldBe listOf("ficus-lyrata", "ficus-elastica")
                searchedIds(fixture, "pthos") shouldBe listOf("epipremnum-aureum")
                searchedIds(fixture, "mpo").shouldBeEmpty()
                searchedIds(fixture, "spiky tree").shouldBeEmpty()
                searchedIds(fixture, "12").shouldBeEmpty()
            }
        }

        test("testStory1_reviewedPlantRanksAboveGeneralOnAnEqualMatch") {
            runTest {
                val plants =
                    fixturePlants().map {
                        if (it.speciesId == "monstera-adansonii") it.copy(reviewed = true) else it
                    }

                searchedIds(FakePlantCatalogue(plants), "monst") shouldBe
                    listOf("monstera-adansonii", "monstera-deliciosa", "rhaphidophora-tetrasperma")
            }
        }

        test("testStory1_atMostTwentySuggestionsComeBackInAlphabeticalOrder") {
            runTest {
                val ids = searchedIds(FakePlantCatalogue(numberedTestPlants()), "test plant")

                ids shouldBe (1..20).map { "faux-specimen-" + it.toString().padStart(2, '0') }
            }
        }
    })
