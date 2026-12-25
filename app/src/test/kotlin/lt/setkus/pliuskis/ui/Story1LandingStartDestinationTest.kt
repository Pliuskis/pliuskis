package lt.setkus.pliuskis.ui

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import lt.setkus.pliuskis.core.presentation.session.SessionState
import lt.setkus.pliuskis.feature.signin.navigation.LANDING_ROUTE
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE

class Story1LandingStartDestinationTest :
    FunSpec({

        test("testStory1_signedOutStartsAtLanding") {
            startDestinationFor(SessionState.SignedOut) shouldBe LANDING_ROUTE
        }

        test("testStory1_signedInStartsAtTheWelcomeHome") {
            startDestinationFor(SessionState.SignedIn) shouldBe WELCOME_ROUTE
        }

        test("testStory1_landingAndSignedInStartAreDifferentRoutes") {
            LANDING_ROUTE shouldNotBe WELCOME_ROUTE
        }
    })
