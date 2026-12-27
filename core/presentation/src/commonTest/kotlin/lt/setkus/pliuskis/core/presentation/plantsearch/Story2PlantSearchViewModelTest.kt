package lt.setkus.pliuskis.core.presentation.plantsearch

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget

private fun row(
    speciesId: String,
    commonName: String?,
    latinName: String,
    photoUrl: String? = null,
) = PlantSuggestionRow(speciesId, commonName, latinName, photoUrl)

class Story2PlantSearchViewModelTest :
    FunSpec({

        test("testStory2_newViewModelIsEmptyAndOneLetterStaysEmpty") {
            runPlantSearchTest { harness ->
                val target = harness.viewModel()

                target.text.value shouldBe ""
                target.state.value shouldBe PlantSearchState.Empty

                target.onQueryChange("m")
                testScheduler.advanceUntilIdle()

                target.text.value shouldBe "m"
                target.state.value shouldBe PlantSearchState.Empty
            }
        }

        test("testStory2_twoLettersShowSuggestionsInRankedOrder") {
            runPlantSearchTest { harness ->
                val target = harness.viewModel()

                target.onQueryChange("mo")
                testScheduler.advanceUntilIdle()

                target.text.value shouldBe "mo"
                target.state.value shouldBe
                    PlantSearchState.Suggestions(
                        listOf(
                            row(
                                "monstera-deliciosa",
                                "Monstera",
                                "Monstera deliciosa",
                                "https://upload.wikimedia.org/monstera-deliciosa.jpg",
                            ),
                            row("dracaena-trifasciata", "Snake plant", "Dracaena trifasciata"),
                            row("monstera-adansonii", "Swiss cheese vine", "Monstera adansonii"),
                            row("rhaphidophora-tetrasperma", "Mini monstera", "Rhaphidophora tetrasperma"),
                        ),
                    )
            }
        }

        test("testStory2_queryWithNoMatchShowsNoMatchAndClearingReturnsToEmpty") {
            runPlantSearchTest { harness ->
                val target = harness.viewModel()

                target.onQueryChange("spiky tree")
                testScheduler.advanceUntilIdle()
                target.state.value shouldBe PlantSearchState.NoMatch

                target.onQueryChange("")
                testScheduler.advanceUntilIdle()
                target.text.value shouldBe ""
                target.state.value shouldBe PlantSearchState.Empty
            }
        }

        test("testStory2_typoQueryStillFindsThePlant") {
            runPlantSearchTest { harness ->
                val target = harness.viewModel()

                target.onQueryChange("monstrea")
                testScheduler.advanceUntilIdle()

                val state = target.state.value
                (state as PlantSearchState.Suggestions).rows.first().speciesId shouldBe "monstera-deliciosa"
            }
        }

        test("testStory2_chooseReturnsTheCareCardTargetOfASuggestedPlant") {
            runPlantSearchTest { harness ->
                val target = harness.viewModel()
                target.onQueryChange("monstrea")
                testScheduler.advanceUntilIdle()

                target.choose("monstera-deliciosa") shouldBe
                    CareCardTarget(
                        speciesId = "monstera-deliciosa",
                        commonName = "Monstera",
                        latinName = "Monstera deliciosa",
                        basicCareOnly = false,
                    )
            }
        }

        test("testStory2_chooseOfAnIdOutsideTheSuggestionsReturnsNull") {
            runPlantSearchTest { harness ->
                val target = harness.viewModel()
                target.onQueryChange("monstrea")
                testScheduler.advanceUntilIdle()

                target.choose("not-in-the-list").shouldBeNull()
            }
        }

        test("testStory2_chooseOfAPlantWithoutACommonNameHasNullCommonName") {
            val plants = fixturePlants() + plant(latinName = "Aglaonema modestum")
            runPlantSearchTest(fixtureSearch(plants)) { harness ->
                val target = harness.viewModel()
                target.onQueryChange("aglaonema")
                testScheduler.advanceUntilIdle()

                target.choose("aglaonema-modestum") shouldBe
                    CareCardTarget(
                        speciesId = "aglaonema-modestum",
                        commonName = null,
                        latinName = "Aglaonema modestum",
                        basicCareOnly = false,
                    )
            }
        }

        test("testStory2_failingSearchShowsNoMatchAndThrowsNothing") {
            runPlantSearchTest(FailingSearch(IllegalStateException("catalogue unreadable"))) { harness ->
                val target = harness.viewModel()

                target.onQueryChange("mo")
                testScheduler.advanceUntilIdle()

                target.text.value shouldBe "mo"
                target.state.value shouldBe PlantSearchState.NoMatch
            }
        }
    })
