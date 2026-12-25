package lt.setkus.pliuskis.feature.signin

import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.signin.SignInError
import lt.setkus.pliuskis.core.presentation.signin.SignInState
import org.junit.Rule
import org.junit.Test

class Story1LandingScreenSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi()

    private fun snapshot(
        state: SignInState,
        darkTheme: Boolean,
    ) {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = darkTheme) {
                PliuskisBackground { LandingScreen(state = state, onGoogleClick = {}, onAppleClick = {}) }
            }
        }
    }

    @Test
    fun testStory1_landingDefaultLight() {
        snapshot(SignInState.SignedOut, darkTheme = false)
    }

    @Test
    fun testStory1_landingDefaultDark() {
        snapshot(SignInState.SignedOut, darkTheme = true)
    }

    @Test
    fun testStory1_landingSignInFailedLight() {
        snapshot(SignInState.Error(SignInError.FAILED), darkTheme = false)
    }

    @Test
    fun testStory1_landingSignInFailedDark() {
        snapshot(SignInState.Error(SignInError.FAILED), darkTheme = true)
    }
}
