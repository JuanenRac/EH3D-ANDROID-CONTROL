// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/MoreScreens.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the pages of "More": the language, the update from GitHub, the help, the about page and the sign-out.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.ThemeId
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.electrohobby3d.eh3d.model.SettingsTexts
import es.electrohobby3d.eh3d.update.AppUpdateState
import es.electrohobby3d.eh3d.update.AppUpdateViewModel

@Composable
fun MorePage(model: Eh3dViewModel) {
    val context = LocalContext.current
    val updates: AppUpdateViewModel = viewModel()
    val state by updates.state.collectAsState()
    LaunchedEffect(Unit) { model.loadNotices(); model.loadSessions(); model.loadSwitches(); model.loadNodeUpdates(); model.loadTwoStep() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(tr("Más"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        Card {
            Title(tr("Sesión"))
            Text(model.login?.let { "${it.name} · ${roleName(it.role)}" }.orEmpty(), color = Forge.Text)
            Text(model.origin, color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            OutlinedButton({ model.signOut() }) { Text(tr("Cerrar sesión")) }
            OutlinedButton({ model.signOut(everywhere = true) }) { Text(tr("Cerrar la sesión en todos los aparatos")) }
        }
        if (!model.notices.absent) Card {
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.Notices) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Avisos"), Modifier.weight(1f), color = Forge.Text)
                Text(if (model.notices.unread.isEmpty()) "›" else model.notices.unread.size.toString(), color = Forge.Amber)
            }
        }
        Card {
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.LotResultsPage) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Resultados de lote"), Modifier.weight(1f), color = Forge.Text)
                Text("›", color = Forge.Amber)
            }
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.Revisions) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Revisiones de proyectos"), Modifier.weight(1f), color = Forge.Text)
                Text("›", color = Forge.Amber)
            }
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.ServerRecords) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Procesos y pruebas de material"), Modifier.weight(1f), color = Forge.Text)
                Text("›", color = Forge.Amber)
            }
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.Schedules) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Trabajos programados"), Modifier.weight(1f), color = Forge.Text)
                Text("›", color = Forge.Amber)
            }
        }
        TwoStepCard(model)
        if (model.sessionList.isNotEmpty()) Card {
            Title(tr("Sesiones abiertas"))
            model.sessionList.forEach { entry ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(listOf(entry.app.ifBlank { "-" }, entry.ip).filter { it.isNotBlank() }.joinToString(" · "), color = Forge.Text)
                        if (entry.current) Text(tr("Esta sesión"), color = Forge.Amber, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!entry.current) TextButton({ model.closeSession(entry.id) }) { Text(tr("Cerrar")) }
                }
            }
        }
        if (model.canAdmin && model.switches.isNotEmpty()) ServerSwitchesCard(model)
        model.nodeUpdates?.let { if (model.canAdmin && it.enabled) NodeUpdatesCard(model, it) }
        PairingCard(model)
        HoldSettingsCard(model)
        Card {
            Title(tr("Actualización desde su servidor"))
            Text(trf("Versión instalada: %s", BuildConfig.VERSION_NAME), color = Forge.Text)
            ServerUpdateBlock(model, updates)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Preguntar al abrir si su servidor tiene una versión nueva"), Modifier.weight(1f), color = Forge.Text)
                Switch(model.checkServerApp, { model.chooseCheckServerApp(it) })
            }
            Text(tr("Activado por defecto. Solo avisa: no se descarga ni se instala nada si usted no lo acepta. El servidor tiene que ofrecerla (interruptor app_update_offer)."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        Card {
            Title(tr("Actualización desde GitHub"))
            Text(trf("Versión instalada: %s", BuildConfig.VERSION_NAME), color = Forge.Text)
            UpdateBlock(state, updates)
        }
        Card {
            Title(tr("Ajustes"))
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.Languages) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Idioma"), Modifier.weight(1f), color = Forge.Text)
                Text(Tr.languages.firstOrNull { it.first == Tr.language }?.second.orEmpty(), color = Forge.Amber)
            }
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.ServerSettings) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(SettingsTexts.text("ssc_title", Tr.language), Modifier.weight(1f), color = Forge.Text)
                Text(if (model.canAdmin) "›" else SettingsTexts.text("ssc_readonly_short", Tr.language), color = Forge.Amber)
            }
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.Themes) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Tema"), Modifier.weight(1f), color = Forge.Text)
                Text(themeName(Forge.theme), color = Forge.Amber)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Mostrar el resumen antes de enviar un trabajo"), Modifier.weight(1f), color = Forge.Text)
                Switch(model.confirmStart, { on -> if (on) model.chooseConfirmStart(true) else context.withPhoneLock(model) { model.chooseConfirmStart(false) } })
            }
            Text(tr("Activado por defecto: qué hace el trabajo, cuánto tarda, hasta dónde llegan los ejes y qué parece mal, con un botón para enviarlo. Desactivado: se envía sin preguntar."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Ignorar los toques cuando otra app se dibuja encima"), Modifier.weight(1f), color = Forge.Text)
                Switch(model.filterObscured, { on -> if (on) model.chooseFilterObscured(true) else context.withPhoneLock(model) { model.chooseFilterObscured(false) } })
            }
            Text(tr("Activado por defecto. Otra app no puede pulsar por usted las órdenes Bambu tapando la pantalla; los botones de parada funcionan siempre."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Pedir el desbloqueo del móvil (huella, cara o PIN) antes de quitar un bloqueo de parada, mover a mano, probar el láser, cambiar ajustes de seguridad y las órdenes Bambu"), Modifier.weight(1f), color = Forge.Text)
                Switch(model.askPhoneLock, { on -> if (on) model.chooseAskPhoneLock(true) else context.withPhoneLock(model) { model.chooseAskPhoneLock(false) } })
            }
            Text(tr("Activado por defecto. Parar nunca pide desbloqueo. Desactivarlo también lo pide."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            if (context.getSystemService(android.app.KeyguardManager::class.java)?.isDeviceSecure != true) Text(tr("Este móvil no tiene bloqueo de pantalla: en lugar del desbloqueo solo se pide confirmar en la pantalla. Se recomienda poner uno en los ajustes del móvil."), color = Forge.Orange, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Mostrar los avisos en la pantalla bloqueada"), Modifier.weight(1f), color = Forge.Text)
                Switch(model.noticesOnLockScreen, { model.chooseNoticesOnLockScreen(it) })
            }
            Text(tr("Apagado por defecto: la pantalla bloqueada solo dice que una máquina necesita atención; los detalles se ven al desbloquear el móvil."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        Card {
            Title(tr("Conexión con el servidor"))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(trf("Tiempo de espera de cada intento: %d s", model.connection.timeoutS), Modifier.weight(1f), color = Forge.Text)
                OutlinedButton({ model.chooseTimeout(model.connection.timeoutS - 5) }) { Text("-") }
                OutlinedButton({ model.chooseTimeout(model.connection.timeoutS + 5) }) { Text("+") }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(trf("Reintentos tras un fallo de red: %d", model.connection.retries), Modifier.weight(1f), color = Forge.Text)
                OutlinedButton({ model.chooseRetries(model.connection.retries - 1) }) { Text("-") }
                OutlinedButton({ model.chooseRetries(model.connection.retries + 1) }) { Text("+") }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Avisar al instante mientras hay un trabajo (sin Google)"), Modifier.weight(1f), color = Forge.Text)
                Switch(model.listen, { model.chooseListen(it) })
            }
            Text(tr("Apagado por defecto. Mientras haya un trabajo, la app pregunta a su servidor cada pocos segundos aunque no esté a la vista; se apaga sola al terminar."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            if (Push.available()) {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Avisos aunque la app esté cerrada (Firebase)"), Modifier.weight(1f), color = Forge.Text)
                    Switch(model.push, { model.choosePush(it) })
                }
                Text(tr("Apagado por defecto. El servidor envía a través de Google solo qué ha pasado, sin nombres; hay que activarlo también en el servidor."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Buscar el servidor en la red local (mDNS)"), Modifier.weight(1f), color = Forge.Text)
                Switch(model.connection.mdns, { model.chooseMdns(it) })
            }
            Text(tr("Apagado por defecto. Lo que se encuentra solo se propone: nunca se conecta solo, y cualquier aparato de la red puede responder."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
        }
        Card {
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.Attachments) }.padding(vertical = 6.dp)) { Text(tr("Adjuntos de un archivo .eh3d"), color = Forge.Text) }
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.Help) }.padding(vertical = 6.dp)) { Text(tr("Ayuda"), color = Forge.Text) }
            Row(Modifier.fillMaxWidth().clickable { model.open(Page.About) }.padding(vertical = 6.dp)) { Text(tr("Acerca de"), color = Forge.Text) }
        }
    }
}

/** The update from the releases of this project on GitHub: look, download the APK (it is checked before Android is asked to install it) and install. */
@Composable
private fun UpdateBlock(state: AppUpdateState, updates: AppUpdateViewModel) {
    when (state) {
        AppUpdateState.Idle -> OutlinedButton({ updates.checkForUpdate() }) { Text(tr("Buscar actualizaciones")) }
        AppUpdateState.Checking -> Text(tr("Buscando…"), color = Forge.Dim)
        AppUpdateState.UpToDate -> { Text(tr("Está al día."), color = Forge.Green); OutlinedButton({ updates.checkForUpdate() }) { Text(tr("Buscar de nuevo")) } }
        is AppUpdateState.Available -> {
            Text(trf("Hay una versión nueva: %s", state.update.version.toString()), color = Forge.Amber)
            if (state.update.notes.isNotBlank()) Text(state.update.notes.take(600), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            Button({ updates.downloadAndInstall(state.update) }) { Text(tr("Descargar e instalar")) }
        }
        is AppUpdateState.Downloading -> Text(trf("Descargando… %s", state.progress?.let { "$it %" } ?: ""), color = Forge.Amber)
        is AppUpdateState.InstallPermissionRequired -> {
            Text(tr("Android pide permitir la instalación desde esta aplicación (una sola vez)."), color = Forge.Text)
            Button({ updates.openInstallPermissionSettings() }) { Text(tr("Abrir el ajuste")) }
        }
        AppUpdateState.Installing -> Text(tr("Abriendo el instalador de Android…"), color = Forge.Amber)
        is AppUpdateState.Failed -> { Text(state.message, color = Forge.Danger); OutlinedButton({ updates.checkForUpdate() }) { Text(tr("Reintentar")) } }
    }
}

@Composable
fun LanguagePage(model: Eh3dViewModel) {
    val context = LocalContext.current
    // the list scrolls on a small phone screen.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
        Text(tr("Idioma"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        Tr.languages.forEach { (code, name) ->
            Row(Modifier.fillMaxWidth().clickable { Tr.choose(context, code) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(Tr.language == code, { Tr.choose(context, code) })
                Text(name, color = Forge.Text)
            }
        }
    }
}

@Composable
fun ThemePage(model: Eh3dViewModel) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
        Text(tr("Tema"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        ThemeId.entries.forEach { theme ->
            Row(Modifier.fillMaxWidth().clickable { Forge.choose(context, theme) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(Forge.theme == theme, { Forge.choose(context, theme) })
                Text(themeName(theme), color = Forge.Text)
            }
        }
    }
}

@Composable
fun HelpPage(model: Eh3dViewModel) {
    var topic by remember { mutableIntStateOf(0) }
    val topics = listOf(
        tr("Empezar") to tr("Escriba la dirección del servidor EH3D-SERVER (la de su red, por ejemplo la de la CM5) y el puerto 18200, y pulse Conectar. Si el servidor aún no tiene usuarios, la app pide el código de alta que aparece en su consola y crea el primer administrador. Después inicie sesión."),
        tr("Máquinas") to tr("La pantalla Máquinas muestra cada máquina del taller: libre, trabajando o esperando al operario, con el progreso del trabajo y lo que queda. Pulse una máquina para seguirla en tiempo real."),
        tr("Parada de emergencia") to tr("El botón rojo para la máquina: se cancela su trabajo, el husillo y los motores se apagan. Pide una segunda pulsación para evitar paradas accidentales. Puede pararla cualquier usuario que haya entrado, también el que solo puede ver. La app da una parada por confirmada solo cuando el servidor lo dice. No sustituye a la seta de emergencia física de la máquina."),
        tr("Visor 2D y 3D") to tr("Muestra la placa, los agujeros (un anillo hasta que se taladran, rellenos después) y las trayectorias (tenues hasta que se cortan). El anillo verde marca dónde está el cabezal; es una estimación a partir de los pasos hechos que informa el servidor. En 3D, arrastre para girar y toque dos veces para volver."),
        tr("Cabezal y cámara") to tr("Si la máquina tiene un nodo de cabezal (EH3D-NODE-BUNGARD-AUX) verá su cámara, las vueltas y la temperatura del husillo y la salida de protección, y podrá medir la altura de la mesa con el láser."),
        tr("Trabajos") to tr("La pestaña Trabajos lista los trabajos del servidor. Un trabajo nunca arranca solo y desde el móvil no se inicia, no se reanuda ni se confirma: eso se hace en Studio o en el panel de la máquina. Desde el móvil puede pausarlo, pararlo, cancelarlo y borrarlo."),
        tr("Preparar un trabajo") to tr("En una máquina libre pulse Preparar trabajo. Elija qué se hace (taladrado, fresado, ambos o un programa de G-code) y el archivo del teléfono; el servidor lo planea y la app muestra las herramientas con su recuento. Apague las que no quiera hacer, o pulse Empezar aquí en una herramienta para omitir las anteriores en el orden del trabajo. Pulse Enviar retenido: el trabajo (con Ambos, los dos) queda retenido en la cola y se inicia en Studio o en el panel de la máquina. Un programa de G-code que falló o se paró se puede continuar desde su línea y el trabajo nuevo también queda retenido; al reanudarlo allí, la máquina vuelve sola al punto donde se paró y arranca el husillo si el programa lo tenía encendido; el refrigerante solo vuelve si activa esa opción."),
        tr("Impresoras 3D") to tr("La página de inicio muestra, solo para leer, las impresoras 3D que vigila el servidor: estado, temperaturas, progreso, tiempo restante, capa y alertas. Lo que una impresora no dice aparece como desconocido. Desde el teléfono no se les puede enviar nada. Si el servidor tiene la lista apagada, no aparece nada."),
        tr("Adjuntos") to tr("En Más, Adjuntos de un archivo .eh3d: elija un proyecto guardado en el teléfono y verá sus hojas de datos, manuales y demás archivos. Los textos y las imágenes se ven dentro de la app; de lo demás se guarda una copia, y la app pregunta antes si puede ser peligroso. No se ejecuta nada y no se usa el servidor."),
        tr("Actualizar") to tr("En Más, Actualización desde GitHub: la app mira la última versión publicada de este proyecto, descarga el APK, comprueba que es de este mismo paquete y de la misma firma y se lo entrega al instalador de Android. Nunca instala nada sin su permiso."),
    )
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
        Text(tr("Ayuda"), style = MaterialTheme.typography.headlineSmall, color = Forge.Text)
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(topics) { i, t -> FilterChip(topic == i, { topic = i }, { Text(t.first) }) }
        }
        Card { Title(topics[topic].first); Text(topics[topic].second, color = Forge.Text) }
    }
}

@Composable
fun AboutPage(model: Eh3dViewModel) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ model.back() }) { Text("‹ " + tr("Volver")) }
        Card {
            Text("EH3D", style = MaterialTheme.typography.headlineMedium, color = Forge.Amber)
            Text(tr("Control de máquinas"), color = Forge.Text)
            Text(trf("Versión %s", BuildConfig.VERSION_NAME), color = Forge.Dim)
            Text(tr("Vigila y para las máquinas Bungard del taller a través de EH3D-SERVER. Es independiente: no está hecha, avalada ni respaldada por Bungard Elektronik."), color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            Text("JuanenRac · Electro Hobby 3D · GPL-3.0-or-later", color = Forge.Dim, style = MaterialTheme.typography.bodySmall)
            Text("github.com/JuanenRac/EH3D-ANDROID-CONTROL", color = Forge.Amber, style = MaterialTheme.typography.bodySmall)
        }
    }
}
