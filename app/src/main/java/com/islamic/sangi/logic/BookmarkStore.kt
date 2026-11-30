package com.islamic.sangi.logic

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** HTML `ic:bm` entry: `{ k, type: "ayah", s, a }` and dua entries `{ k, type: "dua", id }`, both listed on the Bookmarks page. */
data class Bookmark(val key: String, val type: String, val s: Int = 0, val a: Int = 0, val id: String = "")

/**
 * The HTML `bm` list (newest first). [flow] lists the saved ayahs; [toggleAyah] is HTML bmToggle for an ayah.
 * [flow] lists the ayah and the dua entries together, in the saved order (HTML `bm`); consumers filter by `type`.
 * Dua entries whose id is not in [DuaData] are not listed (HTML bmRows `ok` filter).
 * Ayah entries that are not valid (HTML `okRef`) are not listed, like the HTML does when it loads the list.
 */
object BookmarkStore {
    private const val FILE = "bookmarks"
    private const val KEY = "bm"
    private const val KEY_ORDER = "bmo"

    private var state: MutableStateFlow<List<Bookmark>>? = null

    @Synchronized
    private fun st(c: Context): MutableStateFlow<List<Bookmark>> =
        state ?: MutableStateFlow(read(c.applicationContext)).also { state = it }

    fun flow(c: Context): StateFlow<List<Bookmark>> = st(c)

    private var duaState: MutableStateFlow<Set<String>>? = null

    @Synchronized
    private fun duaSt(c: Context): MutableStateFlow<Set<String>> =
        duaState ?: MutableStateFlow(readDua(c.applicationContext)).also { duaState = it }

    /** The ids of the saved duas (HTML entries `{ k: "d:<id>", type: "dua", id }`), for the Dua reader's bookmark button. */
    fun duaIds(c: Context): StateFlow<Set<String>> = duaSt(c)

    /** HTML key of a dua bookmark. */
    fun duaKey(id: String) = "d:$id"

    /** Both lists are refreshed after every change of the saved list. */
    private fun publish(app: Context, flow: MutableStateFlow<List<Bookmark>>) {
        flow.value = read(app)
        duaSt(app).value = readDua(app)
    }

    /** HTML bmToggle({ k: "d:" + id, type: "dua", id }): remove the entry with this key, else put it first. True if saved now. */
    @Synchronized
    fun toggleDua(c: Context, id: String): Boolean {
        val app = c.applicationContext
        val flow = st(app)
        val key = duaKey(id)
        val old = raw(app)
        val found = (0 until old.length()).firstOrNull { old.optJSONObject(it)?.optString("k") == key }
        val out = JSONArray()
        if (found == null) out.put(JSONObject().put("k", key).put("type", "dua").put("id", id))
        for (i in 0 until old.length()) if (i != found) out.put(old.get(i))
        write(app, out)
        publish(app, flow)
        return found == null
    }

    /** HTML okRef(s, a). */
    fun okRef(s: Int, a: Int) = s in 1..114 && a in 1..QuranIndex.AYAHS[s - 1]

    /** HTML key of an ayah bookmark. */
    fun ayahKey(s: Int, a: Int) = "a:$s:$a"

    /**
     * HTML bmToggle({ k, type: "ayah", s, a }): remove the entry with this key, else put it first.
     * Returns true if the ayah is saved now.
     */
    @Synchronized
    fun toggleAyah(c: Context, s: Int, a: Int): Boolean {
        val app = c.applicationContext
        val flow = st(app)
        val key = ayahKey(s, a)
        val old = raw(app)
        val found = (0 until old.length()).firstOrNull { old.optJSONObject(it)?.optString("k") == key }
        val out = JSONArray()
        if (found == null) out.put(JSONObject().put("k", key).put("type", "ayah").put("s", s).put("a", a))
        for (i in 0 until old.length()) if (i != found) out.put(old.get(i))
        write(app, out)
        publish(app, flow)
        return found == null
    }

    /** One entry taken out by [removeKeys]: its place in the saved list (dua entries included) and its JSON, for Undo. */
    class Removed(internal val index: Int, internal val json: JSONObject)

    /**
     * HTML bmRemove(keys): take the entries with these keys out of the list. Returns what was removed, in list order,
     * so [restore] can put each back where it was (HTML `bm.splice(g.i, 0, g.b)`).
     */
    @Synchronized
    fun removeKeys(c: Context, keys: Collection<String>): List<Removed> {
        val app = c.applicationContext
        val flow = st(app)
        val old = raw(app)
        val gone = ArrayList<Removed>()
        val out = JSONArray()
        for (i in 0 until old.length()) {
            val o = old.optJSONObject(i)
            if (o != null && o.optString("k") in keys) gone.add(Removed(i, o)) else out.put(old.get(i))
        }
        if (gone.isEmpty()) return gone
        write(app, out)
        publish(app, flow)
        return gone
    }

    /** Undo of [removeKeys]: every entry goes back to its old place, one after the other, like the HTML splice loop. */
    @Synchronized
    fun restore(c: Context, gone: List<Removed>) {
        val app = c.applicationContext
        val flow = st(app)
        val items = ArrayList<Any>()
        val old = raw(app)
        for (i in 0 until old.length()) items.add(old.get(i))
        for (g in gone) items.add(g.index.coerceAtMost(items.size), g.json)
        val out = JSONArray()
        items.forEach { out.put(it) }
        write(app, out)
        publish(app, flow)
    }

    private fun write(c: Context, a: JSONArray) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).apply()
    }

    /** HTML `ic:bmo`: "new" (newest first) or "old". */
    fun order(c: Context): String =
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_ORDER, "new") ?: "new"

    fun setOrder(c: Context, v: String) {
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_ORDER, v).apply()
    }

    private fun raw(c: Context): JSONArray {
        val text = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return JSONArray()
        return try {
            JSONArray(text)
        } catch (e: Exception) {
            JSONArray()
        }
    }

    private fun readDua(c: Context): Set<String> {
        val a = raw(c)
        val ids = LinkedHashSet<String>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            if (o.optString("type") == "dua" && o.optString("id").isNotEmpty() && DuaData.byId(o.optString("id")) != null) ids.add(o.optString("id"))
        }
        return ids
    }

    private fun read(c: Context): List<Bookmark> {
        val a = raw(c)
        return (0 until a.length()).mapNotNull {
            val o = a.optJSONObject(it) ?: return@mapNotNull null
            val type = o.optString("type")
            if (type == "ayah") {
                val s = o.optInt("s", 0)
                val ay = o.optInt("a", 0)
                if (okRef(s, ay)) Bookmark(o.optString("k"), type, s, ay) else null
            } else if (type == "dua") {
                val id = o.optString("id")
                if (DuaData.byId(id) != null) Bookmark(o.optString("k"), type, id = id) else null
            } else null
        }
    }
}
