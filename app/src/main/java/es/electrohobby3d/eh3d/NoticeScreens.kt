// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/NoticeScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the page of the notices of the server: what happened to the jobs, and marking them as read.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.noticeSentence
import java.text.DateFormat
import java.util.Date

@Composable
fun NoticesPage(model: Eh3dViewModel) {
    val notices = model.notices
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
        Text(tr("Avisos"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        if (notices.absent) Text(tr("Su servidor no ofrece la lista de avisos."), color = Forge.Dim)
        else if (notices.loaded && notices.items.isEmpty()) Text(tr("No hay avisos."), color = Forge.Dim)
        if (notices.unread.isNotEmpty()) OutlinedButton({ model.markNotices(notices.unread) }) { Text(tr("Marcar todos como leídos")) }
        notices.items.forEach { notice ->
            Card(accent = if (notice.read) Forge.Dim else Forge.Amber) {
                if (!notice.read) Title(tr("Sin leer"))
                Text(tr(noticeSentence(notice.kind, notice.sent)), color = if (notice.read) Forge.Dim else Forge.Text)
                val about = listOf(notice.name, notice.machine).filter { it.isNotBlank() }.joinToString(" · ")
                if (about.isNotEmpty()) Text(about, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                if (notice.at > 0) Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(notice.at * 1000)), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                if (!notice.read) TextButton({ model.markNotices(listOf(notice.id)) }) { Text(tr("Marcar como leído")) }
            }
        }
    }
}
