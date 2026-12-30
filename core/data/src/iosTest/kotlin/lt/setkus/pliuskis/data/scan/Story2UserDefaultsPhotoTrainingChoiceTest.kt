package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.data.privacy.UserDefaultsPhotoTrainingChoice
import platform.Foundation.NSUserDefaults

private const val SUITE_PREFIX = "lt.setkus.pliuskis.story2.phototraining"

private fun freshDefaults(name: String): NSUserDefaults {
    val suiteName = "$SUITE_PREFIX.$name"
    NSUserDefaults.standardUserDefaults.removePersistentDomainForName(suiteName)
    return NSUserDefaults(suiteName = suiteName)
}

private fun reopenDefaults(name: String): NSUserDefaults = NSUserDefaults(suiteName = "$SUITE_PREFIX.$name")

private fun removeDefaults(name: String) {
    NSUserDefaults.standardUserDefaults.removePersistentDomainForName("$SUITE_PREFIX.$name")
}

class Story2UserDefaultsPhotoTrainingChoiceTest :
    FunSpec({
        test("testStory2_aFreshInstallHasTheChoiceOff") {
            val name = "fresh"
            try {
                val defaults = freshDefaults(name)

                checkAFreshInstallIsOff { UserDefaultsPhotoTrainingChoice(defaults) }
            } finally {
                removeDefaults(name)
            }
        }

        test("testStory2_aNewInstanceOverTheSameDefaultsReadsTheStoredChoice") {
            val name = "reopen"
            try {
                freshDefaults(name)

                checkTheChoiceSurvivesANewInstance { UserDefaultsPhotoTrainingChoice(reopenDefaults(name)) }
            } finally {
                removeDefaults(name)
            }
        }

        test("testStory2_theChoiceEmitsTrueWithoutARestart") {
            val name = "emits"
            try {
                runTest {
                    val defaults = freshDefaults(name)

                    checkTheChoiceEmitsWithoutARestart { UserDefaultsPhotoTrainingChoice(defaults) }
                }
            } finally {
                removeDefaults(name)
            }
        }
    })
