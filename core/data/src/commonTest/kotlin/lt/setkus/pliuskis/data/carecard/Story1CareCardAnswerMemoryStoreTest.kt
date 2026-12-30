package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest

private fun open(folder: MemoryCopyFolder) = FolderCareCardAnswerStore(folder, Dispatchers.Default)

class Story1CareCardAnswerMemoryStoreTest :
    FunSpec({
        test("testStory1_keptAnswersSurviveANewStoreOldestFirst") {
            runTest {
                val folder = MemoryCopyFolder()
                open(folder).checkKeptAnswersSurviveANewInstanceOldestFirst { open(folder) }
            }
        }

        test("testStory1_aRemovedAnswerStaysRemovedButItsSectionStaysAnswered") {
            runTest {
                val folder = MemoryCopyFolder()
                open(folder).checkARemovedAnswerStaysRemovedButItsSectionStaysAnswered { open(folder) }
            }
        }

        test("testStory1_answeredMarksBelongToOnePlantAndOneCardVersion") {
            runTest {
                val folder = MemoryCopyFolder()
                open(folder).checkAnsweredMarksAreScopedToPlantAndVersion { open(folder) }
            }
        }

        test("testStory1_aSecondAnswerForAnAnsweredSectionIsNotKept") {
            runTest {
                val folder = MemoryCopyFolder()
                open(folder).checkASecondAnswerForAnAnsweredSectionIsNotKept { open(folder) }
            }
        }

        test("testStory1_anUnreadableAnswerFileIsSkippedAndTheOthersStillRead") {
            runTest {
                val folder = MemoryCopyFolder()
                open(folder).checkAnUnreadableAnswerFileIsSkipped(
                    open = { open(folder) },
                    corrupt = { id ->
                        folder.files.keys
                            .filter { it.contains(id) }
                            .forEach { folder.files[it] = "not a kept answer" }
                    },
                )
            }
        }

        test("testStory1_aKeptReasonCodeSurvivesANewStore") {
            runTest {
                val folder = MemoryCopyFolder()
                open(folder).checkAKeptReasonCodeSurvivesANewInstance { open(folder) }
            }
        }

        test("testStory1_everyReasonCodeSurvivesANewStore") {
            runTest {
                val folder = MemoryCopyFolder()
                open(folder).checkEveryReasonCodeSurvivesANewInstance { open(folder) }
            }
        }

        test("testStory1_aKeptAnswerWrittenWithoutAReasonCodeIsReadWithNone") {
            runTest {
                val folder = MemoryCopyFolder()
                open(folder).checkAKeptAnswerWithoutAReasonCodeIsReadWithNone(
                    open = { open(folder) },
                    rewrite = { id, text ->
                        folder.files.keys
                            .filter { it.contains(id) }
                            .forEach { folder.files[it] = text }
                    },
                )
            }
        }

        test("testStory1_clearDeletesTheAnswersAndTheMarks") {
            runTest {
                val folder = MemoryCopyFolder()
                open(folder).checkClearDeletesTheAnswersAndTheMarks({ open(folder) }) { folder.files.keys.toList() }
            }
        }
    })
