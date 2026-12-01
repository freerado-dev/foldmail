package com.foldmail.app.platform

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Thin stand-ins for the few Android classes the shared code relies on, so the data layer of the
 * Android app can run unchanged on the Mac (storage in ~/Library/Application Support/FoldMail).
 */
open class Context {
    val filesDir: File = AppDirs.data
    val cacheDir: File = AppDirs.cache
    val applicationContext: Context get() = this
    val packageName: String = "com.foldmail.mac"
    fun getSharedPreferences(name: String, @Suppress("UNUSED_PARAMETER") mode: Int = 0): SharedPreferences = SharedPreferences.of(name)

    companion object { const val MODE_PRIVATE = 0 }
}

typealias Application = Context

object AppDirs {
    private val home = File(System.getProperty("user.home"))
    private val mac = System.getProperty("os.name").orEmpty().lowercase().contains("mac")
    val data: File = (if (mac) File(home, "Library/Application Support/FoldMail") else File(home, ".foldmail")).apply { mkdirs() }
    val cache: File = (if (mac) File(home, "Library/Caches/FoldMail") else File(home, ".foldmail/cache")).apply { mkdirs() }
}

/** Key/value store in one JSON file per name. */
class SharedPreferences private constructor(private val file: File) {
    private val map = ConcurrentHashMap<String, Any>()

    init {
        try {
            if (file.exists()) {
                val o = JSONObject(file.readText())
                for (k in o.keys()) {
                    val v = o.getJSONObject(k)
                    when (v.getString("t")) {
                        "s" -> map[k] = v.getString("v")
                        "b" -> map[k] = v.getBoolean("v")
                        "i" -> map[k] = v.getInt("v")
                        "l" -> map[k] = v.getLong("v")
                        "set" -> map[k] = v.getJSONArray("v").let { a -> (0 until a.length()).mapTo(HashSet()) { a.getString(it) } }
                    }
                }
            }
        } catch (_: Exception) {}
    }

    fun getString(key: String, def: String?): String? = map[key] as? String ?: def
    fun getBoolean(key: String, def: Boolean): Boolean = map[key] as? Boolean ?: def
    fun getInt(key: String, def: Int): Int = (map[key] as? Number)?.toInt() ?: def
    fun getLong(key: String, def: Long): Long = (map[key] as? Number)?.toLong() ?: def
    @Suppress("UNCHECKED_CAST")
    fun getStringSet(key: String, def: Set<String>?): Set<String>? = (map[key] as? Set<String>) ?: def
    fun contains(key: String) = map.containsKey(key)
    val all: Map<String, Any> get() = map.toMap()

    @Synchronized
    private fun save() {
        try {
            val o = JSONObject()
            for ((k, v) in map) {
                val e = JSONObject()
                when (v) {
                    is String -> e.put("t", "s").put("v", v)
                    is Boolean -> e.put("t", "b").put("v", v)
                    is Int -> e.put("t", "i").put("v", v)
                    is Long -> e.put("t", "l").put("v", v)
                    is Set<*> -> e.put("t", "set").put("v", JSONArray(v.map { it.toString() }))
                    else -> continue
                }
                o.put(k, e)
            }
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(o.toString())
            tmp.renameTo(file)
        } catch (_: Exception) {}
    }

    fun edit() = Editor()

    inner class Editor {
        private val changes = LinkedHashMap<String, Any?>()
        private var clear = false
        fun putString(k: String, v: String?) = apply { changes[k] = v }
        fun putBoolean(k: String, v: Boolean) = apply { changes[k] = v }
        fun putInt(k: String, v: Int) = apply { changes[k] = v }
        fun putLong(k: String, v: Long) = apply { changes[k] = v }
        fun putStringSet(k: String, v: Set<String>?) = apply { changes[k] = v?.toHashSet() }
        fun remove(k: String) = apply { changes[k] = null }
        fun clear() = apply { clear = true }
        fun apply() { commit() }
        fun commit(): Boolean {
            if (clear) map.clear()
            for ((k, v) in changes) if (v == null) map.remove(k) else map[k] = v
            save()
            return true
        }
    }

    companion object {
        private val open = ConcurrentHashMap<String, SharedPreferences>()
        fun of(name: String): SharedPreferences = open.getOrPut(name) { SharedPreferences(File(AppDirs.data, "prefs/$name.json")) }
    }
}

class LruCache<K : Any, V : Any>(private val max: Int) {
    private val m = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?) = size > max
    }
    @Synchronized fun get(k: K): V? = m[k]
    @Synchronized fun put(k: K, v: V): V? = m.put(k, v)
    @Synchronized fun remove(k: K): V? = m.remove(k)
    @Synchronized fun evictAll() = m.clear()
}

/** Subset of android.util.Base64 used by the shared code. */
object Base64 {
    const val NO_WRAP = 2
    const val DEFAULT = 0
    fun encodeToString(b: ByteArray, @Suppress("UNUSED_PARAMETER") flags: Int): String = java.util.Base64.getEncoder().encodeToString(b)
    fun decode(s: String, @Suppress("UNUSED_PARAMETER") flags: Int): ByteArray = java.util.Base64.getMimeDecoder().decode(s)
}

/** Replacement for androidx AndroidViewModel: holds a scope that lives as long as the app. */
open class AndroidViewModel(private val app: Application) {
    val viewModelScope: kotlinx.coroutines.CoroutineScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
    @Suppress("UNCHECKED_CAST")
    fun <T : Application> getApplication(): T = app as T
}
