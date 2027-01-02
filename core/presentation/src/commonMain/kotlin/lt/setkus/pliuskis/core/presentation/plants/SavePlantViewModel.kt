package lt.setkus.pliuskis.core.presentation.plants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

private const val MAX_NICKNAME_LENGTH = 40
private const val MAX_ROOM_LENGTH = 30

private val SUGGESTED_ROOMS = listOf("Living room", "Bedroom", "Kitchen", "Bathroom", "Office")

class SavePlantViewModel internal constructor(
    private val target: CareCardTarget,
    photo: ByteArray?,
    private val savePlant: BaseUseCase<NewPlant, Plant>,
    observePlants: BaseUseCase<Unit, List<Plant>>,
    draft: SavePlantDraft,
) : ViewModel() {
    val photo: ByteArray? = photo

    private val ownRooms = listOfNotNull(draft.room).toMutableSet()

    private val _state =
        MutableStateFlow(
            SavePlantState(
                rooms = roomsWith(ownRooms),
                nickname = draft.nickname.cutAt(MAX_NICKNAME_LENGTH),
                room = draft.room,
                newRoom = draft.newRoom?.cutAt(MAX_ROOM_LENGTH),
            ),
        )

    val state: StateFlow<SavePlantState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            observePlants(Unit).collect { result ->
                result.onRight { plants -> offer(plants.mapNotNull { it.room }) }
            }
        }
    }

    fun setNickname(text: String) {
        _state.update { it.copy(nickname = text.cutAt(MAX_NICKNAME_LENGTH)) }
    }

    fun toggleRoom(room: String) {
        _state.update { it.copy(room = room.takeIf { tapped -> tapped != it.room }) }
    }

    fun openNewRoom() {
        _state.update { it.copy(newRoom = it.newRoom.orEmpty()) }
    }

    fun setNewRoom(text: String) {
        _state.update { it.copy(newRoom = text.cutAt(MAX_ROOM_LENGTH)) }
    }

    fun addRoom() {
        val room = roomNamed(_state.value.newRoom)
        if (room != null) offer(listOf(room))
        _state.update { it.copy(room = room ?: it.room, newRoom = null) }
    }

    fun save() {
        val entered = _state.value
        if (!entered.saving && entered.savedName == null) {
            _state.update { it.copy(saving = true, failed = false) }
            viewModelScope.launch { store(entered) }
        }
    }

    private suspend fun store(entered: SavePlantState) {
        val plant =
            NewPlant(
                speciesId = target.speciesId,
                commonName = target.commonName,
                latinName = target.latinName,
                basicCareOnly = target.basicCareOnly,
                nickname = entered.nickname.trim().ifEmpty { null },
                room = roomNamed(entered.newRoom) ?: entered.room,
                photo = photo,
            )
        savePlant(plant).first().fold(
            ifLeft = { _state.update { it.copy(saving = false, failed = true) } },
            ifRight = { saved ->
                _state.update {
                    it.copy(
                        savedName = saved.nickname ?: saved.commonName ?: saved.latinName,
                        savedPlantId = saved.id,
                    )
                }
            },
        )
    }

    private fun roomNamed(text: String?): String? {
        val typed = text?.trim()?.takeIf { it.isNotEmpty() }
        return typed?.let { name -> _state.value.rooms.firstOrNull { it.equals(name, ignoreCase = true) } ?: name }
    }

    private fun offer(rooms: List<String>) {
        ownRooms += rooms
        _state.update { it.copy(rooms = roomsWith(ownRooms)) }
    }
}

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
fun newSavePlantViewModel(
    target: CareCardTarget,
    photo: ByteArray?,
    savePlant: BaseUseCase<NewPlant, Plant>,
    observePlants: BaseUseCase<Unit, List<Plant>>,
    draft: SavePlantDraft = SavePlantDraft(),
): SavePlantViewModel = SavePlantViewModel(target, photo, savePlant, observePlants, draft)

private fun roomsWith(others: Collection<String>): List<String> {
    val suggested = SUGGESTED_ROOMS.map { it.lowercase() }.toSet()
    val own =
        others
            .filterNot { it.lowercase() in suggested }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
            .distinctBy { it.lowercase() }
    return SUGGESTED_ROOMS + own
}

private fun String.cutAt(length: Int): String {
    val cut = take(length)
    return if (cut.length < this.length && cut.last().isHighSurrogate()) cut.dropLast(1) else cut
}
