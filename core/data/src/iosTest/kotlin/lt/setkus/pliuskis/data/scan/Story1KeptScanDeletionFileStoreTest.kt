package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID

@OptIn(ExperimentalForeignApi::class)
class Story1KeptScanDeletionFileStoreTest :
    FunSpec({
        test("testStory1_accountDeletionLeavesNoKeptScanFileInTheFolder") {
            runTest {
                val folder = NSTemporaryDirectory() + "kept-scans-" + NSUUID().UUIDString
                NSFileManager.defaultManager.createDirectoryAtPath(folder, true, null, null)
                try {
                    FileKeptScanStore(folder).checkAccountDeletionLeavesNoKeptScanFile {
                        NSFileManager.defaultManager
                            .subpathsAtPath(folder)
                            .orEmpty()
                            .filterIsInstance<String>()
                            .map { it.substringAfterLast('/') }
                    }
                } finally {
                    NSFileManager.defaultManager.removeItemAtPath(folder, null)
                }
            }
        }
    })
