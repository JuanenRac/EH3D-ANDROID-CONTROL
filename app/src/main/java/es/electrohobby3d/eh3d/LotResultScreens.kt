// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/LotResultScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the page of the results of the production lots, read only: the application, the project, its `.eh3d` file and the lots it holds.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.LOT_APPS
import es.electrohobby3d.eh3d.model.LotResult

@Composable
fun LotResultsScreen(model: Eh3dViewModel) {
    val lots = model.lots
    LaunchedEffect(Unit) { if (lots.projects == null && !lots.loading) model.lotOpenApp(lots.app) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
        Text(tr("Resultados de lote"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        Text(tr("Solo lectura: el teléfono no importa ni cambia nada."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        Text(tr("Aplicación que guarda el proyecto"), color = Forge.Text)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LOT_APPS.forEach { app -> FilterChip(selected = lots.app == app, onClick = { model.lotOpenApp(app) }, label = { Text(app) }) }
        }
        lots.projects?.let { projects ->
            if (projects.isEmpty()) Text(tr("No hay proyectos de esta aplicación en el servidor."), color = Forge.Dim)
            projects.forEach { project -> OutlinedButton({ model.lotOpenProject(project) }) { Text(if (lots.project?.id == project.id) "• " + project.name else project.name) } }
        }
        lots.files?.let { files ->
            if (files.isEmpty()) Text(tr("Este proyecto no tiene ficheros .eh3d."), color = Forge.Dim)
            files.forEach { file -> OutlinedButton({ model.lotOpenFile(file) }) { Text(if (lots.file == file) "• $file" else file) } }
        }
        if (lots.loading) Text(tr("Buscando…"), color = Forge.Dim)
        lots.error?.let { Text(it, color = Forge.Orange) }
        lots.results?.let { results ->
            if (results.encrypted) Text(tr("La rama de producción está cifrada: no se puede leer."), color = Forge.Orange)
            else if (results.lots.isEmpty()) Text(tr("Este fichero no tiene lotes de producción."), color = Forge.Dim)
            results.lots.forEach { LotCard(it) }
        }
    }
}

@Composable
private fun LotCard(lot: LotResult) {
    Card(accent = if (lot.failed > 0 || lot.issueCount > 0) Forge.Orange else Forge.Amber) {
        Title(trf("Lote %s", lot.lot))
        Text(trf("Cantidad pedida: %s · unidades: %s · no superadas: %s", lot.quantity, lot.units, lot.failed), color = Forge.Text)
        if (lot.release.isNotEmpty()) Text(trf("Versión fabricada: %s", lot.release), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (lot.prototype) Text(tr("Prototipo"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (lot.failedSerials.isNotEmpty()) Text(trf("No superadas: %s", lot.failedSerials.joinToString(", ")), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
        if (lot.issueCount > 0) Text(trf("Incidencias: %s", lot.issueCount), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
        lot.issues.forEach { issue ->
            Text(listOf(issue.code, issue.serial, issue.step, issue.action, issue.note).filter { it.isNotEmpty() }.joinToString(" · "), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
    }
}
