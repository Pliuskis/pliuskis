package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.carecard.CareFeedbackStep
import org.junit.Rule
import org.junit.Test

private const val NARROW_WIDTH_PX = 880

private const val CARD_PARTS = 5

private const val CARD_PARTS_LARGE_FONT = 8

private val NarrowPhone = DeviceConfig.PIXEL_5.copy(screenWidth = NARROW_WIDTH_PX, screenHeight = 3000)

private val MixedFeedback: Map<CareSection, CareFeedbackStep> =
    mapOf(
        CareSection.WHAT_IT_IS to CareFeedbackStep.ASKING,
        CareSection.WATER to CareFeedbackStep.REASON,
        CareSection.PLACEMENT to CareFeedbackStep.THANKED,
        CareSection.EASE to CareFeedbackStep.ASKING,
    )

@Composable
private fun CareFeedbackCardContent(
    card: Story1TestCard,
    darkTheme: Boolean,
) {
    PliuskisTheme(darkTheme = darkTheme) {
        PliuskisBackground {
            CareCardBody(
                target = card.target,
                state = card.state,
                onBack = {},
                onRetry = {},
                feedback = MixedFeedback,
                onYes = {},
                onNo = {},
            )
        }
    }
}

@Composable
private fun CareFeedbackSheetSnapshotContent(darkTheme: Boolean) {
    PliuskisTheme(darkTheme = darkTheme) {
        Surface(modifier = Modifier.fillMaxWidth()) {
            CareFeedbackSheetContent(
                section = CareSection.WATER,
                selected = CareReasonCode.DOESNT_FIT_MY_HOME,
                text = "",
                onSelect = {},
                onTextChange = {},
                onSend = {},
                onSkip = {},
            )
        }
    }
}

private fun Paparazzi.snapshotFeedbackCard(
    card: Story1TestCard,
    darkTheme: Boolean,
    parts: Int,
) {
    repeat(parts) { part ->
        snapshot(name = "part${part + 1}") {
            PagePart(part = part, parts = parts) {
                CareFeedbackCardContent(card, darkTheme)
            }
        }
    }
}

class Story3CareFeedbackSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = NarrowPhone, renderingMode = RenderingMode.SHRINK)

    private val monstera = Story1CareCardFixtures.monstera

    @Test
    fun testStory3_cardWithQuestionRowsLight() {
        paparazzi.snapshotFeedbackCard(monstera, darkTheme = false, parts = CARD_PARTS)
    }

    @Test
    fun testStory3_cardWithQuestionRowsDark() {
        paparazzi.snapshotFeedbackCard(monstera, darkTheme = true, parts = CARD_PARTS)
    }

    @Test
    fun testStory3_reasonSheetContentLight() {
        paparazzi.snapshot { CareFeedbackSheetSnapshotContent(darkTheme = false) }
    }

    @Test
    fun testStory3_reasonSheetContentDark() {
        paparazzi.snapshot { CareFeedbackSheetSnapshotContent(darkTheme = true) }
    }
}

class Story3CareFeedbackLargeFontSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = NarrowPhone.copy(fontScale = 1.5f), renderingMode = RenderingMode.SHRINK)

    private val monstera = Story1CareCardFixtures.monstera

    @Test
    fun testStory3_cardWithQuestionRowsFontScale150() {
        paparazzi.snapshotFeedbackCard(monstera, darkTheme = false, parts = CARD_PARTS_LARGE_FONT)
    }

    @Test
    fun testStory3_cardWithQuestionRowsDarkFontScale150() {
        paparazzi.snapshotFeedbackCard(monstera, darkTheme = true, parts = CARD_PARTS_LARGE_FONT)
    }

    @Test
    fun testStory3_reasonSheetContentFontScale150() {
        paparazzi.snapshot { CareFeedbackSheetSnapshotContent(darkTheme = false) }
    }

    @Test
    fun testStory3_reasonSheetContentDarkFontScale150() {
        paparazzi.snapshot { CareFeedbackSheetSnapshotContent(darkTheme = true) }
    }
}
