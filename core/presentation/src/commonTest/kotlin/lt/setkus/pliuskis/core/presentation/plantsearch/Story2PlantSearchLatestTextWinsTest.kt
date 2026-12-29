package lt.setkus.pliuskis.core.presentation.plantsearch

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lt.setkus.pliuskis.core.plantsearch.PlantSuggestion

private fun PlantSuggestion.toRow() = PlantSuggestionRow(speciesId, commonName, latinName, photoUrl)

class Story2PlantSearchLatestTextWinsTest :
    FunSpec({

        test("testStory2_slowOlderSearchNeverReplacesTheNewerSuggestions") {
            val direct = fixtureSearch()
            val search = DelayedSearch(direct, mapOf("mo" to 1000L))
            runPlantSearchTest(search) { harness ->
                val target = harness.viewModel()
                val expectedForMon = direct("mon").first().fold({ emptyList() }, { it }).map { it.toRow() }
                expectedForMon.shouldNotBeEmpty()

                target.onQueryChange("mo")
                testScheduler.advanceTimeBy(50)
                target.onQueryChange("mon")
                testScheduler.advanceTimeBy(100)
                testScheduler.runCurrent()

                target.state.value shouldBe PlantSearchState.Suggestions(expectedForMon)

                testScheduler.advanceTimeBy(2000)
                testScheduler.runCurrent()

                target.text.value shouldBe "mon"
                target.state.value shouldBe PlantSearchState.Suggestions(expectedForMon)
            }
        }
    })
