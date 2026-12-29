package br.com.thiagojose.flamingo.diary

import android.content.Context
import androidx.core.content.edit
import br.com.thiagojose.flamingo.core.Field

enum class Appearance(val label: String) { SYSTEM("Sistema"), LIGHT("Claro"), DARK("Escuro") }

data class Profile(
    val started: Boolean = false,
    val heightCm: Double? = null,
    val targetKg: Double? = null,
    val automaticRead: Boolean = false,
    val lastReadMillis: Long? = null,
    val appearance: Appearance = Appearance.SYSTEM,
) {
    init {
        require(heightCm == null || Field.HEIGHT_CM.accepts(heightCm))
        require(targetKg == null || Field.WEIGHT_KG.accepts(targetKg))
    }

    override fun toString(): String = "Profile(…)"
}

internal class ProfilePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("flamingo_profile", Context.MODE_PRIVATE)

    fun read(): Profile = Profile(
        started = prefs.getBoolean("started", false),
        heightCm = prefs.getString("height", null)?.toDoubleOrNull()?.takeIf(Field.HEIGHT_CM::accepts),
        targetKg = prefs.getString("target", null)?.toDoubleOrNull()?.takeIf(Field.WEIGHT_KG::accepts),
        automaticRead = prefs.getBoolean("automatic", false),
        lastReadMillis = prefs.getLong("last", 0).takeIf { it > 0 },
        appearance = Appearance.entries.find { it.name == prefs.getString("appearance", null) } ?: Appearance.SYSTEM,
    )

    fun write(profile: Profile) = prefs.edit {
        putBoolean("started", profile.started)
        putString("height", profile.heightCm?.toString())
        putString("target", profile.targetKg?.toString())
        putBoolean("automatic", profile.automaticRead)
        putLong("last", profile.lastReadMillis ?: 0L)
        putString("appearance", profile.appearance.name)
    }

    fun clear() = prefs.edit { clear() }
}
