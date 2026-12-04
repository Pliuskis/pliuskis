package lt.setkus.pliuskis.ui

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.presentation.session.SessionState
import lt.setkus.pliuskis.feature.devices.navigation.DEVICES_ROUTE_PATTERN
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE

/**
 * STORY-2 (first_launch_scan, PLIUS-93), AC7: a signed-out app starts at the welcome screen, never at sign-in; a
 * signed-in app at the device list.
 */
class Story2StartDestinationTest : FunSpec({

    // AC7
    // GIVEN SessionState.SignedOut
    // WHEN the app picks its screen
    // THEN it is the welcome route
    test("testStory2_signedOutStartsAtWelcome") {
        startDestinationFor(SessionState.SignedOut) shouldBe WELCOME_ROUTE
    }

    // AC7
    // GIVEN SessionState.SignedIn
    // WHEN the app picks its screen
    // THEN it is the devices route
    test("testStory2_signedInStartsAtDevices") {
        startDestinationFor(SessionState.SignedIn) shouldBe DEVICES_ROUTE_PATTERN
    }
})
