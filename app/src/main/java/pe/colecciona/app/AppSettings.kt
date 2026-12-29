package pe.colecciona.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Preferencias de la app. Se recuerdan en el teléfono y las pantallas reaccionan al cambiarlas. */
internal object AppSettings {
    private var store: SharedPreferences? = null

    /** Las monedas de plata no circulan: hay que comprarlas. Vienen apagadas y cada quien decide si las colecciona. */
    var silver by mutableStateOf(false); private set
    var film by mutableStateOf(true); private set
    var vibrate by mutableStateOf(true); private set
    /** Con esto apagado se muestran siempre las imágenes del catálogo. */
    var ownPhotos by mutableStateOf(true); private set
    /** Nombre que sale en la carátula del álbum compartido; puede quedar vacío. */
    var albumName by mutableStateOf(""); private set

    /** Monedas que había en la última copia guardada; -1 si nunca se guardó una. */
    var savedCoins by mutableIntStateOf(-1); private set
    var quietUntil by mutableLongStateOf(0L); private set
    /** Buscar monedas nuevas por internet una vez al día. */
    var updates by mutableStateOf(true); private set

    /** Ya vio la bienvenida. */
    var welcomed by mutableStateOf(true); private set

    fun load(context: Context) {
        // Es el mismo archivo que usaba el escáner, para respetar lo que el usuario ya había elegido.
        val saved = context.applicationContext.getSharedPreferences("scan-options", Context.MODE_PRIVATE)
        store = saved
        silver = saved.getBoolean("silver", false); film = saved.getBoolean("film", true); vibrate = saved.getBoolean("vibrate", true)
        ownPhotos = saved.getBoolean("own-photos", true); albumName = saved.getString("album-name", "").orEmpty()
        savedCoins = saved.getInt("copy-coins", -1); quietUntil = saved.getLong("copy-quiet", 0L); updates = saved.getBoolean("updates", true)
        welcomed = saved.getBoolean("welcomed", false)
    }
    fun chooseSilver(value: Boolean) { silver = value; put("silver", value) }
    fun chooseFilm(value: Boolean) { film = value; put("film", value) }
    fun chooseVibrate(value: Boolean) { vibrate = value; put("vibrate", value) }
    fun chooseOwnPhotos(value: Boolean) { ownPhotos = value; put("own-photos", value) }
    fun chooseAlbumName(value: String) { albumName = value.take(24); store?.edit()?.putString("album-name", albumName)?.apply() }
    fun chooseUpdates(value: Boolean) { updates = value; put("updates", value) }
    fun welcome() { welcomed = true; put("welcomed", true) }
    fun copied(coins: Int) { savedCoins = coins; store?.edit()?.putInt("copy-coins", coins)?.apply() }
    fun remindLater(now: Long) { quietUntil = now + CopyReminder.LATER; store?.edit()?.putLong("copy-quiet", quietUntil)?.apply() }
    private fun put(key: String, value: Boolean) { store?.edit()?.putBoolean(key, value)?.apply() }
}
