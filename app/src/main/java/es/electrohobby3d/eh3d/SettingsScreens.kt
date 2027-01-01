// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/SettingsScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the page of the settings of the server, drawn from its contract: the groups in the order of the contract and, for each setting, its label, help and warning in the language of the
// app, the value in force, the default with a button to restore it, whether a change applies at once or needs a restart, and the control of its type (a switch, a number with its range and unit, a text, a
// list, a choice). An administrator changes the ones the server changes while it runs (`PUT /auth/policy`) and the ones it writes in server.cfg (`PUT /settings/values`, in force after a restart, and the page says which are waiting); the ones only set in server.cfg are shown with their value and say so; a secret never shows its
// value; a risky change is asked a second time. When the live contract cannot be read the copy kept in the app is shown, read-only, with the reason. The rules are in model/SettingsContract.kt.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import es.electrohobby3d.eh3d.model.ControlKind
import es.electrohobby3d.eh3d.model.EmbeddedContract
import es.electrohobby3d.eh3d.model.HashState
import es.electrohobby3d.eh3d.model.Identity
import es.electrohobby3d.eh3d.model.asksIdentity
import es.electrohobby3d.eh3d.model.LoadedContract
import es.electrohobby3d.eh3d.model.MachineSetting
import es.electrohobby3d.eh3d.model.Problem
import es.electrohobby3d.eh3d.model.Setting
import es.electrohobby3d.eh3d.model.SettingsTexts
import es.electrohobby3d.eh3d.model.Typed
import es.electrohobby3d.eh3d.model.canRestore
import es.electrohobby3d.eh3d.model.canWriteSetting
import es.electrohobby3d.eh3d.model.contractText
import es.electrohobby3d.eh3d.model.controlKind
import es.electrohobby3d.eh3d.model.groupSettings
import es.electrohobby3d.eh3d.model.defaultAllowed
import es.electrohobby3d.eh3d.model.isHighRisk
import es.electrohobby3d.eh3d.model.isTightenOnly
import es.electrohobby3d.eh3d.model.parseTyped
import es.electrohobby3d.eh3d.model.sameValue
import es.electrohobby3d.eh3d.model.shownValue
import es.electrohobby3d.eh3d.model.tightenCeiling
import es.electrohobby3d.eh3d.model.unitText
import es.electrohobby3d.eh3d.model.unlistedSettings
import es.electrohobby3d.eh3d.model.valueOf

/** A change that waits for the second touch: [weak] is true when the server itself asked for `confirm_weak`. */
private data class PendingChange(val setting: Setting, val value: Any?, val weak: Boolean, val identity: Boolean = false)

/** The text of the page in the language of the app. */
private fun st(key: String, vars: Map<String, Any?> = emptyMap()): String = SettingsTexts.text(key, Tr.language, vars)

/** Keeps what a person typed for a key, or forgets it when it is null. */
private fun MutableMap<String, String>.setDraft(key: String, value: String?) {
    if (value == null) remove(key) else put(key, value)
}

/** A value as the page says it: `on`/`off` for a switch, `-` for nothing. */
private fun saidValue(v: Any?): String = when (v) {
    is Boolean -> st(if (v) "ssc_on" else "ssc_off")
    else -> shownValue(v).ifEmpty { "-" }
}

@Composable
fun ServerSettingsPage(model: Eh3dViewModel) {
    LaunchedEffect(Unit) { model.loadSettings() }
    val view = model.settingsView
    val drafts = remember { mutableStateMapOf<String, String>() }
    var pending by remember { mutableStateOf<PendingChange?>(null) }
    var openPlugin by remember { mutableStateOf<String?>(null) }
    val known = remember { EmbeddedContract.get().settings.map { it.key }.toSet() }
    val role = model.login?.role.orEmpty()
    val context = LocalContext.current

    /** A change a person asked for: a risky setting is asked first (and then sent with the confirmation the server may want); the rest goes straight. */
    val ask: (Setting, Any?) -> Unit = { setting, value ->
        if (isHighRisk(setting) || asksIdentity(setting, value)) {
            pending = PendingChange(setting, value, false)
        } else {
            val weak = setting.confirmWhenLooser
            val again = { pending = PendingChange(setting, value, weak, true) }
            context.withPhoneLock(model) { model.changeSetting(setting, value, weak, onIdentity = again) { pending = PendingChange(setting, value, true) } }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(st("ssc_title"), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
                    OutlinedButton({ model.loadSettings() }) { Text(st("ssc_refresh")) }
                }
                Text(st("ssc_help"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                if (view == null) Text(st("ssc_loading"), color = Forge.Dim)
                else if (view.live) Text(st("ssc_live", mapOf("v" to (view.serverVersion ?: "-"))), color = Forge.Green, style = MaterialTheme.typography.bodySmall)
                else if (view.light) Text(st("ssc_light", mapOf("v" to (view.serverVersion ?: "-"))), color = Forge.Green, style = MaterialTheme.typography.bodySmall)
                else Text(st(if (role == "admin") "ssc_embedded" else "ssc_embedded_values", mapOf("why" to view.why.orEmpty())), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
                if (view != null && view.light && view.hash == HashState.Differs) Text(st("ssc_hash_differs"), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
                if (view != null && (!view.live || role != "admin")) Text(st("ssc_readonly_role"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                if (view != null && view.pending.isNotEmpty()) Text(st("ssc_restart_needed", mapOf("keys" to view.pending.keys.joinToString(", "))), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (view != null) {
            groupSettings(view.contract).forEach { group ->
                item(key = "group-" + group.id) { Title(contractText(group.label, Tr.language).ifEmpty { group.id }) }
                items(group.settings, key = { "setting-" + it.key }) { s -> SettingCard(model, view, s, view.live && s.key !in known, drafts[s.key], { v -> drafts.setDraft(s.key, v) }, ask) }
            }
            val unlisted = if (view.live || view.light) unlistedSettings(view.contract, view.values, view.secretKeys + view.hiddenKeys) else emptyList()
            if (unlisted.isNotEmpty()) {
                item(key = "group-other") { Title(st("ssc_other")) }
                items(unlisted, key = { "unlisted-" + it.key }) { s -> SettingCard(model, view, s, false, null, { }, ask) }
            }
            // an older server has no section of its own: the copy of the app is shown
            val machines = view.contract.machines.ifEmpty { EmbeddedContract.get().machines }
            if (machines.isNotEmpty()) {
                item(key = "machines-title") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Title(st("ssc_machines_title"))
                        Text(st("ssc_machines_help"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                    }
                }
                machines.forEach { plugin ->
                    item(key = "machine-" + plugin.plugin) {
                        TextButton({ openPlugin = if (openPlugin == plugin.plugin) null else plugin.plugin }) {
                            Text((if (openPlugin == plugin.plugin) "▾ " else "▸ ") + contractText(plugin.title, Tr.language).ifEmpty { plugin.plugin } + " (${plugin.settings.size})")
                        }
                    }
                    if (openPlugin == plugin.plugin) items(plugin.settings, key = { "machine-" + plugin.plugin + "-" + it.key }) { MachineSettingLine(it) }
                }
            }
        }
    }

    val asked = pending
    if (asked != null) {
        // typed again for this one change; forgotten with the question
        var password by remember(asked) { mutableStateOf("") }
        var code by remember(asked) { mutableStateOf("") }
        val again = asked.identity || asksIdentity(asked.setting, asked.value)
        val text = if (asked.identity) "" else if (asked.weak) st("ssc_weak_confirm") else st("ssc_confirm_risk", mapOf("key" to asked.setting.key, "warning" to contractText(asked.setting.warning, Tr.language)))
        AskAgain(
            asked.setting.key, (if (text.isEmpty()) "" else text + "\n\n") + asked.setting.key + " = " + saidValue(asked.value), st("ssc_confirm"), st("ssc_cancel"), true,
            onConfirm = {
                pending = null
                val identity = if (again) Identity(password, code) else null
                val weak = asked.weak || asked.setting.confirmWhenLooser
                val onIdentity = { pending = PendingChange(asked.setting, asked.value, weak, true) }
                context.withPhoneLock(model) { model.changeSetting(asked.setting, asked.value, weak, identity, onIdentity) { pending = PendingChange(asked.setting, asked.value, true) } }
            },
            onDismiss = { pending = null },
            fields = if (!again) null else { {
                Text(tr("El servidor pide otra vez la contraseña y, si tiene el segundo paso, un código."), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    password, { password = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Contraseña")) },
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Código de la app de autenticación o código de recuperación")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            } },
        )
    }
}

/** One setting of a machine, to read: its name, its help, its range, its default and which way is stricter. */
@Composable
private fun MachineSettingLine(s: MachineSetting) {
    val language = Tr.language
    val stricter = when (s.stricter) {
        null -> ""
        "lower" -> st("ssc_machines_stricter", mapOf("way" to st("ssc_machines_lower")))
        "higher" -> st("ssc_machines_stricter", mapOf("way" to st("ssc_machines_higher")))
        "true" -> st("ssc_machines_stricter", mapOf("way" to st("ssc_on")))
        "false" -> st("ssc_machines_stricter", mapOf("way" to st("ssc_off")))
        // the strict word of a list, such as `reject`
        else -> st("ssc_machines_stricter", mapOf("way" to s.stricter))
    }
    val byDefault = if (s.default == null || s.default == "") "" else st("ssc_default") + ": " + saidValue(s.default)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(contractText(s.label, language).ifEmpty { s.key }, color = Forge.Text)
        Text(s.key, color = Forge.Dim, style = MaterialTheme.typography.labelSmall)
        Text(contractText(s.help, language), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        Text(listOf(s.range, byDefault, stricter).filter { it.isNotEmpty() }.joinToString(" · "), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
    }
}

/** Whether the controls of the settings are held: while the save of any of them is on its way. */
fun settingsControlsBusy(saving: String?): Boolean = saving != null

/** One setting: what it is, what the server holds now, what it was meant to be, when a change takes effect and the control to change it. */
@Composable
private fun SettingCard(model: Eh3dViewModel, view: LoadedContract, s: Setting, notInCopy: Boolean, draft: String?, onDraft: (String?) -> Unit, ask: (Setting, Any?) -> Unit) {
    val language = Tr.language
    val role = model.login?.role.orEmpty()
    val current = valueOf(s, view.values)
    val kind = controlKind(s)
    val editable = view.live && canWriteSetting(role, s, view.values)
    // what server.cfg already holds and the server does not run yet is what a change starts from
    val held = if (s.key in view.pending) view.pending[s.key] else current
    // one change at a time: while any setting is being saved, no other control sends one (it would be dropped)
    val busy = settingsControlsBusy(model.settingsBusy)
    val serverSecret = s.key in view.secretKeys
    val keptBack = s.key in view.hiddenKeys
    val cut = s.key in view.truncatedKeys
    // a limit that a client may only lower: nothing above the lower of the value that runs and the one waiting in the file is accepted
    val ceiling = tightenCeiling(s, view.values, view.pending)
    val typed = draft?.let { parseTyped(s, it, ceiling) }
    val note = model.settingsNotes[s.key]
    val warning = contractText(s.warning, language)
    val unit = unitText(s.unit)
    val unitLabel: (@Composable () -> Unit)? = if (unit.isEmpty()) null else { { Text(unit) } }
    LaunchedEffect(note) { if (note != null && note.ok) onDraft(null) }
    Card(accent = if (isHighRisk(s)) Forge.Orange else Forge.Amber) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(contractText(s.label, language).ifEmpty { s.key }, color = Forge.Text, style = MaterialTheme.typography.titleSmall)
                Text(s.key, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            }
            if (s.write.via != "none") Pill(st(if (s.apply == "restart") "ssc_apply_restart" else "ssc_apply_now"), if (s.apply == "restart") Forge.Orange else Forge.Green)
        }
        val help = contractText(s.help, language)
        if (help.isNotEmpty()) Text(help, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if ((isHighRisk(s) || s.apply == "restart") && warning.isNotEmpty()) Text(warning, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (isHighRisk(s)) Pill("▲ " + st("ssc_risk_high"), Forge.Danger)
        if (notInCopy) Pill(st("ssc_unknown"), Forge.Dim)
        if (kind == ControlKind.Number && s.min != null && s.max != null) Text(s.min.toString() + "–" + s.max + (if (unit.isEmpty()) "" else " " + unit), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (kind == ControlKind.ListOf) Text(st("ssc_list_hint"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if ((view.live || view.light) && isTightenOnly(s) && ceiling != null) Text(st("ssc_tighten_hint", mapOf("min" to (s.min ?: ""), "max" to ceiling)), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        if (s.secret || serverSecret) {
            Text("●●●  " + st("ssc_secret"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        } else if (keptBack) {
            Text(st("ssc_hidden"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        } else {
            Text(st("ssc_in_force") + ": " + (if (current == null) "-" else saidValue(current) + (if (cut) "…" else "")), color = Forge.Text, style = MaterialTheme.typography.bodyMedium)
            if (s.default != null) Text(st("ssc_default") + ": " + saidValue(s.default), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            if (!editable) {
                if (s.write.via == "file") Text(st("ssc_in_file"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                if (view.live && s.write.via == "api" && view.values["settings_write"] == false) Text(st("ssc_write_off"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            } else {
                when (kind) {
                    ControlKind.Switch -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(saidValue((held ?: s.default) == true), Modifier.weight(1f), color = Forge.Text)
                        Switch((held ?: s.default) == true, { ask(s, it) }, enabled = !busy)
                    }
                    ControlKind.Number, ControlKind.Text, ControlKind.ListOf -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            draft ?: shownValue(if (kind == ControlKind.ListOf) held else (held ?: s.default)), { onDraft(it) }, Modifier.weight(1f), singleLine = true,
                            isError = typed is Typed.Bad, label = unitLabel,
                            keyboardOptions = KeyboardOptions(keyboardType = if (kind == ControlKind.Number) KeyboardType.Number else KeyboardType.Text),
                        )
                        Button({ if (typed is Typed.Ok) ask(s, typed.value) }, enabled = !busy && typed is Typed.Ok && !sameValue(typed.value, held)) { Text(st("ssc_save")) }
                    }
                    ControlKind.Select -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val shown = draft ?: shownValue(held ?: s.default)
                            s.choices.forEach { choice -> FilterChip(shown == choice, { onDraft(choice) }, { Text(choice) }) }
                        }
                        Button({ if (typed is Typed.Ok) ask(s, typed.value) }, enabled = !busy && typed is Typed.Ok && !sameValue(typed.value, held)) { Text(st("ssc_save")) }
                    }
                    ControlKind.Generic -> Unit
                }
                // the default of such a limit is offered only when it is not above the one in force: raising it is done in server.cfg
                if (canRestore(true, s, held) && defaultAllowed(s, ceiling)) OutlinedButton({ ask(s, s.default) }, enabled = !busy) { Text(st("ssc_restore")) }
            }
        }
        if (s.key in view.pending) Text(st("ssc_pending", mapOf("value" to saidValue(view.pending[s.key]))), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
        if (typed is Typed.Bad) {
            val problem = when (typed.problem) {
                Problem.Number -> st("ssc_bad_number", mapOf("min" to (s.min ?: ""), "max" to (s.max ?: "")))
                Problem.Text -> st("ssc_bad_text", mapOf("n" to (s.maxLength ?: 0)))
                Problem.Choice -> st("ssc_bad_choice")
                Problem.Stricter -> st("ssc_bad_stricter", mapOf("min" to (s.min ?: ""), "max" to (ceiling ?: "")))
            }
            Text(problem, color = Forge.Danger, style = MaterialTheme.typography.bodySmall)
        }
        if (note != null) Text(note.text, color = if (note.ok) Forge.Green else Forge.Danger, style = MaterialTheme.typography.bodySmall)
    }
}
