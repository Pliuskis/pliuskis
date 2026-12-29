@file:OptIn(ExperimentalForeignApi::class)

package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.writeToFile

private fun withTemporaryFolder(block: suspend (String) -> Unit) =
    runTest {
        val folder = NSTemporaryDirectory() + "kept-scans-" + NSUUID().UUIDString
        NSFileManager.defaultManager.createDirectoryAtPath(folder, true, null, null)
        try {
            block(folder)
        } finally {
            NSFileManager.defaultManager.removeItemAtPath(folder, null)
        }
    }

private fun corruptEntriesOf(
    id: String,
    folder: String,
) {
    val subpaths =
        NSFileManager.defaultManager
            .subpathsAtPath(folder)
            .orEmpty()
            .filterIsInstance<String>()
    subpaths.filter { it.contains(id) }.forEach { subpath ->
        NSString
            .create(string = "not a kept scan")
            .writeToFile("$folder/$subpath", atomically = true, encoding = NSUTF8StringEncoding, error = null)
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
                    corrupt = { id -> corruptEntriesOf(id, folder) },
                )
            }
        }

        test("testStory2_deletedScansStayDeletedForANewStore") {
            withTemporaryFolder { folder ->
                FileKeptScanStore(folder).checkDeletedScansStayDeleted { FileKeptScanStore(folder) }
            }
        }

        test("testStory2_theAppStoreFolderIsExcludedFromBackup") {
            withTemporaryFolder { applicationSupport ->
                val folder = keptScanDirectory(applicationSupport)

                val excluded =
                    memScoped {
                        val value = alloc<ObjCObjectVar<Any?>>()
                        NSURL
                            .fileURLWithPath(folder)
                            .getResourceValue(value.ptr, forKey = NSURLIsExcludedFromBackupKey, error = null)
                        (value.value as? NSNumber)?.boolValue
                    }
                excluded shouldBe true
            }
        }
    })
