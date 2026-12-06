package com.foldmail.app.data

import com.foldmail.app.platform.Context
import kotlinx.coroutines.flow.MutableStateFlow

/** One of the macOS system sounds used for new-mail notifications. */
class NotificationSound(val key: String, val label: String, val file: String)

val NotificationSounds = listOf(
    NotificationSound("glass", "Glass", "Glass"),
    NotificationSound("ping", "Ping", "Ping"),
    NotificationSound("pop", "Pop", "Pop"),
    NotificationSound("tink", "Tink", "Tink"),
    NotificationSound("purr", "Purr", "Purr"),
    NotificationSound("submarine", "Submarine", "Submarine"),
    NotificationSound("hero", "Hero", "Hero"),
    NotificationSound("funk", "Funk", "Funk"),
    NotificationSound("bottle", "Bottle", "Bottle"),
    NotificationSound("frog", "Frog", "Frog"),
)

fun soundByKey(key: String) = NotificationSounds.firstOrNull { it.key == key } ?: NotificationSounds.first()

/** User settings (theme, notifications), kept in SharedPreferences and observable. */
class AppSettings private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Light is the default. */
    val dark = MutableStateFlow(prefs.getBoolean("dark", false))
    val notifications = MutableStateFlow(prefs.getBoolean("notifications", true))
    val sound = MutableStateFlow(prefs.getString("sound", null) ?: NotificationSounds.first().key)

    val notificationPreview = MutableStateFlow(prefs.getBoolean("notifPreview", true))
    val remoteImages = MutableStateFlow(prefs.getBoolean("remoteImages", true))
    val syncMinutes = MutableStateFlow(prefs.getInt("syncMinutes", 15))

    /** Mac: banners through Script Editor (osascript) instead of FoldMail's own menu-bar icon. */
    val notifyViaScript = MutableStateFlow(prefs.getBoolean("notifyViaScript", false))
    fun setNotifyViaScript(v: Boolean) { prefs.edit().putBoolean("notifyViaScript", v).apply(); notifyViaScript.value = v }
    fun setNotificationPreview(v: Boolean) { prefs.edit().putBoolean("notifPreview", v).apply(); notificationPreview.value = v }
    fun setRemoteImages(v: Boolean) { prefs.edit().putBoolean("remoteImages", v).apply(); remoteImages.value = v }
    fun setSyncMinutes(v: Int) { prefs.edit().putInt("syncMinutes", v).apply(); syncMinutes.value = v }

    val senderPhotos = MutableStateFlow(prefs.getBoolean("senderPhotos", true))
    fun setSenderPhotos(v: Boolean) { prefs.edit().putBoolean("senderPhotos", v).apply(); senderPhotos.value = v }

    val googleClientId = MutableStateFlow(prefs.getString("gClientId", null).orEmpty())
    val googleClientSecret = MutableStateFlow(prefs.getString("gClientSecret", null).orEmpty())
    fun setGoogleClient(id: String, secret: String) {
        prefs.edit().putString("gClientId", id.trim()).putString("gClientSecret", secret.trim()).apply()
        googleClientId.value = id.trim(); googleClientSecret.value = secret.trim()
    }
    val soft = MutableStateFlow(prefs.getBoolean("soft", false))
    fun setSoft(v: Boolean) { prefs.edit().putBoolean("soft", v).apply(); soft.value = v }

    fun setDark(v: Boolean) { prefs.edit().putBoolean("dark", v).apply(); dark.value = v }
    fun setNotifications(v: Boolean) { prefs.edit().putBoolean("notifications", v).apply(); notifications.value = v }
    fun setSound(key: String) { prefs.edit().putString("sound", key).apply(); sound.value = key }

    companion object {
        @Volatile private var instance: AppSettings? = null
        fun get(context: Context): AppSettings =
            instance ?: synchronized(this) { instance ?: AppSettings(context.applicationContext).also { instance = it } }
    }
}
