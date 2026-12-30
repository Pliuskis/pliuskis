package lt.setkus.pliuskis.feature.scan.save

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.espresso.action.ViewActions.pressKey
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3SavePlantSheetTest {
    @get:Rule(order = 0)
    val koin = Story3SavePlantKoinRule()

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness by lazy { Story3SavePlantHarness(composeTestRule, koin) }

    @After
    fun tearDown() {
        harness.clear()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
    }

    private fun openSheet() {
        harness.launch()
        harness.openCareCard()
        harness.openSheet()
    }

    private fun inSheet(text: String) = composeTestRule.onNode(hasText(text) and hasAnyAncestor(hasTestTag(SHEET_TAG)))

    private fun top(text: String): Float = inSheet(text).fetchSemanticsNode().positionInRoot.y

    @Test
    fun testStory3_theSheetShowsItsContentInOrderWithNothingFilledIn() {
        openSheet()

        composeTestRule
            .onNode(
                hasText(SHEET_TITLE) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),
            ).assertIsDisplayed()
        listOf(
            "Nickname (optional)",
            "Leave it empty to call it Monstera.",
            "Room (optional)",
            "Add room",
            "Save",
        ).forEach { inSheet(it).performScrollTo().assertIsDisplayed() }
        assertEquals("", harness.typed(NICKNAME_TAG))
        composeTestRule.onNodeWithTag(NICKNAME_TAG).assert(hasText("Monstera"))
        ROOMS.forEach { harness.room(it).assertIsNotSelected() }
        val order =
            listOf(
                top(SHEET_TITLE),
                top("Nickname (optional)"),
                composeTestRule
                    .onNodeWithTag(NICKNAME_TAG)
                    .fetchSemanticsNode()
                    .positionInRoot.y,
                top("Leave it empty to call it Monstera."),
                top("Room (optional)"),
                top("Living room"),
                top("Save"),
            )
        assertEquals(order.sorted(), order)
    }

    @Test
    fun testStory3_aPlantWithoutACommonNameIsCalledByItsLatinName() {
        harness.launch(UNNAMED_RESULT)
        harness.openCareCard()
        harness.openSheet()

        inSheet("Leave it empty to call it Zamioculcas zamiifolia.").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(NICKNAME_TAG).assert(hasText("Zamioculcas zamiifolia"))
        harness.save()
        assertEquals(listOf("Zamioculcas zamiifolia"), harness.savedNames)
    }

    private fun assertFirstPhotoIsShownAndSaved() {
        harness.openSheet()
        composeTestRule.waitUntil(5_000L) { harness.has(PHOTO_TAG) }
        assertFalse(harness.has(PLACEHOLDER_TAG))
        inSheet(WITH_PHOTO).assertIsDisplayed()

        val plant = harness.save()

        assertArrayEquals(FIRST_PHOTO, plant.photo)
    }

    @Test
    fun testStory3_aLiveScanShowsAndSavesItsFirstPhoto() {
        harness.launch()
        harness.openCareCard()

        assertFirstPhotoIsShownAndSaved()
    }

    @Test
    fun testStory3_anOpenedKeptScanShowsAndSavesItsFirstPhoto() {
        harness.launch(openedFromKept = true)
        harness.openCareCard()

        assertFirstPhotoIsShownAndSaved()
    }

    @Test
    fun testStory3_aPlantFromTheSearchShowsAndSavesTheFirstScanPhoto() {
        harness.launch(Story7ScanAnswers.noPlant)
        harness.openCareCardFromSearch()

        assertFirstPhotoIsShownAndSaved()
    }

    @Test
    fun testStory3_saveStoresTheTargetNicknameAndRoom() {
        openSheet()
        harness.type(NICKNAME_TAG, "Monty")
        harness.tapRoom("Kitchen")

        val plant = harness.save()

        assertEquals("monstera-deliciosa", plant.speciesId)
        assertEquals("Monstera", plant.commonName)
        assertEquals("Monstera deliciosa", plant.latinName)
        assertFalse(plant.basicCareOnly)
        assertEquals("Monty", plant.nickname)
        assertEquals("Kitchen", plant.room)
        assertEquals(listOf("Monty"), harness.savedNames)
    }

    @Test
    fun testStory3_oneRoomAtMostIsSelected() {
        openSheet()

        harness.tapRoom("Kitchen")
        harness.room("Kitchen").assertIsSelected()
        harness.tapRoom("Bedroom")
        harness.room("Bedroom").assertIsSelected()
        harness.room("Kitchen").assertIsNotSelected()
        harness.tapRoom("Bedroom")
        ROOMS.forEach { harness.room(it).assertIsNotSelected() }

        val plant = harness.save()
        assertNull(plant.room)
        assertNull(plant.nickname)
    }

    private fun addRoom(name: String) {
        harness.tapText("Add room")
        composeTestRule.onNodeWithTag(ROOM_NAME_TAG).assert(hasText("Room name"))
        harness.type(ROOM_NAME_TAG, name)
        harness.tapText("Add")
    }

    @Test
    fun testStory3_anAddedRoomAppearsSelected() {
        openSheet()

        addRoom("Hallway")

        harness.room("Hallway").performScrollTo().assertIsSelected()
        assertEquals("Hallway", harness.save().room)
    }

    @Test
    fun testStory3_addingAnExistingRoomSelectsIt() {
        openSheet()

        addRoom(" kitchen ")

        harness.room("Kitchen").performScrollTo().assertIsSelected()
        assertEquals(0, composeTestRule.onAllNodes(hasText("kitchen") and isRoom).fetchSemanticsNodes().size)
    }

    @Test
    fun testStory3_addingBlankTextAddsNoRoom() {
        openSheet()

        addRoom("   ")

        assertEquals(ROOMS.size, composeTestRule.onAllNodes(isRoom).fetchSemanticsNodes().size)
        assertNull(harness.save().room)
    }

    @Test
    fun testStory3_aRoomLeftInTheFieldIsSaved() {
        openSheet()
        harness.tapText("Add room")
        harness.type(ROOM_NAME_TAG, "Hallway")

        assertEquals("Hallway", harness.save().room)
    }

    @Test
    fun testStory3_theNicknameFieldIsAnnouncedWithItsLabel() {
        openSheet()

        composeTestRule.onNodeWithTag(NICKNAME_TAG).assert(hasContentDescription("Nickname (optional)"))
        harness.type(NICKNAME_TAG, "Monty")
        composeTestRule.onNodeWithTag(NICKNAME_TAG).assert(hasContentDescription("Nickname (optional)"))
        assertEquals("Monty", harness.typed(NICKNAME_TAG))
    }

    @Test
    fun testStory3_addRoomPutsTheCursorInTheRoomName() {
        openSheet()

        harness.tapText("Add room")

        composeTestRule.onNodeWithTag(ROOM_NAME_TAG).assertIsFocused()
    }

    private fun assertNoFieldIsFocusedAfterAdding(add: () -> Unit) {
        openSheet()
        harness.tapText("Add room")
        harness.type(ROOM_NAME_TAG, "Hallway")

        add()
        harness.waitForNoTag(ROOM_NAME_TAG)

        composeTestRule.onNodeWithTag(NICKNAME_TAG).assertIsNotFocused()
        harness.room("Hallway").performScrollTo().assertIsSelected()
    }

    @Test
    fun testStory3_doneOnTheKeyboardAddsTheRoomAndLeavesTheNicknameAlone() {
        assertNoFieldIsFocusedAfterAdding { composeTestRule.onNodeWithTag(ROOM_NAME_TAG).performImeAction() }
    }

    @Test
    fun testStory3_enterOnAPhysicalKeyboardAddsTheRoomAndLeavesTheNicknameAlone() {
        assertNoFieldIsFocusedAfterAdding {
            Espresso.onView(isRoot()).perform(pressKey(KeyEvent.KEYCODE_ENTER))
        }
    }

    @Test
    fun testStory3_theAddButtonAddsTheRoomAndLeavesTheNicknameAlone() {
        assertNoFieldIsFocusedAfterAdding { harness.tapText("Add") }
    }

    @Test
    fun testStory3_theFieldsCutLongText() {
        openSheet()

        harness.type(NICKNAME_TAG, "n".repeat(60))
        harness.tapText("Add room")
        harness.type(ROOM_NAME_TAG, "r".repeat(60))

        assertEquals("n".repeat(40), harness.typed(NICKNAME_TAG))
        assertEquals("r".repeat(30), harness.typed(ROOM_NAME_TAG))
    }

    private fun startHeldSave() {
        koin.plants.gate = CompletableDeferred()
        openSheet()
        harness.tapSave()
        composeTestRule.waitUntil(5_000L) { koin.plants.attempts == 1 }
    }

    @Test
    fun testStory3_whileSavingTheButtonSaysSoAndTheSheetStaysOpen() {
        startHeldSave()

        composeTestRule.onNodeWithTag(CONFIRM_TAG).assert(hasText("Saving…")).assertIsNotEnabled()
        Espresso.closeSoftKeyboard()
        Espresso.pressBack()
        composeTestRule.waitForIdle()
        assertTrue("Back closed the sheet", harness.has(SHEET_TAG))
        composeTestRule.onNodeWithTag(SHEET_TAG).performTouchInput { swipeDown() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SHEET_TAG).assertIsDisplayed()

        checkNotNull(koin.plants.gate).complete(Unit)
        composeTestRule.waitUntil(5_000L) { harness.savedNames.isNotEmpty() }
        assertEquals(1, koin.plants.added.size)
        assertEquals(listOf("Monstera"), harness.savedNames)
    }

    @Test
    fun testStory3_aFailedSaveKeepsTheSheetAndSaveTriesAgain() {
        koin.plants.failing = true
        openSheet()
        harness.type(NICKNAME_TAG, "Monty")
        harness.tapRoom("Office")

        harness.tapSave()
        harness.waitForText(SAVE_FAILED)

        val announced = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)
        composeTestRule
            .onNode(hasText(SAVE_FAILED) and (announced or hasAnyAncestor(announced)))
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals("Monty", harness.typed(NICKNAME_TAG))
        harness.room("Office").assertIsSelected()
        assertTrue(harness.has(PHOTO_TAG))
        assertTrue(koin.plants.added.isEmpty())
        assertTrue(harness.savedNames.isEmpty())

        koin.plants.failing = false
        val plant = harness.save()

        assertEquals("Monty", plant.nickname)
        assertEquals("Office", plant.room)
        assertArrayEquals(FIRST_PHOTO, plant.photo)
    }

    private fun assertClosedUnsavedAndEmptyAgain(close: () -> Unit) {
        openSheet()
        harness.type(NICKNAME_TAG, "Monty")
        harness.tapRoom("Office")
        Espresso.closeSoftKeyboard()
        composeTestRule.waitForIdle()

        close()
        harness.waitForNoTag(SHEET_TAG)

        composeTestRule.onNodeWithTag(SAVE_BUTTON_TAG).assertIsDisplayed()
        assertTrue(harness.isShown("Monstera deliciosa"))
        assertEquals(0, koin.plants.attempts)
        harness.openSheet()
        assertEquals("", harness.typed(NICKNAME_TAG))
        harness.room("Office").assertIsNotSelected()
    }

    @Test
    fun testStory3_backClosesTheSheetAndForgetsTheValues() {
        assertClosedUnsavedAndEmptyAgain { Espresso.pressBack() }
    }

    @Test
    fun testStory3_aSwipeDownClosesTheSheetAndForgetsTheValues() {
        assertClosedUnsavedAndEmptyAgain {
            composeTestRule.onNodeWithTag(SHEET_TAG).performTouchInput { swipeDown() }
        }
    }

    @Test
    fun testStory3_afterProcessRecreationTheSheetKeepsTheValuesWithoutThePhoto() {
        openSheet()
        harness.type(NICKNAME_TAG, "Monty")
        harness.tapText("Add room")
        harness.type(ROOM_NAME_TAG, "Hallway")
        harness.tapText("Add")

        harness.recreateProcess()
        harness.waitForTag(SHEET_TAG)

        assertEquals("Monty", harness.typed(NICKNAME_TAG))
        harness.room("Hallway").performScrollTo().assertIsSelected()
        assertTrue(harness.has(PLACEHOLDER_TAG))
        assertFalse(harness.has(PHOTO_TAG))
        inSheet(WITHOUT_PHOTO).performScrollTo().assertIsDisplayed()
        assertTrue(harness.isShown("Monstera deliciosa"))
        val plant = harness.save()
        assertNull(plant.photo)
        assertEquals("Monty", plant.nickname)
        assertEquals("Hallway", plant.room)
    }

    @Test
    fun testStory3_theRoomsAnnounceSelectionAndThePhotoHasNoDescription() {
        openSheet()
        harness.tapRoom("Kitchen")

        ROOMS.forEach { harness.room(it).assert(isRoom) }
        composeTestRule.waitUntil(5_000L) { harness.has(PHOTO_TAG) }
        val described = SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)
        assertEquals(
            0,
            composeTestRule
                .onAllNodes(
                    described and (hasTestTag(PHOTO_TAG) or hasAnyAncestor(hasTestTag(PHOTO_TAG))),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes()
                .size,
        )
    }

    @Test
    fun testStory3_everyControlHasATouchTargetOfAtLeast48dp() {
        openSheet()
        harness.tapText("Add room")
        Espresso.closeSoftKeyboard()
        composeTestRule.waitForIdle()
        val controls = (hasClickAction() or hasSetTextAction()) and hasAnyAncestor(hasTestTag(SHEET_TAG))
        val count = composeTestRule.onAllNodes(controls).fetchSemanticsNodes().size
        assertTrue("Only $count controls", count >= ROOMS.size + 4)
        repeat(count) { index ->
            composeTestRule.onAllNodes(controls)[index].performScrollTo()
            composeTestRule.waitForIdle()
            val nodes = composeTestRule.onAllNodes(controls).fetchSemanticsNodes()
            val node = nodes[index]
            val minimum = with(node.layoutInfo.density) { 48.dp.toPx() } - 1f
            val target = node.touchBoundsInRoot
            assertTrue("Small target ${node.config}: $target", target.width >= minimum && target.height >= minimum)
            nodes.filter { it.id != node.id }.forEach { other ->
                val shared = target.intersect(other.touchBoundsInRoot)
                assertFalse(
                    "${node.config} and ${other.config} share a touch target",
                    shared.width > 1f && shared.height > 1f,
                )
            }
        }
    }
}
