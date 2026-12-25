package lt.setkus.pliuskis.data.scan.integrity

import io.kotest.core.spec.style.FunSpec
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.data.scan.FileKeptScanStore
import java.nio.file.Files

class Story2UnavailableOnDeviceKeptScanFileStoreTest :
    FunSpec({
        test("testStory2_theFileStoreReadsTheUnavailableOnDeviceFailureBackUnchangedFromANewInstance") {
            runTest {
                val folder = Files.createTempDirectory("kept-scans-unavailable").toFile()
                try {
                    FileKeptScanStore(folder)
                        .checkUnavailableOnDeviceFailureSurvivesANewInstance { FileKeptScanStore(folder) }
                } finally {
                    folder.deleteRecursively()
                }
            }
        }
    })
