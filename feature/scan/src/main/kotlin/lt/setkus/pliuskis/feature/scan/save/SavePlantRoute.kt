package lt.setkus.pliuskis.feature.scan.save

import android.graphics.BitmapFactory
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.presentation.plants.SavePlantDraft
import lt.setkus.pliuskis.core.presentation.plants.SavePlantViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

private const val PHOTO_SIZE_PX = 256

private val DraftSaver =
    listSaver<SavePlantDraft, String?>(
        save = { listOf(it.nickname, it.room, it.newRoom) },
        restore = { SavePlantDraft(nickname = it[0].orEmpty(), room = it[1], newRoom = it[2]) },
    )

@Composable
internal fun koinSavePlantViewModel(
    target: CareCardTarget,
    photo: ByteArray?,
    draft: SavePlantDraft,
    session: Int,
): SavePlantViewModel = koinViewModel(key = "save-plant-$session", parameters = { parametersOf(target, photo, draft) })

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList")
@Composable
internal fun SavePlantRoute(
    target: CareCardTarget,
    photo: ByteArray?,
    session: Int,
    savePlantViewModel: @Composable (CareCardTarget, ByteArray?, SavePlantDraft, Int) -> SavePlantViewModel,
    onDismiss: () -> Unit,
    onSaved: (plantId: String, name: String) -> Unit,
) {
    var draft by rememberSaveable(session, stateSaver = DraftSaver) { mutableStateOf(SavePlantDraft()) }
    val viewModel = savePlantViewModel(target, photo, draft, session)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnSaved by rememberUpdatedState(onSaved)
    LaunchedEffect(state.nickname, state.room, state.newRoom) {
        draft = SavePlantDraft(state.nickname, state.room, state.newRoom)
    }
    LaunchedEffect(state.savedName, state.savedPlantId) {
        state.savedPlantId?.let { plantId -> state.savedName?.let { name -> currentOnSaved(plantId, name) } }
    }

    val canHide =
        remember(viewModel) {
            { value: SheetValue -> value != SheetValue.Hidden || !viewModel.state.value.saving }
        }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = canHide)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = {
            if (viewModel.state.value.saving) scope.launch { sheetState.show() } else onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !state.saving),
    ) {
        SavePlantSheetContent(
            plantName = target.commonName ?: target.latinName,
            state = state,
            photo = rememberPlantPhoto(viewModel.photo),
            hasPhoto = viewModel.photo != null,
            onNicknameChange = viewModel::setNickname,
            onToggleRoom = viewModel::toggleRoom,
            onOpenNewRoom = viewModel::openNewRoom,
            onNewRoomChange = viewModel::setNewRoom,
            onAddRoom = viewModel::addRoom,
            onSave = viewModel::save,
        )
    }
}

@Composable
private fun rememberPlantPhoto(photo: ByteArray?): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, photo) {
        value = photo?.let { withContext(Dispatchers.Default) { decodeThumbnail(it) } }
    }
    return bitmap
}

private fun decodeThumbnail(photo: ByteArray): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(photo, 0, photo.size, options)
    var sample = 1
    while (minOf(options.outWidth, options.outHeight) / (sample * 2) >= PHOTO_SIZE_PX) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    return BitmapFactory.decodeByteArray(photo, 0, photo.size, options)?.asImageBitmap()
}
