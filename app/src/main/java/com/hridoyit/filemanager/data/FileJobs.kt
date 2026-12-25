package com.hridoyit.filemanager.data

import android.content.Context
import android.media.MediaScannerConnection
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.tools.Apps
import com.hridoyit.filemanager.tools.ToolException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class Clipboard(val files: List<File>, val isMove: Boolean)

data class Progress(
    @StringRes val title: Int,
    val done: Long,
    val total: Long,
    /** The numbers are a share of the work, not bytes. */
    val isShare: Boolean = false,
) {
    val fraction: Float get() = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f
}

/** Runs file work that must go on when the screen changes. There is one for the whole app. */
class FileJobs private constructor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val storage = StorageRepo(context)
    private val cancelled = AtomicBoolean(false)

    var progress by mutableStateOf<Progress?>(null)
        private set

    /** Goes up after every change, so that open lists read the folder again. */
    var changes by mutableIntStateOf(0)
        private set

    var clipboard by mutableStateOf<Clipboard?>(null)

    fun noteChange() {
        changes++
    }

    fun cancel() = cancelled.set(true)

    fun paste(folder: File) {
        val board = clipboard ?: return
        val title = if (board.isMove) R.string.moving else R.string.copying
        run(title, { board.files.sumOf(FileOps::totalSize) }) { control, touched ->
            var done = 0
            board.files.forEach { file ->
                if (board.isMove) touched += filesIn(file)
                val target = if (board.isMove) FileOps.move(file, folder, control) else FileOps.copy(file, folder, control)
                touched += filesIn(target)
                if (board.isMove) moveStars(file, target)
                done++
                // After a stop or an error, only the files still to do stay ready.
                clipboard = board.copy(files = board.files.drop(done)).takeIf { it.files.isNotEmpty() }
            }
            text(if (board.isMove) R.string.moved else R.string.copied, done)
        }
    }

    fun recycle(files: List<File>, after: () -> Unit = {}) = run(R.string.deleting, { 0 }, after) { control, touched ->
        val roots = storage.roots()
        files.forEach { file ->
            control.check()
            val before = filesIn(file)
            val root = roots.firstOrNull { FileOps.isInside(file, it) } ?: throw FailedException(file.name)
            RecycleBin(root).put(file)
            touched += before
        }
        text(R.string.deleted, files.size)
    }

    fun restore(items: List<DeletedItem>, after: () -> Unit = {}) = run(R.string.restoring, { 0 }, after) { control, touched ->
        items.forEach { item ->
            control.check()
            touched += filesIn(binOf(item).restore(item))
        }
        text(R.string.restored, items.size)
    }

    fun deleteForever(items: List<DeletedItem>, after: () -> Unit = {}) = run(R.string.deleting, { 0 }, after) { control, _ ->
        items.forEach { item ->
            control.check()
            binOf(item).deleteForever(item)
        }
        text(R.string.deleted_forever, items.size)
    }

    fun rename(file: File, name: String, after: () -> Unit = {}) = run(R.string.renaming, { 0 }, after) { _, touched ->
        touched += filesIn(file)
        val target = FileOps.rename(file, name)
        touched += filesIn(target)
        moveStars(file, target)
        null
    }

    fun createFolder(parent: File, name: String) = run(R.string.renaming, { 0 }) { _, _ ->
        FileOps.createFolder(parent, name)
        null
    }

    /** Runs a tool that makes new files. */
    fun make(onMade: (List<File>) -> Unit, work: suspend (Control, (Float) -> Unit) -> List<File>) {
        var made = emptyList<File>()
        run(R.string.working, { SHARE }, { if (made.isNotEmpty()) onMade(made) }, isShare = true) { control, touched ->
            val files = work(control, steps(control))
            touched += files.flatMap(::filesIn)
            made = files
            null
        }
    }

    /** Runs something slow that only gives an answer. */
    fun <T> compute(onDone: (T) -> Unit, work: suspend (Control, (Float) -> Unit) -> T) {
        var answer: Result<T>? = null
        run(R.string.working, { SHARE }, { answer?.onSuccess(onDone) }, isShare = true, isChange = false) { control, _ ->
            answer = Result.success(work(control, steps(control)))
            null
        }
    }

    fun renameAll(files: List<File>, names: List<String>, onMade: (List<File>) -> Unit) =
        make(onMade) { control, step ->
            files.mapIndexed { index, file ->
                control.check()
                val folder = file.parentFile ?: throw FailedException(file.name)
                val name = names[index]
                val target = when {
                    name == file.name -> file
                    name.equals(file.name, ignoreCase = true) -> FileOps.rename(file, name)
                    else -> FileOps.rename(file, FileOps.freeName(folder, name, file.isDirectory).name)
                }
                moveStars(file, target)
                step((index + 1f) / files.size)
                target
            }.also { tellGallery(files.map { it.path }) }
        }

    /** Deletes leftovers at once, without the recycle bin. */
    fun removeJunk(files: List<File>) = run(R.string.deleting, { 0 }) { control, touched ->
        files.forEach {
            control.check()
            touched += it.path
            it.deleteRecursively()
        }
        text(R.string.deleted_forever, files.size)
    }

    fun install(file: File) = compute({ _: Unit -> }) { control, step -> Apps.installParts(context, file, control, step) }

    private fun steps(control: Control): (Float) -> Unit {
        var at = 0L
        return { share ->
            val now = (share * SHARE).toLong().coerceAtMost(SHARE)
            if (now > at) {
                control.onBytes(now - at)
                at = now
            }
        }
    }

    /** Clears what has been in the recycle bins for 30 days. */
    fun removeOldDeleted() {
        if (!storage.hasAccess()) return
        scope.launch(Dispatchers.IO) { storage.roots().forEach { runCatching { RecycleBin(it).removeOld() } } }
    }

    private fun binOf(item: DeletedItem) =
        RecycleBin(storage.roots().first { FileOps.isInside(item.box, it) })

    private fun run(
        @StringRes title: Int,
        size: () -> Long,
        after: () -> Unit = {},
        isShare: Boolean = false,
        isChange: Boolean = true,
        work: suspend (Control, MutableList<String>) -> String?,
    ) {
        if (progress != null) {
            say(text(R.string.busy))
            return
        }
        cancelled.set(false)
        progress = Progress(title, 0, 0, isShare)
        scope.launch {
            val touched = ArrayList<String>()
            val message = withContext(Dispatchers.IO) {
                try {
                    val total = size()
                    progress = Progress(title, 0, total, isShare)
                    var done = 0L
                    var shown = 0L
                    val control = Control(
                        onBytes = {
                            done += it
                            val now = System.currentTimeMillis()
                            if (now - shown > 100) {
                                shown = now
                                progress = Progress(title, done, total, isShare)
                            }
                        },
                        isCancelled = cancelled::get,
                    )
                    work(control, touched)
                } catch (_: CancelledException) {
                    text(R.string.cancelled)
                } catch (_: InsideItselfException) {
                    text(R.string.inside_itself)
                } catch (error: FailedException) {
                    context().getString(R.string.failed_name, error.name)
                } catch (error: ToolException) {
                    text(error.reason)
                } catch (_: OutOfMemoryError) {
                    text(R.string.too_big)
                } catch (error: Exception) {
                    Log.w("FileJobs", "failed", error)
                    // Usually a full or removed storage.
                    if (error.message?.contains("ENOSPC") == true) text(R.string.no_space) else text(R.string.failed)
                }
            }
            tellGallery(touched)
            progress = null
            if (isChange) changes++
            after()
            message?.let(::say)
        }
    }

    /** Favourites follow a file, or everything inside a folder, to its new place. */
    private fun moveStars(from: File, to: File) {
        val prefs = Prefs(context)
        val old = prefs.favourites
        val new = old.map {
            if (it == from.path || it.startsWith(from.path + "/")) to.path + it.removePrefix(from.path) else it
        }.toSet()
        if (new != old) prefs.favourites = new
    }

    /** Photo and music apps learn about the change from Android's media list, and so do our own lists. */
    private fun tellGallery(paths: List<String>) {
        val all = paths.distinct()
        val left = AtomicInteger(all.size)
        all.chunked(500).forEach {
            MediaScannerConnection.scanFile(context, it.toTypedArray(), null) { _, _ ->
                if (left.decrementAndGet() == 0) scope.launch { changes++ }
            }
        }
    }

    private fun filesIn(file: File): List<String> =
        if (file.isDirectory) file.walkTopDown().filter { it.isFile }.take(5000).map { it.path }.toList() + file.path
        else listOf(file.path)

    private fun context() = Prefs.localized(context)
    private fun text(@StringRes id: Int) = context().getString(id)
    private fun text(@StringRes id: Int, count: Int) = context().getString(id, count.toString())
    private fun say(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    companion object {
        private const val SHARE = 1000L

        @Volatile
        private var instance: FileJobs? = null

        fun get(context: Context): FileJobs = instance ?: synchronized(this) {
            instance ?: FileJobs(context.applicationContext).also { instance = it }
        }
    }
}
