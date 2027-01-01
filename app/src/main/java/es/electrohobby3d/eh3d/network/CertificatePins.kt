// =============================================================================
// EH3D-ANDROID-CONTROL - network/CertificatePins.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
package es.electrohobby3d.eh3d.network

import android.content.Context
import java.net.HttpURLConnection
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/** A new key of [host] in a chain the system trusts, waiting for the person to accept it. */
data class RenewedCertificate(val host: String, val pin: String)

/** What is decided about the chain of certificates a secure server shows (the same rules as the iPhone app's `PinStore.decide`). */
sealed interface PinDecision {
    /** The chain holds a key already pinned for this server. */
    data object Trusted : PinDecision
    /** Nothing is pinned yet and the system already trusts the chain: this pin is kept for next time. */
    data class FirstUse(val pin: String) : PinDecision
    /** The key changed, the server was already seen with a certificate the system trusts and the system trusts the new one: refused until the person accepts it, with no pairing again. */
    data class Renewed(val pin: String) : PinDecision
    /** A pin exists and nothing in the chain matches it: the connection is refused and the person told. */
    data object Mismatch : PinDecision
    /** Nothing is pinned and the system does not trust the chain either (a private authority): refused until that key is paired. */
    data class UnknownAuthority(val pin: String) : PinDecision
}

/**
 * The pins kept for each server, as the base64 SHA-256 of the public key (SPKI) of a certificate; a server keeps at most four, the newest last. [get], [put] and [remove] are the storage
 * (the preferences of the app, a map in the tests).
 */
class PinStore(private val get: (String) -> String?, private val put: (String, String) -> Unit, private val remove: (String) -> Unit) {
    private fun key(host: String) = "pin_" + host.lowercase()
    private fun publicKey(host: String) = "pinpublic_" + host.lowercase()

    /** Whether a kept key of [host] has been seen in a chain the system trusts: only then is a renewed certificate accepted. */
    fun isPublic(host: String): Boolean = get(publicKey(host)) != null

    /** Records what [isPublic] answers. */
    fun markPublic(host: String) = put(publicKey(host), "1")

    /** The next certificate of [host] is judged by its kept keys only, until one is seen again in a chain the system trusts. */
    fun unmarkPublic(host: String) = remove(publicKey(host))

    fun pins(host: String): List<String> = get(key(host)).orEmpty().split(',').filter { it.isNotEmpty() }

    fun add(pin: String, host: String) {
        val clean = pin.trim()
        if (!isWellFormed(clean)) return
        val list = pins(host).filter { it != clean } + clean
        put(key(host), list.takeLast(4).joinToString(","))
    }

    fun clear(host: String) { remove(key(host)); unmarkPublic(host) }

    /** Whether [decision] lets the connection go on, keeping what has to be kept. A renewed certificate does not: nothing of it is kept until a person accepts it ([accept]). */
    fun take(host: String, decision: PinDecision, systemTrusts: Boolean): Boolean = when (decision) {
        PinDecision.Trusted -> { if (systemTrusts) markPublic(host); true }
        is PinDecision.FirstUse -> { add(decision.pin, host); markPublic(host); true }
        is PinDecision.Renewed, PinDecision.Mismatch, is PinDecision.UnknownAuthority -> false
    }

    /** The person accepted the new certificate that was shown: its key is kept too. */
    fun accept(shown: RenewedCertificate) = add(shown.pin, shown.host)

    /**
     * Decides about a chain: [chainPins] are the pins of every certificate the server showed, the leaf first; [systemTrusts] is the answer of the system's own check; [verifiedPins] are the
     * pins of the certificates the chain was proved to lead to when the system does not trust it (null: not checked, in the tests).
     */
    fun decide(host: String, chainPins: List<String>, systemTrusts: Boolean, verifiedPins: List<String>? = null): PinDecision {
        val kept = pins(host)
        val matches = usable(chainPins, systemTrusts, verifiedPins).any { it in kept }
        if (matches) return PinDecision.Trusted
        val first = chainPins.firstOrNull() ?: return PinDecision.Mismatch
        // a chain the system does not trust (self-signed, private authority) never replaces a kept key, and neither does a public one for a server never seen with such a chain
        if (kept.isNotEmpty()) return if (systemTrusts && isPublic(host)) PinDecision.Renewed(chainPins.getOrNull(1) ?: first) else PinDecision.Mismatch
        // a public chain pins the issuer of the leaf (not the root, which signs for everybody); a private one pins the installation's own authority, the top of what the server shows
        return if (systemTrusts) PinDecision.FirstUse(chainPins.getOrNull(1) ?: first)
        else PinDecision.UnknownAuthority(chainPins.last())
    }

    companion object {
        /** A SHA-256 in base64 is 44 characters with one "=" at the end. */
        fun isWellFormed(pin: String): Boolean =
            pin.length == 44 && pin.endsWith("=") && pin.dropLast(1).all { (it in 'a'..'z') || (it in 'A'..'Z') || (it in '0'..'9') || it == '+' || it == '/' }

        fun usable(chainPins: List<String>, systemTrusts: Boolean, verified: List<String>?): List<String> =
            if (systemTrusts || verified == null) chainPins else chainPins.filter { it in verified }

        /** The base64 SHA-256 of the SubjectPublicKeyInfo of [certificate]: the usual pin. */
        fun spkiPin(certificate: X509Certificate): String =
            Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(certificate.publicKey.encoded))

        /** The pin a QR code of EH3D-STUDIO carries: `eh3d-pin:<base64>` or `eh3d-pin:<host>:<base64>`; null for anything else. */
        fun parseQr(text: String): Pair<String?, String>? {
            val source = text.trim()
            if (!source.startsWith("eh3d-pin:")) return null
            val rest = source.removePrefix("eh3d-pin:")
            if (isWellFormed(rest)) return null to rest
            val split = rest.lastIndexOf(':')
            if (split <= 0) return null
            val host = rest.substring(0, split)
            val pin = rest.substring(split + 1)
            return if (isWellFormed(pin)) host to pin else null
        }
    }
}

/**
 * The trust of the app in the certificate of its server: the system's own authorities (never the ones a person installed on the phone), plus the pin of the key kept the first time for each
 * server; a chain that the system does not trust is accepted only when it leads to a key already paired for that server; a new key in a chain the system trusts, for a server
 * already seen with such a chain (a renewed public certificate), is refused until the person accepts it. The host name is still checked by HttpsURLConnection.
 */
object ServerTrust {
    /** The switch of the pinning (on by default): off, a secure connection is judged by the authorities of the system only and no key of a server is kept. */
    const val PIN_SWITCH = "pin_server_key"
    const val PIN_BY_DEFAULT = true

    @Volatile private var store: PinStore? = null
    @Volatile private var mismatchHost: String? = null
    @Volatile private var unpairedHost: String? = null
    @Volatile private var renewed: RenewedCertificate? = null
    /** Told of a new certificate that waits for the person; called from the thread of the connection. */
    @Volatile var onRenewed: ((RenewedCertificate) -> Unit)? = null
    @Volatile var pinning: Boolean = PIN_BY_DEFAULT
        private set
    @Volatile private var keep: (Boolean) -> Unit = {}

    fun init(context: Context) {
        val preferences = context.applicationContext.getSharedPreferences("eh3d-control", Context.MODE_PRIVATE)
        store = PinStore({ preferences.getString(it, null) }, { k, v -> preferences.edit().putString(k, v).apply() }, { preferences.edit().remove(it).apply() })
        pinning = preferences.getBoolean(PIN_SWITCH, PIN_BY_DEFAULT)
        keep = { value -> preferences.edit().putBoolean(PIN_SWITCH, value).apply() }
    }

    /** Turns the pinning on or off (the switch of the settings). */
    fun choosePinning(value: Boolean) { pinning = value; keep(value) }

    /** Pairs the server at [host] with the key of a QR code of Studio (`eh3d-pin:...`): from then on its certificate is accepted only with that key. False when the text is not a pin, or names another host. */
    fun pair(host: String, qrText: String): Boolean {
        val pins = store ?: return false
        val (named, pin) = PinStore.parseQr(qrText) ?: return false
        if (host.isBlank() || (named != null && !named.equals(host, ignoreCase = true))) return false
        pins.add(pin, host)
        // a key paired by hand is the only one accepted until it has been seen in a chain the system trusts
        pins.unmarkPublic(host)
        return pins.pins(host).contains(pin)
    }

    /** The keys kept for [host]. */
    fun pinsOf(host: String): List<String> = store?.pins(host).orEmpty()

    /** Forgets the keys of [host]: the next secure connection pins again the first time. */
    fun forget(host: String) { store?.clear(host) }

    /** True once after a connection was refused because the certificate did not match the pin (or came from an authority nobody paired). */
    fun takeMismatch(): Boolean { val had = mismatchHost != null; mismatchHost = null; return had }

    /** True once after a connection was refused because nobody paired the authority of its certificate and nothing was kept for that server: it has to be paired, nothing changed. */
    fun takeUnpaired(): Boolean { val had = unpairedHost != null; unpairedHost = null; return had }

    /** The person accepted [shown]: true when it is still the certificate that waits, and its key is kept. */
    fun acceptRenewed(shown: RenewedCertificate): Boolean {
        val pins = store ?: return false
        if (shown != renewed) return false
        pins.accept(shown)
        renewed = null
        return true
    }

    /** Gives a secure [connection] to [host] the pinned trust; a plain one is left as it is (the app only lets plain HTTP go to a private address). */
    fun prepare(connection: HttpURLConnection, host: String) {
        if (!pinning) return
        val pins = store ?: return
        if (connection is HttpsURLConnection) connection.sslSocketFactory = factory(pins, host)
    }

    /** The same trust for a socket of its own (the streams of events). */
    fun socketFactory(host: String): SSLSocketFactory = store?.takeIf { pinning }?.let { factory(it, host) } ?: SSLSocketFactory.getDefault() as SSLSocketFactory

    private fun systemManager(keyStore: KeyStore?): X509TrustManager {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(keyStore)
        return factory.trustManagers.filterIsInstance<X509TrustManager>().first()
    }

    private fun factory(pins: PinStore, host: String): SSLSocketFactory {
        val system = systemManager(null)
        val manager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = throw CertificateException("no client certificates")
            override fun getAcceptedIssuers(): Array<X509Certificate> = system.acceptedIssuers
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val certificates = chain.orEmpty().toList()
                if (certificates.isEmpty()) throw CertificateException("empty chain")
                val systemTrusts = runCatching { system.checkServerTrusted(chain, authType) }.isSuccess
                val hashes = certificates.map(PinStore::spkiPin)
                // when the system does not trust the chain, a pin only counts for a certificate that the chain really leads to
                var verified: List<String>? = null
                if (!systemTrusts) {
                    verified = emptyList()
                    val kept = pins.pins(host)
                    for ((index, certificate) in certificates.withIndex()) {
                        if (hashes[index] !in kept) continue
                        if (leadsTo(chain, authType, certificate)) { verified = listOf(hashes[index]); break }
                    }
                }
                val decision = pins.decide(host, hashes, systemTrusts, verified)
                if (!pins.take(host, decision, systemTrusts)) {
                    mismatchHost = null
                    unpairedHost = null
                    if (decision is PinDecision.UnknownAuthority) unpairedHost = host else mismatchHost = host
                    if (decision is PinDecision.Renewed) RenewedCertificate(host, decision.pin).let { renewed = it; onRenewed?.invoke(it) }
                    throw CertificateException("the certificate of the server is not the one paired")
                }
            }
        }
        val context = SSLContext.getInstance("TLS")
        context.init(null, arrayOf(manager), null)
        return context.socketFactory
    }

    /** Checks the chain again with [anchor] as the only authority: true when the leaf is signed through the chain up to it and is in date. */
    private fun leadsTo(chain: Array<out X509Certificate>?, authType: String?, anchor: X509Certificate): Boolean = runCatching {
        val keyStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null); setCertificateEntry("anchor", anchor) }
        systemManager(keyStore).checkServerTrusted(chain, authType)
    }.isSuccess
}
