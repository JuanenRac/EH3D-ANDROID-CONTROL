// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/update/SshSignature.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - checks an OpenSSH signature (`ssh-keygen -Y sign`) made with the Ed25519 key of the EH3D releases. Only verification, only the public key.
// Android has no Ed25519 of its own before version 13, so the check is here (RFC 8032): every value in it is public, so nothing has to run in constant time.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.update

import java.math.BigInteger
import java.security.MessageDigest
import java.util.Base64

/** The signature of a file, as `ssh-keygen -Y verify` checks it. Whatever cannot be read, or is not exactly what is expected, is a refusal. */
object SshSignature {
    /** The public key of the EH3D releases, in the form `ssh-keygen` writes it (SHA256:yUsqDokXpCjmjnMQZIe1rTF3a7xAejiP9KhRLI5hqKo). */
    const val RELEASE_KEY = "AAAAC3NzaC1lZDI1NTE5AAAAILidTpyj1I0Eegn/A2tt+ATI9kbY74PhtPxKbQfszYHl"

    /** The namespace the releases are signed in: a signature made for another purpose with the same key does not count. */
    const val NAMESPACE = "eh3d-release"

    private const val MAGIC = "SSHSIG"
    private const val BEGIN = "-----BEGIN SSH SIGNATURE-----"
    private const val END = "-----END SSH SIGNATURE-----"
    private const val TYPE = "ssh-ed25519"

    /** True only when [armored] is a signature of exactly [message], in [namespace], by the key [trustedKey]. */
    fun verify(message: ByteArray, armored: String, trustedKey: String = RELEASE_KEY, namespace: String = NAMESPACE): Boolean = runCatching {
        val trusted = Base64.getDecoder().decode(trustedKey)
        val blob = Reader(decodeArmor(armored) ?: return false)
        if (!blob.bytes(MAGIC.length).contentEquals(MAGIC.toByteArray())) return false
        if (blob.number() != 1L) return false
        val publicKey = blob.string()
        val signedNamespace = blob.string()
        val reserved = blob.string()
        val algorithm = blob.string()
        val signature = Reader(blob.string())
        if (!blob.atEnd() || !publicKey.contentEquals(trusted) || !signedNamespace.contentEquals(namespace.toByteArray())) return false
        val digest = when (String(algorithm, Charsets.US_ASCII)) {
            "sha512" -> "SHA-512"
            "sha256" -> "SHA-256"
            else -> return false
        }
        val key = Reader(publicKey)
        if (String(key.string(), Charsets.US_ASCII) != TYPE) return false
        val point = key.string()
        if (String(signature.string(), Charsets.US_ASCII) != TYPE) return false
        val value = signature.string()
        if (!key.atEnd() || !signature.atEnd() || point.size != 32 || value.size != 64) return false
        val signed = MAGIC.toByteArray() + text(signedNamespace) + text(reserved) + text(algorithm) + text(MessageDigest.getInstance(digest).digest(message))
        Ed25519.verify(point, signed, value)
    }.getOrDefault(false)

    private fun decodeArmor(armored: String): ByteArray? {
        val text = armored.trim()
        if (!text.startsWith(BEGIN) || !text.endsWith(END) || text.length < BEGIN.length + END.length) return null
        return Base64.getDecoder().decode(text.substring(BEGIN.length, text.length - END.length).filterNot { it.isWhitespace() })
    }

    /** A string of the SSH wire format: its length in four bytes and its bytes. */
    private fun text(bytes: ByteArray): ByteArray = byteArrayOf((bytes.size ushr 24).toByte(), (bytes.size ushr 16).toByte(), (bytes.size ushr 8).toByte(), bytes.size.toByte()) + bytes

    /** Reads the SSH wire format; a length that does not fit throws, which [verify] turns into a refusal. */
    private class Reader(private val data: ByteArray) {
        private var at = 0
        fun bytes(count: Int): ByteArray {
            require(count >= 0 && count <= data.size - at)
            return data.copyOfRange(at, at + count).also { at += count }
        }
        fun number(): Long = bytes(4).fold(0L) { sum, b -> (sum shl 8) or (b.toLong() and 0xff) }
        fun string(): ByteArray = number().let { require(it <= data.size); bytes(it.toInt()) }
        fun atEnd() = at == data.size
    }
}

/** Ed25519 verification (RFC 8032), in extended coordinates. */
internal object Ed25519 {
    private val TWO = BigInteger.valueOf(2)
    private val P = BigInteger.ONE.shiftLeft(255) - BigInteger.valueOf(19)
    private val L = BigInteger.ONE.shiftLeft(252) + BigInteger("27742317777372353535851937790883648493")
    private val D = (BigInteger.valueOf(-121665) * BigInteger.valueOf(121666).modInverse(P)).mod(P)
    private val D2 = (D * TWO).mod(P)
    private val SQRT_MINUS_ONE = TWO.modPow((P - BigInteger.ONE).shiftRight(2), P)

    private class Point(val x: BigInteger, val y: BigInteger, val z: BigInteger, val t: BigInteger) {
        /** The unified addition of the curve: it also doubles. */
        operator fun plus(o: Point): Point {
            val a = ((y - x) * (o.y - o.x)).mod(P)
            val b = ((y + x) * (o.y + o.x)).mod(P)
            val c = (t * D2 * o.t).mod(P)
            val d = (z * o.z * TWO).mod(P)
            val e = b - a
            val f = d - c
            val g = d + c
            val h = b + a
            return Point((e * f).mod(P), (g * h).mod(P), (f * g).mod(P), (e * h).mod(P))
        }

        operator fun times(scalar: BigInteger): Point {
            var sum = ZERO
            for (bit in scalar.bitLength() - 1 downTo 0) {
                sum += sum
                if (scalar.testBit(bit)) sum += this
            }
            return sum
        }

        fun negated() = Point((P - x).mod(P), y, z, (P - t).mod(P))

        fun encoded(): ByteArray {
            val inverse = z.modInverse(P)
            var value = (y * inverse).mod(P)
            if ((x * inverse).mod(P).testBit(0)) value = value.setBit(255)
            return ByteArray(32) { value.shiftRight(8 * it).toInt().toByte() }
        }
    }

    private val ZERO = Point(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)
    private val BASE: Point by lazy {
        val y = (BigInteger.valueOf(4) * BigInteger.valueOf(5).modInverse(P)).mod(P)
        checkNotNull(decode(ByteArray(32) { y.shiftRight(8 * it).toInt().toByte() }))
    }

    private fun number(littleEndian: ByteArray) = BigInteger(1, littleEndian.reversedArray())

    private fun decode(bytes: ByteArray): Point? {
        val value = number(bytes)
        val sign = value.testBit(255)
        val y = value.clearBit(255)
        if (y >= P) return null
        val yy = (y * y).mod(P)
        val u = (yy - BigInteger.ONE).mod(P)
        val v = (D * yy + BigInteger.ONE).mod(P)
        val v3 = (v * v * v).mod(P)
        val v7 = (v3 * v3 * v).mod(P)
        var x = (u * v3 * (u * v7).modPow((P - BigInteger.valueOf(5)).shiftRight(3), P)).mod(P)
        val check = (v * x * x).mod(P)
        if (check != u) {
            if (check != (P - u).mod(P)) return null
            x = (x * SQRT_MINUS_ONE).mod(P)
        }
        if (x.signum() == 0 && sign) return null
        if (x.testBit(0) != sign) x = P - x
        return Point(x, y, BigInteger.ONE, (x * y).mod(P))
    }

    fun verify(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean {
        if (publicKey.size != 32 || signature.size != 64) return false
        val a = decode(publicKey) ?: return false
        val r = signature.copyOfRange(0, 32)
        val s = number(signature.copyOfRange(32, 64))
        if (s >= L) return false
        val hash = MessageDigest.getInstance("SHA-512")
        hash.update(r)
        hash.update(publicKey)
        hash.update(message)
        val k = number(hash.digest()).mod(L)
        return (BASE * s + a.negated() * k).encoded().contentEquals(r)
    }
}
