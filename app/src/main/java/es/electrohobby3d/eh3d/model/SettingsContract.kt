// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/SettingsContract.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the settings of the server drawn from its contract (`GET /api/v1/settings/contract`, docs/settings-contract.json and docs/CLIENT_SYNC.md of EH3D-SERVER).
// The server lists every key of `server.cfg` with its group, type, range, default, unit, whether a change applies at once or after a restart, the route that writes it, the role it needs,
// whether it is a secret, its risk and its label, help and warning in eight languages. The app keeps a copy of that file (assets/settings-contract.json, checked by tools/sync_settings_contract.py)
// for when the live one cannot be read; the page then shows it read-only. Nothing here holds a secret: the value of a secret key is never asked for, shown or written. The rules are the ones of
// EH3D-STUDIO (src/services/settingscontract.ts); the iPhone app has the same file, the same texts and the same rules.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import es.electrohobby3d.eh3d.network.ApiException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

/** The version of the document that the app understands. */
const val CONTRACT_SCHEMA = "eh3d.settings.contract/1"

/** The languages of the texts of the contract; every other language of the app reads the English text (a variant reads its main language). */
val CONTRACT_LANGS: List<String> = listOf("en", "es", "de", "fr", "it", "ja", "zh", "pt")

/**
 * How a setting is written: `policy` (the security page, a route and a method), `api` (written in server.cfg by `PUT /settings/values`, in force after a restart) or `file` (only in server.cfg, no route).
 * [mode] is `any` (any value in the range) or `tighten_only` (a limit a client may only make stricter: with [stricter] `lower`, a value higher than the one in force is refused with `setting_not_stricter`).
 */
data class SettingWrite(val via: String, val method: String?, val path: String?, val file: String?, val mode: String? = null, val stricter: String? = null)

/** One setting of the server as its contract describes it. [default] and the values are plain: a boolean, a whole number (as a Long), a text or a list of them. */
data class Setting(
    val key: String, val group: String, val type: String, val default: Any?, val apply: String, val write: SettingWrite,
    val role: String?, val scope: String?, val confirmWhenLooser: Boolean, val secret: Boolean, val risk: String,
    val min: Long?, val max: Long?, val unit: String?, val maxLength: Int?, val format: String?, val choices: List<String>,
    val label: Map<String, String>, val help: Map<String, String>, val warning: Map<String, String>,
)

data class ContractGroup(val id: String, val label: Map<String, String>)

data class SettingsContract(val schema: String, val languages: List<String>, val groups: List<ContractGroup>, val settings: List<Setting>, val machines: List<MachinePlugin> = emptyList())

/** One setting of a machine of a plugin (section `machine_settings` of the contract). The app only shows it. [stricter] is `lower`, `higher`, `true`, `false`, the strict word of a list or null. */
data class MachineSetting(
    val key: String, val type: String, val default: Any?, val unit: String?, val stricter: String?, val secret: Boolean, val range: String,
    val label: Map<String, String>, val help: Map<String, String>,
)

data class MachinePlugin(val plugin: String, val title: Map<String, String>, val settings: List<MachineSetting>)

const val MACHINE_SCHEMA = "eh3d.machines.settings/1"

/**
 * The contract as the page holds it: where it came from, the values in force (none for the copy) and why the live one was not used (a code of the server, `unreachable`, `shape`, `newer`); null for a live one.
 * [live] is the full contract of an administrator; [light] is the copy of the app with the values of `GET /settings/values` (any login, read only); neither is the copy alone. For a light answer [hash] says
 * whether the list of settings of the server is the copy of the app, and the lists name the keys the server marks secret (never any value), keeps back, cut or changed through the security page.
 */
data class LoadedContract(
    val contract: SettingsContract, val live: Boolean, val values: Map<String, Any?>, val serverVersion: String?, val why: String?,
    val light: Boolean = false, val hash: HashState? = null, val secretKeys: List<String> = emptyList(), val hiddenKeys: List<String> = emptyList(),
    val truncatedKeys: List<String> = emptyList(), val overriddenKeys: List<String> = emptyList(),
    /** Saved in server.cfg and waiting for a restart (`pending_restart` of the full contract): the key and the value in the file; [values] keeps the running ones. */
    val pending: Map<String, Any?> = emptyMap(),
)

/** One group of the page: its id, its label and its settings in the order of the contract. */
data class SettingsGroup(val id: String, val label: Map<String, String>, val settings: List<Setting>)

/** The kind of control a setting is drawn with. Everything the page does not know how to edit is [Generic]: a read-only line with the value as the server gives it. */
enum class ControlKind { Switch, Number, Text, Select, ListOf, Generic }

/** What is wrong with what a person typed, before anything is sent. */
enum class Problem { Number, Text, Choice, Stricter }

/** What a person typed for a setting: the value to send, or what the app found wrong. */
sealed interface Typed {
    data class Ok(val value: Any?) : Typed
    data class Bad(val problem: Problem) : Typed
}

/** What became of a change that was sent. */
sealed interface SaveResult {
    /** The server took it; [restartRequired] says it is read when the server starts. */
    data class Saved(val restartRequired: Boolean) : SaveResult
    /** The value is looser than recommended: ask the person again and send it with `confirm_weak`. */
    data object NeedsWeakConfirm : SaveResult
    /** A change of the security page that the server only takes with the password (and the code) of the person: nothing was changed. */
    data object NeedsIdentity : SaveResult
    /** The server refused or could not be reached. */
    data class Refused(val error: ApiException) : SaveResult
}

private fun JSONObject.text(name: String): String? = if (has(name) && !isNull(name)) optString(name) else null
private fun JSONObject.whole(name: String): Long? = if (has(name) && !isNull(name) && opt(name) is Number) optLong(name) else null

private fun texts(o: JSONObject?): Map<String, String> {
    if (o == null) return emptyMap()
    val out = LinkedHashMap<String, String>()
    for (k in o.keys()) { val v = o.opt(k); if (v is String) out[k] = v }
    return out
}

/** A JSON value as plain data: null, a boolean, a Long, a Double, a text or a list. */
internal fun plainValue(v: Any?): Any? = when {
    v == null || v == JSONObject.NULL -> null
    v is JSONArray -> (0 until v.length()).map { plainValue(v.get(it)) }
    v is Int -> v.toLong()
    v is Long -> v
    v is Number -> v.toDouble().let { d -> if (d == Math.rint(d) && Math.abs(d) < 1e15) d.toLong() else d }
    v is Boolean || v is String -> v
    else -> v.toString()
}

private fun parseSetting(o: JSONObject): Setting? {
    val key = o.text("key") ?: return null
    if (key.isEmpty()) return null
    val write = o.optJSONObject("write") ?: return null
    val values = o.optJSONArray("values")
    return Setting(
        key = key, group = o.text("group").orEmpty(), type = o.text("type").orEmpty(), default = if (o.has("default")) plainValue(o.get("default")) else null,
        apply = o.text("apply") ?: "restart",
        write = SettingWrite(write.text("via").orEmpty(), write.text("method"), write.text("path"), write.text("file"), write.text("mode"), write.text("stricter")),
        role = o.text("role"), scope = o.text("scope"), confirmWhenLooser = o.optBoolean("confirm_when_looser", false), secret = o.optBoolean("secret", false),
        risk = o.text("risk") ?: "none", min = o.whole("min"), max = o.whole("max"), unit = o.text("unit"), maxLength = o.whole("max_length")?.toInt(), format = o.text("format"),
        choices = if (values == null) emptyList() else (0 until values.length()).map { values.get(it).toString() },
        label = texts(o.optJSONObject("label")), help = texts(o.optJSONObject("help")), warning = texts(o.optJSONObject("warning")),
    )
}

/** The contract in a JSON text, or null when it is not a contract the app can draw: another schema, no groups or settings, or a setting with no key or no `write`. */
fun parseContract(text: String): SettingsContract? {
    val root = try { JSONObject(text) } catch (_: Exception) { return null }
    if (root.text("schema") != CONTRACT_SCHEMA) return null
    val groups = root.optJSONArray("groups") ?: return null
    val settings = root.optJSONArray("settings") ?: return null
    val parsed = ArrayList<Setting>()
    for (i in 0 until settings.length()) parsed += parseSetting(settings.optJSONObject(i) ?: return null) ?: return null
    val listed = (0 until groups.length()).mapNotNull { groups.optJSONObject(it) }.mapNotNull { g -> g.text("id")?.let { ContractGroup(it, texts(g.optJSONObject("label"))) } }
    val languages = root.optJSONArray("languages")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
    return SettingsContract(CONTRACT_SCHEMA, languages, listed, parsed, parseMachines(root.optJSONObject("machine_settings")))
}

/** The settings of the machines of each plugin; empty when the contract has none (an older server) or another schema. A setting that is not well formed is left out. */
private fun parseMachines(section: JSONObject?): List<MachinePlugin> {
    if (section == null || section.text("schema") != MACHINE_SCHEMA) return emptyList()
    val plugins = section.optJSONArray("plugins") ?: return emptyList()
    return (0 until plugins.length()).mapNotNull { plugins.optJSONObject(it) }.mapNotNull { p ->
        val plugin = p.text("plugin") ?: return@mapNotNull null
        val list = p.optJSONArray("settings") ?: return@mapNotNull null
        val settings = (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { parseMachineSetting(it) }
        if (settings.isEmpty()) null else MachinePlugin(plugin, texts(p.optJSONObject("title")), settings)
    }
}

private fun parseMachineSetting(o: JSONObject): MachineSetting? {
    val key = o.text("key") ?: return null
    val type = o.text("type") ?: return null
    val unit = o.text("unit")
    val values = o.optJSONArray("values")
    val range = when {
        o.has("min") && o.has("max") -> "${o.opt("min")} – ${o.opt("max")}" + (unit?.let { " $it" } ?: "")
        values != null -> (0 until values.length()).joinToString(" | ") { values.get(it).toString() }
        else -> ""
    }
    return MachineSetting(
        key = key, type = type, default = if (o.has("default") && !o.isNull("default")) plainValue(o.get("default")) else null, unit = unit,
        stricter = o.text("stricter"), secret = o.optBoolean("secret", false), range = range, label = texts(o.optJSONObject("label")), help = texts(o.optJSONObject("help")),
    )
}

/** The answer of `GET /api/v1/settings/contract`: the contract with the values in force and the version of the server; null when it is not a contract. */
fun parseLiveContract(text: String): LoadedContract? {
    val contract = parseContract(text) ?: return null
    val root = JSONObject(text)
    val values = LinkedHashMap<String, Any?>()
    root.optJSONObject("values")?.let { v -> for (k in v.keys()) values[k] = plainValue(v.get(k)) }
    val pending = LinkedHashMap<String, Any?>()
    root.optJSONObject("pending_restart")?.let { p -> for (k in p.keys()) pending[k] = plainValue(p.get(k)) }
    return LoadedContract(contract, true, values, root.text("server_version"), null, pending = pending)
}

/**
 * The contract the page uses: the live one when the server gives it and the app understands it; otherwise the copy kept in the app (read-only, without values) and the reason.
 * [read] is the request, so a test can stand in for the server.
 */
suspend fun loadContract(read: suspend () -> String, embedded: SettingsContract): LoadedContract {
    return try {
        parseLiveContract(read()) ?: LoadedContract(embedded, false, emptyMap(), null, "shape")
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        LoadedContract(embedded, false, emptyMap(), null, (error as? ApiException)?.code ?: "unreachable")
    }
}

/** The text of a field of the contract in the language of the person: the language itself, its main language (`pt-br` reads `pt`), English, then any text there is. */
fun contractText(map: Map<String, String>, language: String): String {
    val full = language.lowercase()
    return map[full]?.takeIf { it.isNotBlank() } ?: map[full.substringBefore('-')]?.takeIf { it.isNotBlank() } ?: map["en"]?.takeIf { it.isNotBlank() } ?: map.values.firstOrNull { it.isNotBlank() }.orEmpty()
}

/** The groups of the page, in the order of the contract. A setting whose group the contract does not list (a newer server) goes into a group made from its id, after the others: nothing is hidden. */
fun groupSettings(contract: SettingsContract): List<SettingsGroup> {
    val order = contract.groups.map { it.id }.toMutableList()
    val labels = contract.groups.associate { it.id to it.label }.toMutableMap()
    for (s in contract.settings) if (s.group !in order) { order += s.group; labels[s.group] = mapOf("en" to s.group) }
    return order.map { id -> SettingsGroup(id, labels.getValue(id), contract.settings.filter { it.group == id }) }.filter { it.settings.isNotEmpty() }
}

/** A setting made for a key nobody described: no label but its name, nothing the person may change. */
fun genericSetting(key: String, value: Any?): Setting = Setting(
    key = key, group = "other", type = when (value) { is Boolean -> "boolean"; is Long -> "integer"; else -> "unknown" }, default = null, apply = "restart",
    write = SettingWrite("none", null, null, null), role = null, scope = null, confirmWhenLooser = false, secret = false, risk = "none",
    min = null, max = null, unit = null, maxLength = null, format = null, choices = emptyList(), label = mapOf("en" to key), help = emptyMap(), warning = emptyMap(),
)

/** The keys the server reports a value for (or marks secret or keeps back, [kept]) and the contract does not list (a key newer than both the contract and the copy of the app): drawn read-only, so nothing the server holds is hidden. */
fun unlistedSettings(contract: SettingsContract, values: Map<String, Any?>, kept: List<String> = emptyList()): List<Setting> {
    val known = contract.settings.map { it.key }.toSet()
    return (values.keys + kept).toSet().filter { it !in known }.sorted().map { genericSetting(it, values[it]) }
}

fun controlKind(s: Setting): ControlKind = when (s.type) {
    "boolean" -> ControlKind.Switch
    "integer" -> if (s.min != null && s.max != null) ControlKind.Number else ControlKind.Text
    "string" -> ControlKind.Text
    "enum" -> if (s.choices.isNotEmpty()) ControlKind.Select else ControlKind.Text
    "list" -> ControlKind.ListOf
    else -> ControlKind.Generic
}

/** Whether a change of this setting needs the second touch: its risk is one that can open the server, weaken the security or touch a machine or data. */
fun isHighRisk(s: Setting): Boolean = s.risk == "security" || s.risk == "exposure" || s.risk == "machine" || s.risk == "data"

private val ROLE_RANK = mapOf("viewer" to 0, "operator" to 1, "admin" to 2)

/** Whether a role is at least the one the contract asks for (an unknown role asked for is never reached). */
fun roleAtLeast(have: String, need: String): Boolean = (ROLE_RANK[have] ?: -1) >= (ROLE_RANK[need] ?: Int.MAX_VALUE)

/** Whether this role may change the setting through the API: the contract names a route for it, it is no secret and the role is enough. The scope of a token is the server's to check. */
fun canWriteSetting(role: String, s: Setting, values: Map<String, Any?> = emptyMap()): Boolean {
    if (s.secret || (s.write.via != "policy" && s.write.via != "api") || s.write.method.isNullOrEmpty() || s.write.path.isNullOrEmpty()) return false
    // the server says it takes no change of server.cfg from a client
    if (s.write.via == "api" && values["settings_write"] == false) return false
    if (s.role != null && !roleAtLeast(role, s.role)) return false
    return controlKind(s) != ControlKind.Generic
}

/** Whether a client may only make this setting stricter, that is lower (`write.mode = tighten_only`, `write.stricter = lower`). Raising such a limit is done in server.cfg. */
fun isTightenOnly(s: Setting): Boolean = s.write.mode == "tighten_only" && s.write.stricter == "lower"

/**
 * The highest value a client may send for a limit that can only be made stricter: the lower of the value the server runs with and the one waiting in server.cfg (a limit cannot be raised in two steps
 * either), and never more than the top of its range. Null for a setting that is not such a limit, and when nothing at all is known. With no value known (the copy alone) it is the top of the range.
 */
fun tightenCeiling(s: Setting, values: Map<String, Any?> = emptyMap(), pending: Map<String, Any?> = emptyMap()): Long? {
    if (!isTightenOnly(s)) return null
    val known = listOfNotNull(valueOf(s, values) as? Long, pending[s.key] as? Long)
    return (listOfNotNull(s.max) + known).minOrNull()
}

/** Whether the default of a setting may be offered as a restore: a limit that can only be lowered does not offer a default that is above the value in force ([ceiling]); raising it is done in server.cfg. */
fun defaultAllowed(s: Setting, ceiling: Long?): Boolean = ceiling == null || (s.default as? Long)?.let { it <= ceiling } != false

/** The route of the contract without the `/api/v1` that the client adds. */
fun writePath(s: Setting): String = (s.write.path ?: "").removePrefix("/api/v1")

/** The value of a setting as it is in force: the live value, else nothing (a copy of the contract knows no values). A secret has none. */
fun valueOf(s: Setting, values: Map<String, Any?>): Any? = if (s.secret || !values.containsKey(s.key)) null else values[s.key]

/** Two values are the same when they are equal as data (a list is compared by its items). */
fun sameValue(a: Any?, b: Any?): Boolean = a == b

/** A value as a line of text: empty for nothing, `a, b` for a list and the plain text otherwise. */
fun shownValue(v: Any?): String = when (v) {
    null -> ""
    is List<*> -> v.joinToString(", ") { it.toString() }
    else -> v.toString()
}

/** Whether the person can bring the setting back to its default: it is editable, has a value that is not the default and the contract gives a default. */
fun canRestore(editable: Boolean, s: Setting, current: Any?): Boolean = editable && !s.secret && current != null && s.default != null && !sameValue(current, s.default)

private val WHOLE_NUMBER = Regex("^-?\\d{1,15}$")

/**
 * Checks what was typed against the contract before anything is sent: the type, the range of a number, the length of a text and the choices of an enum. For a limit that can only be made stricter,
 * [ceiling] (see [tightenCeiling]) is the highest value accepted: a number in the range but above it is [Problem.Stricter].
 */
fun parseTyped(s: Setting, input: String, ceiling: Long? = null): Typed = when (controlKind(s)) {
    ControlKind.Number -> {
        val n = if (WHOLE_NUMBER.matches(input.trim())) input.trim().toLong() else null
        if (n == null || n < (s.min ?: Long.MIN_VALUE) || n > (s.max ?: Long.MAX_VALUE)) Typed.Bad(Problem.Number)
        else if (ceiling != null && isTightenOnly(s) && n > ceiling) Typed.Bad(Problem.Stricter)
        else Typed.Ok(n)
    }
    ControlKind.Text ->
        if (s.type == "integer") { if (WHOLE_NUMBER.matches(input.trim())) Typed.Ok(input.trim().toLong()) else Typed.Bad(Problem.Number) }
        else if (s.maxLength != null && input.length > s.maxLength) Typed.Bad(Problem.Text)
        else Typed.Ok(input)
    ControlKind.Select -> s.choices.firstOrNull { it == input }?.let { Typed.Ok(it) } ?: Typed.Bad(Problem.Choice)
    ControlKind.ListOf -> Typed.Ok(input.split(",").map { it.trim() }.filter { it.isNotEmpty() })
    else -> Typed.Bad(Problem.Text)
}

/** The password of the login typed again, and the code of the second step when the person has it on. Used for one request and dropped; never stored. */
data class Identity(val password: String, val code: String)

/**
 * Whether the app asks for the password (and the code) before it sends this change at all: switching the backup or the accounts of the programs on. Every other change of the security page that
 * lowers the security is asked for too, but only the server knows which those are: it refuses and [saveSetting] answers [SaveResult.NeedsIdentity] (docs/AUTH.md of EH3D-SERVER, "Asked again").
 */
fun asksIdentity(s: Setting, value: Any?): Boolean = (s.key == "backup_enabled" || s.key == "tokens_manage_accounts") && value == true

/** The body of the write of a setting; a value of the security page that is looser than recommended is sent with `confirm_weak`. [identity] is only given when the person was asked for it. */
fun writeBody(s: Setting, value: Any?, confirmWeak: Boolean, identity: Identity? = null): String {
    val json = JSONObject().put("key", s.key)
    json.put("value", if (value is List<*>) JSONArray(value) else value)
    if (confirmWeak && s.write.via == "policy") json.put("confirm_weak", true)
    if (identity != null && s.write.via == "policy") {
        json.put("account_password", identity.password)
        TwoStep.clean(identity.code).takeIf { it.isNotEmpty() }?.let { json.put("code", it) }
    }
    return json.toString()
}

/** Whether the answer of a write says the key is read when the server starts; without a `changed` the contract's own `apply` decides. */
fun restartRequired(answer: String, s: Setting): Boolean {
    val root = try { JSONObject(answer) } catch (_: Exception) { null }
    // the security page answers what it did in `changed`; the route of server.cfg answers flat
    val said = root?.optJSONObject("changed") ?: root
    return if (said != null && said.has("restart_required")) said.optBoolean("restart_required") else s.apply == "restart"
}

/**
 * Sends one change by the method and the route that the entry of the contract names. [send] makes the request (method, path without `/api/v1`, body) and answers the text of the reply.
 * The server asking for `confirm_weak` is [SaveResult.NeedsWeakConfirm], asking for the password or the code is [SaveResult.NeedsIdentity]; any other refusal is [SaveResult.Refused] with the error as it came.
 */
suspend fun saveSetting(send: suspend (String, String, String) -> String, s: Setting, value: Any?, confirmWeak: Boolean, identity: Identity? = null): SaveResult {
    require(canWriteSetting("admin", s)) { "${s.key} is not written through the API" }
    return try {
        val answer = send((s.write.method ?: "PUT").uppercase(), writePath(s), writeBody(s, value, confirmWeak, identity))
        SaveResult.Saved(restartRequired(answer, s))
    } catch (error: CancellationException) {
        throw error
    } catch (error: ApiException) {
        when (error.code) {
            "weak_confirm_required" -> SaveResult.NeedsWeakConfirm
            "account_password_required", "account_code_required" -> SaveResult.NeedsIdentity
            else -> SaveResult.Refused(error)
        }
    }
}

/** The texts of the page of the settings in the eight languages (`assets/settings-texts.json`): `{"key": {"en": "...", "es": "...", ...}}`. A language the table does not have shows the English text. */
object SettingsTexts {
    @Volatile private var table: Map<String, Map<String, String>> = emptyMap()

    /** True once a table has been installed. */
    val loaded: Boolean get() = table.isNotEmpty()

    fun parse(json: String): Map<String, Map<String, String>> {
        val root = JSONObject(json)
        val out = LinkedHashMap<String, Map<String, String>>()
        for (key in root.keys()) out[key] = texts(root.optJSONObject(key))
        return out
    }

    /** Puts a table in place (the tests do it without a context). */
    fun install(json: String) { table = parse(json) }

    /** Loads the table once with [read]; a table that cannot be read leaves the page with the key as its text. */
    fun ensureLoaded(read: () -> String) {
        if (loaded) return
        try { install(read()) } catch (_: Exception) { }
    }

    fun keys(): Set<String> = table.keys

    /** The text of [key] in [language], with `{name}` holes filled from [vars]; the key itself when the table does not have it. */
    fun text(key: String, language: String, vars: Map<String, Any?> = emptyMap()): String {
        var out = table[key]?.let { contractText(it, language) }.orEmpty().ifEmpty { key }
        for ((name, value) in vars) out = out.replace("{$name}", value.toString())
        return out
    }
}

/** The copy of the contract that the app carries (`assets/settings-contract.json`); the page uses it when the live one cannot be read. */
object EmbeddedContract {
    @Volatile private var copy: SettingsContract? = null

    val loaded: Boolean get() = copy != null

    fun install(json: String) { copy = parseContract(json) }

    fun ensureLoaded(read: () -> String) {
        if (loaded) return
        try { install(read()) } catch (_: Exception) { }
    }

    /** The copy, or an empty contract when it could not be read: the page then shows nothing but says why. */
    fun get(): SettingsContract = copy ?: SettingsContract(CONTRACT_SCHEMA, CONTRACT_LANGS, emptyList(), emptyList())
}

/** The unit of a setting as it is written next to a number: a length is shown with its international symbol; any other unit as the contract writes it. */
fun unitText(unit: String?): String = when (unit) {
    "millimetres" -> "mm"
    "micrometres" -> "\u00b5m"
    else -> unit.orEmpty()
}
