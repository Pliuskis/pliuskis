package lt.setkus.pliuskis.core.plantsearch

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest

class Story1SearchPlantsByNameUseCaseTest :
    FunSpec({
        test("testStory1_failingCatalogueEmitsOneLeftWithTheException") {
            runTest {
                val failure = IllegalStateException("catalogue unreadable")

                val emissions = SearchPlantsByNameUseCase(ThrowingPlantCatalogue(failure))("monstera").toList()

                emissions shouldHaveSize 1
                emissions.single().leftOrNull() shouldBeSameInstanceAs failure
            }
        }

        test("testStory1_workingCatalogueEmitsOneRightWithTheSuggestions") {
            runTest {
                val emissions = SearchPlantsByNameUseCase(FakePlantCatalogue(fixturePlants()))("monst").toList()

                emissions shouldHaveSize 1
                val suggestions = emissions.single().getOrNull().orEmpty()
                suggestions.map { it.speciesId } shouldBe
                    listOf("monstera-deliciosa", "monstera-adansonii", "rhaphidophora-tetrasperma")
                suggestions.first().commonName shouldBe "Monstera"
                suggestions.first().latinName shouldBe "Monstera deliciosa"
                suggestions.first().reviewed shouldBe false
                suggestions.first().photoUrl shouldBe null
            }
        }
    })
