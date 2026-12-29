// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/PushEvent.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - what a message of the server through Firebase can say. Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

enum class PushEvent { Waiting, Failed, Finished, NodeCertificate }

/** The event of the `eh3d` field of a message; anything else says nothing. */
fun pushEvent(word: String?): PushEvent? = when (word) {
    "waiting" -> PushEvent.Waiting
    "failed" -> PushEvent.Failed
    "finished" -> PushEvent.Finished
    "node_certificate" -> PushEvent.NodeCertificate
    else -> null
}
