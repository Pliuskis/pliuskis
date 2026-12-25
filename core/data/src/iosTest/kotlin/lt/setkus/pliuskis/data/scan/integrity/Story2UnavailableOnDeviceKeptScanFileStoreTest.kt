@file:OptIn(ExperimentalForeignApi::class)

package lt.setkus.pliuskis.data.scan.integrity

import io.kotest.core.spec.style.FunSpec
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.data.scan.FileKeptScanStore
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID

class Story2UnavailableOnDeviceKeptScanFileStoreTest :
    FunSpec({
        test("testStory2_theFileStoreReadsTheUnavailableOnDeviceFailureBackUnchangedFromANewInstance") {
            runTest {
                val folder = NSTemporaryDirectory() + "kept-scans-unavailable-" + NSUUID().UUIDString
                NSFileManager.defaultManager.createDirectoryAtPath(folder, true, null, null)
                try {
                    FileKeptScanStore(folder)
                        .checkUnavailableOnDeviceFailureSurvivesANewInstance { FileKeptScanStore(folder) }
                } finally {
                    NSFileManager.defaultManager.removeItemAtPath(folder, null)
                }
            }
        }
    })
