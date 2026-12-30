package lt.setkus.pliuskis.data.privacy

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice

private const val FILE_NAME = "photo_training_choice"
private const val KEY_ALLOWED = "allowed"

class SharedPreferencesPhotoTrainingChoice(
    private val preferences: SharedPreferences,
) : PhotoTrainingChoice {
    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val state = MutableStateFlow(preferences.getBoolean(KEY_ALLOWED, false))

    override val allowed: StateFlow<Boolean> = state.asStateFlow()

    override fun set(allowed: Boolean) {
        preferences.edit().putBoolean(KEY_ALLOWED, allowed).apply()
        state.value = allowed
    }
}
