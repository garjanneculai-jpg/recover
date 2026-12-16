package com.gnitia.recover

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Base64
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Copie de siguranță: baza de date + fișierele salvate, într-un singur .zip.
 * Opțional criptată cu o parolă: AES-256-CTR + HMAC-SHA256, cheie derivată cu PBKDF2 (fișier .grb).
 */
object Backup {

    private fun dbFile(ctx: Context) = ctx.getDatabasePath(Db.DB_NAME)
    private fun mediaDir(ctx: Context) = File(ctx.filesDir, "media")

    private val MAGIC = byteArrayOf('G'.code.toByte(), 'N'.code.toByte(), 'R'.code.toByte(), 'B'.code.toByte(), 1)
    private const val ITER = 150_000
    private const val HEAD = 5 + 16 + 16
    const val PREFIX = "GnitiaRecover-"

    class WrongPassword : Exception()

    // ---------------- Parola ----------------

    private fun derive(password: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, ITER, 512)).encoded

    /** Păstrăm doar cheia derivată (nu parola), ca să putem face copii automate criptate. */
    fun setPassword(ctx: Context, password: String?) {
        val p = Prefs(ctx)
        if (password.isNullOrEmpty()) { p.bkSalt = ""; p.bkKey = ""; return }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        p.bkSalt = Base64.encodeToString(salt, Base64.NO_WRAP)
        p.bkKey = Base64.encodeToString(derive(password, salt), Base64.NO_WRAP)
    }

    fun encrypted(ctx: Context) = Prefs(ctx).bkKey.isNotEmpty()

    fun fileName(ctx: Context): String {
        val d = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date())
        return PREFIX + d + if (encrypted(ctx)) ".grb" else ".zip"
    }

    /** Criptează tot ce trece prin el; la închidere adaugă semnătura HMAC. */
    private class EncOut(out: OutputStream, private val c: Cipher, private val mac: Mac) : FilterOutputStream(out) {
        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
        override fun write(b: ByteArray, off: Int, len: Int) {
            val e = c.update(b, off, len) ?: return
            mac.update(e); out.write(e)
        }
        override fun close() {
            val e = c.doFinal()
            if (e != null && e.isNotEmpty()) { mac.update(e); out.write(e) }
            out.write(mac.doFinal())
            out.close()
        }
    }

    private fun wrap(ctx: Context, raw: OutputStream): OutputStream {
        val p = Prefs(ctx)
        if (p.bkKey.isEmpty()) return raw
        val key = Base64.decode(p.bkKey, Base64.NO_WRAP)
        val salt = Base64.decode(p.bkSalt, Base64.NO_WRAP)
        val iv = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/CTR/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, 0, 32, "AES"), IvParameterSpec(iv))
        }
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, 32, 32, "HmacSHA256")) }
        val head = MAGIC + salt + iv
        raw.write(head); mac.update(head)
        return EncOut(raw, c, mac)
    }

    // ---------------- Copie ----------------

    /** Întoarce numărul de fișiere puse în arhivă. */
    fun export(ctx: Context, to: Uri): Int {
        val out = ctx.contentResolver.openOutputStream(to) ?: error(ctx.getString(R.string.err_write))
        return write(ctx, out)
    }

    private fun write(ctx: Context, out: OutputStream): Int {
        Db.get(ctx).checkpoint()
        var n = 0
        ZipOutputStream(wrap(ctx, out.buffered())).use { z ->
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

    /** Copia automată în dosarul ales; păstrăm ultimele 3. */
    fun auto(ctx: Context, force: Boolean = false): Boolean {
        val p = Prefs(ctx)
        if (p.backupTree.isEmpty() || (p.backupEvery <= 0 && !force) || p.termsVersion < Legal.VERSION) return false
        val now = System.currentTimeMillis()
        if (!force && now - p.lastBackup < p.backupEvery * 86_400_000L - 30 * 60_000L) return false
        val tree = Uri.parse(p.backupTree)
        val cr = ctx.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val name = fileName(ctx)
        val doc = DocumentsContract.createDocument(cr, parent, "application/octet-stream", name) ?: return false
        try {
            write(ctx, cr.openOutputStream(doc) ?: return false)
        } catch (e: Throwable) {
            try { DocumentsContract.deleteDocument(cr, doc) } catch (_: Exception) {}
            throw e
        }
        p.lastBackup = now
        // Păstrăm doar ultimele 3 copii făcute de aplicație.
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val old = ArrayList<Pair<String, String>>()
        cr.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val n = c.getString(1) ?: continue
                if (n.startsWith(PREFIX) && (n.endsWith(".zip") || n.endsWith(".grb"))) old.add(c.getString(0) to n)
            }
        }
        old.sortedByDescending { it.second }.drop(3).forEach {
            try { DocumentsContract.deleteDocument(cr, DocumentsContract.buildDocumentUriUsingTree(tree, it.first)) } catch (_: Exception) {}
        }
        return true
    }

    // ---------------- Restaurare ----------------

    /** Copiază fișierul ales în aplicație; întoarce fișierul și dacă e criptat. */
    fun fetch(ctx: Context, from: Uri): Pair<File, Boolean> {
        val f = File(ctx.cacheDir, "restore.bin")
        (ctx.contentResolver.openInputStream(from) ?: error(ctx.getString(R.string.err_read))).use { i ->
            f.outputStream().use { i.copyTo(it) }
        }
        val head = ByteArray(5)
        val enc = f.length() > HEAD + 32 && f.inputStream().use { it.read(head) == 5 } && head.contentEquals(MAGIC)
        return f to enc
    }

    /** Verifică semnătura și decriptează în arhiva .zip. Parolă greșită → WrongPassword. */
    private fun decrypt(ctx: Context, f: File, password: String): File {
        val raf = RandomAccessFile(f, "r")
        val head = ByteArray(HEAD); raf.readFully(head)
        val salt = head.copyOfRange(5, 21); val iv = head.copyOfRange(21, 37)
        val key = derive(password, salt)
        val bodyLen = f.length() - HEAD - 32
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, 32, 32, "HmacSHA256")) }
        mac.update(head)
        val buf = ByteArray(64 * 1024)
        var left = bodyLen
        while (left > 0) { val r = raf.read(buf, 0, minOf(buf.size.toLong(), left).toInt()); if (r < 0) break; mac.update(buf, 0, r); left -= r }
        val tag = ByteArray(32); raf.readFully(tag)
        if (!MessageDigest.isEqual(tag, mac.doFinal())) { raf.close(); throw WrongPassword() }
        val c = Cipher.getInstance("AES/CTR/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(key, 0, 32, "AES"), IvParameterSpec(iv))
        }
        val out = File(ctx.cacheDir, "restore.zip")
        raf.seek(HEAD.toLong()); left = bodyLen
        out.outputStream().buffered().use { o ->
            while (left > 0) {
                val r = raf.read(buf, 0, minOf(buf.size.toLong(), left).toInt()); if (r < 0) break
                c.update(buf, 0, r)?.let { o.write(it) }; left -= r
            }
            c.doFinal()?.let { o.write(it) }
        }
        raf.close()
        return out
    }

    /** Înlocuiește tot ce e salvat acum cu conținutul copiei. */
    fun restore(ctx: Context, file: File, password: String?): Int {
        val zip = if (password != null) decrypt(ctx, file, password) else file
        val tmp = File(ctx.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        var n = 0
        var hasDb = false
        try {
            ZipInputStream(zip.inputStream().buffered()).use { z ->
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
        } finally {
            file.delete(); if (zip != file) zip.delete()
        }
        if (!hasDb) { tmp.deleteRecursively(); error(ctx.getString(R.string.err_not_backup)) }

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
