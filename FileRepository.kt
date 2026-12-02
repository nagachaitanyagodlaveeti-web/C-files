package com.cfiles.app

import android.content.Context
import java.io.File

/**
 * Create / list / read / edit / delete text files inside the app's private folder.
 * Every name is validated so a file name can never escape that folder (path traversal).
 */
class FileRepository(context: Context) {

    private val root: File = File(context.filesDir, "cfiles").apply { mkdirs() }

    private fun safeFile(name: String): File {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "File name is required" }
        require(clean.length <= 100) { "File name too long" }
        require(!clean.contains("/") && !clean.contains("\\") && !clean.contains("..")) {
            "File name has invalid characters"
        }
        val f = File(root, clean)
        require(f.canonicalPath.startsWith(root.canonicalPath + File.separator)) { "Invalid path" }
        return f
    }

    fun list(): List<String> =
        root.listFiles()?.filter { it.isFile }?.map { it.name }?.sortedBy { it.lowercase() } ?: emptyList()

    fun read(name: String): String = safeFile(name).readText()

    fun create(name: String, content: String = "") {
        val f = safeFile(name)
        require(!f.exists()) { "A file with this name already exists" }
        f.writeText(content)
    }

    fun save(name: String, content: String) = safeFile(name).writeText(content)

    fun rename(old: String, new: String) {
        val to = safeFile(new)
        require(!to.exists()) { "A file with this name already exists" }
        require(safeFile(old).renameTo(to)) { "Rename failed" }
    }

    fun delete(name: String) {
        safeFile(name).delete()
    }
}
