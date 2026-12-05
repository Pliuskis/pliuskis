package lt.setkus.pliuskis.ui

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import lt.setkus.pliuskis.core.presentation.session.SessionState
import lt.setkus.pliuskis.feature.devices.navigation.DEVICES_ROUTE_PATTERN
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE

class Story2StartDestinationTest : FunSpec({

    test("testStory2_signedOutStartsAtWelcome") {
        startDestinationFor(SessionState.SignedOut) shouldBe WELCOME_ROUTE
    }

    test("testStory2_signedInStartsAtDevices") {
        startDestinationFor(SessionState.SignedIn) shouldBe DEVICES_ROUTE_PATTERN
    }
})
