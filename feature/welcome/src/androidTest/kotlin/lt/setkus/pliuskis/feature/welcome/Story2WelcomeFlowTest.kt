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

private const val CAMERA_ENTRY = "test camera entry"
private const val PHOTO_ENTRY = "test photo entry"
private const val SIGN_IN_SCREEN = "test sign-in screen"
private const val CAMERA_ROUTE = "test_camera"
private const val PHOTO_ROUTE = "test_photo"
private const val SIGN_IN_ROUTE = "test_sign_in"

private val PICKED_PHOTO: Uri = Uri.parse("content://media/picker/0/test/1")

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

    @Test
    fun testStory2_scanWithoutPermissionShowsExplainerFirst() {
        launch(cameraGranted = false)

        tap(SCAN)

        assertShown(EXPLAINER_TITLE)
        assertEquals(emptyList<String>(), registry.permissionRequests)
    }

    @Test
    fun testStory2_scanWithPermissionOpensCamera() {
        launch(cameraGranted = true)

        tap(SCAN)

        assertShown(CAMERA_ENTRY)
        assertEquals(emptyList<String>(), registry.permissionRequests)
    }

    @Test
    fun testStory2_allowCameraGrantedOpensCamera() {
        launch()
        registry.permissionGranted = true
        tap(SCAN)

        tap(ALLOW_CAMERA)

        assertEquals(listOf(Manifest.permission.CAMERA), registry.permissionRequests)
        assertShown(CAMERA_ENTRY)
    }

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

    @Test
    fun testStory2_backFromExplainerShowsWelcome() {
        launch()
        tap(SCAN)

        tapBack()

        assertShown(SCAN)
        assertShown(SIGN_IN)
    }

    @Test
    fun testStory2_backFromDeniedShowsWelcome() {
        launch()
        openDeniedScreen()

        tapBack()

        assertShown(SCAN)
        assertShown(SIGN_IN)
    }

    @Test
    fun testStory2_openSettingsOpensAppSettings() {
        launch()
        openDeniedScreen()

        tap(OPEN_SETTINGS)

        assertEquals(1, settingsOpened)
    }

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

    @Test
    fun testStory2_galleryFromDeniedChoosesPhoto() {
        launch()
        openDeniedScreen()
        registry.pickedPhoto = PICKED_PHOTO

        tap(CHOOSE_FROM_GALLERY)

        assertEquals(listOf(PICKED_PHOTO), chosenPhotos)
        assertShown(PHOTO_ENTRY)
    }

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
