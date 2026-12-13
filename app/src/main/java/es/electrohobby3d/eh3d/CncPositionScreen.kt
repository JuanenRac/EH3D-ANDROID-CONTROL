// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/CncPositionScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.CncPosition
import es.electrohobby3d.eh3d.model.WorkMachine
import es.electrohobby3d.eh3d.model.Xyz

/**
 * Where a CNC machine is, read only and only while the person keeps it open: one reading when it is opened and another each time the person asks. There is no move here (the jog has its own
 * confirmation and hold-to-run button), and nothing is read by itself.
 */
@Composable
fun CncPositionBlock(w: WorkMachine, model: Eh3dViewModel) {
    var open by remember { mutableStateOf(false) }
    val position = model.positions[w.id]
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ if (open) open = false else { open = true; model.readPosition(w) } }) { Text(if (open) tr("Ocultar la posición") else tr("Ver la posición")) }
        if (open) OutlinedButton({ model.readPosition(w) }) { Text(tr("Actualizar la posición")) }
    }
    if (!open || position == null) return
    Text(position.state.ifEmpty { "-" } + if (position.latched) " · " + tr("Enclavada") else "", color = if (position.latched) Forge.Danger else Forge.Text, style = MaterialTheme.typography.bodyMedium)
    Text(row(tr("Máquina"), position.machine), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
    Text(row(tr("Pieza"), position.work), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
    Text(
        trf("Husillo %s rpm", CncPosition.whole(position.spindleRpm)) + " · " +
            trf("avance %s, rápido %s, husillo %s", percent(position.feedPct), percent(position.rapidPct), percent(position.spindlePct)),
        color = Forge.Dim, style = MaterialTheme.typography.bodySmall,
    )
}

private fun row(label: String, at: Xyz): String = "$label: X ${CncPosition.mm(at.x)} · Y ${CncPosition.mm(at.y)} · Z ${CncPosition.mm(at.z)}"

private fun percent(value: Double?): String = if (value == null) "-" else CncPosition.whole(value) + " %"
