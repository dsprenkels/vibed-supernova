package nl.as8.vibed.supernova

import android.content.Context
import nl.as8.vibed.supernova.core.Codec
import nl.as8.vibed.supernova.core.GameState

/** Saves the whole game state as one text value in SharedPreferences. */
class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("supernova", Context.MODE_PRIVATE)

    fun load(): GameState = Codec.decode(prefs.getString(KEY, null))

    fun save(s: GameState) {
        prefs.edit().putString(KEY, Codec.encode(s)).apply()
    }

    /** Load, change and save in one go (used by the reminder in the background). */
    @Synchronized
    fun update(f: (GameState) -> GameState): GameState = f(load()).also { prefs.edit().putString(KEY, Codec.encode(it)).commit() }

    companion object { private const val KEY = "state" }
}
