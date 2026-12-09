// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/model/LaserObjects.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the settings of single objects of a laser job (docs/MACHINE_PLUGINS.md and docs/CLIENT_SYNC.md of EH3D-SERVER; the contract of EH3D-PHOENIX-LASER, whose words, keys and codes these are):
// the objects of a vector job, the five changes a person may make to one of them (power, speed, passes, mode, layer), the rules that decide before anything is sent, and the reading of the answers of the
// two routes of the laser plugin. The rules here are a copy of the ones of the server so that a change that would be refused is shown before it is sent; the server decides in the end. The server only
// checks the changes for now: it applies nothing to a job and sends nothing to a machine. The pure part, so a test can check it without a screen. The same rules as EH3D-STUDIO (laserobjects.ts).
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.model

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One object of a vector job: its identity (the one the changes name), its name, its layer, how many strokes it has and how long it is. */
data class LaserObject(val id: String, val name: String, val layer: String, val strokes: Int, val lengthMm: Double)

/** A layer of the job with the power and the speed its operation gives. */
data class ObjectLayer(val layer: String, val powerPct: Double, val speed: Double)

/** The limits of the machine. [onExcess] holds the words `on_excess` takes on this machine: `reject`, and `clamp` only when the machine brings values back. */
data class ObjectLimits(val maxPowerPct: Double, val maxSpeed: Double, val maxPasses: Int, val maxOverrides: Int, val onExcess: List<String>)

/** The answer of `POST .../laser/objects`. */
data class ObjectList(val count: Int, val digest: String, val objects: List<LaserObject>, val layers: List<ObjectLayer>, val limits: ObjectLimits)

/** One change as it is sent: the identity of the object and the keys that are given. */
data class Override(val id: String, val power: Double? = null, val speed: Double? = null, val passes: Int? = null, val mode: String? = null, val layer: String? = null)

/** A rule that a change breaks: its code and the identity of the object it failed for. */
data class Refusal(val code: String, val objectId: String)

/** What a person typed for one object: an empty text leaves what the layer says. */
data class ObjectEdit(val power: String = "", val speed: String = "", val passes: String = "", val mode: String = "", val layer: String = "") {
    val blank: Boolean get() = power.isBlank() && speed.isBlank() && passes.isBlank() && mode.isBlank() && layer.isBlank()
}

/** The vector job the changes are made for: its paths and its operations (what else a job holds stays out of the requests made here). */
data class Drawing(val paths: JSONArray, val operations: JSONArray)

/** A note of the check of the server: the rule, the object and the sentence of the server. */
data class CheckedNote(val code: String, val objectId: String, val message: String)

/** The answer of `POST .../laser/objects/check`. [applied] and [forwarded] say whether the server applied the changes to a job and sent them to a machine: false for now. [digestMatches] is null when no digest was sent. */
data class Checked(val applied: Boolean, val forwarded: Boolean, val count: Int, val digestMatches: Boolean?, val notes: List<CheckedNote>, val overrides: List<Override>)

/** What the rules say about the changes typed for the objects of a list: the first rule that is broken (the one the server would tell), what would be brought back to a limit and the changes that were typed. */
data class Preview(val first: Refusal?, val notes: List<Refusal>, val overrides: List<Override>)

/** The result of reading the job a person typed: the job, or why it is not one (`syntax` for text that is not JSON, `shape` for JSON that is not a job). */
data class DrawingParse(val value: Drawing?, val reason: String = "")

object LaserObjects {
    /** The version of the section `objects` of the settings contract that the app understands. */
    const val SCHEMA = "eh3d.objects.contract/1"

    /** The most changes of a job: no client may raise it. */
    const val MAX_OVERRIDES = 1000
    const val CODE_PREFIX = "PHOENIX-LASER-OBJ-"

    const val TOO_LARGE = "PHOENIX-LASER-OBJ-TOO-LARGE"
    const val SYNTAX = "PHOENIX-LASER-OBJ-SYNTAX"
    const val BAD_ID = "PHOENIX-LASER-OBJ-BAD-ID"
    const val BAD_KEY = "PHOENIX-LASER-OBJ-BAD-KEY"
    const val BAD_VALUE = "PHOENIX-LASER-OBJ-BAD-VALUE"
    const val DUPLICATE = "PHOENIX-LASER-OBJ-DUPLICATE"
    const val TOO_MANY = "PHOENIX-LASER-OBJ-TOO-MANY"
    const val EMPTY = "PHOENIX-LASER-OBJ-EMPTY"
    const val UNKNOWN_ID = "PHOENIX-LASER-OBJ-UNKNOWN-ID"
    const val UNKNOWN_LAYER = "PHOENIX-LASER-OBJ-UNKNOWN-LAYER"
    const val POWER_ABOVE_LAYER = "PHOENIX-LASER-OBJ-POWER-ABOVE-LAYER"
    const val SPEED_BELOW_LAYER = "PHOENIX-LASER-OBJ-SPEED-BELOW-LAYER"
    const val SPEED_OVER_LIMIT = "PHOENIX-LASER-OBJ-SPEED-OVER-LIMIT"
    const val PASSES_OVER_LIMIT = "PHOENIX-LASER-OBJ-PASSES-OVER-LIMIT"
    const val OVER_LIMIT = "PHOENIX-LASER-OBJ-OVER-LIMIT"

    /** The stable codes of the contract of the objects, in the order of the contract. A refusal of the server starts its detail with one of them. */
    val CODES: List<String> = listOf(
        TOO_LARGE, SYNTAX, BAD_ID, BAD_KEY, BAD_VALUE, DUPLICATE, TOO_MANY, EMPTY, UNKNOWN_ID, UNKNOWN_LAYER,
        POWER_ABOVE_LAYER, SPEED_BELOW_LAYER, SPEED_OVER_LIMIT, PASSES_OVER_LIMIT, OVER_LIMIT,
    )

    /** The three modes an object may be given. */
    val MODES: List<String> = listOf("cut", "engrave", "skip")

    private const val SPEED_MIN = 1.0
    private const val SPEED_MAX = 30000.0
    private const val MOST_PASSES = 1000
    private const val MOST_LAYER_CHARS = 64
    private const val EPS = 1e-9

    /** A vector job to start from: two objects on the layer `cut` and one on `mark`. */
    const val EXAMPLE_DRAWING = """{
 "paths": [
  {"id": "logo", "name": "Logo", "layer": "cut", "points": [[10, 10], [30, 10], [30, 30]], "closed": true},
  {"id": "hole", "layer": "cut", "points": [[15, 15], [20, 15], [20, 20]], "closed": true},
  {"id": "label", "layer": "mark", "points": [[5, 5], [25, 5]]}
 ],
 "operations": [
  {"layer": "cut", "mode": "cut", "power_pct": 30, "speed": 600, "passes": 1},
  {"layer": "mark", "mode": "engrave", "power_pct": 10, "speed": 3000}
 ]
}"""

    /** The key of the text that says a code in the language of the person (`lo_code_power_above_layer`), or null for a code of another family. */
    fun codeKey(code: String): String? =
        if (code.startsWith(CODE_PREFIX) && code.length > CODE_PREFIX.length) "lo_code_" + code.substring(CODE_PREFIX.length).lowercase().replace('-', '_') else null

    /**
     * The refusal that a `422 bad_objects` of the server says: the code at the start of its detail and the first object it names between single quotes. Null for any other error. The [detail] is the
     * message of the exception of the client (the detail of the server).
     */
    fun refusalOf(code: String, detail: String): Refusal? {
        if (code != "bad_objects") return null
        val said = Regex("^(PHOENIX-LASER-OBJ-[A-Z-]+):").find(detail)?.groupValues?.get(1) ?: return null
        val obj = Regex("'([^']*)'").find(detail)?.groupValues?.get(1).orEmpty()
        return Refusal(said, obj)
    }

    private fun JSONObject.number(name: String): Double? = if (has(name) && !isNull(name) && opt(name) is Number) optDouble(name).takeIf { it.isFinite() } else null

    /** The answer of `POST .../laser/objects`, or null when it is not a list of objects. An object with no id is not one; a missing name is its id. */
    fun parseList(text: String): ObjectList? {
        val root = try { JSONObject(text) } catch (_: JSONException) { return null }
        val limits = root.optJSONObject("limits") ?: return null
        val objects = root.optJSONArray("objects") ?: return null
        val layers = root.optJSONArray("layers") ?: return null
        val outObjects = ArrayList<LaserObject>()
        for (i in 0 until objects.length()) {
            val o = objects.optJSONObject(i) ?: return null
            val id = o.str("id")
            if (id.isEmpty()) return null
            outObjects += LaserObject(id, o.str("name").ifEmpty { id }, o.str("layer"), o.number("strokes")?.toInt() ?: 1, o.number("length_mm") ?: 0.0)
        }
        val outLayers = ArrayList<ObjectLayer>()
        for (i in 0 until layers.length()) {
            val l = layers.optJSONObject(i) ?: return null
            val name = l.str("layer")
            val power = l.number("power_pct") ?: return null
            val speed = l.number("speed") ?: return null
            if (!l.has("layer")) return null
            outLayers += ObjectLayer(name, power, speed)
        }
        val maxPower = limits.number("max_power_pct") ?: return null
        val maxSpeed = limits.number("max_speed") ?: return null
        val maxPasses = limits.number("max_passes") ?: return null
        val words = limits.optJSONArray("on_excess")?.let { a -> (0 until a.length()).mapNotNull { (a.opt(it) as? String) } }.orEmpty()
        // `reject` is always there; `clamp` only when the machine says so
        val onExcess = if ("reject" in words) words else listOf("reject") + words.filter { it != "clamp" }
        val most = (limits.number("max_overrides")?.toInt() ?: MAX_OVERRIDES).coerceIn(1, MAX_OVERRIDES)
        return ObjectList(outObjects.size, root.str("digest"), outObjects, outLayers, ObjectLimits(maxPower, maxSpeed, maxPasses.toInt(), most, onExcess))
    }

    /** The answer of `POST .../laser/objects/check`, or null when it is not one (`ok` is not true). */
    fun parseChecked(text: String): Checked? {
        val root = try { JSONObject(text) } catch (_: JSONException) { return null }
        if (root.opt("ok") != true) return null
        val notes = ArrayList<CheckedNote>()
        root.optJSONArray("notes")?.let { a ->
            for (i in 0 until a.length()) {
                val n = a.optJSONObject(i) ?: continue
                val code = n.str("code")
                if (code.isNotEmpty()) notes += CheckedNote(code, n.str("object"), n.str("message"))
            }
        }
        val overrides = ArrayList<Override>()
        root.optJSONArray("overrides")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val id = o.str("id")
                if (id.isEmpty()) continue
                overrides += Override(id, o.number("power"), o.number("speed"), o.number("passes")?.toInt(), (o.opt("mode") as? String), (o.opt("layer") as? String))
            }
        }
        val matches = if (root.has("digest_matches") && root.opt("digest_matches") is Boolean) root.optBoolean("digest_matches") else null
        return Checked(root.optBoolean("applied", false), root.optBoolean("forwarded", false), root.number("count")?.toInt() ?: overrides.size, matches, notes, overrides)
    }

    /** The job a person typed: a JSON object with a list of paths (not empty) and a list of operations. */
    fun parseDrawing(text: String): DrawingParse {
        val root = try { JSONObject(text) } catch (_: JSONException) { return DrawingParse(null, "syntax") }
        val paths = root.optJSONArray("paths")
        val operations = root.optJSONArray("operations")
        if (paths == null || paths.length() == 0 || operations == null) return DrawingParse(null, "shape")
        return DrawingParse(Drawing(paths, operations))
    }

    /** The body of the route that lists the objects: the job. */
    fun listBody(drawing: Drawing): String = JSONObject().put("paths", drawing.paths).put("operations", drawing.operations).toString()

    private val PLAIN_NUMBER = Regex("""[0-9]+(\.[0-9]+)?|\.[0-9]+""")

    /** A number as a person types it (a comma is a point); null when it is empty or is not a plain number (no sign, no exponent, no suffix). */
    fun typed(text: String): Double? {
        val t = text.trim().replace(',', '.')
        if (!PLAIN_NUMBER.matches(t)) return null
        return t.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /**
     * The change a person typed for an object: the override, nothing (null) when nothing was typed, or a refusal with `PHOENIX-LASER-OBJ-BAD-VALUE` for a value that is not a number in its range, a mode
     * or a layer name the server would take.
     */
    fun toOverride(id: String, e: ObjectEdit): Pair<Override?, Refusal?> {
        val bad = null to Refusal(BAD_VALUE, id)
        if (e.blank) return null to null
        var power: Double? = null
        var speed: Double? = null
        var passes: Int? = null
        var mode: String? = null
        var layer: String? = null
        if (e.power.isNotBlank()) {
            val n = typed(e.power)
            if (n == null || !(n > 0.0 && n <= 100.0)) return bad
            power = n
        }
        if (e.speed.isNotBlank()) {
            val n = typed(e.speed)
            if (n == null || n < SPEED_MIN || n > SPEED_MAX) return bad
            speed = n
        }
        if (e.passes.isNotBlank()) {
            val n = typed(e.passes)
            if (n == null || n != Math.floor(n) || n < 1.0 || n > MOST_PASSES) return bad
            passes = n.toInt()
        }
        if (e.mode.isNotBlank()) {
            val m = e.mode.trim().lowercase()
            if (m !in MODES) return bad
            mode = m
        }
        if (e.layer.isNotBlank()) {
            val l = e.layer.trim().lowercase()
            // no control character and no comma, as the server says
            if (l.length > MOST_LAYER_CHARS || l.any { it.code < 0x20 || it.code == 0x7f || it == ',' }) return bad
            layer = l
        }
        return Override(id, power, speed, passes, mode, layer) to null
    }

    /** The most changes a request may hold: what the machine says, never over 1000, and what the person typed when it is lower (a client only lowers the limit). */
    fun hardenedMax(limit: Int, typedText: String): Int {
        val ceiling = limit.coerceIn(1, MAX_OVERRIDES)
        val n = typed(typedText) ?: return ceiling
        return Math.min(ceiling.toDouble(), Math.max(1.0, Math.floor(n))).toInt()
    }

    /** The `on_excess` the app sends: `clamp` only when the person chose it and the machine takes it, `reject` otherwise. */
    fun allowedExcess(limits: ObjectLimits, chosen: String): String = if (chosen == "clamp" && "clamp" in limits.onExcess) "clamp" else "reject"

    /**
     * What the rules of the server would say about the changes typed for the objects of a list, before anything is sent: the same rules in the same order (a value that does not read, too many changes,
     * an object or a layer that is not there, then power over the layer or the machine, speed over the machine or under the layer, passes over the machine). With `clamp` an excess is a note and the
     * value is brought back; what no value can bring back is still a refusal. [maxOverrides] may only be lower than what the machine allows.
     */
    fun previewRules(list: ObjectList, edits: Map<String, ObjectEdit>, onExcess: String, maxOverrides: Int = MAX_OVERRIDES): Preview {
        val overrides = ArrayList<Override>()
        val notes = ArrayList<Refusal>()
        val most = hardenedMax(Math.min(list.limits.maxOverrides, maxOverrides), "")
        for (o in list.objects) {
            val (value, refusal) = toOverride(o.id, edits[o.id] ?: ObjectEdit())
            if (refusal != null) return Preview(refusal, notes, overrides)
            if (value == null) continue
            if (overrides.size >= most) return Preview(Refusal(TOO_MANY, o.id), notes, overrides)
            overrides += value
        }
        val layers = list.layers.associateBy { it.layer.lowercase() }
        val byId = list.objects.associateBy { it.id }
        for (ov in overrides) {
            if (ov.layer != null && ov.layer !in layers) return Preview(Refusal(UNKNOWN_LAYER, ov.id), notes, overrides)
        }
        val lim = list.limits
        for (ov in overrides) {
            val obj = byId[ov.id] ?: return Preview(Refusal(UNKNOWN_ID, ov.id), notes, overrides)
            val base = layers[ov.layer ?: obj.layer.lowercase()]
            fun refuse(code: String) = Preview(Refusal(code, ov.id), notes, overrides)
            var power = ov.power
            var speed = ov.speed
            var passes = ov.passes
            if (power != null) {
                if (base == null) return refuse(UNKNOWN_LAYER)
                val ceiling = Math.min(base.powerPct, lim.maxPowerPct)
                if (power > ceiling + EPS) {
                    if (onExcess == "reject") return refuse(POWER_ABOVE_LAYER)
                    notes += Refusal(POWER_ABOVE_LAYER, ov.id)
                    power = ceiling
                }
            }
            if (speed != null) {
                if (base == null) return refuse(UNKNOWN_LAYER)
                if (speed > lim.maxSpeed + EPS) {
                    if (onExcess == "reject") return refuse(SPEED_OVER_LIMIT)
                    notes += Refusal(SPEED_OVER_LIMIT, ov.id)
                    speed = lim.maxSpeed
                } else if (speed < base.speed - EPS) {
                    if (onExcess == "reject") return refuse(SPEED_BELOW_LAYER)
                    notes += Refusal(SPEED_BELOW_LAYER, ov.id)
                    speed = base.speed
                }
            }
            if (passes != null && passes > lim.maxPasses) {
                if (onExcess == "reject") return refuse(PASSES_OVER_LIMIT)
                notes += Refusal(PASSES_OVER_LIMIT, ov.id)
                passes = lim.maxPasses
            }
            val over = (power != null && power > lim.maxPowerPct + EPS) || (speed != null && speed > lim.maxSpeed + EPS) || (passes != null && passes > lim.maxPasses)
            if (over && ov.mode != "skip") return refuse(OVER_LIMIT)
        }
        return Preview(null, notes, overrides)
    }

    /** The preview of what is on the page: the `on_excess` the machine allows and the most changes lowered by what the person typed. */
    fun previewOf(list: ObjectList, edits: Map<String, ObjectEdit>, chosenExcess: String, maxText: String): Preview =
        previewRules(list, edits, allowedExcess(list.limits, chosenExcess), hardenedMax(list.limits.maxOverrides, maxText))

    /** One change as the request writes it: the identity and only the keys that are given. */
    fun overrideJson(o: Override): JSONObject {
        val j = JSONObject().put("id", o.id)
        o.power?.let { j.put("power", it) }
        o.speed?.let { j.put("speed", it) }
        o.passes?.let { j.put("passes", it) }
        o.mode?.let { j.put("mode", it) }
        o.layer?.let { j.put("layer", it) }
        return j
    }

    /** The request the check route takes: the job, the changes, `on_excess` (only when it is `clamp`), the most changes (only when lowered) and the digest of the list they were made for. */
    fun checkBody(drawing: Drawing, list: ObjectList, preview: Preview, onExcess: String, typedMax: String): String {
        val body = JSONObject().put("paths", drawing.paths).put("operations", drawing.operations)
            .put("overrides", JSONArray().also { a -> preview.overrides.forEach { a.put(overrideJson(it)) } }).put("digest", list.digest)
        if (onExcess == "clamp") body.put("on_excess", "clamp")
        val most = hardenedMax(list.limits.maxOverrides, typedMax)
        if (most < list.limits.maxOverrides) body.put("max_overrides", most)
        return body.toString()
    }

    /** A number as the texts write it: a whole number without a decimal point. */
    fun plain(n: Double): String = if (n == Math.floor(n) && Math.abs(n) < 1e15) n.toLong().toString() else n.toString()
}

/** The texts of the page of the objects in the eight languages (`assets/laser-objects-texts.json`): `{"lo_key": {"en": "...", "es": "...", ...}}`, the rows `lo_*` of Studio. A language the table does not have shows English. */
object LaserObjectsTexts {
    @Volatile private var table: Map<String, Map<String, String>> = emptyMap()

    /** True once a table has been installed. */
    val loaded: Boolean get() = table.isNotEmpty()

    fun parse(json: String): Map<String, Map<String, String>> {
        val root = JSONObject(json)
        val out = LinkedHashMap<String, Map<String, String>>()
        for (key in root.keys()) {
            val row = root.optJSONObject(key) ?: continue
            out[key] = row.keys().asSequence().associateWith { row.optString(it) }
        }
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

    /** The sentence of a rule of the contract of the objects in [language]; the code itself when this table does not know it. */
    fun codeText(code: String, language: String): String {
        val key = LaserObjects.codeKey(code) ?: return code
        return if (key in table) text(key, language) else code
    }
}
