package com.gnitia.recover

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Msg(
    val id: Long, val pkg: String, val convo: String, val sender: String, val text: String,
    val ts: Long, val deleted: Boolean, val deletedAt: Long, val image: String?, val group: Boolean, val mine: Boolean,
)

data class Convo(
    val pkg: String, val convo: String, val lastText: String, val lastTs: Long,
    val count: Int, val deletedCount: Int, val group: Boolean,
)

data class Media(
    val id: Long, val pkg: String, val path: String, val orig: String, val name: String,
    val kind: String, val ts: Long, val size: Long, val deleted: Boolean,
)

/** Baza de date locală (rămâne doar pe telefon). */
class Db private constructor(ctx: Context) : SQLiteOpenHelper(ctx, "recover.db", null, 1) {

    init { setWriteAheadLoggingEnabled(true) }

    companion object {
        @Volatile private var inst: Db? = null
        fun get(c: Context): Db = inst ?: synchronized(this) { inst ?: Db(c.applicationContext).also { inst = it } }
        const val UNKNOWN = "⟨mesaj șters înainte ca aplicația să-l poată salva⟩"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE msg(id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT NOT NULL, convo TEXT NOT NULL,
            sender TEXT NOT NULL, text TEXT NOT NULL, ts INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0,
            deleted_at INTEGER NOT NULL DEFAULT 0, image TEXT, grp INTEGER NOT NULL DEFAULT 0,
            mine INTEGER NOT NULL DEFAULT 0, saved_at INTEGER NOT NULL)""")
        db.execSQL("CREATE UNIQUE INDEX msg_u ON msg(pkg, convo, sender, ts, text)")
        db.execSQL("CREATE INDEX msg_c ON msg(pkg, convo, ts)")
        db.execSQL("CREATE INDEX msg_d ON msg(deleted, deleted_at)")
        db.execSQL("""CREATE TABLE media(id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT NOT NULL, path TEXT NOT NULL,
            orig TEXT NOT NULL UNIQUE, name TEXT NOT NULL, kind TEXT NOT NULL, ts INTEGER NOT NULL,
            size INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("CREATE INDEX media_t ON media(ts)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    // ---------------- Mesaje ----------------

    private fun Cursor.msg() = Msg(
        getLong(0), getString(1), getString(2), getString(3), getString(4), getLong(5),
        getInt(6) == 1, getLong(7), getString(8), getInt(9) == 1, getInt(10) == 1,
    )

    private val cols = "id, pkg, convo, sender, text, ts, deleted, deleted_at, image, grp, mine"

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

    fun conversations(query: String = ""): List<Convo> {
        val q = "%${query.trim()}%"
        val where = if (query.isBlank()) "" else "WHERE convo LIKE ? OR sender LIKE ? OR text LIKE ?"
        val args = if (query.isBlank()) emptyArray() else arrayOf(q, q, q)
        return readableDatabase.rawQuery(
            """SELECT pkg, convo, MAX(ts) AS last, COUNT(*), SUM(deleted), MAX(grp),
               (SELECT text FROM msg m2 WHERE m2.pkg=msg.pkg AND m2.convo=msg.convo ORDER BY ts DESC, id DESC LIMIT 1)
               FROM msg $where GROUP BY pkg, convo ORDER BY last DESC LIMIT 400""", args
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(Convo(c.getString(0), c.getString(1), c.getString(6) ?: "", c.getLong(2),
                    c.getInt(3), c.getInt(4), c.getInt(5) == 1))
            }
        }
    }

    fun deleteConvo(pkg: String, convo: String) {
        writableDatabase.delete("msg", "pkg=? AND convo=?", arrayOf(pkg, convo))
    }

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
        writableDatabase.delete("msg", "ts<?", arrayOf(before.toString()))
        writableDatabase.delete("media", "ts<?", arrayOf(before.toString()))
        return files
    }

    fun clearAll() {
        writableDatabase.delete("msg", null, null)
        writableDatabase.delete("media", null, null)
    }
}
