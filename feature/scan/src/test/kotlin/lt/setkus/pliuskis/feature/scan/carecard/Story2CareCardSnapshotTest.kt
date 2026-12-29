package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.runtime.Composable
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import lt.setkus.pliuskis.core.presentation.carecard.CareCardError
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import org.junit.Rule
import org.junit.Test

@Composable
private fun CareCardStateSnapshotContent(
    target: CareCardTarget,
    state: CareCardState,
    darkTheme: Boolean,
) {
    PliuskisTheme(darkTheme = darkTheme) {
        PliuskisBackground {
            CareCardScreen(
                target = target,
                state = state,
                onBack = {},
                onRetry = {},
                checkedAtFormatter = story2Formatter(STORY2_NEXT_DAY_MILLIS),
            )
        }
    }
}

internal fun Paparazzi.snapshotCareCardState(
    target: CareCardTarget,
    state: CareCardState,
    darkTheme: Boolean = false,
    parts: Int = 1,
) {
    repeat(parts) { part ->
        snapshot(name = if (parts == 1) null else "part${part + 1}") {
            PagePart(part = part, parts = parts) {
                CareCardStateSnapshotContent(target, state, darkTheme)
            }
        }
    }
}

class Story2CareCardSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = Phone, renderingMode = RenderingMode.SHRINK)

    private val monstera = Story1CareCardFixtures.monstera

    private val hydrangea = Story1CareCardFixtures.hydrangea

    @Test
    fun testStory2_monsteraSourcesSection() {
        paparazzi.snapshotCareCardState(monstera.target, monstera.stateWith(CardFreshness.CURRENT), parts = 2)
    }

    @Test
    fun testStory2_monsteraSourcesSectionDark() {
        paparazzi.snapshotCareCardState(
            monstera.target,
            monstera.stateWith(CardFreshness.CURRENT),
            darkTheme = true,
            parts = 2,
        )
    }

    @Test
    fun testStory2_sourcesUnavailableForAiDraftedAdvice() {
        val card = monstera.withSources(emptyList()).withSafetySource(null)
        paparazzi.snapshotCareCardState(card.target, card.stateWith(CardFreshness.CURRENT), parts = 2)
    }

    @Test
    fun testStory2_monsteraOfflineNote() {
        paparazzi.snapshotCareCardState(monstera.target, monstera.stateWith(CardFreshness.OFFLINE), parts = 2)
    }

    @Test
    fun testStory2_monsteraNotCheckedNote() {
        paparazzi.snapshotCareCardState(monstera.target, monstera.stateWith(CardFreshness.NOT_CHECKED), parts = 2)
    }

    @Test
    fun testStory2_hydrangeaOfflineNoteOrder() {
        paparazzi.snapshotCareCardState(hydrangea.target, hydrangea.stateWith(CardFreshness.OFFLINE), parts = 2)
    }

    @Test
    fun testStory2_loading() {
        paparazzi.snapshotCareCardState(hydrangea.target, CareCardState.Loading)
    }

    @Test
    fun testStory2_loadingDark() {
        paparazzi.snapshotCareCardState(hydrangea.target, CareCardState.Loading, darkTheme = true)
    }

    @Test
    fun testStory2_errorOffline() {
        paparazzi.snapshotCareCardState(monstera.target, CareCardState.Error(CareCardError.OFFLINE))
    }

    @Test
    fun testStory2_errorFailed() {
        paparazzi.snapshotCareCardState(hydrangea.target, CareCardState.Error(CareCardError.FAILED))
    }

    @Test
    fun testStory2_errorFailedDark() {
        paparazzi.snapshotCareCardState(monstera.target, CareCardState.Error(CareCardError.FAILED), darkTheme = true)
    }
}

class Story2CareCardLargeFontSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = Phone.copy(fontScale = 2f), renderingMode = RenderingMode.SHRINK)

    private val monstera = Story1CareCardFixtures.monstera

    @Test
    fun testStory2_notCheckedNoteFontScale200() {
        paparazzi.snapshotCareCardState(monstera.target, monstera.stateWith(CardFreshness.NOT_CHECKED), parts = 4)
    }

    @Test
    fun testStory2_errorOfflineFontScale200() {
        paparazzi.snapshotCareCardState(monstera.target, CareCardState.Error(CareCardError.OFFLINE))
    }

    @Test
    fun testStory2_errorFailedFontScale200() {
        paparazzi.snapshotCareCardState(monstera.target, CareCardState.Error(CareCardError.FAILED))
    }
}
