// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/TwoStepScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the card of two-step sign-in in "More": turn it on with an authenticator app, keep the recovery codes, make new ones and turn it off.
// The password and the codes typed here are used for one request and dropped; nothing of this card is stored on the phone.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation

private fun Context.activity(): Activity? = this as? Activity ?: (this as? ContextWrapper)?.baseContext?.activity()

/** While the secret or the recovery codes are on screen the window is secure: the list of recent apps and screen captures cannot show them. */
@Composable
private fun HideFromRecents(hide: Boolean) {
    val window = LocalContext.current.activity()?.window ?: return
    DisposableEffect(window, hide) {
        if (hide) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (hide) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@Composable
fun TwoStepCard(model: Eh3dViewModel) {
    val ui = model.twoStep
    val status = ui.status ?: return
    val context = LocalContext.current
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var noApp by remember { mutableStateOf(false) }
    val setup = ui.setup
    HideFromRecents(ui.recovery.isNotEmpty() || setup != null)
    Card {
        Title(tr("Inicio de sesión en dos pasos"))
        when {
            ui.recovery.isNotEmpty() -> {
                Text(tr("Códigos de recuperación: guárdelos ahora, no se volverán a mostrar. Cada uno sirve una vez."), color = Forge.Orange)
                SelectionContainer { Text(ui.recovery.joinToString("\n"), color = Forge.Text, fontFamily = FontFamily.Monospace) }
                Button({ model.twoStepSaved() }) { Text(tr("Ya los he guardado")) }
            }
            setup != null -> {
                if (setup.uri.isNotEmpty()) Button({
                    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(setup.uri))) } catch (_: ActivityNotFoundException) { noApp = true }
                }) { Text(tr("Abrir en la app de autenticación")) }
                if (noApp) Text(tr("No hay ninguna app de autenticación en este teléfono: escriba la clave en la de otro aparato."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
                Text(tr("O escriba esta clave en la app de autenticación:"), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
                SelectionContainer { Text(setup.secret.chunked(4).joinToString(" "), color = Forge.Text, fontFamily = FontFamily.Monospace) }
                OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Código de 6 cifras de la app")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                Button({ model.twoStepEnable(code); code = "" }, enabled = code.isNotBlank() && !ui.busy) { Text(tr("Confirmar el código")) }
                TextButton({ code = ""; model.twoStepCancel() }) { Text(tr("Cancelar")) }
            }
            else -> {
                Text(
                    if (status.enabled) trf("Activado: al iniciar sesión se pide, además de la contraseña, un código de la app de autenticación. Códigos de recuperación sin usar: %d.", status.recoveryLeft)
                    else tr("Apagado. Si lo activa, al iniciar sesión se pedirá además un código de una app de autenticación."),
                    color = Forge.Text,
                )
                OutlinedTextField(
                    password, { password = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Contraseña")) },
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (!status.enabled) {
                    Button({ model.twoStepBegin(password); password = "" }, enabled = password.isNotEmpty() && !ui.busy) { Text(tr("Activar")) }
                } else {
                    OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Código de la app de autenticación o código de recuperación")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                    val ready = password.isNotEmpty() && code.isNotBlank() && !ui.busy
                    // a change of safety: the unlock of the phone first, like the others
                    OutlinedButton({ context.withPhoneLock(model) { model.twoStepNewCodes(password, code); password = ""; code = "" } }, enabled = ready) { Text(tr("Códigos de recuperación nuevos")) }
                    OutlinedButton({ context.withPhoneLock(model) { model.twoStepDisable(password, code); password = ""; code = "" } }, enabled = ready) { Text(tr("Desactivar")) }
                }
            }
        }
        ui.message?.let { Text(it, color = Forge.Danger, style = MaterialTheme.typography.bodySmall) }
    }
}
