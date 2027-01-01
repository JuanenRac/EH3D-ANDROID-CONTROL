// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/Notifier.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the notices of the phone: a machine that waits for the operator or stops. Shown only while the app watches the server, and only if the person allowed notices.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import es.electrohobby3d.eh3d.model.Notice
import es.electrohobby3d.eh3d.model.NoticeKind

object Notifier {
    private const val CHANNEL = "machines"
    /** Whether the notices appear on the locked screen with the machine and what happened; off, which is the default, the locked screen only says that a machine needs attention. */
    const val LOCK_SCREEN_SWITCH = "notices_on_lock_screen"
    const val LOCK_SCREEN_BY_DEFAULT = false
    /** The one generic notice shown on the locked screen while the switch is off. */
    const val GENERIC_ID = 0x45483344

    /** The visibility of a notice on the locked screen for the switch. */
    fun lockScreenVisibility(show: Boolean): Int = if (show) NotificationCompat.VISIBILITY_PUBLIC else NotificationCompat.VISIBILITY_SECRET

    /** The notice for a change of the fleet (the same text whether the app watches or the periodic job does). */
    fun showNotice(context: Context, n: Notice) = show(
        context, n.machineId.hashCode(), n.machineName,
        when (n.kind) {
            NoticeKind.Waiting -> tr("Espera al operario: confirme el paso en la máquina.")
            NoticeKind.Ended -> tr("El trabajo ha terminado o se ha detenido.")
            NoticeKind.Failed -> tr("El trabajo ha fallado.")
            NoticeKind.Alarm -> tr("La máquina está en alarma o en error: mírela.")
        },
    )

    fun show(context: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, tr("Máquinas"), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 0, Intent(context, Eh3dActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val show = context.getSharedPreferences("eh3d-control", Context.MODE_PRIVATE).getBoolean(LOCK_SCREEN_SWITCH, LOCK_SCREEN_BY_DEFAULT)
        manager.notify(id, NotificationCompat.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(text).setContentIntent(open).setAutoCancel(true)
            .setVisibility(lockScreenVisibility(show)).build())
        // A secret notice shows nothing on the locked screen, whatever the settings of the phone, so this one says that something waits.
        if (!show) manager.notify(GENERIC_ID, NotificationCompat.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("EH3D").setContentText(tr("Una máquina necesita atención.")).setContentIntent(open).setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setSilent(true).build())
    }
}
