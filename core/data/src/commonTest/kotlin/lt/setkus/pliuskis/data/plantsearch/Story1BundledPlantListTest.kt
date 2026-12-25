package lt.setkus.pliuskis.data.plantsearch

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveAtLeastSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotBeBlank
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.plantsearch.SearchPlantsByNameUseCase

private const val MIN_PLANTS = 280
private const val PHOTO_PREFIX = "https://upload.wikimedia.org/"
private const val MIN_PHOTO_SHARE = 0.9
private const val SCHEME_MARK = "://"
private const val HOST_MARK = "wikimedia.org"
private const val QUERY_MARK = "?"
private const val FRAGMENT_MARK = "#"
private val QUOTE_AND_HYBRID_MARKS = charArrayOf('×', '\'', '"', '‘', '’', '“', '”')

private fun speciesIdOf(latinName: String): String =
    latinName
        .lowercase()
        .filterNot { it in QUOTE_AND_HYBRID_MARKS }
        .split(" ")
        .filter { it.isNotBlank() }
        .joinToString("-")

private class ExpectedPlant(
    val speciesId: String,
    val commonName: String,
    val otherNames: List<String> = emptyList(),
    val oldLatinNames: List<String> = emptyList(),
)

private val REQUIRED_PLANTS =
    listOf(
        ExpectedPlant("monstera-deliciosa", "Monstera", listOf("Swiss cheese plant", "Thai Constellation")),
        ExpectedPlant("monstera-adansonii", "Swiss cheese vine"),
        ExpectedPlant("rhaphidophora-tetrasperma", "Mini monstera"),
        ExpectedPlant(
            "thaumatophyllum-bipinnatifidum",
            "Split-leaf philodendron",
            oldLatinNames = listOf("Philodendron bipinnatifidum"),
        ),
        ExpectedPlant(
            "dracaena-trifasciata",
            "Snake plant",
            listOf("Mother-in-law's tongue"),
            listOf("Sansevieria trifasciata"),
        ),
        ExpectedPlant("zamioculcas-zamiifolia", "ZZ plant"),
        ExpectedPlant("ficus-lyrata", "Fiddle-leaf fig"),
        ExpectedPlant("ficus-elastica", "Rubber plant"),
        ExpectedPlant("epipremnum-aureum", "Pothos", listOf("Devil's ivy"), listOf("Scindapsus aureus")),
        ExpectedPlant("spathiphyllum-wallisii", "Peace lily"),
    )

class Story1BundledPlantListTest :
    FunSpec({
        test("testStory1_shippedListIsLargeConsistentAndAllGeneral") {
            runTest {
                val plants = BundledPlantCatalogue().plants()

                plants shouldHaveAtLeastSize MIN_PLANTS
                plants.map { it.speciesId }.toSet().size shouldBe plants.size
                plants.forEach { plant ->
                    plant.latinName.shouldNotBeBlank()
                    plant.speciesId shouldBe speciesIdOf(plant.latinName)
                    plant.reviewed shouldBe false
                    plant.photoUrl?.let { url ->
                        url.shouldStartWith(PHOTO_PREFIX)
                        url.removePrefix(PHOTO_PREFIX).shouldNotContain(SCHEME_MARK)
                        url.removePrefix(PHOTO_PREFIX).shouldNotContain(HOST_MARK)
                        url.shouldNotContain(QUERY_MARK)
                        url.shouldNotContain(FRAGMENT_MARK)
                    }
                }
                val withPhoto = plants.count { it.photoUrl != null }
                (withPhoto.toDouble() / plants.size >= MIN_PHOTO_SHARE) shouldBe true
            }
        }

        test("testStory1_shippedListHoldsTheTenRequiredPlantsWithTheirNames") {
            runTest {
                val byId = BundledPlantCatalogue().plants().associateBy { it.speciesId }

                REQUIRED_PLANTS.forEach { expected ->
                    val plant = byId.getValue(expected.speciesId)
                    plant.commonName shouldBe expected.commonName
                    expected.otherNames.forEach { plant.otherNames shouldContain it }
                    expected.oldLatinNames.forEach { plant.oldLatinNames shouldContain it }
                }
            }
        }

        test("testStory1_shippedListFindsTheLeadingPlantForTypoCommonAndOldLatinQueries") {
            runTest {
                val catalogue = BundledPlantCatalogue()
                val byId = catalogue.plants().associateBy { it.speciesId }
                val useCase = SearchPlantsByNameUseCase(catalogue)

                mapOf(
                    "monstrea" to "monstera-deliciosa",
                    "snake plant" to "dracaena-trifasciata",
                    "sansevieria trifasciata" to "dracaena-trifasciata",
                ).forEach { (query, expectedId) ->
                    val suggestions =
                        useCase(query)
                            .toList()
                            .single()
                            .getOrNull()
                            .orEmpty()
                    val first = suggestions.first()
                    first.speciesId shouldBe expectedId
                    val plant = byId.getValue(expectedId)
                    first.commonName shouldBe plant.commonName
                    first.latinName shouldBe plant.latinName
                    first.photoUrl shouldBe plant.photoUrl
                }
            }
        }
    })
