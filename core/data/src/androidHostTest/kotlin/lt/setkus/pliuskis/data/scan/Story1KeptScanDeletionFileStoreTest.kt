package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import kotlinx.coroutines.test.runTest
import java.nio.file.Files

class Story1KeptScanDeletionFileStoreTest :
    FunSpec({
        test("testStory1_accountDeletionLeavesNoKeptScanFileInTheFolder") {
            runTest {
                val folder = Files.createTempDirectory("kept-scans").toFile()
                try {
                    FileKeptScanStore(folder).checkAccountDeletionLeavesNoKeptScanFile {
                        val files = folder.walkTopDown().toList()
                        files.filter { it.isFile }.map { it.name }
                    }
                } finally {
                    folder.deleteRecursively()
                }
            }
        }
    })
