package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import org.junit.Rule
import org.junit.Test

internal val Phone = DeviceConfig.PIXEL_5.copy(screenHeight = 3000)

private val PartOverlap = 96.dp

private const val MAX_HEIGHT_TO_WIDTH = 1000f / 360f

internal fun Paparazzi.snapshotCareCard(
    card: Story1TestCard,
    darkTheme: Boolean = false,
    parts: Int = 1,
) {
    repeat(parts) { part ->
        snapshot(name = if (parts == 1) null else "part${part + 1}") {
            PagePart(part = part, parts = parts) {
                CareCardSnapshotContent(card, darkTheme)
            }
        }
    }
}

@Composable
internal fun PagePart(
    part: Int,
    parts: Int,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = Modifier.clipToBounds()) { measurables, constraints ->
        val width = constraints.maxWidth
        val page = measurables.single()
        val pageHeight = page.maxIntrinsicHeight(width)
        val overlap = PartOverlap.roundToPx()
        val partHeight = (pageHeight + (parts - 1) * overlap + parts - 1) / parts
        check(partHeight <= width * MAX_HEIGHT_TO_WIDTH) {
            "a page of $pageHeight px needs more than $parts parts to stay readable"
        }
        val coveredHeight = partHeight * parts - overlap * (parts - 1)
        val placeable = page.measure(Constraints.fixed(width, coveredHeight))
        layout(width, partHeight) {
            placeable.place(0, -part * (partHeight - overlap))
        }
    }
}

@Composable
private fun CareCardSnapshotContent(
    card: Story1TestCard,
    darkTheme: Boolean,
) {
    PliuskisTheme(darkTheme = darkTheme) {
        PliuskisBackground {
            CareCardScreen(target = card.target, state = card.state, onBack = {}, onRetry = {})
        }
    }
}

class Story1CareCardSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = Phone, renderingMode = RenderingMode.SHRINK)

    @Test
    fun testStory1_monsteraToxicWarningLook() {
        paparazzi.snapshotCareCard(Story1CareCardFixtures.monstera, parts = 2)
    }

    @Test
    fun testStory1_miniUnknownWarningLook() {
        paparazzi.snapshotCareCard(Story1CareCardFixtures.mini, parts = 2)
    }

    @Test
    fun testStory1_calatheaSafeForPetsNeutralLook() {
        paparazzi.snapshotCareCard(Story1CareCardFixtures.calathea, parts = 2)
    }

    @Test
    fun testStory1_spiderSafePositiveLook() {
        paparazzi.snapshotCareCard(Story1CareCardFixtures.spider, parts = 2)
    }

    @Test
    fun testStory1_hydrangeaGeneralGuidance() {
        paparazzi.snapshotCareCard(Story1CareCardFixtures.hydrangea, parts = 2)
    }

    @Test
    fun testStory1_monsteraDark() {
        paparazzi.snapshotCareCard(Story1CareCardFixtures.monstera, darkTheme = true, parts = 2)
    }
}

class Story1CareCardLargeFontSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = Phone.copy(fontScale = 2f), renderingMode = RenderingMode.SHRINK)

    @Test
    fun testStory1_monsteraFontScale200() {
        paparazzi.snapshotCareCard(Story1CareCardFixtures.monstera, parts = 4)
    }

    @Test
    fun testStory1_hydrangeaFontScale200() {
        paparazzi.snapshotCareCard(Story1CareCardFixtures.hydrangea, parts = 4)
    }
}
