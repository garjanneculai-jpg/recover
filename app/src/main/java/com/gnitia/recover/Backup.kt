package com.gnitia.recover

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Copie de siguranță: baza de date + fișierele salvate, într-un singur .zip. */
object Backup {

    private fun dbFile(ctx: Context) = ctx.getDatabasePath(Db.DB_NAME)
    private fun mediaDir(ctx: Context) = File(ctx.filesDir, "media")

    /** Întoarce numărul de fișiere puse în arhivă. */
    fun export(ctx: Context, to: Uri): Int {
        Db.get(ctx).checkpoint()
        var n = 0
        val out = ctx.contentResolver.openOutputStream(to) ?: error("Nu pot scrie fișierul.")
        ZipOutputStream(out.buffered()).use { z ->
            z.putNextEntry(ZipEntry(Db.DB_NAME))
            dbFile(ctx).inputStream().use { it.copyTo(z) }
            z.closeEntry(); n++
            val base = ctx.filesDir
            mediaDir(ctx).walkTopDown().filter { it.isFile }.forEach { f ->
                z.putNextEntry(ZipEntry(f.relativeTo(base).invariantSeparatorsPath))
                f.inputStream().use { it.copyTo(z) }
                z.closeEntry(); n++
            }
        }
        return n
    }

    /** Înlocuiește tot ce e salvat acum cu conținutul copiei. */
    fun restore(ctx: Context, from: Uri): Int {
        val tmp = File(ctx.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        var n = 0
        var hasDb = false
        val input = ctx.contentResolver.openInputStream(from) ?: error("Nu pot citi fișierul.")
        ZipInputStream(input.buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val name = e.name
                // Doar ce am pus noi: baza și dosarul media/, fără „..”.
                val ok = !e.isDirectory && !name.contains("..") && !name.startsWith("/") &&
                    (name == Db.DB_NAME || name.startsWith("media/"))
                if (ok) {
                    val f = File(tmp, name)
                    if (!f.canonicalPath.startsWith(tmp.canonicalPath + File.separator)) continue
                    f.parentFile?.mkdirs()
                    f.outputStream().use { z.copyTo(it) }
                    if (name == Db.DB_NAME) hasDb = true
                    n++
                }
                z.closeEntry()
            }
        }
        if (!hasDb) { tmp.deleteRecursively(); error("Acesta nu este o copie Gnitia Recover.") }

        MediaWatch.stop()
        Db.reset()
        val db = dbFile(ctx)
        listOf(db, File(db.path + "-wal"), File(db.path + "-shm"), File(db.path + "-journal")).forEach { it.delete() }
        File(tmp, Db.DB_NAME).copyTo(db, overwrite = true)

        // Căile fișierelor din bază sunt absolute: le punem exact unde erau.
        val media = mediaDir(ctx)
        media.deleteRecursively()
        File(tmp, "media").takeIf { it.isDirectory }?.copyRecursively(media, overwrite = true)
        tmp.deleteRecursively()

        // Dacă aplicația a fost reinstalată, dosarul ei poate avea altă cale: corectăm.
        Db.get(ctx).fixPaths(ctx.filesDir.path)
        MediaWatch.startAsync(ctx)
        return n
    }
}
