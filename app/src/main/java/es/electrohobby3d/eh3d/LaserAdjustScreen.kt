// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/LaserAdjustScreen.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import es.electrohobby3d.eh3d.model.AdjustBound
import es.electrohobby3d.eh3d.model.AdjustCheck
import es.electrohobby3d.eh3d.model.LiveAdjust
import es.electrohobby3d.eh3d.model.WorkMachine
import es.electrohobby3d.eh3d.model.checkAdjust

/**
 * The adjustment of a laser job that runs or is held, for an operator: it is drawn only while the machine says the adjustment is on and a job is active. Whole percents of what the job was planned
 * with, inside the bounds the server gave and the lower ceiling of the phone (never more power, never a slower head: that is done in Studio). The server decides in the end. Simulator only.
 */
@Composable
fun LaserAdjustBlock(w: WorkMachine, model: Eh3dViewModel) {
    if (!model.canOperate) return
    val live = w.liveAdjust ?: return
    Title(tr("Ajuste del trabajo láser"))
    if (!live.enabled) {
        Text(tr("El ajuste de un trabajo láser en marcha está apagado en el servidor (laser_live_adjust, solo en server.cfg)."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        return
    }
    if (!live.offered) {
        Text(tr("No hay ningún trabajo en marcha ni retenido en esta máquina."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        return
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    var power by remember(live.job) { mutableStateOf("") }
    var speed by remember(live.job) { mutableStateOf("") }
    var problem by remember(live.job) { mutableStateOf("") }
    val numbers = KeyboardOptions(keyboardType = KeyboardType.Number)
    Text(trf("Trabajo %s: potencia %s %%, velocidad %s %%", live.job, live.powerPct?.toString() ?: "-", live.speedPct?.toString() ?: "-"), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(power, { power = it; problem = "" }, label = { Text(trf("Potencia (%s)", phoneRange(live.power, max = LiveAdjust.PHONE_POWER_MAX))) }, keyboardOptions = numbers, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(speed, { speed = it; problem = "" }, label = { Text(trf("Velocidad (%s)", phoneRange(live.speed, min = LiveAdjust.PHONE_SPEED_MIN))) }, keyboardOptions = numbers, singleLine = true, modifier = Modifier.fillMaxWidth())
    Text(tr("Desde el móvil solo se baja la potencia o se sube la velocidad: un cabezal más lento o más potencia quema más y se ajusta en Studio."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    if (problem.isNotEmpty()) Text(problem, color = Forge.Danger, style = MaterialTheme.typography.bodySmall)
    OutlinedButton(
        {
            when (val check = checkAdjust(power, speed, live)) {
                AdjustCheck.Empty -> problem = tr("Escribe una potencia o una velocidad.")
                is AdjustCheck.Refused -> problem = adjustProblem(check)
                is AdjustCheck.Ready -> { problem = ""; context.withPhoneLock(model) { model.laserAdjust(w, check.body) } }
            }
        },
        enabled = model.canOrder, modifier = Modifier.fillMaxWidth(),
    ) { Text(tr("Ajustar el trabajo")) }
}

private fun phoneRange(bound: AdjustBound?, min: Int = 0, max: Int = Int.MAX_VALUE): String =
    if (bound == null) "-" else "${bound.min.coerceAtLeast(min)}-${bound.max.coerceAtMost(max)} %"

private fun adjustProblem(refused: AdjustCheck.Refused): String = when (refused.problem) {
    "not_whole" -> tr("Usa un número entero de porcentaje.")
    "below" -> tr("Es menos que el valor mínimo que admite el teléfono o el servidor.")
    "above" -> tr("Es más que el valor máximo que admite el teléfono o el servidor.")
    else -> tr("El servidor no ha dado límites para este valor.")
}
