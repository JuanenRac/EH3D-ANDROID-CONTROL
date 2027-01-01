// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/AttachmentScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the attachments of an `.eh3d` file of the phone: the list, text and pictures shown inside, a copy saved of anything else. The file stays on the phone and the server is
// not asked. Nothing is run, a link is only written out, and saving a program, a script, a page, an archive or an unknown file asks first. The rules are in model/Attachments.kt.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import es.electrohobby3d.eh3d.model.Attachment
import es.electrohobby3d.eh3d.model.AttachmentView
import es.electrohobby3d.eh3d.model.Attachments
import es.electrohobby3d.eh3d.model.ByteSource
import es.electrohobby3d.eh3d.model.Eh3dException
import es.electrohobby3d.eh3d.model.Eh3dProblem
import es.electrohobby3d.eh3d.model.Eh3dProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer

/** The chosen document, read where it is: only the pieces that are asked for. A provider that cannot seek is refused. */
private class DocumentSource(private val descriptor: ParcelFileDescriptor) : ByteSource, Closeable {
    private val stream = FileInputStream(descriptor.fileDescriptor)
    private val channel = stream.channel
    override val size: Long = channel.size()

    override fun read(from: Long, count: Int): ByteArray {
        val buffer = ByteBuffer.allocate(count)
        while (buffer.hasRemaining()) if (channel.read(buffer, from + buffer.position()) < 0) break
        return if (buffer.hasRemaining()) buffer.array().copyOf(buffer.position()) else buffer.array()
    }

    override fun close() {
        stream.close()
        descriptor.close()
    }
}

/** What is being looked at: a text cut in blocks or a picture. */
data class ShownAttachment(val name: String, val blocks: List<String> = emptyList(), val picture: Bitmap? = null)

/** What went wrong, said by the screen in the language of the app. */
enum class AttachmentTrouble { NOT_PROJECT, UNSUPPORTED, DAMAGED, TOO_LARGE, NO_VIEW, UNREADABLE, NOT_SAVED }

class AttachmentsViewModel(app: Application) : AndroidViewModel(app) {
    var project by mutableStateOf<Eh3dProject?>(null)
        private set
    var trouble by mutableStateOf<AttachmentTrouble?>(null)
        private set
    var shown by mutableStateOf<ShownAttachment?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set
    /** The attachment that waits for the answer of the person before it is saved. */
    var asking by mutableStateOf<Attachment?>(null)
        private set
    /** The name of a copy already checked against its hash, waiting for the place where it goes. */
    var readyName by mutableStateOf<String?>(null)
        private set

    private var source: DocumentSource? = null
    private var work: Job? = null
    private var chooserOpened = false
    private val copy: File get() = File(getApplication<Application>().cacheDir, "attachment-copy")

    private fun run(onTrouble: AttachmentTrouble, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        trouble = null
        saved = false
        work = viewModelScope.launch {
            try {
                block()
            } catch (error: Eh3dException) {
                trouble = when (error.problem) {
                    Eh3dProblem.NOT_PROJECT -> AttachmentTrouble.NOT_PROJECT
                    Eh3dProblem.UNSUPPORTED -> AttachmentTrouble.UNSUPPORTED
                    Eh3dProblem.DAMAGED -> AttachmentTrouble.DAMAGED
                    Eh3dProblem.TOO_LARGE -> AttachmentTrouble.TOO_LARGE
                }
            } catch (_: IOException) {
                trouble = onTrouble
            } catch (_: SecurityException) {
                trouble = onTrouble
            } catch (_: OutOfMemoryError) {
                trouble = AttachmentTrouble.TOO_LARGE
            } finally {
                busy = false
            }
        }
    }

    fun open(uri: Uri) {
        if (busy) return
        forget()
        run(AttachmentTrouble.UNREADABLE) {
            val (opened, found) = withContext(Dispatchers.IO) {
                val descriptor = getApplication<Application>().contentResolver.openFileDescriptor(uri, "r") ?: throw IOException("no file")
                val document = try { DocumentSource(descriptor) } catch (error: IOException) { descriptor.close(); throw error }
                try { document to Attachments.open(document) } catch (error: Exception) { document.close(); throw error }
            }
            source = opened
            project = found
        }
    }

    fun show(attachment: Attachment) {
        val open = project ?: return
        shown = null
        run(AttachmentTrouble.UNREADABLE) {
            val view = Attachments.viewOf(attachment)
            val result = withContext(Dispatchers.IO) {
                if (view == AttachmentView.TEXT) {
                    val bytes = Attachments.readAttachment(open, attachment, Attachments.MAX_TEXT)
                    ShownAttachment(attachment.name, blocks = Attachments.textBlocks(String(bytes, Charsets.UTF_8)))
                } else {
                    val bytes = Attachments.readAttachment(open, attachment, Attachments.MAX_IMAGE)
                    picture(bytes)?.let { ShownAttachment(attachment.name, picture = it) }
                }
            }
            if (result == null) trouble = AttachmentTrouble.NO_VIEW else shown = result
        }
    }

    /** A picture told by its first bytes, made small enough for the screen while it is read; null for anything else. */
    private fun picture(bytes: ByteArray): Bitmap? {
        if (Attachments.pictureType(bytes) == null) return null
        val options = BitmapFactory.Options()
        options.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        var sample = 1
        while (options.outWidth / sample > 2048 || options.outHeight / sample > 2048) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    fun closeShown() { shown = null }

    /** The person wants a copy: a dangerous or unknown file asks first. */
    fun wantCopy(attachment: Attachment) {
        if (attachment.asks) asking = attachment else prepare(attachment)
    }

    fun answer(yes: Boolean) {
        val attachment = asking ?: return
        asking = null
        if (yes) prepare(attachment)
    }

    /** The copy is made and checked inside the app first, so a damaged attachment never reaches the place the person chooses. */
    private fun prepare(attachment: Attachment) {
        val open = project ?: return
        dropCopy()
        run(AttachmentTrouble.NOT_SAVED) {
            withContext(Dispatchers.IO) {
                var good = false
                try {
                    copy.outputStream().use { Attachments.copyAttachment(open, attachment, Attachments.MAX_SAVE, it) }
                    good = true
                } finally {
                    if (!good) copy.delete()
                }
            }
            chooserOpened = false
            readyName = attachment.name
        }
    }

    /** True once for each copy: the chooser of the place is opened one time, also when the screen is drawn again. */
    fun takeChooser(): Boolean {
        if (readyName == null || chooserOpened) return false
        chooserOpened = true
        return true
    }

    fun writeCopy(uri: Uri?) {
        readyName = null
        if (uri == null) { dropCopy(); return }
        run(AttachmentTrouble.NOT_SAVED) {
            withContext(Dispatchers.IO) {
                val resolver = getApplication<Application>().contentResolver
                var good = false
                try {
                    val target = resolver.openOutputStream(uri) ?: throw IOException("no place")
                    target.use { out -> copy.inputStream().use { it.copyTo(out) } }
                    good = true
                } finally {
                    copy.delete()
                    // a half written file is taken away again, where the place allows it
                    if (!good) runCatching { DocumentsContract.deleteDocument(resolver, uri) }
                }
            }
            saved = true
        }
    }

    private fun dropCopy() {
        readyName = null
        copy.delete()
    }

    private fun forget() {
        work?.cancel()
        project = null
        shown = null
        asking = null
        trouble = null
        saved = false
        dropCopy()
        source?.let { runCatching { it.close() } }
        source = null
    }

    override fun onCleared() { forget() }
}

private fun troubleText(trouble: AttachmentTrouble): String = when (trouble) {
    AttachmentTrouble.NOT_PROJECT -> tr("Esto no es un proyecto .eh3d.")
    AttachmentTrouble.UNSUPPORTED -> tr("Este proyecto usa un formato que esta app no sabe leer.")
    AttachmentTrouble.DAMAGED -> tr("El archivo está dañado o su contenido no coincide con su registro.")
    AttachmentTrouble.TOO_LARGE -> tr("Demasiado grande para el teléfono.")
    AttachmentTrouble.NO_VIEW -> tr("La app no puede mostrar esa imagen; guarde una copia.")
    AttachmentTrouble.UNREADABLE -> tr("No se pudo leer el archivo.")
    AttachmentTrouble.NOT_SAVED -> tr("No se pudo guardar la copia.")
}

@Composable
fun AttachmentsPage(model: Eh3dViewModel) {
    val files: AttachmentsViewModel = viewModel()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) files.open(uri) }
    val place = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri -> files.writeCopy(uri) }
    LaunchedEffect(files.readyName) {
        val name = files.readyName
        if (name != null && files.takeChooser()) place.launch(name)
    }
    val shown = files.shown
    // the Back of the phone closes the file that is shown before it leaves the page
    BackHandler(enabled = shown != null) { files.closeShown() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TextButton({ if (shown != null) files.closeShown() else model.back() }) { Text("‹ " + tr("Volver")) }
            Text(tr("Adjuntos de un archivo .eh3d"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        }
        if (files.busy) item { Text(tr("Leyendo…"), color = Forge.Amber) }
        files.trouble?.let { item { Text(troubleText(it), color = Forge.Danger) } }
        if (files.saved) item { Text(tr("Copia guardada."), color = Forge.Green) }
        if (shown != null) {
            item { Text(shown.name, color = Forge.Amber, style = MaterialTheme.typography.titleMedium) }
            shown.picture?.let { item { Image(it.asImageBitmap(), shown.name, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) } }
            items(shown.blocks) { Text(it, color = Forge.Text, style = MaterialTheme.typography.bodySmall) }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Elija un archivo .eh3d guardado en el teléfono para ver lo que lleva adjunto. No se envía a ningún sitio ni se ejecuta nada: se muestran los textos y las imágenes, y de lo demás se puede guardar una copia."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                    Button({ picker.launch(arrayOf("*/*")) }, enabled = !files.busy) { Text(tr("Elegir el archivo .eh3d")) }
                }
            }
            val list = files.project?.attachments
            if (list != null && list.isEmpty()) item { Text(tr("Este proyecto no tiene adjuntos."), color = Forge.Dim) }
            items(list.orEmpty(), key = { it.sha256 }) { AttachmentCard(it, files) }
        }
    }
    files.asking?.let { attachment ->
        AlertDialog(
            onDismissRequest = { files.answer(false) },
            title = { ObscuredDialogGuard(); Text(attachment.name) },
            text = { Text(tr("Este adjunto puede ser peligroso (un programa, una página, un archivo comprimido o de una clase desconocida). Guarde la copia solo si sabe de dónde viene.")) },
            confirmButton = { TextButton({ files.answer(true) }) { Text(tr("Guardar de todos modos"), color = Forge.Danger) } },
            dismissButton = { TextButton({ files.answer(false) }) { Text(tr("Cancelar")) } },
        )
    }
}

@Composable
private fun AttachmentCard(attachment: Attachment, files: AttachmentsViewModel) {
    Card {
        Text(attachment.name, color = Forge.Text)
        Text((listOf(attachment.kind, Attachments.sizeText(attachment.size)) + attachment.components).joinToString(" · "), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (attachment.asks) Pill(tr("Puede ser peligroso"), Forge.Danger)
        val url = attachment.url
        if (url != null) {
            Text(tr("No está dentro del archivo; está en:"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            Text(url, color = Forge.Text, style = MaterialTheme.typography.bodySmall)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Attachments.viewOf(attachment) != AttachmentView.NONE) OutlinedButton({ files.show(attachment) }, enabled = !files.busy) { Text(tr("Ver")) }
                OutlinedButton({ files.wantCopy(attachment) }, enabled = !files.busy && files.readyName == null) { Text(tr("Guardar copia")) }
            }
        }
    }
}
