package lt.setkus.pliuskis.feature.scan.carecard

import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import org.junit.Rule
import org.junit.Test

class Story3CareCardAiLineSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = Phone, renderingMode = RenderingMode.SHRINK)

    private val monstera = Story1CareCardFixtures.monstera

    @Test
    fun testStory3_aiDraftedContentEndsWithAiLine() {
        paparazzi.snapshotCareCard(monstera.withDraftedByAi(true), parts = 2)
    }

    @Test
    fun testStory3_notAiDraftedContentEndsWithAiLine() {
        paparazzi.snapshotCareCard(monstera.withDraftedByAi(false), parts = 2)
    }

    @Test
    fun testStory3_aiDraftedContentEndsWithAiLineDark() {
        paparazzi.snapshotCareCard(monstera.withDraftedByAi(true), darkTheme = true, parts = 2)
    }
}
