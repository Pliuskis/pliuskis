package lt.setkus.pliuskis.feature.welcome

import android.Manifest
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE
import lt.setkus.pliuskis.feature.welcome.navigation.welcomeScreens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val SCAN = "Scan a plant"
private const val SIGN_IN = "Sign in"
private const val EXPLAINER_TITLE = "Allow the camera to scan your plant"
private const val ALLOW_CAMERA = "Allow camera"
private const val CHOOSE_FROM_GALLERY = "Choose from gallery"
private const val DENIED_TITLE = "Camera access is off"
private const val OPEN_SETTINGS = "Open settings"
private const val BACK = "Back"

/** What the app's destinations behind the welcome screens show in this test. */
private const val CAMERA_ENTRY = "test camera entry"
private const val PHOTO_ENTRY = "test photo entry"
private const val SIGN_IN_SCREEN = "test sign-in screen"
private const val CAMERA_ROUTE = "test_camera"
private const val PHOTO_ROUTE = "test_photo"
private const val SIGN_IN_ROUTE = "test_sign_in"

private val PICKED_PHOTO: Uri = Uri.parse("content://media/picker/0/test/1")

/**
 * The system's answers to the camera permission request and the photo picker, given at once: the permission result
 * is [permissionGranted], the picker returns [pickedPhoto] (null: the user cancelled). It records what was launched.
 */
private class FakeActivityResultRegistry : ActivityResultRegistry() {
    var permissionGranted = false
    var pickedPhoto: Uri? = null
    val permissionRequests = mutableListOf<String>()
    val photoPickerRequests = mutableListOf<PickVisualMediaRequest>()

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
        when (contract) {
            is ActivityResultContracts.RequestPermission -> {
                permissionRequests += input as String
                dispatchResult(requestCode, permissionGranted)
            }
            is ActivityResultContracts.PickVisualMedia -> {
                photoPickerRequests += input as PickVisualMediaRequest
                dispatchResult(requestCode, pickedPhoto)
            }
            else -> error("Unexpected contract $contract")
        }
    }
}

/**
 * STORY-2 (first_launch_scan, PLIUS-93), AC10 to AC12 and AC14, and the flow side of AC13: the welcome screens in a
 * navigation host, with the camera permission, the photo picker and the settings page faked, and test destinations
 * for the app's camera, photo and sign-in screens.
 */
@RunWith(AndroidJUnit4::class)
class Story2WelcomeFlowTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val registry = FakeActivityResultRegistry()
    private val chosenPhotos = mutableListOf<Uri>()
    private var settingsOpened = 0

    private fun launch(cameraGranted: Boolean = false) {
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                PliuskisTheme(darkTheme = false) {
                    val navController = rememberNavController()
                    NavHost(navController = navController, startDestination = WELCOME_ROUTE) {
                        welcomeScreens(
                            navController = navController,
                            onSignIn = { navController.navigate(SIGN_IN_ROUTE) },
                            onOpenCamera = { navController.navigate(CAMERA_ROUTE) },
                            onPhotoChosen = { uri ->
                                chosenPhotos += uri
                                navController.navigate(PHOTO_ROUTE)
                            },
                            isCameraGranted = { _: Context -> cameraGranted },
                            openSettings = { _: Context -> settingsOpened++ },
                        )
                        composable(CAMERA_ROUTE) { Text(CAMERA_ENTRY) }
                        composable(PHOTO_ROUTE) { Text(PHOTO_ENTRY) }
                        composable(SIGN_IN_ROUTE) { Text(SIGN_IN_SCREEN) }
                    }
                }
            }
        }
    }

    private fun tap(text: String) {
        composeTestRule.onNodeWithText(text).performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    private fun tapBack() {
        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        composeTestRule.waitForIdle()
    }

    private fun assertShown(text: String) {
        composeTestRule.onNodeWithText(text).assertIsDisplayed()
    }

    private fun openDeniedScreen() {
        registry.permissionGranted = false
        tap(SCAN)
        tap(ALLOW_CAMERA)
        assertShown(DENIED_TITLE)
    }

    // AC10
    // GIVEN camera permission not granted
    // WHEN the user taps "Scan a plant"
    // THEN the camera explainer is shown and no system prompt is requested
    @Test
    fun testStory2_scanWithoutPermissionShowsExplainerFirst() {
        launch(cameraGranted = false)

        tap(SCAN)

        assertShown(EXPLAINER_TITLE)
        assertEquals(emptyList<String>(), registry.permissionRequests)
    }

    // AC10
    // GIVEN camera permission granted
    // WHEN the user taps "Scan a plant"
    // THEN the camera entry point is shown, with no explainer and no prompt
    @Test
    fun testStory2_scanWithPermissionOpensCamera() {
        launch(cameraGranted = true)

        tap(SCAN)

        assertShown(CAMERA_ENTRY)
        assertEquals(emptyList<String>(), registry.permissionRequests)
    }

    // AC11
    // GIVEN the camera explainer
    // WHEN the user taps "Allow camera" and the system grants the camera permission
    // THEN android.permission.CAMERA was requested once and the camera entry point is shown
    @Test
    fun testStory2_allowCameraGrantedOpensCamera() {
        launch()
        registry.permissionGranted = true
        tap(SCAN)

        tap(ALLOW_CAMERA)

        assertEquals(listOf(Manifest.permission.CAMERA), registry.permissionRequests)
        assertShown(CAMERA_ENTRY)
    }

    // AC11
    // GIVEN the camera explainer
    // WHEN the user taps "Allow camera" and the camera permission is refused
    // THEN the camera denied screen is shown
    @Test
    fun testStory2_allowCameraRefusedShowsDeniedScreen() {
        launch()
        registry.permissionGranted = false
        tap(SCAN)

        tap(ALLOW_CAMERA)

        assertEquals(listOf(Manifest.permission.CAMERA), registry.permissionRequests)
        assertShown(DENIED_TITLE)
        assertShown(OPEN_SETTINGS)
    }

    // AC12
    // GIVEN the camera explainer
    // WHEN the user taps Back
    // THEN the welcome screen is shown
    @Test
    fun testStory2_backFromExplainerShowsWelcome() {
        launch()
        tap(SCAN)

        tapBack()

        assertShown(SCAN)
        assertShown(SIGN_IN)
    }

    // AC12
    // GIVEN the camera denied screen
    // WHEN the user taps Back
    // THEN the welcome screen is shown
    @Test
    fun testStory2_backFromDeniedShowsWelcome() {
        launch()
        openDeniedScreen()

        tapBack()

        assertShown(SCAN)
        assertShown(SIGN_IN)
    }

    // AC13 (flow side)
    // GIVEN the camera denied screen
    // WHEN the user taps "Open settings"
    // THEN the app's settings page is opened once
    @Test
    fun testStory2_openSettingsOpensAppSettings() {
        launch()
        openDeniedScreen()

        tap(OPEN_SETTINGS)

        assertEquals(1, settingsOpened)
    }

    // AC14
    // GIVEN the camera explainer
    // WHEN the user taps "Choose from gallery" and picks a photo
    // THEN the system photo picker was launched for images only, and the photo entry point gets the chosen photo
    @Test
    fun testStory2_galleryFromExplainerChoosesPhoto() {
        launch()
        registry.pickedPhoto = PICKED_PHOTO
        tap(SCAN)

        tap(CHOOSE_FROM_GALLERY)

        assertEquals(1, registry.photoPickerRequests.size)
        assertEquals(ActivityResultContracts.PickVisualMedia.ImageOnly, registry.photoPickerRequests.single().mediaType)
        assertEquals(listOf(PICKED_PHOTO), chosenPhotos)
        assertShown(PHOTO_ENTRY)
    }

    // AC14
    // GIVEN the camera denied screen
    // WHEN the user taps "Choose from gallery" and picks a photo
    // THEN the photo entry point gets the chosen photo, with no camera permission needed
    @Test
    fun testStory2_galleryFromDeniedChoosesPhoto() {
        launch()
        openDeniedScreen()
        registry.pickedPhoto = PICKED_PHOTO

        tap(CHOOSE_FROM_GALLERY)

        assertEquals(listOf(PICKED_PHOTO), chosenPhotos)
        assertShown(PHOTO_ENTRY)
    }

    // AC14
    // GIVEN the camera explainer
    // WHEN the user opens the photo picker and cancels it
    // THEN no photo is chosen and the explainer is still shown
    @Test
    fun testStory2_cancelledGalleryStaysOnScreen() {
        launch()
        registry.pickedPhoto = null
        tap(SCAN)

        tap(CHOOSE_FROM_GALLERY)

        assertTrue(chosenPhotos.isEmpty())
        assertEquals(1, registry.photoPickerRequests.size)
        assertShown(EXPLAINER_TITLE)
    }
}
