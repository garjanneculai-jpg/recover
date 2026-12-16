package com.gnitia.recover

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Msg(
    val id: Long, val pkg: String, val convo: String, val sender: String, val text: String,
    val ts: Long, val deleted: Boolean, val deletedAt: Long, val image: String?, val group: Boolean, val mine: Boolean,
    val edited: Boolean = false,
)

/** O versiune veche a unui mesaj modificat. */
data class Edit(val text: String, val at: Long)

data class Convo(
    val pkg: String, val convo: String, val lastText: String, val lastTs: Long,
    val count: Int, val deletedCount: Int, val group: Boolean,
)

/** O notificare oarecare (istoricul tuturor notificărilor). */
data class Notif(val id: Long, val pkg: String, val title: String, val text: String, val ts: Long)

data class Stats(
    val total: Int, val deleted: Int, val edited: Int, val media: Int, val mediaDeleted: Int, val deletedWeek: Int,
    val perApp: List<Triple<String, Int, Int>>, val topDeleters: List<Triple<String, String, Int>>, val byHour: IntArray,
)

data class Media(
    val id: Long, val pkg: String, val path: String, val orig: String, val name: String,
    val kind: String, val ts: Long, val size: Long, val deleted: Boolean,
)

/** Baza de date locală (rămâne doar pe telefon). */
class Db private constructor(ctx: Context) : SQLiteOpenHelper(ctx, DB_NAME, null, 3) {

    init { setWriteAheadLoggingEnabled(true) }

    companion object {
        @Volatile private var inst: Db? = null
        fun get(c: Context): Db = inst ?: synchronized(this) { inst ?: Db(c.applicationContext).also { inst = it } }
        const val DB_NAME = "recover.db"

        /** Închide baza (înainte de restaurarea unei copii). */
        fun reset() = synchronized(this) { inst?.close(); inst = null }
        const val UNKNOWN = "⟨mesaj șters înainte ca aplicația să-l poată salva⟩"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE msg(id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT NOT NULL, convo TEXT NOT NULL,
            sender TEXT NOT NULL, text TEXT NOT NULL, ts INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0,
            deleted_at INTEGER NOT NULL DEFAULT 0, image TEXT, grp INTEGER NOT NULL DEFAULT 0,
            mine INTEGER NOT NULL DEFAULT 0, saved_at INTEGER NOT NULL, edited INTEGER NOT NULL DEFAULT 0)""")
        createEdits(db)
        db.execSQL("CREATE UNIQUE INDEX msg_u ON msg(pkg, convo, sender, ts, text)")
        db.execSQL("CREATE INDEX msg_c ON msg(pkg, convo, ts)")
        db.execSQL("CREATE INDEX msg_d ON msg(deleted, deleted_at)")
        db.execSQL("""CREATE TABLE media(id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT NOT NULL, path TEXT NOT NULL,
            orig TEXT NOT NULL UNIQUE, name TEXT NOT NULL, kind TEXT NOT NULL, ts INTEGER NOT NULL,
            size INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("CREATE INDEX media_t ON media(ts)")
        createNotif(db)
    }

    private fun createNotif(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS notif(id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT NOT NULL,
            title TEXT NOT NULL, text TEXT NOT NULL, ts INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS notif_t ON notif(ts)")
    }

    private fun createEdits(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS edits(id INTEGER PRIMARY KEY AUTOINCREMENT, msg_id INTEGER NOT NULL, text TEXT NOT NULL, ts INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS edits_m ON edits(msg_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE msg ADD COLUMN edited INTEGER NOT NULL DEFAULT 0")
            createEdits(db)
        }
        if (oldVersion < 3) createNotif(db)
    }

    // ---------------- Mesaje ----------------

    private fun Cursor.msg() = Msg(
        getLong(0), getString(1), getString(2), getString(3), getString(4), getLong(5),
        getInt(6) == 1, getLong(7), getString(8), getInt(9) == 1, getInt(10) == 1, getInt(11) == 1,
    )

    private val cols = "id, pkg, convo, sender, text, ts, deleted, deleted_at, image, grp, mine, edited"

    private fun list(sql: String, vararg args: String): List<Msg> =
        readableDatabase.rawQuery(sql, args).use { c -> buildList { while (c.moveToNext()) add(c.msg()) } }

    /** Întoarce id-ul nou sau -1 dacă mesajul exista deja. */
    fun insert(pkg: String, convo: String, sender: String, text: String, ts: Long, group: Boolean,
               mine: Boolean, image: String? = null, deleted: Boolean = false): Long {
        val v = ContentValues().apply {
            put("pkg", pkg); put("convo", convo); put("sender", sender); put("text", text); put("ts", ts)
            put("grp", if (group) 1 else 0); put("mine", if (mine) 1 else 0); put("image", image)
            put("saved_at", System.currentTimeMillis())
            if (deleted) { put("deleted", 1); put("deleted_at", System.currentTimeMillis()) }
        }
        return writableDatabase.insertWithOnConflict("msg", null, v, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun exists(pkg: String, convo: String, sender: String, text: String, since: Long): Boolean =
        readableDatabase.rawQuery(
            "SELECT 1 FROM msg WHERE pkg=? AND convo=? AND sender=? AND text=? AND ts>=? LIMIT 1",
            arrayOf(pkg, convo, sender, text, since.toString())
        ).use { it.moveToFirst() }

    fun setImage(id: Long, path: String) {
        writableDatabase.update("msg", ContentValues().apply { put("image", path) }, "id=?", arrayOf(id.toString()))
    }

    fun byTs(pkg: String, convo: String, ts: Long) =
        list("SELECT $cols FROM msg WHERE pkg=? AND convo=? AND ts=?", pkg, convo, ts.toString())

    fun lastFrom(pkg: String, convo: String, sender: String, since: Long) =
        list("SELECT $cols FROM msg WHERE pkg=? AND convo=? AND sender=? AND ts>=? AND deleted=0 ORDER BY ts DESC LIMIT 1",
            pkg, convo, sender, since.toString()).firstOrNull()

    fun markDeleted(id: Long) {
        writableDatabase.update("msg", ContentValues().apply {
            put("deleted", 1); put("deleted_at", System.currentTimeMillis())
        }, "id=? AND deleted=0", arrayOf(id.toString()))
    }

    fun messages(pkg: String, convo: String, limit: Int = 600) =
        list("SELECT * FROM (SELECT $cols FROM msg WHERE pkg=? AND convo=? ORDER BY ts DESC, id DESC LIMIT $limit) ORDER BY ts, id",
            pkg, convo)

    fun deleted(limit: Int = 300) =
        list("SELECT $cols FROM msg WHERE deleted=1 ORDER BY deleted_at DESC LIMIT $limit")

    /** Conversațiile, cu filtre: text, aplicație, perioadă (de la `since`), doar cele cu mesaje șterse. */
    fun conversations(query: String = "", pkg: String? = null, since: Long = 0, onlyDeleted: Boolean = false): List<Convo> {
        val conds = ArrayList<String>(); val args = ArrayList<String>()
        if (query.isNotBlank()) { val q = "%${query.trim()}%"; conds.add("(convo LIKE ? OR sender LIKE ? OR text LIKE ?)"); args += listOf(q, q, q) }
        if (pkg != null) { conds.add("pkg=?"); args.add(pkg) }
        if (since > 0) { conds.add("ts>=?"); args.add(since.toString()) }
        val where = if (conds.isEmpty()) "" else "WHERE " + conds.joinToString(" AND ")
        val having = if (onlyDeleted) "HAVING SUM(deleted)>0" else ""
        return readableDatabase.rawQuery(
            """SELECT pkg, convo, MAX(ts) AS last, COUNT(*), SUM(deleted), MAX(grp),
               (SELECT text FROM msg m2 WHERE m2.pkg=msg.pkg AND m2.convo=msg.convo ORDER BY ts DESC, id DESC LIMIT 1)
               FROM msg $where GROUP BY pkg, convo $having ORDER BY last DESC LIMIT 400""", args.toTypedArray()
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(Convo(c.getString(0), c.getString(1), c.getString(6) ?: "", c.getLong(2),
                    c.getInt(3), c.getInt(4), c.getInt(5) == 1))
            }
        }
    }

    /** Aplicațiile care au conversații salvate. */
    fun convoApps(): List<String> =
        readableDatabase.rawQuery("SELECT DISTINCT pkg FROM msg", null).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    fun deleteConvo(pkg: String, convo: String) {
        writableDatabase.delete("edits", "msg_id IN (SELECT id FROM msg WHERE pkg=? AND convo=?)", arrayOf(pkg, convo))
        writableDatabase.delete("msg", "pkg=? AND convo=?", arrayOf(pkg, convo))
    }

    /** Mesajul `id` a fost modificat: păstrăm vechiul text în istoric. */
    fun edit(id: Long, oldText: String, newText: String) {
        val w = writableDatabase
        w.beginTransaction()
        try {
            w.insert("edits", null, ContentValues().apply {
                put("msg_id", id); put("text", oldText); put("ts", System.currentTimeMillis())
            })
            w.updateWithOnConflict("msg", ContentValues().apply { put("text", newText); put("edited", 1) },
                "id=?", arrayOf(id.toString()), SQLiteDatabase.CONFLICT_IGNORE)
            w.setTransactionSuccessful()
        } finally { w.endTransaction() }
    }

    fun edits(id: Long): List<Edit> =
        readableDatabase.rawQuery("SELECT text, ts FROM edits WHERE msg_id=? ORDER BY ts", arrayOf(id.toString()))
            .use { c -> buildList { while (c.moveToNext()) add(Edit(c.getString(0), c.getLong(1))) } }

    fun lastEdit(id: Long): Long =
        readableDatabase.rawQuery("SELECT MAX(ts) FROM edits WHERE msg_id=?", arrayOf(id.toString()))
            .use { if (it.moveToFirst()) it.getLong(0) else 0 }

    fun edited(limit: Int = 300) =
        list("SELECT $cols FROM msg WHERE edited=1 ORDER BY (SELECT MAX(ts) FROM edits WHERE msg_id=msg.id) DESC LIMIT $limit")

    fun deleteMsg(id: Long) { writableDatabase.delete("msg", "id=?", arrayOf(id.toString())) }

    fun count(where: String = "1"): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM msg WHERE $where", null).use { it.moveToFirst(); it.getInt(0) }

    // ---------------- Fișiere ----------------

    private fun Cursor.media() = Media(getLong(0), getString(1), getString(2), getString(3), getString(4),
        getString(5), getLong(6), getLong(7), getInt(8) == 1)

    private val mcols = "id, pkg, path, orig, name, kind, ts, size, deleted"

    /** Mărimea copiei existente pentru un fișier original, sau -1. */
    fun mediaSize(orig: String): Long =
        readableDatabase.rawQuery("SELECT size FROM media WHERE orig=?", arrayOf(orig))
            .use { if (it.moveToFirst()) it.getLong(0) else -1 }

    fun putMedia(pkg: String, path: String, orig: String, name: String, kind: String, ts: Long, size: Long) {
        val v = ContentValues().apply {
            put("pkg", pkg); put("path", path); put("orig", orig); put("name", name); put("kind", kind)
            put("ts", ts); put("size", size); put("deleted", 0)
        }
        writableDatabase.insertWithOnConflict("media", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun media(kind: String? = null, limit: Int = 240): List<Media> {
        val (w, a) = when (kind) {
            null -> "1" to emptyArray<String>()
            "deleted" -> "deleted=1" to emptyArray()
            else -> "kind=?" to arrayOf(kind)
        }
        return readableDatabase.rawQuery("SELECT $mcols FROM media WHERE $w ORDER BY ts DESC LIMIT $limit", a)
            .use { c -> buildList { while (c.moveToNext()) add(c.media()) } }
    }

    fun mediaSince(since: Long) =
        readableDatabase.rawQuery("SELECT $mcols FROM media WHERE ts>=? AND deleted=0 AND kind!='status'", arrayOf(since.toString()))
            .use { c -> buildList { while (c.moveToNext()) add(c.media()) } }

    fun markMediaDeleted(id: Long) {
        writableDatabase.update("media", ContentValues().apply { put("deleted", 1) }, "id=?", arrayOf(id.toString()))
    }

    /** Fișierul salvat cel mai apropiat în timp (±3 min) de un mesaj „🎤” sau „📷”. */
    fun near(pkg: String, ts: Long, kind: String): Media? =
        readableDatabase.rawQuery(
            "SELECT $mcols FROM media WHERE pkg=? AND kind=? AND ts BETWEEN ? AND ? ORDER BY ABS(ts-?) LIMIT 1",
            arrayOf(pkg, kind, (ts - 180_000).toString(), (ts + 180_000).toString(), ts.toString())
        ).use { if (it.moveToFirst()) it.media() else null }

    // ---------------- Statistici ----------------

    private fun int(sql: String) = readableDatabase.rawQuery(sql, null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun stats(): Stats {
        val r = readableDatabase
        val perApp = r.rawQuery("SELECT pkg, COUNT(*), SUM(deleted) FROM msg GROUP BY pkg ORDER BY 2 DESC LIMIT 12", null)
            .use { c -> buildList { while (c.moveToNext()) add(Triple(c.getString(0), c.getInt(1), c.getInt(2))) } }
        val top = r.rawQuery("""SELECT pkg, sender, COUNT(*) FROM msg WHERE deleted=1 AND mine=0 AND text!=?
            GROUP BY pkg, sender ORDER BY 3 DESC LIMIT 10""", arrayOf(UNKNOWN))
            .use { c -> buildList { while (c.moveToNext()) add(Triple(c.getString(0), c.getString(1), c.getInt(2))) } }
        val hours = IntArray(24)
        r.rawQuery("SELECT CAST(strftime('%H', deleted_at/1000, 'unixepoch', 'localtime') AS INTEGER), COUNT(*) FROM msg WHERE deleted=1 GROUP BY 1", null)
            .use { c -> while (c.moveToNext()) { val h = c.getInt(0); if (h in 0..23) hours[h] = c.getInt(1) } }
        val week = System.currentTimeMillis() - 7 * 86_400_000L
        return Stats(int("SELECT COUNT(*) FROM msg"), int("SELECT COUNT(*) FROM msg WHERE deleted=1"),
            int("SELECT COUNT(*) FROM msg WHERE edited=1"), int("SELECT COUNT(*) FROM media"),
            int("SELECT COUNT(*) FROM media WHERE deleted=1"), int("SELECT COUNT(*) FROM msg WHERE deleted=1 AND deleted_at>=$week"),
            perApp, top, hours)
    }

    // ---------------- Toate notificările ----------------

    fun putNotif(pkg: String, title: String, text: String, ts: Long) {
        val dup = readableDatabase.rawQuery("SELECT 1 FROM notif WHERE pkg=? AND title=? AND text=? AND ts>=? LIMIT 1",
            arrayOf(pkg, title, text, (ts - 120_000).toString())).use { it.moveToFirst() }
        if (dup) return
        writableDatabase.insert("notif", null, ContentValues().apply {
            put("pkg", pkg); put("title", title); put("text", text); put("ts", ts)
        })
    }

    fun notifs(query: String = "", limit: Int = 500): List<Notif> {
        val q = "%${query.trim()}%"
        val (w, a) = if (query.isBlank()) "1" to emptyArray<String>() else "(title LIKE ? OR text LIKE ?)" to arrayOf(q, q)
        return readableDatabase.rawQuery("SELECT id, pkg, title, text, ts FROM notif WHERE $w ORDER BY ts DESC LIMIT $limit", a)
            .use { c -> buildList { while (c.moveToNext()) add(Notif(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4))) } }
    }

    fun clearNotifs() { writableDatabase.delete("notif", null, null) }

    /** Scrie tot din jurnalul WAL în fișierul principal (înainte de copie). */
    fun checkpoint() { writableDatabase.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { it.moveToFirst() } }

    /** După restaurare: căile salvate trebuie să înceapă cu dosarul actual al aplicației. */
    fun fixPaths(filesDir: String) {
        val w = writableDatabase
        for ((t, col) in listOf("msg" to "image", "media" to "path")) {
            val rows = ArrayList<Pair<Long, String>>()
            w.rawQuery("SELECT id, $col FROM $t WHERE $col IS NOT NULL", null).use {
                while (it.moveToNext()) rows.add(it.getLong(0) to it.getString(1))
            }
            for ((id, path) in rows) {
                val i = path.indexOf("/media/")
                if (i < 0) continue
                val fixed = filesDir + path.substring(i)
                if (fixed != path) w.update(t, ContentValues().apply { put(col, fixed) }, "id=?", arrayOf(id.toString()))
            }
        }
    }

    fun removeMedia(id: Long) { writableDatabase.delete("media", "id=?", arrayOf(id.toString())) }

    fun mediaCount(where: String = "1"): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM media WHERE $where", null).use { it.moveToFirst(); it.getInt(0) }

    /** Tot ce e mai vechi de `before`: șterge din bază și întoarce fișierele de șters. */
    fun purge(before: Long): List<String> {
        val files = ArrayList<String>()
        readableDatabase.rawQuery("SELECT image FROM msg WHERE ts<? AND image IS NOT NULL", arrayOf(before.toString()))
            .use { while (it.moveToNext()) files.add(it.getString(0)) }
        readableDatabase.rawQuery("SELECT path FROM media WHERE ts<?", arrayOf(before.toString()))
            .use { while (it.moveToNext()) files.add(it.getString(0)) }
        writableDatabase.delete("edits", "msg_id IN (SELECT id FROM msg WHERE ts<?)", arrayOf(before.toString()))
        writableDatabase.delete("msg", "ts<?", arrayOf(before.toString()))
        writableDatabase.delete("media", "ts<?", arrayOf(before.toString()))
        writableDatabase.delete("notif", "ts<?", arrayOf(before.toString()))
        return files
    }

    fun clearAll() {
        writableDatabase.delete("edits", null, null)
        writableDatabase.delete("msg", null, null)
        writableDatabase.delete("media", null, null)
        writableDatabase.delete("notif", null, null)
    }
}
