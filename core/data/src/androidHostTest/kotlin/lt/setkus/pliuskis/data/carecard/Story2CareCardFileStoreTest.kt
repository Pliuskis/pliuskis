package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files

private fun withTemporaryFolder(block: suspend (File) -> Unit) =
    runTest {
        val folder = Files.createTempDirectory("care-cards").toFile()
        try {
            block(folder)
        } finally {
            folder.deleteRecursively()
        }
    }

class Story2CareCardFileStoreTest :
    FunSpec({
        test("testStory2_copiesAreReadBackByANewStoreOverTheSameFolder") {
            withTemporaryFolder { folder ->
                checkCopiesSurviveANewStore({ fileCareCardCopies(folder) }) { folder.list().orEmpty().toList() }
            }
        }

        test("testStory2_clearedCopiesStayAway") {
            withTemporaryFolder { folder ->
                checkClearedCopiesStayAway({ fileCareCardCopies(folder) }) { folder.list().orEmpty().toList() }
            }
        }

        test("testStory2_theFolderIsCareCardsInsideTheNoBackupFolder") {
            withTemporaryFolder { noBackupFilesDir ->
                careCardDirectory(noBackupFilesDir) shouldBe File(noBackupFilesDir, "care-cards")
                careCardDirectory(noBackupFilesDir).isDirectory shouldBe true
            }
        }
    })
