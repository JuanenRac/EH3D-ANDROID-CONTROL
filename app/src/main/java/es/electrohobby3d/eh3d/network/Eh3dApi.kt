// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/network/Eh3dApi.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the client of the API of EH3D-SERVER (docs/API.md of that project): plain java.net, JSON by hand, one request at a time on the IO dispatcher.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d.network

import es.electrohobby3d.eh3d.BuildConfig
import es.electrohobby3d.eh3d.model.WorkCheck
import es.electrohobby3d.eh3d.model.WorkChecks
import es.electrohobby3d.eh3d.model.StopAllReport
import es.electrohobby3d.eh3d.model.TwoStep
import es.electrohobby3d.eh3d.model.TwoStepSetup
import es.electrohobby3d.eh3d.model.TwoStepStatus
import es.electrohobby3d.eh3d.model.parseStopAll
import es.electrohobby3d.eh3d.model.StopAnswer
import es.electrohobby3d.eh3d.model.parseStopAnswer
import es.electrohobby3d.eh3d.model.BambuCertificate
import es.electrohobby3d.eh3d.model.HoldTicket
import es.electrohobby3d.eh3d.model.ServerNotice
import es.electrohobby3d.eh3d.model.parseNotices
import es.electrohobby3d.eh3d.model.readNoticesBody
import es.electrohobby3d.eh3d.model.HoldToRun
import es.electrohobby3d.eh3d.model.AuthSession
import es.electrohobby3d.eh3d.model.ConnectionSettings
import es.electrohobby3d.eh3d.model.Fleet
import es.electrohobby3d.eh3d.model.HeadStatus
import es.electrohobby3d.eh3d.model.BoardProcess
import es.electrohobby3d.eh3d.model.HeadOff
import es.electrohobby3d.eh3d.model.HeadCheck
import es.electrohobby3d.eh3d.model.HeadOn
import es.electrohobby3d.eh3d.model.HeadOutputs
import es.electrohobby3d.eh3d.model.MaterialTest
import es.electrohobby3d.eh3d.model.PrinterFiles
import es.electrohobby3d.eh3d.model.SharedProject
import es.electrohobby3d.eh3d.model.BambuReading
import es.electrohobby3d.eh3d.model.ScheduleList
import es.electrohobby3d.eh3d.model.parseBambuReading
import es.electrohobby3d.eh3d.model.parseSchedules
import es.electrohobby3d.eh3d.model.parseHeadCheck
import es.electrohobby3d.eh3d.model.parseHeadOutputs
import es.electrohobby3d.eh3d.model.parseMaterialTests
import es.electrohobby3d.eh3d.model.parsePrinterFiles
import es.electrohobby3d.eh3d.model.parseProcesses
import es.electrohobby3d.eh3d.model.parseSharedProject
import es.electrohobby3d.eh3d.model.parseSharedProjects
import es.electrohobby3d.eh3d.model.LIGHT_MAX_BYTES
import es.electrohobby3d.eh3d.model.LIGHT_PATH
import es.electrohobby3d.eh3d.model.LightReply
import es.electrohobby3d.eh3d.model.Quality
import es.electrohobby3d.eh3d.model.RingLight
import es.electrohobby3d.eh3d.model.SpindleInfo
import es.electrohobby3d.eh3d.model.parseSpindle
import es.electrohobby3d.eh3d.model.parseQuality
import es.electrohobby3d.eh3d.model.parseRingLight
import es.electrohobby3d.eh3d.model.Job
import es.electrohobby3d.eh3d.model.JobSummary
import es.electrohobby3d.eh3d.model.Measure
import es.electrohobby3d.eh3d.model.parseAllowDollar
import es.electrohobby3d.eh3d.model.parseFleet
import es.electrohobby3d.eh3d.model.parseHead
import es.electrohobby3d.eh3d.model.parseJob
import es.electrohobby3d.eh3d.model.parseJobs
import es.electrohobby3d.eh3d.model.parseMeasure
import es.electrohobby3d.eh3d.model.JobView
import es.electrohobby3d.eh3d.model.Checked
import es.electrohobby3d.eh3d.model.LaserObjects
import es.electrohobby3d.eh3d.model.ObjectList
import es.electrohobby3d.eh3d.model.RefreshRule
import es.electrohobby3d.eh3d.model.RetryRules
import es.electrohobby3d.eh3d.model.MachineSafety
import es.electrohobby3d.eh3d.model.PnpNode
import es.electrohobby3d.eh3d.model.CheckedImage
import es.electrohobby3d.eh3d.model.Identity
import es.electrohobby3d.eh3d.model.NodeUpdateList
import es.electrohobby3d.eh3d.model.certificateBody
import es.electrohobby3d.eh3d.model.parseShownCertificate
import es.electrohobby3d.eh3d.model.RestartWaiting
import es.electrohobby3d.eh3d.model.parseRestartWaiting
import es.electrohobby3d.eh3d.model.restartBody
import es.electrohobby3d.eh3d.model.imageBody
import es.electrohobby3d.eh3d.model.parseCheckedImage
import es.electrohobby3d.eh3d.model.parseRestarting
import es.electrohobby3d.eh3d.model.sendBody
import es.electrohobby3d.eh3d.model.LotResults
import es.electrohobby3d.eh3d.model.NodeVersion
import es.electrohobby3d.eh3d.model.StoreProject
import es.electrohobby3d.eh3d.model.parseLotResults
import es.electrohobby3d.eh3d.model.parseStoreEh3dFiles
import es.electrohobby3d.eh3d.model.parseStoreProjects
import es.electrohobby3d.eh3d.model.UpdateNodeInfo
import es.electrohobby3d.eh3d.model.parseNodeUpdates
import es.electrohobby3d.eh3d.model.parseUpdateNodeInfo
import es.electrohobby3d.eh3d.model.parseNodeVersions
import es.electrohobby3d.eh3d.model.PolicySwitch
import es.electrohobby3d.eh3d.model.Printer
import es.electrohobby3d.eh3d.model.WorkJob
import es.electrohobby3d.eh3d.model.WorkMachine
import es.electrohobby3d.eh3d.model.parsePnpNodes
import es.electrohobby3d.eh3d.model.parsePolicySwitches
import es.electrohobby3d.eh3d.model.heldPrintBody
import es.electrohobby3d.eh3d.model.phoneFileBody
import es.electrohobby3d.eh3d.model.parseWorkJobs
import es.electrohobby3d.eh3d.model.parsePreview
import es.electrohobby3d.eh3d.model.FolderBranches
import es.electrohobby3d.eh3d.model.FolderProjects
import es.electrohobby3d.eh3d.model.HISTORY_ASK
import es.electrohobby3d.eh3d.model.parseFolderBranches
import es.electrohobby3d.eh3d.model.parseFolderProjects
import es.electrohobby3d.eh3d.model.PrinterAccess
import es.electrohobby3d.eh3d.model.PrinterHistory
import es.electrohobby3d.eh3d.model.parsePrinterAccess
import es.electrohobby3d.eh3d.model.parsePrinterHistory
import es.electrohobby3d.eh3d.model.parsePrinters
import es.electrohobby3d.eh3d.model.parseSessions
import es.electrohobby3d.eh3d.model.parseWorkMachines
import es.electrohobby3d.eh3d.model.readCapped
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** The application this app says it logs in for (`POST /auth/login`): the server keeps it with the login and in the audit. */
const val LOGIN_APP = "android"
/** The longest answer of the server that is read: a server or a proxy on the network that sends more cannot fill the memory of the phone (the answer ends as `download_too_big`). */
const val API_MAX_BYTES = 16 * 1024 * 1024

/** The text of an answer, read up to [API_MAX_BYTES]; a longer one is an error, never kept. */
internal fun readAnswer(stream: java.io.InputStream?, status: Int): String {
    if (stream == null) return ""
    val bytes = try { stream.use { readCapped(it, API_MAX_BYTES) } } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer") }
        ?: throw ApiException(status, "download_too_big", "the answer is longer than $API_MAX_BYTES bytes")
    return bytes.toString(Charsets.UTF_8)
}

/**
 * The server refused, or could not be reached: [status] is the HTTP status (0 when there was no answer) and [code] the `error` code of the server, if it sent one.
 * [neverSent] is true when the connection could not even be made, so nothing of the request went out.
 */
class ApiException(val status: Int, val code: String, message: String, val neverSent: Boolean = false) : IOException(message) {
    val unauthorized get() = status == 401

    /** The server knows who it is but the role does not allow it: the login is kept. */
    val forbidden get() = status == 403

    /** At start-up the kept session is deleted only when the server itself refused it (401); a server out of reach, a 5xx or a page of another service keeps it. */
    val endsKeptSession get() = unauthorized
}

/** Who is signed in: the token (a login's or a program's), the name and the role (`viewer`, `operator` or `admin`); the id of the login and the seconds it lasts, when the server says them. */
data class Login(val token: String, val name: String, val role: String, val sessionId: String = "", val expiresS: Long = 0)

/** What a role may do: an operator also plans, starts, confirms and cancels jobs; a viewer only watches. */
object Roles {
    fun canOperate(role: String) = role == "operator" || role == "admin"
    /** Only an administrator sets the spindle of a machine. */
    fun canAdmin(role: String) = role == "admin"
}

/** True when `text` is one JSON value (an object or an array): what the API always answers with. */
fun isJson(text: String): Boolean = runCatching { val v = org.json.JSONTokener(text).nextValue(); v is JSONObject || v is org.json.JSONArray }.getOrDefault(false)

/** [url] with [ticket] as its query. */
fun ticketUrl(url: String, ticket: String): String = url + (if (url.contains('?')) "&" else "?") + "ticket=" + URLEncoder.encode(ticket, "UTF-8")

/** The pure part of the error of the server: its code and its detail, or what the status says. */
fun describeError(status: Int, body: String): Pair<String, String> {
    val json = runCatching { JSONObject(body) }.getOrNull()
    val code = json?.optString("error").orEmpty().ifBlank { "http_$status" }
    val detail = json?.optString("detail").orEmpty()
    return code to detail
}

/**
 * The client of the API. It follows the client of the suite (docs/SERVER_CLIENT.md of EH3D-COMMON): every try has [settings] `timeoutS` seconds; after a failure on the network it waits 200 ms, 400 ms... and tries
 * again up to `retries` more times, and a POST is never sent twice (only a connection that could not be made is tried again for any method); a login that is in the last quarter of its life is renewed by itself
 * before the next request; a 401 makes it forget the token. [pause] and [clockMs] are the waiting and the clock, so the tests do not wait.
 */
open class Eh3dApi(
    private val origin: String, var token: String = "", var settings: ConnectionSettings = ConnectionSettings(),
    private val pause: suspend (Long) -> Unit = { delay(it) }, private val clockMs: () -> Long = System::currentTimeMillis,
) {
    /** How long the login lasts and when it ends (milliseconds of [clockMs]); 0 while the app does not know. */
    @Volatile private var lifeTotalS = 0L
    @Volatile private var expiresAtMs = 0L
    @Volatile private var renewing = false

    /** Whether a request renews a login that is in the last quarter of its life; the tests turn it off. */
    var autoRefresh = true

    /** Takes the life of a login the server has just told (`expires_s`), counted from now. */
    private fun adoptLife(expiresS: Long) {
        if (expiresS <= 0) return
        if (lifeTotalS <= 0 || expiresS > lifeTotalS) lifeTotalS = expiresS
        expiresAtMs = clockMs() + expiresS * 1000
    }

    private fun forgetToken() { token = ""; lifeTotalS = 0; expiresAtMs = 0 }

    /**
     * Listens to one stream of events until it ends; [onMessage] is called for every message. Cancelling the caller closes the socket. A refusal never forgets the token: the ordinary requests decide that.
     */
    @OptIn(InternalCoroutinesApi::class)
    suspend fun listen(kind: LiveKind, onMessage: () -> Unit): Unit = withContext(Dispatchers.IO) {
        val stream = LiveStream(origin, token, kind, "EH3D-ANDROID-CONTROL/${BuildConfig.VERSION_NAME}", settings.timeoutS)
        // a blocked read does not see a cancel: closing the socket ends it
        val closer = currentCoroutineContext().job.invokeOnCompletion(onCancelling = true, invokeImmediately = true) { stream.close() }
        try {
            stream.open()
            ensureActive()
            stream.read(onMessage)
        } finally {
            closer.dispose()
            stream.close()
        }
    }

    private fun configure(connection: HttpURLConnection, method: String, body: String?) {
        connection.requestMethod = method
        connection.connectTimeout = settings.timeoutS * 1000
        connection.readTimeout = settings.timeoutS * 1000
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "EH3D-ANDROID-CONTROL/${BuildConfig.VERSION_NAME}")
        if (token.isNotEmpty()) connection.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
        }
    }

    /** One try: the connection is made first, so a failure there is known to have sent nothing. */
    private suspend fun once(path: String, method: String, body: String?, readTimeoutS: Int = settings.timeoutS): String = withContext(Dispatchers.IO) {
        val connection = try { URL(origin.trimEnd('/') + "/api/v1" + path).openConnection() as HttpURLConnection } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer", neverSent = true) }
        try {
            configure(connection, method, body)
            connection.readTimeout = readTimeoutS * 1000
            ServerTrust.prepare(connection, connection.url.host)
            try { connection.connect() } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer", neverSent = true) }
            if (body != null) try { connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) } } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer") }
            val status = try { connection.responseCode } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer") }
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = readAnswer(stream, status)
            if (status !in 200..299) {
                val (code, detail) = describeError(status, text)
                // the server refused the login: the token is forgotten here, and nothing else asks with it (the person signs in again)
                if (status == 401 && token.isNotEmpty() && !path.endsWith("/login")) forgetToken()
                throw ApiException(status, code, detail.ifBlank { code })
            }
            // another web service (a router, a proxy page) answers 200 with something that is not JSON: that is an error to show, not a crash
            if (!isJson(text)) throw ApiException(status, "bad_json", "the answer is not JSON")
            text
        } finally { connection.disconnect() }
    }

    /**
     * One try of the light view of the settings: `If-None-Match` carries the ETag of the last answer, a `304` is [LightReply.NotModified], and an answer longer than [LIGHT_MAX_BYTES] is never read to the end
     * (it ends as the error `download_too_big`). The text is not checked here: the model reads it whole or refuses it.
     */
    private suspend fun onceLight(etag: String?): LightReply = withContext(Dispatchers.IO) {
        val connection = try { URL(origin.trimEnd('/') + "/api/v1" + LIGHT_PATH).openConnection() as HttpURLConnection } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer", neverSent = true) }
        try {
            configure(connection, "GET", null)
            ServerTrust.prepare(connection, connection.url.host)
            if (etag != null) connection.setRequestProperty("If-None-Match", etag)
            try { connection.connect() } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer", neverSent = true) }
            val status = try { connection.responseCode } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer") }
            if (status == 304) return@withContext LightReply.NotModified
            if (status !in 200..299) {
                val text = readAnswer(connection.errorStream, status)
                val (code, detail) = describeError(status, text)
                if (status == 401 && token.isNotEmpty()) forgetToken()
                throw ApiException(status, code, detail.ifBlank { code })
            }
            val declared = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: 0L
            val bytes = try { if (declared > LIGHT_MAX_BYTES) null else connection.inputStream.use { readCapped(it, LIGHT_MAX_BYTES) } } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer") }
            if (bytes == null) throw ApiException(status, "download_too_big", "the answer is longer than $LIGHT_MAX_BYTES bytes")
            LightReply.Fresh(bytes.toString(Charsets.UTF_8), connection.getHeaderField("ETag"))
        } finally { connection.disconnect() }
    }

    /** Renews the login first when it is in the last quarter of its life; a failure here is left to the request itself to find out. */
    private suspend fun renewIfDue(path: String) {
        if (!autoRefresh || renewing || token.isEmpty() || path.startsWith("/auth/") || path.endsWith("/login")) return
        if (!RefreshRule.due(lifeTotalS, (expiresAtMs - clockMs()) / 1000)) return
        renewing = true
        try { refresh() } catch (_: ApiException) { } finally { renewing = false }
    }

    protected suspend fun call(path: String, method: String = "GET", body: String? = null): String {
        renewIfDue(path)
        var retry = 0
        while (true) {
            try { return once(path, method, body) } catch (error: ApiException) {
                if (retry >= settings.retries || !RetryRules.mayRepeat(method, error.status, error.neverSent)) throw error
                pause(RetryRules.delayMs(retry))
                retry += 1
            }
        }
    }

    private fun q(value: String) = URLEncoder.encode(value, "UTF-8")

    /** Longer than the server can wait for a machine (its setting goes up to 60 s, plus 12 s). */
    private val STOP_ALL_WAIT_S = 75

    /** The server may take its own time limit to talk to the printer before it answers. */
    private val PRINTER_FILES_WAIT_S = 120

    /** The server waits up to 90 s for the check of a head. */
    private val HEAD_CHECK_WAIT_S = 120

    /** Longer than the server takes to ask a node and send it an image (120 s for the upload alone). */
    private val NODE_SEND_WAIT_S = 150

    /** The image goes up with the check, and the server asks the node before it answers. */
    private val NODE_CHECK_WAIT_S = 60

    suspend fun health(): String = JSONObject(call("/health")).optString("version")

    /** What the server says about the version of the app it offers (a server of before has no such route and answers 404). */
    suspend fun appOffer(): String = call("/app/android")

    /**
     * Writes the APK the server offers to [dest], with the same login and the same pinned key as every request. No more than [size] bytes (what the server announced)
     * are ever written; [onProgress] gets the percent. The caller checks the hash and who signed it.
     */
    open suspend fun downloadApp(dest: java.io.File, size: Long, onProgress: (Int) -> Unit): Unit = withContext(Dispatchers.IO) {
        val connection = try { URL(origin.trimEnd('/') + "/api/v1/app/android/apk").openConnection() as HttpURLConnection } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer", neverSent = true) }
        try {
            configure(connection, "GET", null)
            ServerTrust.prepare(connection, connection.url.host)
            try {
                connection.connect()
                val status = connection.responseCode
                if (status !in 200..299) {
                    val (code, detail) = describeError(status, readAnswer(connection.errorStream, status))
                    if (status == 401 && token.isNotEmpty()) forgetToken()
                    throw ApiException(status, code, detail.ifBlank { code })
                }
                var written = 0L
                connection.inputStream.use { input ->
                    dest.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            written += read
                            if (written > size) throw ApiException(status, "download_too_big", "the file is longer than the server said")
                            output.write(buffer, 0, read)
                            onProgress((written * 100 / size.coerceAtLeast(1)).toInt())
                        }
                    }
                }
            } catch (error: ApiException) { throw error } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer") }
        } finally { connection.disconnect() }
    }
    suspend fun setupNeeded(): Boolean = JSONObject(call("/setup")).optBoolean("needed")

    suspend fun setup(code: String, name: String, password: String): Unit {
        call("/setup", "POST", JSONObject().put("code", code).put("name", name).put("password", password).toString())
    }

    suspend fun login(name: String, password: String, code: String = ""): Login {
        // The single login of the server: the application it is for is kept with the login and in the audit. [code] is the second step, sent only when the person typed one.
        val body = JSONObject().put("name", name).put("password", password).put("app", LOGIN_APP)
        if (code.isNotEmpty()) body.put("code", code)
        val j = JSONObject(call("/auth/login", "POST", body.toString()))
        val expires = j.optLong("expires_s", 0)
        val result = Login(j.optString("token"), j.optString("name", name), j.optString("role", "viewer"), j.optString("session_id"), expires)
        token = result.token
        adoptLife(expires)
        return result
    }

    // ---- two-step sign-in of the own account (`/auth/totp`)
    private fun <T> read(value: T?): T = value ?: throw ApiException(200, "bad_json", "the answer is not what the route gives")

    suspend fun totpStatus(): TwoStepStatus = read(TwoStep.parseStatus(call("/auth/totp")))

    /** A secret for an authenticator app, after the password; nothing changes until a code of it is sent to [totpEnable]. */
    suspend fun totpSetup(password: String): TwoStepSetup = read(TwoStep.parseSetup(call("/auth/totp/setup", "POST", JSONObject().put("password", password).toString())))

    /** Turns the second step on with the first code of the app: the other logins of the person are closed; answers the recovery codes. */
    suspend fun totpEnable(code: String): List<String> = read(TwoStep.parseRecovery(call("/auth/totp/enable", "POST", JSONObject().put("code", code).toString())))

    suspend fun totpDisable(password: String, code: String) { call("/auth/totp/disable", "POST", JSONObject().put("password", password).put("code", code).toString()) }

    /** New recovery codes; the earlier ones stop working. */
    suspend fun totpRecoveryCodes(password: String, code: String): List<String> =
        read(TwoStep.parseRecovery(call("/auth/totp/recovery-codes", "POST", JSONObject().put("password", password).put("code", code).toString())))

    /** Makes the login last again (`POST /auth/refresh`): the token stays the same; answers the seconds that are left. */
    suspend fun refresh(): Long {
        val left = JSONObject(call("/auth/refresh", "POST", "{}")).optLong("expires_s", 0)
        adoptLife(left)
        return left
    }

    /** The notices of the server for this person, the newest first (`GET /notifications`). */
    suspend fun notifications(): List<ServerNotice> = read(parseNotices(call("/notifications?limit=100")))

    /** Marks as read the notices that are named, for this person only. */
    suspend fun markNotificationsRead(ids: List<Long>) { call("/notifications/read", "POST", readNoticesBody(ids)) }

    /** The open logins of the person who asks (`GET /auth/sessions`), the newest first. */
    suspend fun sessions(): List<AuthSession> = parseSessions(call("/auth/sessions"))

    /** Closes one login of the list (a phone that was lost): its token stops working at once. */
    suspend fun closeSession(id: String) { call("/auth/sessions/${q(id)}", "DELETE") }

    /** Ends every login of the person, this one too. */
    suspend fun logoutAll() { call("/auth/logout-all", "POST", "{}") }

    /** The machines of the plugins of the server (laser, pick-and-place, printer...) with what each says of itself in `detail`; the ones of the drilling and routing machines are in the fleet. */
    suspend fun workMachines(): List<WorkMachine> = parseWorkMachines(call("/work/machines"))

    /** The objects of a vector job of a laser machine with the layers its operations give and the limits of the machine (`POST .../laser/objects`, scope `jobs:prepare`); [body] is the job (`LaserObjects.listBody`). Nothing is created. */
    suspend fun laserObjects(machine: String, body: String): ObjectList =
        LaserObjects.parseList(call("/work/machines/${q(machine)}/laser/objects", "POST", body)) ?: throw ApiException(200, "bad_json", "the answer is not a list of objects")

    /** Asks the server to check the changes of the objects against the job and the machine (`POST .../laser/objects/check`). A broken rule is `422 bad_objects` (see `LaserObjects.refusalOf`). Nothing is applied to a job and nothing is sent to a machine. */
    suspend fun checkLaserObjects(machine: String, body: String): Checked =
        LaserObjects.parseChecked(call("/work/machines/${q(machine)}/laser/objects/check", "POST", body)) ?: throw ApiException(200, "bad_json", "the answer is not a check of the changes")

    /** The feeder and head nodes of the pick-and-place machines, with their health as the server last saw it (read only; a server where the nodes are switched off answers 501). */
    suspend fun pnpNodes(): List<PnpNode> = parsePnpNodes(call("/pnp/nodes"))

    /** The firmware version of each node next to the one the server expects (read only; `501 node_versions_off` while the server does not read them). */
    suspend fun nodeVersions(): List<NodeVersion> = parseNodeVersions(call("/nodes/versions"))

    /** The drilling nodes registered for firmware updates and whether the updates are on (administrator; the phone registers and revokes none). */
    suspend fun nodeUpdates(): NodeUpdateList = parseNodeUpdates(call("/node-updates")) ?: throw ApiException(200, "bad_json", "the answer is not the list of the nodes")

    /** What one node says now: the server asks it and nothing is written on it (read only). */
    suspend fun updateNodeInfo(id: String): UpdateNodeInfo = parseUpdateNodeInfo(call("/node-updates/${q(id)}/info")) ?: throw ApiException(200, "bad_json", "the answer has no version")

    /** The fingerprint of the certificate a node reached over HTTPS shows now (`GET .../certificate`): only the handshake, nothing is sent to the node. */
    suspend fun nodeCertificate(id: String): String =
        parseShownCertificate(call("/node-updates/${q(id)}/certificate")) ?: throw ApiException(200, "bad_json", "the answer has no fingerprint")

    /** Trusts that certificate, after the person compared it, with the password typed again (`POST .../certificate`). The server never replaces a confirmed one. */
    suspend fun confirmNodeCertificate(id: String, sha256: String, identity: Identity) { call("/node-updates/${q(id)}/certificate", "POST", certificateBody(sha256, identity)) }

    /** Has the server check an image and its signature for a node (`POST .../image`): nothing is written on the node. */
    suspend fun checkNodeImage(id: String, image: ByteArray, signature: String): CheckedImage {
        val path = "/node-updates/${q(id)}/image"
        renewIfDue(path)
        val answer = once(path, "POST", imageBody(image, signature), maxOf(settings.timeoutS, NODE_CHECK_WAIT_S))
        return parseCheckedImage(answer) ?: throw ApiException(200, "bad_json", "the answer is not the check of an image")
    }

    /** Confirms that very image with the password typed again (`POST .../send`): one request, sent once, and the node restarts. The upload to the node may take minutes. */
    suspend fun sendNodeImage(id: String, sha256: String, identity: Identity) {
        val path = "/node-updates/${q(id)}/send"
        renewIfDue(path)
        val answer = once(path, "POST", sendBody(sha256, identity), maxOf(settings.timeoutS, NODE_SEND_WAIT_S))
        if (!parseRestarting(answer)) throw ApiException(200, "bad_json", "the answer does not say the node is restarting")
    }

    private fun segment(value: String) = q(value).replace("+", "%20")

    /** The jobs scheduled for a time of day that the person sees (`GET /work/schedules`). */
    suspend fun schedules(): ScheduleList = parseSchedules(call("/work/schedules")) ?: throw ApiException(200, "bad_json", "the answer is not the list of scheduled jobs")

    /** Takes one scheduled job away (`DELETE /work/schedules/{id}`); a job it already queued stays. */
    suspend fun removeSchedule(id: String) { call("/work/schedules/${segment(id)}", "DELETE") }

    /** What a `bambu` machine says of its printer (`GET .../state`), read only. */
    suspend fun bambuState(machine: String): BambuReading =
        parseBambuReading(call("/work/machines/${segment(machine)}/state")) ?: throw ApiException(200, "bad_json", "the answer is not the state of a printer")

    /** The projects the person sees (`GET /projects`), without their withdrawn revisions. */
    suspend fun sharedProjects(): List<SharedProject> = parseSharedProjects(call("/projects?limit=200")) ?: throw ApiException(200, "bad_json", "the answer is not the list of projects")

    /** One project with its revisions; the withdrawn ones only when [withdrawn] asks for them. */
    suspend fun sharedProject(id: String, withdrawn: Boolean): SharedProject =
        parseSharedProject(call("/projects/${segment(id)}" + (if (withdrawn) "?withdrawn=true" else ""))) ?: throw ApiException(200, "bad_json", "the answer is not a project")

    /** Withdraws one revision, or brings it back (the owner of the project or an administrator). No file is deleted. */
    suspend fun setRevisionWithdrawn(id: String, number: Long, withdraw: Boolean) { call("/projects/${segment(id)}/revisions/$number/" + (if (withdraw) "withdraw" else "restore"), "POST", "{}") }

    /** The processes of the pick-and-place boards the server keeps (read only). */
    suspend fun boardProcesses(): List<BoardProcess> = parseProcesses(call("/pnp/processes")) ?: throw ApiException(200, "bad_json", "the answer is not the list of processes")

    /** The results of the material tests of a laser (read only). */
    suspend fun materialTests(): List<MaterialTest> = parseMaterialTests(call("/laser/material-tests")) ?: throw ApiException(200, "bad_json", "the answer is not the list of tests")

    /** The actuators and the dispenser of a head node, read now. */
    suspend fun headOutputs(node: String): HeadOutputs = parseHeadOutputs(call("/pnp/nodes/${segment(node)}/outputs")) ?: throw ApiException(200, "bad_json", "the answer is not the outputs of a head")

    /**
     * Switches something of a head on, or runs its check: the password typed now opens the order (`POST /auth/motion-unlock`), which is then sent once and never
     * repeated. Returns the result of the check, or null for the other orders. There is no other call of the app that switches an output on.
     */
    suspend fun headSwitchOn(node: String, password: String, order: HeadOn): HeadCheck? {
        call("/auth/motion-unlock", "POST", JSONObject().put("password", password).toString())
        val check = order === HeadOn.Check
        val text = once("/pnp/nodes/${segment(node)}/${order.route}", "POST", order.body, if (check) maxOf(settings.timeoutS, HEAD_CHECK_WAIT_S) else settings.timeoutS)
        return if (check) parseHeadCheck(text) ?: throw ApiException(200, "bad_json", "the answer is not the check of a head") else null
    }

    /**
     * Says that a person looked at the head and every nozzle is parked: the password typed now opens the order, which is then sent once and never repeated.
     * The server does not switch anything on with it.
     */
    suspend fun confirmHeadParked(node: String, password: String) {
        call("/auth/motion-unlock", "POST", JSONObject().put("password", password).toString())
        once("/pnp/nodes/${segment(node)}/parked", "POST", JSONObject().put("confirm", true).toString())
    }

    /** Switches one actuator of a head off. */
    suspend fun headActuatorOff(node: String, actuator: Int) { call("/pnp/nodes/${segment(node)}/actuator", "POST", HeadOff.actuator(actuator)) }

    /** Stops the paste dispenser of a head. */
    suspend fun headDispenserStop(node: String) { call("/pnp/nodes/${segment(node)}/dispenser", "POST", HeadOff.dispenser()) }

    /** The `.3mf` files of a Bambu Lab printer (`GET .../bambu/files`). */
    suspend fun printerFiles(machine: String): PrinterFiles =
        parsePrinterFiles(renewIfDue("/work/machines").let { once("/work/machines/${segment(machine)}/bambu/files", "GET", null, maxOf(settings.timeoutS, PRINTER_FILES_WAIT_S)) }) ?: throw ApiException(200, "bad_json", "the answer is not the list of files")

    /** Writes one file of the printer into [out], never more than [max] bytes, with the same login and the same pinned key as every request. */
    suspend fun downloadPrinterFile(machine: String, name: String, max: Long, out: java.io.OutputStream): Unit = withContext(Dispatchers.IO) {
        val path = "/api/v1/work/machines/${segment(machine)}/bambu/files/${segment(name)}"
        val connection = try { URL(origin.trimEnd('/') + path).openConnection() as HttpURLConnection } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer", neverSent = true) }
        try {
            configure(connection, "GET", null)
            connection.readTimeout = PRINTER_FILES_WAIT_S * 1000
            ServerTrust.prepare(connection, connection.url.host)
            try { connection.connect() } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer", neverSent = true) }
            val status = try { connection.responseCode } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer") }
            if (status !in 200..299) {
                val (code, detail) = describeError(status, readAnswer(connection.errorStream, status))
                if (status == 401 && token.isNotEmpty()) forgetToken()
                throw ApiException(status, code, detail.ifBlank { code })
            }
            try {
                connection.inputStream.use { input ->
                    val buffer = ByteArray(8192)
                    var written = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        written += n
                        if (written > max) throw ApiException(status, "download_too_big", "the file is longer than the server said")
                        // a copy that cannot be written is not a server that does not answer
                        try { out.write(buffer, 0, n) } catch (error: IOException) { throw ApiException(status, "local_write", error.message ?: "the copy cannot be written") }
                    }
                    val declared = connection.getHeaderField("Content-Length")?.toLongOrNull()
                    if (declared != null && written != declared) throw ApiException(0, "unreachable", "the file did not arrive whole")
                }
            } catch (error: ApiException) { throw error
            } catch (error: IOException) { throw ApiException(0, "unreachable", error.message ?: "no answer") }
        } finally { connection.disconnect() }
    }

    /** The projects one application keeps in the store of the server (read only). */
    suspend fun storeProjects(app: String): List<StoreProject> = parseStoreProjects(call("/apps/${q(app)}/projects?limit=200")) ?: throw ApiException(200, "bad_json", "the answer is not the list of projects")

    /** The `.eh3d` files of one project of the store (read only). */
    suspend fun storeEh3dFiles(app: String, id: String): List<String> =
        parseStoreEh3dFiles(call("/apps/${q(app)}/projects/${q(id).replace("+", "%20")}/files")) ?: throw ApiException(200, "bad_json", "the answer is not the list of files")

    /** The production lots of one `.eh3d` file (read only; `409 fabrication_off` while the switch is off). */
    suspend fun lotResults(app: String, id: String, file: String): LotResults =
        parseLotResults(call("/apps/${q(app)}/projects/${q(id).replace("+", "%20")}/fabrication/branches/production?file=${q(file)}")) ?: throw ApiException(200, "bad_json", "the answer is not the lots of the file")

    /**
     * The 3D printers the server watches, read only: this GET is the only thing the phone asks about them (a server with the list switched off answers 501). An answer that is not the contract
     * is `bad_json`, never an empty list.
     */
    suspend fun printers(): List<Printer> = parsePrinters(call("/printers")) ?: throw ApiException(200, "bad_json", "the answer is not the list of printers")

    /** What a printer says in plain words, in the language of the person (`GET /printers/{id}/access?lang=`, contract `eh3d.printers.access/1`). Read only. An answer that is not the contract is `bad_json`. */
    suspend fun printerAccess(id: String, lang: String): PrinterAccess =
        parsePrinterAccess(call("/printers/${q(id)}/access?lang=${q(lang)}")) ?: throw ApiException(200, "bad_json", "the answer is not the plain words of a printer")

    /** How the last prints of a printer went (`GET /printers/{id}/history?limit=`, contract `eh3d.printers.history/1`), the newest first. Read only. */
    suspend fun printerHistory(id: String): PrinterHistory =
        parsePrinterHistory(call("/printers/${q(id)}/history?limit=$HISTORY_ASK")) ?: throw ApiException(200, "bad_json", "the answer is not the history of a printer")

    /**
     * The project files (`.eh3d`) in the folder of the server (`GET /folder-projects`, contract `eh3d.project-list/1`), read only. A server whose folder is not set answers 409 `project_folder_off`; a folder
     * that cannot be read, 500 `project_folder_unreadable`. An answer that is not the contract is `bad_json`.
     */
    suspend fun folderProjects(): FolderProjects = parseFolderProjects(call("/folder-projects")) ?: throw ApiException(200, "bad_json", "the answer is not the list of project files")

    /** The branches of one project file of the folder, by the identifier inside the file (`GET /folder-projects/{id}/branches`). Read only. */
    suspend fun folderBranches(id: String): FolderBranches =
        parseFolderBranches(call("/folder-projects/${q(id).replace("+", "%20")}/branches")) ?: throw ApiException(200, "bad_json", "the answer is not the branches of a project file")

    /** The jobs of the generic queue of the server (the newest first, at most 100): the ones that wait, run or are held are the ones the app shows. */
    suspend fun workJobs(): List<WorkJob> = parseWorkJobs(call("/work/jobs?limit=100"))
    /** The travel check and the loosened rules of one job, from its view (`GET /work/jobs/{id}`). */
    suspend fun workCheck(id: String): WorkCheck = WorkChecks.parse(call("/work/jobs/${q(id)}")) ?: throw ApiException(200, "bad_json", "the answer is not a job")

    /**
     * The route of the server that starts a job of the queue. No screen of the app calls it: a phone never sets a machine going. With [hash] the start names the hash that was shown, so a job that
     * changed since is refused (`stale_authorization`) and nothing starts; without it the body is empty, as before.
     */
    suspend fun startWorkJob(id: String, hash: String = "") { call("/work/jobs/${q(id)}/start", "POST", if (hash.isEmpty()) "{}" else JSONObject().put("toolpath_sha256", hash).toString()) }

    /** The route that authorizes the hash of a job that waits (scope `jobs:authorize`). No screen of the app calls it: the authorization is given in Studio or on the panel of the machine. */
    suspend fun authorizeWorkJob(id: String, hash: String) { call("/work/jobs/${q(id)}/authorize", "POST", JSONObject().put("toolpath_sha256", hash).toString()) }

    /** Creates a print from a file of the phone: the server checks it and keeps it in the queue, held. Nothing is started. */
    suspend fun createHeldPrint(machine: String, name: String, text: String) { call("/work/jobs", "POST", heldPrintBody(machine, name, text)) }

    /** Sends a program file to a CNC or laser machine: the server checks it and keeps it held. Nothing is started, and no phone can start it. */
    suspend fun sendPhoneFile(machine: String, name: String, text: String) { call("/work/machines/${q(machine)}/phone-file", "POST", phoneFileBody(name, text)) }

    /** Cancels a job of the queue that waits or is held. */
    suspend fun cancelWorkJob(id: String) { call("/work/jobs/${q(id)}/cancel", "POST", "{}") }

    /**
     * The emergency stop of a machine of a plugin, at once and with no question: the route of its plugin when it has one (CNC and 3D printer: heaters off, motors released, machine latched; laser:
     * the job ends, a real controller gets the feed hold and the soft reset, and the machine latches), else the cancel of the job that runs on it. A server from before the laser had that route
     * (404 or 501) is asked to cancel the job instead. A machine with neither a route nor a job asks for nothing. A stop that got no answer is sent once more: the server takes a stop twice
     * without harm, and one that never arrived is worse than one that arrives twice. [answered] gets what the server says of the stop (the cancel of a job says nothing: sent).
     * Returns false when there was nothing to send.
     */
    suspend fun emergencyStopWork(machine: WorkMachine, answered: (StopAnswer) -> Unit = {}): Boolean {
        val cancel: String? = if (machine.job.isNotEmpty()) "/work/jobs/${q(machine.job)}/cancel" else null
        val own: String? = MachineSafety.stopRoute(machine.plugin)?.let { "/work/machines/${q(machine.id)}/$it" }
        val path = own ?: cancel ?: return false
        val answer = try {
            sendStop(path)
        } catch (error: ApiException) {
            if (machine.plugin != "laser" || own == null || cancel == null || (error.status != 404 && error.status != 501)) throw error
            sendStop(cancel)
        }
        answered(parseStopAnswer(answer))
        return true
    }

    /**
     * The stop of every machine the server drives (`POST /stop-all`): one request, sent once, and the report of how each machine ended. The answer may take as long as the server waits for the
     * slowest machine, so it is given longer than the other requests; a server that cannot be reached fails at the connection, as fast as always.
     */
    suspend fun stopEverything(): StopAllReport =
        parseStopAll(once("/stop-all", "POST", "{}", maxOf(settings.timeoutS, STOP_ALL_WAIT_S))) ?: throw ApiException(200, "bad_json", "the answer is not a stop report")

    /** One stop, sent once more when it got no answer. */
    private suspend fun sendStop(path: String): String =
        try { call(path, "POST", "{}") } catch (error: ApiException) { if (error.status == 0) call(path, "POST", "{}") else throw error }

    /** One order to a machine of the plugin `bambu` (`light`, `fan`, `temperature` or `print`); the bodies are those of `BambuOrders`. The POST is never sent twice once the server has answered. */
    suspend fun bambuOrder(machine: String, order: String, body: String) {
        call("/work/machines/${q(machine)}/bambu/$order", "POST", body)
    }

    /** Switches one heater of a 3D printer off (a target of 0). Like a stop, one with no answer is sent once more: twice does no harm. */
    suspend fun heaterOff(machine: String, heater: String) {
        val path = "/work/machines/${q(machine)}/temperatures"
        val body = MachineSafety.heaterOffBody(heater)
        try { call(path, "PUT", body) } catch (error: ApiException) { if (error.status == 0) call(path, "PUT", body) else throw error }
    }

    /** The restart of the server that waits for a person, or null (an administrator only; `GET /updates`). */
    suspend fun restartWaiting(): RestartWaiting? = parseRestartWaiting(call("/updates"))

    /** Confirms the restart that was on the screen (`POST /updates/restart`), sent once. */
    suspend fun confirmRestart(shown: RestartWaiting) { call("/updates/restart", "POST", restartBody(shown)) }

    /** Where a CNC machine is (`GET`, read only); the text of the answer is read by `CncPosition.parse`. */
    suspend fun cncPosition(machine: String): String = call("/work/machines/${q(machine)}/position")

    /** Adjusts the laser job that runs on a machine (`POST /work/machines/{id}/laser/adjust`, an operator): the body is the one `checkAdjust` made; the text of the answer is read by `LiveAdjust.parseAnswer`. */
    suspend fun laserAdjust(machine: String, body: String): String = call("/work/machines/${q(machine)}/laser/adjust", "POST", body)

    /** Makes the server forget the certificate it remembered for a Bambu printer (an administrator, after the person confirmed); the answer says `forgotten`. Sent once like any order. */
    suspend fun bambuForgetCertificate(machine: String): String =
        call("/work/machines/${q(machine)}/bambu/forget-certificate", "POST", BambuCertificate.forgetBody())

    /** Whether the server takes a jog or a test fire at all (`GET /auth/motion-unlock`, its field `enabled`: the switch `hand_motion_enabled`, off by default there). */
    suspend fun handMotionEnabled(): Boolean = HoldToRun.parseEnabled(call("/auth/motion-unlock"))

    /** Asks for a hold-to-run of a machine after the person confirmed apart (`POST /work/machines/{id}/hold`): a phone jogs or test-fires only while it beats the hold. */
    suspend fun holdArm(machine: String): HoldTicket =
        HoldToRun.parseTicket(call("/work/machines/${q(machine)}/hold", "POST", HoldToRun.askBody())) ?: throw ApiException(200, "bad_json", "the answer is not a hold")

    /** One beat of the hold while the finger is on the button. */
    suspend fun holdBeat(machine: String, hold: String) { call("/work/machines/${q(machine)}/hold/${q(hold)}/beat", "POST", "{}") }

    /** The finger left the button: the hold ends (and the server stops a move it allowed that may still be going). */
    suspend fun holdRelease(machine: String, hold: String) { call("/work/machines/${q(machine)}/hold/${q(hold)}", "DELETE") }

    /** A jog or a test fire that names the hold (`HoldToRun.jogBody`, `HoldToRun.fireBody`). Never sent twice once the server has answered. */
    suspend fun heldOrder(machine: String, route: String, body: String) { call("/work/machines/${q(machine)}/$route", "POST", body) }

    /** Releases the latch of an emergency stop or of a fault (an administrator); a plugin that does not latch has no such route and nothing is asked. Returns false when there was nothing to send. */
    suspend fun releaseWork(machine: WorkMachine): Boolean = releaseWorkReply(machine) != null

    /** The same release with the text of the answer (it may say that the printer was not restarted); null when there was nothing to send. */
    suspend fun releaseWorkReply(machine: WorkMachine): String? {
        val route = MachineSafety.releaseRoute(machine.plugin) ?: return null
        return call("/work/machines/${q(machine.id)}/$route", "POST", "{}")
    }

    /** The contract of the settings of the server with the values in force (`GET /settings/contract`): administrators only, any other role is refused with 403. Answers the text of the reply. */
    suspend fun settingsContract(): String = call("/settings/contract")

    /**
     * The values in force of the settings, light and read only (`GET /settings/values`): any login. [etag] is the tag of the last answer; the server answers `304` when nothing changed. The text of a new
     * answer is read by the model (`parseLight`), which refuses what it does not trust.
     */
    suspend fun settingsValues(etag: String?): LightReply {
        renewIfDue(LIGHT_PATH)
        var retry = 0
        while (true) {
            try { return onceLight(etag) } catch (error: ApiException) {
                if (retry >= settings.retries || !RetryRules.mayRepeat("GET", error.status, error.neverSent)) throw error
                pause(RetryRules.delayMs(retry))
                retry += 1
            }
        }
    }

    /** Writes one setting by the method and the route its entry of the contract names (path without `/api/v1`). Answers the text of the reply: the new policy and, in `changed`, what the server did. */
    suspend fun writeSetting(method: String, path: String, body: String): String = call(path, method, body)

    /** The switches of security of the server that the app explains (administrators only; any other role is refused with 403). */
    suspend fun policySwitches(): List<PolicySwitch> = parsePolicySwitches(call("/auth/policy"))

    suspend fun session(): Login {
        val j = JSONObject(call("/session"))
        return Login(token, j.optString("name"), j.optString("role", "viewer"))
    }

    suspend fun logout() { runCatching { call("/auth/logout", "POST", "{}") } }

    suspend fun fleet(): Fleet = parseFleet(call("/fleet"))

    /** Registers this phone for the notices the server sends through Firebase, or takes it away. */
    suspend fun registerPhone(token: String) { call("/push/devices", "POST", org.json.JSONObject().put("token", token).toString()) }
    suspend fun forgetPhone(token: String) { call("/push/devices", "DELETE", org.json.JSONObject().put("token", token).toString()) }
    suspend fun jobs(machine: String? = null): List<JobSummary> = parseJobs(call("/jobs" + (machine?.let { "?machine=${q(it)}" } ?: "")))
    suspend fun job(id: String): Job = parseJob(call("/jobs/${q(id)}"))
    suspend fun start(id: String) { call("/jobs/${q(id)}/start", "POST", "{}") }
    /** [question] is the one on the screen (`pause.question`): the server refuses the answer when the job asks something else by then. A server of an earlier version gives none. */
    suspend fun confirm(id: String, question: String? = null) { call("/jobs/${q(id)}/confirm", "POST", answerBody(question)) }
    suspend fun cancel(id: String) { call("/jobs/${q(id)}/cancel", "POST", "{}") }
    suspend fun delete(id: String) { call("/jobs/${q(id)}", "DELETE") }
    /** Holds a running G-code job, and lets a held one (or one that goes on after a stop) go on. */
    suspend fun pause(id: String) { call("/jobs/${q(id)}/pause", "POST", "{}") }
    suspend fun resume(id: String, question: String? = null) { call("/jobs/${q(id)}/resume", "POST", answerBody(question)) }
    private fun answerBody(question: String?): String = question?.let { org.json.JSONObject().put("question", it).toString() } ?: "{}"

    /** Makes a new job, ready and not started, from the request the server kept for a cancelled or failed one, with the work already done left out: the file is not asked for again. */
    suspend fun resumeFrom(id: String): Job = parseJob(call("/jobs/${q(id)}/resume-from", "POST", "{}"))

    /** The switch of the machine for the `$` lines of GRBL (read only here: an administrator changes it in Studio). */
    suspend fun allowDollar(machine: String): Boolean = parseAllowDollar(call("/machines/${q(machine)}"))

    /** Plans a job and answers its view, creating nothing: the tools of the file, the holes, the lines of a G-code program. */
    suspend fun preview(machine: String, body: String): JobView = parsePreview(call("/machines/${q(machine)}/preview", "POST", body))

    /** Plans a job and keeps it ready (it never starts by itself); the answer is the job. */
    suspend fun createJob(machine: String, body: String): Job = parseJob(call("/machines/${q(machine)}/jobs", "POST", body))

    /** The spindle of the machine, its limits and the switch that says what happens to a job that asks for more. */
    suspend fun spindle(machine: String): SpindleInfo = parseSpindle(call("/machines/${q(machine)}/spindle"))

    /** Sets the spindle (`original`, `vfd` or empty for none) and/or the switch (`reject` or `warn`); what is null stays as it was. Administrator only. */
    suspend fun setSpindle(machine: String, spindle: String?, guard: String?): SpindleInfo {
        val body = JSONObject()
        if (spindle != null) body.put("spindle", spindle)
        if (guard != null) body.put("guard", guard)
        return parseSpindle(call("/machines/${q(machine)}/spindle", "PUT", body.toString()))
    }

    suspend fun head(machine: String): HeadStatus = parseHead(call("/machines/${q(machine)}/head/status"))
    suspend fun measure(machine: String, samples: Int = 7): Measure = parseMeasure(call("/machines/${q(machine)}/head/measure?samples=$samples", "POST", "{}"))

    /** The ring of LEDs around the camera: off (level 0) or on in the white of the camera at a level; the node keeps its own ceiling. */
    suspend fun setLight(machine: String, level: Int): RingLight {
        val path = "/machines/${q(machine)}/head/light"
        return parseRingLight(call(if (level <= 0) "$path?on=0" else "$path?on=1&level=${level.coerceAtMost(100)}&tone=white&sectors=all", "POST", "{}"))
    }

    /** A quality check: the ring is lit at [light] (0: left as it is), the picture is taken, the analyser of the shop judges it and the ring shows how it went. [holeMm] is the width of the hole of the job in the centre (0: none). */
    suspend fun inspect(machine: String, light: Int, holeMm: Double): Quality {
        val holes = if (holeMm > 0.0) """[{"x_mm":0,"y_mm":0,"dia_mm":${"%.3f".format(java.util.Locale.ROOT, holeMm)}}]""" else "[]"
        val lit = if (light > 0) ""","light":${light.coerceAtMost(100)},"restore_light":true""" else ""
        return parseQuality(call("/machines/${q(machine)}/head/inspect", "POST", """{"holes":$holes$lit}"""))
    }

    /** The last check of the machine (made from here or from another program), or null when there has been none since the server started. */
    suspend fun lastInspection(machine: String): Quality? =
        try { parseQuality(call("/machines/${q(machine)}/head/inspect")) } catch (error: ApiException) { if (error.code == "no_inspection") null else throw error }

    /** Makes the profile of the analyser one of the presets: 0 standard, 1 fine pitch, 2 prototype. */
    suspend fun inspectPreset(machine: String, index: Int) {
        val name = listOf("standard", "fine_pitch", "prototype")[index.coerceIn(0, 2)]
        call("/machines/${q(machine)}/head/inspect/profile", "PUT", """{"preset":"$name"}""")
    }

    /** Sets the scale of the picture from the hole that was just measured. */
    suspend fun inspectCalibrate(machine: String) { call("/machines/${q(machine)}/head/inspect/calibrate", "POST", "{}") }

    /** The address of the camera of the head, as the server hands it on; the token is in the address because a picture cannot carry a header. */
    /** The address of the camera without any credential: [withTicket] adds a one-use ticket just before it is opened. */
    fun streamUrl(machine: String): String = origin.trimEnd('/') + "/api/v1/machines/${q(machine)}/head/stream"

    /** [url] with a new ticket in it (good for one use within half a minute): the token of the session never goes in an address. */
    suspend fun withTicket(url: String): String = ticketUrl(url, JSONObject(call("/tickets", "POST", "{}")).optString("ticket"))

    /** The stop button of a machine: whatever job is active on it is ended at once (the server reaches the machine without waiting for the line it is sending). */
    suspend fun stopMachine(machine: String): StopAnswer = parseStopAnswer(call("/machines/${q(machine)}/stop", "POST", "{}"))
}
