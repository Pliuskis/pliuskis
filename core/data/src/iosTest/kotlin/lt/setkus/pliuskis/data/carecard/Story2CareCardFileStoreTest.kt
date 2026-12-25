@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUUID

private fun withTemporaryFolder(block: suspend (String) -> Unit) =
    runTest {
        val folder = NSTemporaryDirectory() + "care-cards-" + NSUUID().UUIDString
        NSFileManager.defaultManager.createDirectoryAtPath(folder, true, null, null)
        try {
            block(folder)
        } finally {
            NSFileManager.defaultManager.removeItemAtPath(folder, null)
        }
    }

private fun filesIn(folder: String): List<String> =
    NSFileManager.defaultManager
        .contentsOfDirectoryAtPath(folder, null)
        .orEmpty()
        .filterIsInstance<String>()

class Story2CareCardFileStoreTest :
    FunSpec({
        test("testStory2_copiesAreReadBackByANewStoreOverTheSameFolder") {
            withTemporaryFolder { folder ->
                checkCopiesSurviveANewStore({ fileCareCardCopies(folder) }) { filesIn(folder) }
            }
        }

        test("testStory2_clearedCopiesStayAway") {
            withTemporaryFolder { folder ->
                checkClearedCopiesStayAway({ fileCareCardCopies(folder) }) { filesIn(folder) }
            }
        }

        test("testStory2_theFolderIsCareCardsAndIsExcludedFromBackup") {
            withTemporaryFolder { applicationSupport ->
                val folder = careCardDirectory(applicationSupport)

                val excluded =
                    memScoped {
                        val value = alloc<ObjCObjectVar<Any?>>()
                        NSURL
                            .fileURLWithPath(folder)
                            .getResourceValue(value.ptr, forKey = NSURLIsExcludedFromBackupKey, error = null)
                        (value.value as? NSNumber)?.boolValue
                    }
                folder shouldBe "$applicationSupport/care-cards"
                excluded shouldBe true
            }
        }
    })
