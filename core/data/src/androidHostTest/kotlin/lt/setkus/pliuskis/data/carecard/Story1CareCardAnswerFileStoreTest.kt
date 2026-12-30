package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files

private fun withTemporaryFolder(block: suspend (File) -> Unit) =
    runTest {
        val folder = Files.createTempDirectory("care-card-answers").toFile()
        try {
            block(folder)
        } finally {
            folder.deleteRecursively()
        }
    }

class Story1CareCardAnswerFileStoreTest :
    FunSpec({
        test("testStory1_keptAnswersSurviveANewStoreOverTheSameFolderOldestFirst") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(
                    folder,
                ).checkKeptAnswersSurviveANewInstanceOldestFirst { fileCareCardAnswerStore(folder) }
            }
        }

        test("testStory1_aRemovedAnswerStaysRemovedButItsSectionStaysAnswered") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkARemovedAnswerStaysRemovedButItsSectionStaysAnswered {
                    fileCareCardAnswerStore(folder)
                }
            }
        }

        test("testStory1_answeredMarksBelongToOnePlantAndOneCardVersion") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(
                    folder,
                ).checkAnsweredMarksAreScopedToPlantAndVersion { fileCareCardAnswerStore(folder) }
            }
        }

        test("testStory1_aSecondAnswerForAnAnsweredSectionIsNotKept") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(
                    folder,
                ).checkASecondAnswerForAnAnsweredSectionIsNotKept { fileCareCardAnswerStore(folder) }
            }
        }

        test("testStory1_anUnreadableAnswerFileIsSkippedAndTheOthersStillRead") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkAnUnreadableAnswerFileIsSkipped(
                    open = { fileCareCardAnswerStore(folder) },
                    corrupt = { id ->
                        folder
                            .walkTopDown()
                            .filter { it.isFile && it.path.contains(id) }
                            .forEach { it.writeText("not a kept answer") }
                    },
                )
            }
        }

        test("testStory1_aKeptReasonCodeSurvivesANewStore") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkAKeptReasonCodeSurvivesANewInstance {
                    fileCareCardAnswerStore(folder)
                }
            }
        }

        test("testStory1_everyReasonCodeSurvivesANewStore") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkEveryReasonCodeSurvivesANewInstance {
                    fileCareCardAnswerStore(folder)
                }
            }
        }

        test("testStory1_aKeptAnswerWrittenWithoutAReasonCodeIsReadWithNone") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(folder).checkAKeptAnswerWithoutAReasonCodeIsReadWithNone(
                    open = { fileCareCardAnswerStore(folder) },
                    rewrite = { id, text ->
                        folder
                            .walkTopDown()
                            .filter { it.isFile && it.path.contains(id) }
                            .forEach { it.writeText(text) }
                    },
                )
            }
        }

        test("testStory1_clearDeletesTheAnswersAndTheMarks") {
            withTemporaryFolder { folder ->
                fileCareCardAnswerStore(
                    folder,
                ).checkClearDeletesTheAnswersAndTheMarks({ fileCareCardAnswerStore(folder) }) {
                    folder
                        .walkTopDown()
                        .filter { it.isFile }
                        .map { it.name }
                        .toList()
                }
            }
        }

        test("testStory1_theAnswerFolderIsInsideTheNoBackupFilesFolder") {
            withTemporaryFolder { noBackupFilesDir ->
                val folder = careCardAnswerDirectory(noBackupFilesDir)

                folder.isDirectory shouldBe true
                folder.canonicalPath.startsWith(noBackupFilesDir.canonicalPath + File.separator) shouldBe true
            }
        }
    })
