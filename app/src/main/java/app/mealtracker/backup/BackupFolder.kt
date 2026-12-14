package app.mealtracker.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * A folder the backup is written to or read from. On the phone this is a folder chosen with
 * Android's folder picker ([DocFolder]); in tests it is an ordinary directory ([FileFolder]).
 */
interface BackupFolder {
    val name: String
    /** Names of the files and folders inside. */
    fun list(): List<String>
    fun folder(name: String): BackupFolder?
    fun createFolder(name: String): BackupFolder
    fun read(name: String): InputStream?
    fun write(name: String, mime: String, block: (OutputStream) -> Unit)

    fun readText(name: String): String? = read(name)?.use { it.readBytes().decodeToString() }
    fun writeText(name: String, text: String) =
        write(name, "application/json") { it.write(text.encodeToByteArray()) }
}

class FileFolder(private val dir: File) : BackupFolder {
    override val name: String get() = dir.name
    override fun list(): List<String> = dir.list()?.toList().orEmpty()
    override fun folder(name: String) = File(dir, name).takeIf { it.isDirectory }?.let(::FileFolder)
    override fun createFolder(name: String): BackupFolder {
        val d = File(dir, name)
        if (!d.mkdirs() && !d.isDirectory) throw IOException("Couldn't create $name")
        return FileFolder(d)
    }
    override fun read(name: String): InputStream? = File(dir, name).takeIf { it.isFile }?.inputStream()
    override fun write(name: String, mime: String, block: (OutputStream) -> Unit) {
        File(dir, name).outputStream().use(block)
    }
}

/** A folder from the Storage Access Framework (ACTION_OPEN_DOCUMENT_TREE). */
class DocFolder(private val context: Context, private val doc: DocumentFile) : BackupFolder {
    // Listing a document folder is slow, so do it once.
    private val children: Map<String, DocumentFile> by lazy {
        doc.listFiles().mapNotNull { f -> f.name?.let { it to f } }.toMap()
    }

    override val name: String get() = doc.name ?: "folder"
    override fun list(): List<String> = children.keys.toList()
    override fun folder(name: String) = children[name]?.takeIf { it.isDirectory }?.let { DocFolder(context, it) }

    override fun createFolder(name: String): BackupFolder {
        val d = doc.createDirectory(name) ?: throw IOException("Couldn't create the folder $name")
        return DocFolder(context, d)
    }

    override fun read(name: String): InputStream? =
        children[name]?.takeIf { it.isFile }?.let { context.contentResolver.openInputStream(it.uri) }

    override fun write(name: String, mime: String, block: (OutputStream) -> Unit) {
        val f = doc.createFile(mime, name) ?: throw IOException("Couldn't create $name")
        val out = context.contentResolver.openOutputStream(f.uri) ?: throw IOException("Couldn't write $name")
        out.use(block)
    }

    companion object {
        fun fromTree(context: Context, uri: Uri): DocFolder {
            val d = DocumentFile.fromTreeUri(context, uri) ?: throw IOException("That folder can't be opened")
            return DocFolder(context, d)
        }
    }
}
