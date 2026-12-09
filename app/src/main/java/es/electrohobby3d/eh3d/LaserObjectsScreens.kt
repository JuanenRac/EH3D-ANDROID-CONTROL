// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/LaserObjectsScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the page of the settings of single objects of a laser job (an operator): the vector job, the objects the server lists (identity, name, layer, strokes, length), the five changes
// a person may make to each one (power, speed, passes, mode, layer), what the rules would refuse before anything is sent and the check of the server. The server only checks for now: nothing is applied
// to a job and nothing is sent to a machine, and the page says so. The same panel as the laser tab of EH3D-STUDIO; every text is a row `lo_*` of Studio in the eight languages.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.Checked
import es.electrohobby3d.eh3d.model.LaserObject
import es.electrohobby3d.eh3d.model.LaserObjects
import es.electrohobby3d.eh3d.model.LaserObjectsTexts
import es.electrohobby3d.eh3d.model.ObjectEdit
import es.electrohobby3d.eh3d.model.ObjectList
import es.electrohobby3d.eh3d.model.Preview
import es.electrohobby3d.eh3d.model.Refusal

/** A text of the page of the objects in the language of the app, with its `{holes}` filled. */
fun lo(key: String, vars: Map<String, Any?> = emptyMap()): String = LaserObjectsTexts.text(key, Tr.language, vars)

/** The sentence of a rule of the contract of the objects in the language of the app. */
fun loWhy(code: String): String = LaserObjectsTexts.codeText(code, Tr.language)

/** The line that says what the rules refuse: the sentence of the rule and the object. */
fun loBad(refusal: Refusal): String = lo("lo_preview_bad", mapOf("why" to loWhy(refusal.code), "id" to refusal.objectId))

/** The limits of the machine and the layers of the job, as the two lines that go over the list. */
fun loLimitsLine(list: ObjectList): String {
    val lim = list.limits
    return lo("lo_limits", mapOf("power" to LaserObjects.plain(lim.maxPowerPct), "speed" to LaserObjects.plain(lim.maxSpeed), "passes" to lim.maxPasses, "count" to lim.maxOverrides))
}

fun loLayersLine(list: ObjectList): String =
    lo("lo_layers", mapOf("list" to (list.layers.joinToString(", ") { "${it.layer} (${LaserObjects.plain(it.powerPct)} %, ${LaserObjects.plain(it.speed)} mm/min)" }.ifEmpty { "-" })))

@Composable
fun LaserObjectsPage(model: Eh3dViewModel) {
    val ui = model.laserObjects
    val machine = model.workMachines.firstOrNull { it.id == ui.machine }
    val loaded = ui.loaded
    val preview = ui.preview
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) { TextButton({ model.back() }) { Text("‹ " + tr("Volver")) } }
            Text(lo("lo_title"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
            Text(machine?.name?.ifBlank { ui.machine } ?: ui.machine, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        item {
            Card {
                Text(lo("lo_intro"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    ui.drawingText, { model.setObjectsDrawing(it) }, label = { Text(lo("lo_drawing")) }, minLines = 6, maxLines = 12, modifier = Modifier.fillMaxWidth(),
                    enabled = !ui.busy && model.canOperate,
                )
                Text(lo("lo_drawing_hint"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ model.useObjectsExample() }, enabled = !ui.busy && model.canOperate) { Text(lo("lo_example")) }
                    Button({ model.listLaserObjects() }, enabled = !ui.busy && model.canOperate) { Text(lo("lo_load")) }
                }
                if (ui.problem.isNotEmpty()) Text(ui.problem, color = Forge.Orange)
            }
        }
        if (loaded != null && preview != null) {
            item {
                Card {
                    Text(loLimitsLine(loaded.list), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                    Text(loLayersLine(loaded.list), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                }
            }
            items(loaded.list.objects, key = { "object-" + it.id }) { o ->
                ObjectCard(model, o, ui.edits[o.id] ?: ObjectEdit(), loaded.list, refused = preview.first?.objectId == o.id)
            }
            item { OptionsCard(model, loaded.list, ui.excess, ui.maxText) }
            item { PreviewCard(model, preview, ui.canCheck, ui.checked) }
        }
        item { androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 8.dp)) }
    }
}

/** One object of the list: what the server says of it and the five changes. An empty box leaves what the layer says. */
@Composable
private fun ObjectCard(model: Eh3dViewModel, o: LaserObject, e: ObjectEdit, list: ObjectList, refused: Boolean) {
    Card(accent = if (refused) Forge.Orange else Forge.Amber) {
        Text(o.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
        Text("${lo("lo_col_id")}: ${o.id}", color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        Text(
            "${lo("lo_col_layer")}: ${o.layer} · ${lo("lo_col_strokes")}: ${o.strokes} · ${lo("lo_col_length")}: ${LaserObjects.plain(o.lengthMm)}",
            color = Forge.Dim, style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                e.power, { model.editObject(o.id, "power", it) }, label = { Text(lo("lo_col_power"), maxLines = 1) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                e.speed, { model.editObject(o.id, "speed", it) }, label = { Text(lo("lo_col_speed"), maxLines = 1) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            e.passes, { model.editObject(o.id, "passes", it) }, label = { Text(lo("lo_col_passes"), maxLines = 1) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        Text(lo("lo_col_mode"), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(e.mode.isEmpty(), { model.editObject(o.id, "mode", "") }, { Text(lo("lo_same")) })
            LaserObjects.MODES.forEach { m -> FilterChip(e.mode == m, { model.editObject(o.id, "mode", m) }, { Text(lo("lo_mode_$m")) }) }
        }
        Text(lo("lo_col_move"), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(e.layer.isEmpty(), { model.editObject(o.id, "layer", "") }, { Text(lo("lo_same")) })
            list.layers.forEach { l -> FilterChip(e.layer == l.layer, { model.editObject(o.id, "layer", l.layer) }, { Text(l.layer) }) }
        }
    }
}

/** What happens to a value over a limit (only when the machine brings values back) and the most objects with changes (it can only be lowered). */
@Composable
private fun OptionsCard(model: Eh3dViewModel, list: ObjectList, excess: String, maxText: String) {
    Card {
        if ("clamp" in list.limits.onExcess) {
            Text(lo("lo_on_excess"), color = Forge.Text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(excess != "clamp", { model.setObjectsExcess("reject") }, { Text(lo("lo_reject")) })
                FilterChip(excess == "clamp", { model.setObjectsExcess("clamp") }, { Text(lo("lo_clamp")) })
            }
        }
        OutlinedTextField(
            maxText, { model.setObjectsMax(it) }, label = { Text(lo("lo_max")) }, placeholder = { Text(list.limits.maxOverrides.toString()) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        Text(lo("lo_max_hint"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    }
}

/** What the rules here say before anything is sent, the button that asks the server, and what the server answered (with the sentence that nothing was applied or sent). */
@Composable
private fun PreviewCard(model: Eh3dViewModel, preview: Preview, canCheck: Boolean, checked: Checked?) {
    Card(accent = if (preview.first != null) Forge.Orange else Forge.Amber) {
        val first = preview.first
        if (first != null) Text(loBad(first), color = Forge.Orange)
        else if (preview.overrides.isEmpty()) Text(lo("lo_preview_none"), color = Forge.Dim)
        else Pill(lo("lo_preview_ok"), Forge.Green)
        NotesList(preview.notes.map { it.objectId to it.code })
        Button({ model.checkLaserObjects() }, enabled = canCheck && model.canOrder, modifier = Modifier.fillMaxWidth()) { Text(lo("lo_check")) }
        if (checked != null) {
            Pill(lo("lo_accepted", mapOf("n" to checked.count)), Forge.Green)
            NotesList(checked.notes.map { it.objectId to it.code })
            if (checked.digestMatches == false) Text(lo("lo_stale"), color = Forge.Orange)
            if (!checked.applied || !checked.forwarded) Text(lo("lo_not_applied"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** What was brought back to a limit: the object and the rule. */
@Composable
private fun NotesList(notes: List<Pair<String, String>>) {
    if (notes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(lo("lo_notes"), color = Forge.Text, style = MaterialTheme.typography.bodySmall)
        notes.forEach { (id, code) -> Text("$id: ${loWhy(code)}", color = Forge.Dim, style = MaterialTheme.typography.bodySmall) }
    }
}
