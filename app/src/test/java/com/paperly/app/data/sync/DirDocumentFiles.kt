package com.paperly.app.data.sync

import android.net.Uri
import com.paperly.app.core.file.DocumentFileStore
import com.paperly.app.core.file.StoredFile
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/** Book files kept as plain `<documentId>` files in a folder (tests only). */
internal class DirDocumentFiles(private val dir: File) : DocumentFileStore {
    override suspend fun store(source: Uri, documentId: String): StoredFile = throw UnsupportedOperationException()

    override suspend fun storeFrom(input: InputStream, documentId: String): StoredFile {
        val target = File(dir, documentId)
        check(!target.exists()) { "exists" }
        val bytes = input.readBytes()
        target.writeBytes(bytes)
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        return StoredFile(target.path, bytes.size.toLong(), sha)
    }

    override fun resolve(documentId: String): File? = File(dir, documentId).takeIf { it.isFile }

    override suspend fun delete(documentId: String): Boolean = File(dir, documentId).delete()
}
