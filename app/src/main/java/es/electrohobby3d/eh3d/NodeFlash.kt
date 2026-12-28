// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/NodeFlash.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d

import es.electrohobby3d.eh3d.model.CheckedImage

/** The update of one node while it is prepared. It holds no password and no code. */
class NodeFlash(
    val node: String, val imageName: String = "", val image: ByteArray? = null, val signatureName: String = "", val signature: String = "",
    val checked: CheckedImage? = null, val certificate: String? = null, val busy: Boolean = false, val done: Boolean = false, val error: String? = null,
) {
    fun copy(
        imageName: String = this.imageName, image: ByteArray? = this.image, signatureName: String = this.signatureName, signature: String = this.signature,
        checked: CheckedImage? = this.checked, certificate: String? = this.certificate, busy: Boolean = this.busy, done: Boolean = this.done, error: String? = this.error,
    ) = NodeFlash(node, imageName, image, signatureName, signature, checked, certificate, busy, done, error)
}
