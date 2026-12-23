// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/FolderScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the project files (.eh3d) that the server finds in its own folder and their branches, on the home page, read only: nothing is written and nothing is asked until the person
// presses the button (the server reads its folder each time). A server whose folder is not set (the default) says so with the sentence of its refusal. A file the server could not read is a line with
// its code and does not hide the others; the notes of a branch are said in the language of the app and a code the app does not know is shown as it is. No path of the disk is shown: the server gives
// none. The iPhone app has the same card (App/FolderViews.swift).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.FolderBranch
import es.electrohobby3d.eh3d.model.FolderListing
import es.electrohobby3d.eh3d.model.FolderProject
import es.electrohobby3d.eh3d.model.FolderView

/** The word of a note of a branch; a code the app does not know is shown as it is. */
fun folderCodeWord(code: String): String = when (code) {
    "unknown" -> tr("Nota desconocida")
    "sealed" -> tr("Sellada")
    "encrypted" -> tr("Cifrada (sin abrir)")
    "signed" -> tr("Firmada")
    "out_of_date" -> tr("Desactualizada")
    else -> code
}

/** One line of a branch: its name, the program that wrote it with its version and how many files it has. */
fun folderBranchLine(b: FolderBranch): String {
    val program = if (b.app.isEmpty() || b.app == "-") "-" else if (b.appVersion.isEmpty()) b.app else b.app + " " + b.appVersion
    val line = trf("Rama %s · programa %s · %s ficheros", b.id, program, b.files?.toString() ?: "-")
    return if (b.codes.isEmpty()) line else line + " · " + b.codes.joinToString(", ") { folderCodeWord(it) }
}

/** The part of the home page for the project files of the folder of the server. */
fun LazyListScope.folderItems(folder: FolderListing, onRead: () -> Unit, onReadBranches: (FolderProject) -> Unit) {
    item {
        Card {
            Title(tr("Ficheros de proyecto de la carpeta del servidor"))
            Text(tr("Solo lectura: los ficheros .eh3d que el servidor encuentra en su carpeta, con sus ramas. La ruta del disco nunca se muestra."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            TextButton(onRead) { Text(if (folder.view == FolderView.Idle) tr("Ver los ficheros de proyecto") else tr("Volver a leer la carpeta")) }
            when (folder.view) {
                FolderView.Idle -> Unit
                FolderView.Off, FolderView.Failed -> Text(folder.message, color = if (folder.view == FolderView.Off) Forge.Dim else Forge.Orange, style = MaterialTheme.typography.bodySmall)
                FolderView.Listed -> {
                    if (folder.projects.isEmpty()) Text(tr("La carpeta no tiene ficheros de proyecto."), color = Forge.Dim)
                    if (folder.truncated) Text(tr("La carpeta tiene más ficheros de los que se listan: solo se muestran los 500 primeros por nombre."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (folder.view == FolderView.Listed) items(folder.projects, key = { "folder-" + it.file }) { FolderProjectCard(it, folder.fresh[it.id], onReadBranches) }
}

@Composable
fun FolderProjectCard(p: FolderProject, fresh: List<FolderBranch>?, onReadBranches: (FolderProject) -> Unit) {
    val broken = p.errorCode != null
    Card(accent = if (broken) Forge.Orange else Forge.Amber) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (broken) p.file else p.name.ifEmpty { p.id }, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
            if (!broken) Text(p.file, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            if (broken) Text(trf("No se puede leer (%s)", p.errorCode), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
            if (!broken) {
                p.warnings.forEach { Text(folderCodeWord(it), color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
                val branches = fresh ?: p.branches
                if (branches.isEmpty()) Text(tr("Este proyecto no tiene ramas."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                branches.forEach { Text(folderBranchLine(it), color = Forge.Text, style = MaterialTheme.typography.bodySmall) }
                if (p.id.isNotEmpty()) TextButton({ onReadBranches(p) }) { Text(tr("Volver a leer las ramas")) }
            }
        }
    }
}
