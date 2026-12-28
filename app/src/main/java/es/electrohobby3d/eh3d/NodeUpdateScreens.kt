// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/NodeUpdateScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the firmware updates of the drilling nodes on the More page, read only: the registered nodes and, when the person asks, the version one of them runs.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import es.electrohobby3d.eh3d.model.NodeUpdateList

@Composable
fun NodeUpdatesCard(model: Eh3dViewModel, list: NodeUpdateList) {
    Card {
        Title(tr("Firmware de los nodos de taladrado"))
        Text(tr("Solo lectura: el teléfono no envía ni instala firmware. Se actualiza desde EH3D-STUDIO o en el panel del nodo."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (list.nodes.isEmpty()) Text(tr("No hay ningún nodo registrado para actualizaciones."), color = Forge.Text)
        list.nodes.forEach { node ->
            Text(node.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
            val kind = when (node.kind) {
                "bungard" -> tr("Nodo de taladrado")
                "aux" -> tr("Nodo auxiliar de taladrado")
                else -> node.kind
            }
            Text(kind + " · " + trf("Placa %s · máquina %s", node.board, node.machine), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            model.updateNodeInfos[node.id]?.let { info ->
                Text(trf("Versión instalada: %s", info.version), color = Forge.Text)
                if (info.takesUpdates) Text(tr("El nodo admite actualizaciones desde el servidor."), color = Forge.Green, style = MaterialTheme.typography.bodySmall)
                else Text(tr("El nodo no admite actualizaciones desde el servidor: actívelas en su panel."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
            }
            model.updateNodeErrors[node.id]?.let { Text(it, color = Forge.Orange, style = MaterialTheme.typography.bodySmall) }
            OutlinedButton({ model.readUpdateNode(node.id) }, enabled = node.id !in model.updateNodeReading) { Text(tr("Leer la versión")) }
        }
    }
}
