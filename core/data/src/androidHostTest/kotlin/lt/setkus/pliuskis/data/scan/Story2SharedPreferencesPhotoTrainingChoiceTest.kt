package lt.setkus.pliuskis.data.scan

import android.content.SharedPreferences
import io.kotest.core.spec.style.FunSpec
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.data.privacy.SharedPreferencesPhotoTrainingChoice

private class MapPreferences : SharedPreferences {
    val values = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = values.toMutableMap()

    override fun getString(
        key: String,
        defValue: String?,
    ): String? = values[key] as? String ?: defValue

    override fun getStringSet(
        key: String,
        defValues: MutableSet<String>?,
    ): MutableSet<String>? = defValues

    override fun getInt(
        key: String,
        defValue: Int,
    ): Int = values[key] as? Int ?: defValue

    override fun getLong(
        key: String,
        defValue: Long,
    ): Long = values[key] as? Long ?: defValue

    override fun getFloat(
        key: String,
        defValue: Float,
    ): Float = values[key] as? Float ?: defValue

    override fun getBoolean(
        key: String,
        defValue: Boolean,
    ): Boolean = values[key] as? Boolean ?: defValue

    override fun contains(key: String): Boolean = values.containsKey(key)

    override fun edit(): SharedPreferences.Editor = MapEditor(values)

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit
}

private class MapEditor(
    private val target: MutableMap<String, Any?>,
) : SharedPreferences.Editor {
    private val pending = mutableMapOf<String, Any?>()
    private var clearing = false

    override fun putString(
        key: String,
        value: String?,
    ) = apply { pending[key] = value }

    override fun putStringSet(
        key: String,
        values: MutableSet<String>?,
    ) = apply { pending[key] = values }

    override fun putInt(
        key: String,
        value: Int,
    ) = apply { pending[key] = value }

    override fun putLong(
        key: String,
        value: Long,
    ) = apply { pending[key] = value }

    override fun putFloat(
        key: String,
        value: Float,
    ) = apply { pending[key] = value }

    override fun putBoolean(
        key: String,
        value: Boolean,
    ) = apply { pending[key] = value }

    override fun remove(key: String) = apply { pending[key] = null }

    override fun clear() = apply { clearing = true }

    override fun commit(): Boolean {
        if (clearing) target.clear()
        pending.forEach { (key, value) -> if (value == null) target.remove(key) else target[key] = value }
        return true
    }

    override fun apply() {
        commit()
    }
}

class Story2SharedPreferencesPhotoTrainingChoiceTest :
    FunSpec({
        test("testStory2_aFreshInstallHasTheChoiceOff") {
            val storage = MapPreferences()

            checkAFreshInstallIsOff { SharedPreferencesPhotoTrainingChoice(storage) }
        }

        test("testStory2_aNewInstanceOverTheSameStorageReadsTheStoredChoice") {
            val storage = MapPreferences()

            checkTheChoiceSurvivesANewInstance { SharedPreferencesPhotoTrainingChoice(storage) }
        }

        test("testStory2_theChoiceEmitsTrueWithoutARestart") {
            runTest {
                val storage = MapPreferences()

                checkTheChoiceEmitsWithoutARestart { SharedPreferencesPhotoTrainingChoice(storage) }
            }
        }
    })
