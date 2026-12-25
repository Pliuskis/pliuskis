package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files

private fun withTemporaryFolder(block: suspend (File) -> Unit) =
    runTest {
        val folder = Files.createTempDirectory("kept-scans").toFile()
        try {
            block(folder)
        } finally {
            folder.deleteRecursively()
        }
    }

class Story2KeptScanFileStoreTest :
    FunSpec({
        test("testStory2_aNewStoreOverTheSameFolderReadsWaitingAndReadyScansBackByteForByte") {
            withTemporaryFolder { folder ->
                FileKeptScanStore(folder).checkWaitingAndReadyScansSurviveANewInstance { FileKeptScanStore(folder) }
            }
        }

        test("testStory2_anUnreadableEntryIsSkippedAndTheOtherEntriesStillRead") {
            withTemporaryFolder { folder ->
                FileKeptScanStore(folder).checkAnUnreadableEntryIsSkipped(
                    open = { FileKeptScanStore(folder) },
                    corrupt = { id ->
                        folder
                            .walkTopDown()
                            .filter { it.isFile && it.path.contains(id) }
                            .forEach { it.writeText("not a kept scan") }
                    },
                )
            }
        }

        test("testStory2_deletedScansStayDeletedForANewStore") {
            withTemporaryFolder { folder ->
                FileKeptScanStore(folder).checkDeletedScansStayDeleted { FileKeptScanStore(folder) }
            }
        }

        test("testStory2_theAppStoreFolderIsInsideTheNoBackupFilesFolder") {
            withTemporaryFolder { noBackupFilesDir ->
                val folder = keptScanDirectory(noBackupFilesDir)

                folder.isDirectory shouldBe true
                folder.canonicalPath.startsWith(noBackupFilesDir.canonicalPath) shouldBe true
            }
        }
    })
