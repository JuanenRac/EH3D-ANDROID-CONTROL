// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/ServerEndpoint.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL — safe endpoint parsing.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import java.net.URI

data class ServerEndpoint(val origin: String) {
    companion object {
        /** Builds the normal private-LAN HTTP origin entered by an operator. */
        fun fromHostAndPort(hostInput: String, portInput: String): ServerEndpoint? {
            val source = hostInput.trim()
            val scheme = if (source.startsWith("https://", ignoreCase = true)) "https" else "http"
            // only plain digits are a port: toIntOrNull also reads the digits of other scripts (the iPhone app does not)
            val port = portNumber(portInput.trim()) ?: return null
            val authority = withoutScheme(source).substringBefore('/')
            // the colons of a bracketed IPv6 address are part of it: a port comes after the closing bracket
            val hostEnd = if (authority.startsWith("[")) authority.indexOf(']') + 1 else authority.indexOf(':').let { if (it < 0) authority.length else it }
            val after = authority.substring(hostEnd)
            // a port written with the address has to be the one of the port field: another one is never replaced in silence
            if (after.isNotEmpty() && after != ":" && (after.first() != ':' || portNumber(after.drop(1)) != port)) return null
            return parse("${scheme}://${authority.substring(0, hostEnd)}:${port}")
        }

        private fun portNumber(text: String): Int? = text.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }?.toIntOrNull()?.takeIf { it in 1..65535 }

        /**
         * What the two fields of the entry screen show for a saved address. The scheme is written when it is https, so the field still says how the password travels.
         */
        fun entryFields(origin: String): Pair<String, String> {
            if (origin.isBlank()) return "" to "18200"
            val secure = origin.startsWith("https://", ignoreCase = true)
            val rest = withoutScheme(origin)
            val withPort = PORT_AT_END.matchEntire(rest)
            val host = withPort?.groupValues?.get(1) ?: rest
            val port = withPort?.groupValues?.get(2) ?: if (secure) "443" else "80"
            return (if (secure) "https://$host" else host) to port
        }

        /**
         * Where the password goes: the saved address only while the fields still show it, else the address they name. Null when they name none, and then nothing is sent:
         * never a fall back to another server than the one typed.
         */
        fun signInOrigin(hostInput: String, portInput: String, saved: String): String? {
            if (parse(saved) != null && entryFields(saved) == (hostInput.trim() to portInput.trim())) return saved
            return fromHostAndPort(hostInput, portInput)?.origin
        }

        /**
         * True when what the person typed names a place outside the home network but does not ask for a secure connection: a public address or a name without "https://".
         * The app refuses to send the password that way, and the sign-in explains it instead of just staying disabled.
         */
        fun needsSecureConnection(hostInput: String): Boolean {
            val source = hostInput.trim()
            if (source.isEmpty() || source.startsWith("https://", ignoreCase = true)) return false
            val host = withoutScheme(source).substringBefore('/').substringBefore(':')
            return host.isNotEmpty() && !isPrivateLanHost(host)
        }

        /**
         * True when what the person typed is a public IPv4 address (not a name, not an address of the house): such an address stops working the day the operator changes it, and the sign-in says so
         * and suggests a name that follows the house (dynamic DNS).
         */
        fun usesPublicIpAddress(hostInput: String): Boolean {
            val source = hostInput.trim()
            if (source.isEmpty()) return false
            val host = withoutScheme(source).substringBefore('/').substringBefore(':')
            return IPV4.matches(host) && !isPrivateLanHost(host)
        }

        /** True when the address is plain HTTP: the password would cross the network in clear text, so the person is told and asked before it is sent. */
        fun isPlain(origin: String): Boolean = origin.startsWith("http://", ignoreCase = true)

        /** What was typed without its `http://` or `https://`, whatever the case (`HTTP://` is the same scheme; the iPhone app reads it so too). */
        private fun withoutScheme(source: String): String = source.replaceFirst(SCHEME, "")

        private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)

        private val PORT_AT_END = Regex("""^(.*):(\d+)$""")

        // No leading zeros: some resolvers read "010.0.0.1" as octal, i.e. the public address 8.0.0.1.
        private val IPV4 = Regex("""^(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}$""")

        /**
         * Plain HTTP is allowed only to a private-LAN or loopback address. The host must be an IPv4 literal
         * (or "localhost"): a name such as "10.attacker.example" merely starts like a private address and
         * would send the password in clear text to the public internet.
         */
        internal fun isPrivateLanHost(host: String): Boolean {
            if (host == "localhost") return true
            if (!IPV4.matches(host)) return false
            val octets = host.split('.').map { it.toInt() }
            return octets[0] == 127 || octets[0] == 10 || (octets[0] == 192 && octets[1] == 168) || (octets[0] == 172 && octets[1] in 16..31)
        }

        fun parse(value: String): ServerEndpoint? = try {
            val uri = URI(value.trim())
            val host = uri.host ?: return null
            // a port that does not exist is not an address (java.net.URI reads any number)
            if (uri.port != -1 && uri.port !in 1..65535) return null
            val accepted = uri.scheme == "https" || (uri.scheme == "http" && isPrivateLanHost(host))
            // an address is an origin: a path after it (other than the slash) is not part of it, and the iPhone app refuses it
            val bare = uri.rawPath.isNullOrEmpty() || uri.rawPath == "/"
            if (!accepted || !bare || uri.userInfo != null || uri.query != null || uri.fragment != null) null
            else ServerEndpoint("${uri.scheme}://${host}" + if (uri.port == -1) "" else ":${uri.port}")
        } catch (_: Exception) { null }
    }
}
