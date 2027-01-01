// =============================================================================
// EH3D-ANDROID-CONTROL - app/src/main/java/es/electrohobby3d/eh3d/Eh3dViewModel.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// EH3D-ANDROID-CONTROL - the state of the app: who is signed in, the fleet as the server reports it, the job and the camera of the machine that is open, and what the buttons do.
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D). GPL-3.0-or-later.
package es.electrohobby3d.eh3d

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import es.electrohobby3d.eh3d.model.StopAllReport
import es.electrohobby3d.eh3d.model.WorkCheck
import es.electrohobby3d.eh3d.model.WorkChecks
import es.electrohobby3d.eh3d.model.isTextProgram
import es.electrohobby3d.eh3d.model.AuthSession
import es.electrohobby3d.eh3d.model.BambuCertificate
import es.electrohobby3d.eh3d.model.RestartWaiting
import es.electrohobby3d.eh3d.network.RenewedCertificate
import es.electrohobby3d.eh3d.network.ServerTrust
import es.electrohobby3d.eh3d.model.CncPosition
import es.electrohobby3d.eh3d.model.Candidate
import es.electrohobby3d.eh3d.model.ConnectionSettings
import es.electrohobby3d.eh3d.model.Fleet
import es.electrohobby3d.eh3d.model.FolderListing
import es.electrohobby3d.eh3d.model.FolderProject
import es.electrohobby3d.eh3d.model.FolderView
import es.electrohobby3d.eh3d.model.folderViewAfterFailure
import es.electrohobby3d.eh3d.model.EmbeddedContract
import es.electrohobby3d.eh3d.model.LightCache
import es.electrohobby3d.eh3d.model.LoadedContract
import es.electrohobby3d.eh3d.model.SaveResult
import es.electrohobby3d.eh3d.model.ServerErrors
import es.electrohobby3d.eh3d.model.Setting
import es.electrohobby3d.eh3d.model.SettingsReaders
import es.electrohobby3d.eh3d.model.SettingsTexts
import es.electrohobby3d.eh3d.model.readSettings
import es.electrohobby3d.eh3d.model.Identity
import es.electrohobby3d.eh3d.model.saveSetting
import es.electrohobby3d.eh3d.model.OrderGate
import es.electrohobby3d.eh3d.model.PnpNode
import es.electrohobby3d.eh3d.model.BoardProcess
import es.electrohobby3d.eh3d.model.HeadCheck
import es.electrohobby3d.eh3d.model.HeadOn
import es.electrohobby3d.eh3d.model.HeadOutputs
import es.electrohobby3d.eh3d.model.MaterialTest
import es.electrohobby3d.eh3d.model.PrinterFile
import es.electrohobby3d.eh3d.model.PrinterFiles
import es.electrohobby3d.eh3d.model.SharedProject
import es.electrohobby3d.eh3d.model.BAMBU_MIN_WAIT_S
import es.electrohobby3d.eh3d.model.BambuReading
import es.electrohobby3d.eh3d.model.ScheduleList
import es.electrohobby3d.eh3d.model.mayRemoveSchedule
import es.electrohobby3d.eh3d.model.PRINTER_FILE_FALLBACK_MAX
import es.electrohobby3d.eh3d.model.mayWithdraw
import es.electrohobby3d.eh3d.model.LotResults
import es.electrohobby3d.eh3d.model.readCapped
import es.electrohobby3d.eh3d.model.MAX_FIRMWARE_BYTES
import es.electrohobby3d.eh3d.model.MAX_SIGNATURE_BYTES
import es.electrohobby3d.eh3d.model.NodeUpdateList
import es.electrohobby3d.eh3d.model.keepsCheckedImage
import es.electrohobby3d.eh3d.model.updateMayBeRunning
import es.electrohobby3d.eh3d.model.StoreProject
import es.electrohobby3d.eh3d.model.NodeVersion
import es.electrohobby3d.eh3d.model.UpdateNodeInfo
import es.electrohobby3d.eh3d.model.keepsDetail
import es.electrohobby3d.eh3d.model.mayHaveArrived
import es.electrohobby3d.eh3d.model.BambuOrders
import es.electrohobby3d.eh3d.model.mayOrder
import es.electrohobby3d.eh3d.model.withDetail
import es.electrohobby3d.eh3d.model.PolicySwitch
import es.electrohobby3d.eh3d.model.PrinterListing
import es.electrohobby3d.eh3d.model.PrinterView
import es.electrohobby3d.eh3d.model.printersAfterFailure
import es.electrohobby3d.eh3d.model.PrinterWords
import es.electrohobby3d.eh3d.model.NoticeList
import es.electrohobby3d.eh3d.model.accessMissing
import es.electrohobby3d.eh3d.model.MachineSafety
import es.electrohobby3d.eh3d.model.HoldTicket
import es.electrohobby3d.eh3d.model.HoldToRun
import es.electrohobby3d.eh3d.model.WorkJob
import es.electrohobby3d.eh3d.model.WorkMachine
import es.electrohobby3d.eh3d.model.addCandidate
import es.electrohobby3d.eh3d.model.ServerLink
import es.electrohobby3d.eh3d.model.LinkPolicy
import es.electrohobby3d.eh3d.model.LinkState
import es.electrohobby3d.eh3d.model.PendingStop
import es.electrohobby3d.eh3d.model.StopNote
import es.electrohobby3d.eh3d.model.stopsToResend
import es.electrohobby3d.eh3d.model.classifyFailure
import es.electrohobby3d.eh3d.model.followStops
import es.electrohobby3d.eh3d.model.StopAnswer
import es.electrohobby3d.eh3d.model.StopKind
import es.electrohobby3d.eh3d.model.noteOfStop
import es.electrohobby3d.eh3d.model.stopLostText
import es.electrohobby3d.eh3d.model.SLOW_STOP_MS
import es.electrohobby3d.eh3d.model.slowStopText
import es.electrohobby3d.eh3d.model.stopFailureLine
import es.electrohobby3d.eh3d.model.printerNotReset
import es.electrohobby3d.eh3d.model.pluginListGone
import es.electrohobby3d.eh3d.model.workNotices
import es.electrohobby3d.eh3d.model.workStates
import es.electrohobby3d.eh3d.model.readingIsOld
import es.electrohobby3d.eh3d.model.anyJobGoingOn
import es.electrohobby3d.eh3d.model.fleetJobs
import es.electrohobby3d.eh3d.model.fleetNotices
import es.electrohobby3d.eh3d.model.fleetStates
import es.electrohobby3d.eh3d.model.resumeRefusal
import es.electrohobby3d.eh3d.model.HeadStatus
import es.electrohobby3d.eh3d.model.Checked
import es.electrohobby3d.eh3d.model.Drawing
import es.electrohobby3d.eh3d.model.LaserObjects
import es.electrohobby3d.eh3d.model.LiveAdjust
import es.electrohobby3d.eh3d.model.LaserObjectsTexts
import es.electrohobby3d.eh3d.model.ObjectEdit
import es.electrohobby3d.eh3d.model.ObjectList
import es.electrohobby3d.eh3d.model.Preview
import es.electrohobby3d.eh3d.model.Quality
import es.electrohobby3d.eh3d.model.Job
import es.electrohobby3d.eh3d.model.JobStates
import es.electrohobby3d.eh3d.model.JobSummary
import es.electrohobby3d.eh3d.model.JobView
import es.electrohobby3d.eh3d.model.Measure
import es.electrohobby3d.eh3d.model.Prepare
import es.electrohobby3d.eh3d.model.Side
import es.electrohobby3d.eh3d.model.SideState
import es.electrohobby3d.eh3d.model.Work
import es.electrohobby3d.eh3d.model.SpindleInfo
import es.electrohobby3d.eh3d.network.ApiException
import es.electrohobby3d.eh3d.network.Eh3dApi
import es.electrohobby3d.eh3d.network.LiveKind
import es.electrohobby3d.eh3d.model.LiveRules
import es.electrohobby3d.eh3d.model.keepListening
import es.electrohobby3d.eh3d.network.Login
import es.electrohobby3d.eh3d.model.TwoStep
import es.electrohobby3d.eh3d.model.TwoStepStatus
import es.electrohobby3d.eh3d.model.TwoStepUi
import es.electrohobby3d.eh3d.network.Roles
import kotlinx.coroutines.Job as Task
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive

/** What the page of the lot results has read so far: each step is null until the server answered it. */
data class LotBrowse(
    val app: String = "studio", val projects: List<StoreProject>? = null, val project: StoreProject? = null, val files: List<String>? = null, val file: String? = null,
    val results: LotResults? = null, val loading: Boolean = false, val error: String? = null,
)

/** What the page of the revisions has read: the list of projects and the one that is open. */
data class RevisionsUi(val projects: List<SharedProject>? = null, val open: SharedProject? = null, val showWithdrawn: Boolean = false, val loading: Boolean = false, val error: String? = null)

/** What the page of the records has read; a list is null while it has not been read or when the server does not give it. */
data class RecordsUi(val processes: List<BoardProcess>? = null, val tests: List<MaterialTest>? = null, val loading: Boolean = false, val error: String? = null)

/** The outputs of one head node as last read; the buttons that switch off do not depend on it. */
data class HeadUi(val outputs: HeadOutputs? = null, val loading: Boolean = false, val error: String? = null, val check: HeadCheck? = null)

/** The files of one printer as last listed. */
data class PrinterFilesUi(val files: PrinterFiles? = null, val loading: Boolean = false, val error: String? = null)

/** What the page of the scheduled jobs has read; [list] is null while it has not been read. */
data class SchedulesUi(val list: ScheduleList? = null, val loading: Boolean = false, val error: String? = null)

/** The state of one `bambu` machine as last read; [readyAtMs] is when the server may be asked again (the clock of [Eh3dViewModel]). */
data class BambuStateUi(val reading: BambuReading? = null, val loading: Boolean = false, val error: String? = null, val readyAtMs: Long = 0L)

/** The pages of the app; the back button walks back through the ones that were opened. */
sealed interface Page {
    data object Home : Page
    data object Jobs : Page
    data object More : Page
    data object Help : Page
    data object About : Page
    data object Languages : Page
    data object Themes : Page
    /** The notices of the server. */
    data object Notices : Page
    /** The attachments of an `.eh3d` file of the phone. */
    data object Attachments : Page
    /** Every setting and switch of the server, drawn from its contract. */
    data object ServerSettings : Page
    /** The results of the production lots, read only. */
    data object LotResultsPage : Page
    /** The revisions of the projects: withdraw and restore. */
    data object Revisions : Page
    /** The processes of the pick-and-place boards and the laser material tests, read only. */
    data object ServerRecords : Page
    /** The jobs scheduled for a time of day: list and take away. */
    data object Schedules : Page
    data class Machine(val id: String) : Page
    data class JobPage(val id: String) : Page
    /** The page that prepares a job on a machine: what to do, the file, its tools and where to start. */
    data class Prepare(val machine: String) : Page
    /** The settings of single objects of a laser job: the objects of a vector job, the changes to each one and the check of the server. */
    data class LaserObjects(val machine: String) : Page
}

/** The job the objects were listed for and the list the server gave. */
data class LoadedObjects(val drawing: Drawing, val list: ObjectList)

/** What the page of the objects of a laser job holds: the job as it was typed, what the server listed, what the person typed for each object, the choices, the answer of the check and the sentence of a problem. */
data class LaserObjectsUi(
    val machine: String = "",
    val drawingText: String = LaserObjects.EXAMPLE_DRAWING,
    val loaded: LoadedObjects? = null,
    val edits: Map<String, ObjectEdit> = emptyMap(),
    val excess: String = "reject",
    val maxText: String = "",
    val checked: Checked? = null,
    val problem: String = "",
    val busy: Boolean = false,
) {
    /** What the rules would say about the changes typed, before anything is sent; null while no list is loaded. */
    val preview: Preview? get() = loaded?.let { LaserObjects.previewOf(it.list, edits, excess, maxText) }

    /** True when the changes can go to the server to be checked: a list, at least one change and no rule broken. */
    val canCheck: Boolean get() = !busy && preview?.let { it.first == null && it.overrides.isNotEmpty() } == true
}

/** What became of the last change of a setting: it was saved (or not) and the sentence to say it, in the language of the app. */
data class SettingNote(val ok: Boolean, val text: String)

/** What the page that prepares a job holds: the work chosen, the file of each side with what the server planned from it, and the free G-code program. */
data class PrepareUi(
    val work: Work = Work.Drill,
    val drill: SideState = SideState(), val route: SideState = SideState(),
    val gcodeName: String = "", val gcode: String = "", val skip: Int = 0,
    /** Start the spindle and the coolant again when a program goes on after a stop: off unless the person turns it on. */
    val restoreOutputs: Boolean = false,
    val gcodeView: JobView? = null, val gcodeError: String = "",
    val loading: Boolean = false, val busy: Boolean = false,
) {
    fun side(side: Side) = if (side == Side.Drill) drill else route
    fun with(side: Side, state: SideState) = if (side == Side.Drill) copy(drill = state) else copy(route = state)
}

enum class Phase { Booting, SignedOut, FirstSetup, SignedIn }

/** The four moments the sign-in goes through, for the screen to say what it is doing. */
enum class Busy { No, Connecting, Working }

/** How often the home page asks whether a restart of the server waits. */
private const val RESTART_EVERY_MS = 30_000L

class Eh3dViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("eh3d-control", Context.MODE_PRIVATE)
    private val store = PreferencesStore(preferences)
    private val box = KeystoreBox()
    private val sessions = SessionVault(store, box)
    private var api = Eh3dApi("")

    /** The time-out, the retries and the search on the local network (off unless the person turns it on), as the settings of the connection keep them. */
    var connection by mutableStateOf(ConnectionSettings.read(preferences::getInt, preferences::getBoolean)); private set
    /** The servers found on the local network, for the person to choose one; nothing connects by itself. */
    var candidates by mutableStateOf(emptyList<Candidate>()); private set
    var searching by mutableStateOf(false); private set
    /** True once a search has ended (so "nothing found" is only said after one). */
    var searchEnded by mutableStateOf(false); private set
    private var discovery: ServerDiscovery? = null
    /** The open logins of the person (this phone, Studio, the others) and the machines of the plugins of the server. */
    var sessionList by mutableStateOf(emptyList<AuthSession>()); private set
    /** The notices of the server; nothing is marked as read until the person says so. */
    var notices by mutableStateOf(NoticeList()); private set
    var workMachines by mutableStateOf(emptyList<WorkMachine>()); private set
    /** The feeder and head nodes of the pick-and-place machines, read only; empty while the server has none or has the nodes switched off. */
    var pnpNodes by mutableStateOf(emptyList<PnpNode>()); private set
    /** The heads whose confirmation of the parked nozzles is on its way, so that it is not sent twice. */
    var parkedSending by mutableStateOf(emptySet<String>()); private set
    var revisions by mutableStateOf(RevisionsUi()); private set
    var records by mutableStateOf(RecordsUi()); private set
    var headOutputs by mutableStateOf(emptyMap<String, HeadUi>()); private set
    var printerFiles by mutableStateOf(emptyMap<String, PrinterFilesUi>()); private set
    private var revisionsAsk = 0
    var schedules by mutableStateOf(SchedulesUi()); private set
    var bambuStates by mutableStateOf(emptyMap<String, BambuStateUi>()); private set
    /** The firmware versions of the nodes, read only; empty while the server does not read them or does not have the route. */
    var nodeVersions by mutableStateOf(emptyList<NodeVersion>()); private set
    /** The 3D printers the server watches, read only; hidden while the server has the list switched off or does not have it. */
    var printers by mutableStateOf(PrinterListing.HIDDEN); private set
    /** What each printer of the list says in plain words and how its last prints went, by the key of the printer; empty while the server does not give them (an older server) or the list is hidden. Read only. */
    var printerWords by mutableStateOf(emptyMap<String, PrinterWords>()); private set
    /** The project files (`.eh3d`) of the folder of the server, read only: nothing is asked until the person asks (the server reads its folder each time). */
    var folder by mutableStateOf(FolderListing.IDLE); private set
    /** The jobs of the generic queue of the server (the ones of the machines of the plugins) and, for an administrator, the switches of security of the server that the app explains. */
    var workJobs by mutableStateOf(emptyList<WorkJob>()); private set
    /** The travel check and the loosened rules of the jobs on screen, by job id; the view of a job does not change, so it is asked once. */
    var workChecks by mutableStateOf(emptyMap<String, WorkCheck>()); private set
    var switches by mutableStateOf(emptyList<PolicySwitch>()); private set
    /** The firmware updates of the drilling nodes, read only; null while the page has nothing to show (not an administrator, or a server without them). */
    var nodeUpdates by mutableStateOf<NodeUpdateList?>(null); private set
    /** What each node said when it was last asked, and the ones being asked now or that did not answer, by id of the node. */
    var updateNodeInfos by mutableStateOf(emptyMap<String, UpdateNodeInfo>()); private set
    var updateNodeReading by mutableStateOf(emptySet<String>()); private set
    var updateNodeErrors by mutableStateOf(emptyMap<String, String>()); private set
    /** The update being prepared, of one node at a time: the two files, what the server said of them and what became of the confirmation. */
    var nodeFlash by mutableStateOf<NodeFlash?>(null); private set
    var lots by mutableStateOf(LotBrowse()); private set
    private var lotAsk = 0
    /** The page of the settings: the contract (the live one, or the copy of the app read-only), what became of each change and the key that is being saved. */
    var settingsView by mutableStateOf<LoadedContract?>(null); private set
    /** The tag and the answer of the last light view of the settings (`GET /settings/values`), and the token they were read with: another login forgets them. */
    private val lightCache = LightCache()
    private var lightOwner = ""
    var settingsNotes by mutableStateOf(emptyMap<String, SettingNote>()); private set
    var settingsBusy by mutableStateOf<String?>(null); private set

    var phase by mutableStateOf(Phase.Booting); private set
    var busy by mutableStateOf(Busy.No); private set
    var origin by mutableStateOf(preferences.getString("origin", "") ?: ""); private set
    var login: Login? by mutableStateOf(null); private set
    /** Whether the sign-in asks for the code of the second step. The code itself is never kept here or on the phone. */
    var codeAsked by mutableStateOf(false); private set
    /** The card of two-step sign-in of the account: in memory only, with the secret and the recovery codes while they are shown. */
    var twoStep by mutableStateOf(TwoStepUi()); private set
    var fleet by mutableStateOf(Fleet.EMPTY); private set
    /** How the link to the server is: the failures in a row and when the last good answer came. What is on the screen is the last that was known. */
    var link by mutableStateOf(ServerLink()); private set
    private val linkPolicy = LinkPolicy()
    /** The clock of the screen, moved every second while the app is in sight: what is old is told as old also when nothing answers. */
    var nowMs by mutableStateOf(0L); private set
    private var ticker: Task? = null
    val linkState: LinkState get() = link.state(linkPolicy, nowMs)
    /** True while the server does not answer (or answers as another service): what is on the screen is the last that was known. */
    val offline: Boolean get() = linkState == LinkState.Offline || linkState == LinkState.WrongServer
    /** The stops that were sent and what the fleet says of them since. */
    var stopNotes by mutableStateOf(emptyList<StopNote>()); private set
    private var pendingStops = emptyList<PendingStop>()
    /** The server whose stop warnings are on screen. */
    private var stopOrigin = preferences.getString("origin", "") ?: ""
    /** Whether the summary of a job is shown before it starts (on by default; the person can turn it off in the settings). */
    var confirmStart by mutableStateOf(preferences.getBoolean("confirm_start", true)); private set
    /** The steps and feed of a jog and the power and length of a test fire from this phone (settings of the app; the server keeps its own tops). */
    var holdSettings by mutableStateOf(es.electrohobby3d.eh3d.model.HoldSettings.read { preferences.getString(it, null) }); private set
    /** Whether a touch is dropped while another app draws over this one (on by default; see [ObscuredTouchPolicy]). */
    var filterObscured by mutableStateOf(preferences.getBoolean(ObscuredTouchPolicy.SWITCH, ObscuredTouchPolicy.ENABLED_BY_DEFAULT)); private set
    /** Whether the phone's own lock is asked before Resume, Confirm and the orders to a Bambu printer (on by default; see [PhoneLock]). */
    var askPhoneLock by mutableStateOf(preferences.getBoolean(PhoneLock.SWITCH, PhoneLock.ASK_BY_DEFAULT)); private set
    /** Whether the notices show the machine and what happened on the locked screen (off by default: only that a machine needs attention). */
    var noticesOnLockScreen by mutableStateOf(preferences.getBoolean(Notifier.LOCK_SCREEN_SWITCH, Notifier.LOCK_SCREEN_BY_DEFAULT)); private set
    var message: String? by mutableStateOf(null); private set

    /** The job the server did not go on with by itself, and its reason: the page of that job keeps it, a message that goes away is not enough. */
    var resumeRefused: Pair<String, String>? by mutableStateOf(null); private set
    var rememberMe by mutableStateOf(sessions.has()); private set
    var jobs: List<JobSummary> by mutableStateOf(emptyList()); private set
    var job: Job? by mutableStateOf(null); private set
    var head: HeadStatus? by mutableStateOf(null); private set
    var noHead by mutableStateOf(false); private set
    var measure: Measure? by mutableStateOf(null); private set
    /** The last quality check of the machine on screen, and whether one is running now. */
    var quality: Quality? by mutableStateOf(null); private set
    var qualityBusy by mutableStateOf(false); private set
    private var qualityLooked = false
    /** The spindle of the machine on screen (null until the server has answered). */
    var spindle: SpindleInfo? by mutableStateOf(null); private set
    private var spindleLooked = false
    /** Whether the machine on screen lets its G-code jobs carry the `$` lines of GRBL (null until the server has answered). */
    var dollarAllowed: Boolean? by mutableStateOf(null); private set
    /** The job being prepared, and the text of the G-code programs started from here (to go on from the line where one stopped without choosing the file again). */
    var prepare by mutableStateOf(PrepareUi()); private set
    /** The page of the settings of single objects of a laser job. */
    var laserObjects by mutableStateOf(LaserObjectsUi()); private set
    /** The number format a person chose for the drilling files that declare none; empty while none is chosen. Kept on the phone. */
    var drillFormat by mutableStateOf(preferences.getString("drill_format", "").orEmpty().takeIf { it in Prepare.DRILL_FORMATS }.orEmpty()); private set
    private val gcodeSources = HashMap<String, Pair<String, String>>()
    private var previewing: Task? = null
    val stack = mutableStateListOf<Page>(Page.Home)
    private var visible = true
    private var poller: Task? = null
    private var starting: Task? = null
    private var listeners: List<Task> = emptyList()
    private var listening: Eh3dApi? = null
    private var streamsUp: Set<LiveKind> = emptySet()
    @Volatile private var serverChanged = false
    private var lastStates = emptyMap<String, String>()
    private var lastJobs = emptyMap<String, String>()

    val page: Page get() = stack.last()
    val canOperate: Boolean get() = Roles.canOperate(login?.role.orEmpty())
    val canAdmin: Boolean get() = Roles.canAdmin(login?.role.orEmpty())
    /** Whether the buttons that set a machine going are on: an operator and a link that is answering now. */
    val canOrder: Boolean get() = mayOrder(canOperate, linkState)
    val streamUrl: (String) -> String get() = { api.streamUrl(it) }
    /** Gives the camera address a ticket just before it is opened. */
    val resolveStream: suspend (String) -> String get() = { api.withTicket(it) }

    init {
        ServerTrust.onRenewed = { shown -> viewModelScope.launch { if (shown != declinedCertificate) renewedCertificate = shown } }
        SessionVault.purgeLegacy(store)   // the user and the password that an earlier version kept are deleted at the first start
        start()
    }

    fun savedOrigin(): String = origin

    private companion object {
        /** How many times the start-up is tried again while the server is out of reach and the kept session is waiting. */
        const val START_RETRIES = 12
        /** How long the search for the server on the local network lasts. */
        const val SEARCH_MS = 8_000L
    }

    /** The permission of the local network has just been given: what failed for the lack of it is tried again at once. */
    fun localNetworkGranted() {
        if (message == localNetworkMissingText()) message = null
        if (phase == Phase.SignedIn) { stopListening(); poll() }
        else if (busy == Busy.No && origin.isNotBlank() && sessions.has()) { starting?.cancel(); phase = Phase.Booting; start() }
    }

    /** Why a server was not reached: the permission of the local network when that is what is missing, else [otherwise]. */
    private fun unreached(address: String, otherwise: String): String = if (localNetworkMissing(getApplication(), address)) localNetworkMissingText() else otherwise

    private fun start() {
        starting = viewModelScope.launch {
            if (origin.isBlank()) { phase = Phase.SignedOut; return@launch }
            api = Eh3dApi(origin, settings = connection)
            val kept = sessions.load(origin)
            if (kept != null) {
                val mine = api
                api.token = kept.value
                var wait = 5_000L
                for (attempt in 0 until START_RETRIES) {
                    try {
                        login = api.session()
                        try { api.refresh() } catch (_: ApiException) { }   // a session that is back from a start gets its life whole again, and the app learns how long it lasts
                        phase = Phase.SignedIn; poll(); return@launch
                    } catch (error: ApiException) {
                        // Only a refusal of the server deletes the kept session; with no link it stays and the start is tried again.
                        if (error.endsKeptSession) { sessions.clear(); api.token = ""; break }
                        message = unreached(origin, tr("Sin conexión con el servidor."))
                        phase = Phase.SignedOut
                        delay(wait)
                        wait = (wait * 2).coerceAtMost(60_000L)
                        if (api !== mine || phase != Phase.SignedOut) return@launch   // the person signed in or chose another server in the meantime
                    }
                }
            }
            phase = Phase.SignedOut
        }
    }

    /** Looks at the server before asking for a password: does it need its first administrator? */
    fun connect(host: String, port: String, then: (Boolean) -> Unit) {
        declinedCertificate = null   // the person asks again: a certificate they turned down is shown again
        val endpoint = ServerEndpoint.fromHostAndPort(host, port)
        if (endpoint == null) { message = tr("La dirección del servidor no es válida (use una dirección de la red local o https://)."); return }
        viewModelScope.launch {
            busy = Busy.Connecting
            try {
                val probe = Eh3dApi(endpoint.origin, settings = connection)
                val needed = probe.setupNeeded()
                api = probe
                origin = endpoint.origin
                codeAsked = false
                preferences.edit().putString("origin", origin).apply()
                phase = if (needed) Phase.FirstSetup else Phase.SignedOut
                message = null
                then(needed)
            } catch (error: ApiException) { message = if (error.status == 0) unreached(endpoint.origin, errorText(error)) else errorText(error) } finally { busy = Busy.No }
        }
    }

    fun firstSetup(code: String, name: String, password: String) {
        viewModelScope.launch {
            busy = Busy.Working
            try { api.setup(code.trim(), name.trim(), password); doSignIn(origin, name.trim(), password, false) } catch (error: ApiException) { message = errorText(error) } finally { busy = Busy.No }
        }
    }

    fun signIn(address: String, name: String, password: String, remember: Boolean, code: String = "") {
        declinedCertificate = null
        viewModelScope.launch {
            busy = Busy.Working
            try { doSignIn(address, name, password, remember, TwoStep.clean(code)) } catch (error: ApiException) {
                codeAsked = TwoStep.asksCode(codeAsked, error.status, error.code)
                message = if (error.status == 0) unreached(address, errorText(error)) else errorText(error)
            } finally { busy = Busy.No }
        }
    }

    /** The name, the password or the address changed: the code that was asked belonged to the sign-in before. */
    fun forgetCodeAsked() { codeAsked = false }

    private suspend fun doSignIn(address: String, name: String, password: String, remember: Boolean, code: String = "") {
        // signing in happens only while signed out: another address is another server, also while a kept session of the old one still waits to be tried
        if (origin != address) { api = Eh3dApi(address, settings = connection); origin = address }
        val result = api.login(name.trim(), password, code)
        codeAsked = false
        api.token = result.token
        login = result
        if (remember) sessions.save(origin, "token", result.token) else sessions.clear()   // only the token of the session is ever kept, and only when asked
        rememberMe = remember
        preferences.edit().putString("origin", origin).apply()
        message = null
        phase = Phase.SignedIn
        FleetWatch.schedule(getApplication())
        registerForPush()
        // the warnings of a stop belong to their server
        if (stopOrigin != origin) { stopLost = emptyMap(); stopNotes = emptyList(); stopUnconfirmed = emptySet(); stopAll = null; stopAllFailed = false; stopOrigin = origin }
        val again = stopsToResend(pendingStops, clock(), origin = origin)
        pendingStops = emptyList()
        again.forEach { id -> stopping(id) { api.stopMachine(id) } }
        poll()
    }

    fun signOut(everywhere: Boolean = false) {
        poller?.cancel()
        stopListening()
        FleetWatch.cancel(getApplication()); LiveListen.stop(getApplication())
        stopSearch()
        // the call that ends the session goes with the token that is being closed, not with the empty one set just below; a sign-out waits for nothing, so it is not tried again
        val closing = Eh3dApi(origin, api.token, ConnectionSettings(connection.timeoutS, 0))
        viewModelScope.launch { if (everywhere) runCatching { closing.logoutAll() } else closing.logout() }
        sessions.clear()
        rememberMe = false
        api.token = ""
        codeAsked = false
        forgetServerData()
        phase = Phase.SignedOut
    }

    /** Everything that was read from the server, whichever way the session ends. The warnings of a stop stay: they are cleared when the person signs in to another server. */
    private fun forgetServerData() {
        login = null; twoStep = TwoStepUi(); fleet = Fleet.EMPTY
        job = null; head = null; jobs = emptyList(); measure = null; quality = null; qualityLooked = false; spindle = null; spindleLooked = false; dollarAllowed = null; noHead = false
        notices = NoticeList(); sessionList = emptyList(); workMachines = emptyList(); pnpNodes = emptyList(); nodeVersions = emptyList(); workJobs = emptyList(); workChecks = emptyMap(); switches = emptyList()
        settingsView = null; settingsNotes = emptyMap(); lastStates = emptyMap(); lastJobs = emptyMap(); lastWorkStates = emptyMap(); workStale = false; link = ServerLink(); positions = emptyMap(); laserObjects = LaserObjectsUi()
        forgetNodeUpdates(); forgetRestart(); forgetLots(); forgetRecords(); printers = PrinterListing.HIDDEN; printerWords = emptyMap(); folder = FolderListing.IDLE
        stack.clear(); stack.add(Page.Home)
    }

    // ---- the settings of the connection
    private fun saveConnection(value: ConnectionSettings) {
        connection = value
        api.settings = value
        preferences.edit().putInt(ConnectionSettings.KEY_TIMEOUT, value.timeoutS).putInt(ConnectionSettings.KEY_RETRIES, value.retries).putBoolean(ConnectionSettings.KEY_MDNS, value.mdns).apply()
    }

    fun chooseTimeout(seconds: Int) = saveConnection(connection.withTimeout(seconds))
    fun chooseRetries(count: Int) = saveConnection(connection.withRetries(count))

    /** The search for the server on the local network is off by default; turning it off also stops a search that is running and forgets what it found. */
    var push by mutableStateOf(preferences.getBoolean(Push.SWITCH, false)); private set

    /** Switches the notices through Firebase: the server learns or forgets this phone. A server without them answers an error that changes nothing here. */
    fun choosePush(on: Boolean) {
        push = on
        preferences.edit().putBoolean(Push.SWITCH, on).apply()
        if (on) registerForPush() else {
            val server = api
            Push.withToken { token -> viewModelScope.launch { runCatching { server.forgetPhone(token) }; Push.stop() } }
        }
    }

    private fun registerForPush() {
        if (!push || !Push.available()) return
        val server = api
        Push.withToken { token -> viewModelScope.launch { runCatching { server.registerPhone(token) } } }
    }

    var listen by mutableStateOf(preferences.getBoolean(LiveListen.SWITCH, false)); private set

    fun chooseListen(on: Boolean) {
        listen = on
        preferences.edit().putBoolean(LiveListen.SWITCH, on).apply()
        if (!on) LiveListen.stop(getApplication())
    }

    fun chooseMdns(on: Boolean) { saveConnection(connection.withMdns(on)); if (!on) { stopSearch(); candidates = emptyList() } }

    /** Looks for `_eh3d._tcp` on the local network for a few seconds (only when the person turned the search on); what is found is shown, never used by itself. */
    fun searchNetwork() {
        if (!connection.mdns || searching) return
        candidates = emptyList()
        searchEnded = false
        searching = true
        val found = ServerDiscovery(getApplication()) { host, port, secure -> candidates = addCandidate(candidates, host, port, secure) }
        discovery = found
        found.start()
        viewModelScope.launch { delay(SEARCH_MS); if (discovery === found) stopSearch() }
    }

    fun stopSearch() { discovery?.stop(); discovery = null; if (searching) searchEnded = true; searching = false }

    override fun onCleared() { discovery?.stop() }

    // ---- the project files of the folder of the server (read only)
    /** Reads the list of project files of the folder of the server. A server without a folder (409 `project_folder_off`) is said as a plain fact; any other refusal is told with its sentence. */
    fun readFolder() {
        viewModelScope.launch {
            folder = try {
                val read = api.folderProjects()
                FolderListing(FolderView.Listed, read.projects, read.truncated)
            } catch (error: ApiException) {
                if (error.unauthorized) { signOutQuietly(); folder } else FolderListing(folderViewAfterFailure(error.code), message = errorText(error))
            }
        }
    }

    /** Reads again the branches of one project file, by the identifier inside the file. */
    fun readFolderBranches(project: FolderProject) {
        if (project.id.isEmpty()) return
        viewModelScope.launch {
            try {
                val read = api.folderBranches(project.id)
                folder = folder.copy(fresh = folder.fresh + (project.id to read.branches))
            } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else message = errorText(error) }
        }
    }

    // ---- two-step sign-in of the own account
    /** Reads whether the account has the second step. A server without it (404), or a login that may not ask (403), shows no card. */
    fun loadTwoStep() {
        viewModelScope.launch {
            try {
                val status = api.totpStatus()
                if (login != null) twoStep = twoStep.copy(status = status)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else if (error.status == 403 || error.status == 404) twoStep = TwoStepUi()
            }
        }
    }

    private fun twoStepAsk(work: suspend () -> Unit) {
        if (twoStep.busy) return
        twoStep = twoStep.copy(busy = true, message = null)
        viewModelScope.launch {
            try { work() } catch (error: ApiException) {
                if (error.unauthorized) { signOutQuietly(); return@launch }
                twoStep = twoStep.copy(message = errorText(error))
                when (error.code) {
                    "totp_no_setup" -> twoStep = twoStep.copy(setup = null)
                    "totp_already_enabled", "totp_not_enabled" -> { twoStep = twoStep.copy(setup = null); loadTwoStep() }
                    // the answer was lost: ask the server what it did
                    "unreachable" -> loadTwoStep()
                }
            } finally { twoStep = twoStep.copy(busy = false) }
        }
    }

    fun twoStepBegin(password: String) = twoStepAsk { twoStep = twoStep.copy(setup = api.totpSetup(password)) }

    fun twoStepEnable(code: String) = twoStepAsk {
        val codes = api.totpEnable(TwoStep.clean(code))
        twoStep = twoStep.copy(status = TwoStepStatus(true, codes.size), setup = null, recovery = codes)
        loadSessions()   // the server closed the other logins
    }

    fun twoStepDisable(password: String, code: String) = twoStepAsk {
        api.totpDisable(password, TwoStep.clean(code))
        twoStep = twoStep.copy(status = TwoStepStatus(false, 0), recovery = emptyList())
    }

    fun twoStepNewCodes(password: String, code: String) = twoStepAsk {
        val codes = api.totpRecoveryCodes(password, TwoStep.clean(code))
        twoStep = twoStep.copy(status = TwoStepStatus(true, codes.size), recovery = codes)
    }

    fun twoStepCancel() { twoStep = twoStep.copy(setup = null, message = null) }

    /** The person says the recovery codes are kept: they are not shown again. */
    fun twoStepSaved() { twoStep = twoStep.copy(recovery = emptyList()) }

    // ---- the notices of the server
    /** The list, or "not offered" for a server without it (404) and a login that may not read it (403). Anything else is for the caller. */
    private suspend fun readNotices(): NoticeList = try { NoticeList(api.notifications(), loaded = true) } catch (error: ApiException) {
        if (error.status == 403 || error.status == 404) NoticeList(loaded = true, absent = true) else throw error
    }

    fun loadNotices() {
        viewModelScope.launch {
            try { notices = readNotices() } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else if (error.status != 0) message = errorText(error) }
        }
    }

    fun markNotices(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try { api.markNotificationsRead(ids); notices = notices.markedRead(ids) } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else message = errorText(error) }
        }
    }

    // ---- the open logins
    fun loadSessions() {
        viewModelScope.launch {
            try { sessionList = api.sessions() } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else if (!error.forbidden) message = errorText(error) }
        }
    }

    fun closeSession(id: String) {
        viewModelScope.launch {
            try { api.closeSession(id); sessionList = api.sessions() } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else message = errorText(error) }
        }
    }

    // ---- the machines of the plugins and the switches of the server
    /** The machines whose emergency stop did not reach their controller, with what to say of each: a red line that stays until the person closes it. */
    var stopLost by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    fun dismissStopLost(machine: String) { stopLost = stopLost - machine }

    /** The machines whose last stop nothing has confirmed: the pages of the machine and of its job keep the stop button for them, also when no job is active. */
    var stopUnconfirmed by mutableStateOf<Set<String>>(emptySet())
        private set

    /** What the server answered to a stop: a failure is a red line, anything else a note that says no more than the server said. */
    private fun tellStop(machineId: String, machineName: String, answer: StopAnswer) {
        val lost = stopLostText(machineName, answer)
        stopNotes = stopNotes.filter { it.machineId != machineId }
        if (lost == null) {
            stopLost = stopLost - machineId
            stopNotes = stopNotes + noteOfStop(machineId, machineName, clock(), answer)
        } else {
            stopLost = stopLost + (machineId to lost)
            message = lost
        }
        // `idle` confirms nothing and takes nothing back
        if (answer.kind == StopKind.Stopped) stopUnconfirmed = stopUnconfirmed - machineId else if (answer.kind != StopKind.Idle) stopUnconfirmed = stopUnconfirmed + machineId
    }

    /** While a stop has no answer the screen says so after a few seconds; [endSlowStop] takes the line back when the answer or the failure is there. */
    private fun watchSlowStop(machineId: String, machineName: String): Task = viewModelScope.launch {
        delay(SLOW_STOP_MS)
        stopLost = stopLost + (machineId to slowStopText(machineName))
    }

    private fun endSlowStop(watch: Task, machineId: String, machineName: String) {
        watch.cancel()
        if (stopLost[machineId] == slowStopText(machineName)) stopLost = stopLost - machineId
    }

    /** The emergency stop of a machine of a plugin: one touch, no question. It says only what the server says of it: stopped, sent and not confirmed, or not delivered. */
    fun emergencyStopWork(machine: WorkMachine) {
        val slow = watchSlowStop(machine.id, machine.name)
        viewModelScope.launch {
            try {
                var answer: StopAnswer? = null
                val sent = api.emergencyStopWork(machine) { answer = it }
                endSlowStop(slow, machine.id, machine.name)
                if (sent) answer?.let { tellStop(machine.id, machine.name, it) }
            } catch (error: ApiException) {
                endSlowStop(slow, machine.id, machine.name)
                stopNotes = stopNotes.filter { it.machineId != machine.id }
                stopUnconfirmed = stopUnconfirmed + machine.id
                stopFailureLine(machine.name, error.status, error.unauthorized, error.code)?.let { stopLost = stopLost + (machine.id to it) }
                message = if (error.unauthorized || error.status == 0 || error.status >= 500) tr("La orden de parada NO ha llegado al servidor. Use la parada física de la máquina.") else errorText(error)
                if (error.unauthorized) signOutQuietly()
            }
            refreshNow()
        }
    }

    // ---- the hold-to-run button of a jog or a test fire: the person confirmed apart before the button is shown
    /** The machine whose hold-to-run button is held now, or null. */
    var holding by mutableStateOf<String?>(null)
        private set
    private var holdTask: Task? = null
    /** Whether the server has moving by hand and the test fire switched off (`hand_motion_enabled`, off by default there), as last read or as a refusal said. */
    var handMotionOff by mutableStateOf(false)
        private set

    /** Asks the server whether it takes a jog or a test fire at all; when it cannot be asked, what is known stays and the server still refuses by itself. */
    fun readHandMotion() {
        viewModelScope.launch {
            try { takeHandMotion(api.handMotionEnabled()) } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() }
        }
    }

    /** Switched off, no confirmation stays: the control has to be armed again. */
    private fun takeHandMotion(on: Boolean) { handMotionOff = !on; if (!on) handUnlocked = emptySet() }

    /**
     * The finger is on the button: a hold is asked for, beaten twice in each window of the server while the finger stays (for the longest time the server allows at the most), and the order
     * (`HoldToRun.JOG_ROUTE` or `HoldToRun.FIRE_ROUTE`, its body made with the hold) goes once. When the finger leaves, [holdUp] ends it and the hold is let go: the server stops a move it
     * allowed that may still be going. A beat that fails ends the hold here too, so the machine never goes on without the finger on the button.
     */
    fun holdDown(machine: WorkMachine, route: String, body: (String) -> String) {
        if (holdTask != null || !canOrder) return
        holding = machine.id
        holdTask = viewModelScope.launch {
            var ticket: HoldTicket? = null
            try {
                val t = api.holdArm(machine.id)
                ticket = t
                val started = clock()
                val beats = launch {
                    while (isActive && !HoldToRun.overdue(t, started, clock())) {
                        delay(HoldToRun.beatEveryMs(t))
                        try { api.holdBeat(machine.id, t.hold) } catch (error: ApiException) {
                            if (error.code == "hand_motion_off") takeHandMotion(false)
                            message = errorText(error)
                            break
                        }
                    }
                    if (HoldToRun.overdue(t, started, clock())) message = tr("Se acabó el tiempo máximo del botón mantenido: suéltelo y vuelva a pulsarlo.")
                }
                api.heldOrder(machine.id, route, body(t.hold))
                beats.join()
            } catch (error: ApiException) {
                if (error.code == "hand_motion_off") takeHandMotion(false)
                if (error.unauthorized) signOutQuietly() else message = orderError(error)
            } finally {
                val t = ticket
                if (t != null) withContext(NonCancellable) { runCatching { api.holdRelease(machine.id, t.hold) } }
                holding = null
                holdTask = null
            }
        }
    }

    /** The finger left the hold-to-run button. */
    fun holdUp() { holdTask?.cancel() }

    /** One order to a Bambu printer, sent once; the screen has asked twice for the ones that heat, pause or stop. */
    fun bambuOrder(machine: WorkMachine, name: String, body: String) {
        val stops = body == BambuOrders.printBody("stop")
        val lost: (ApiException) -> String = { error ->
            if (stops && (error.status == 0 || error.status >= 500)) tr("La orden de detener la impresión puede no haber llegado a la impresora. Mírela y deténgala en su pantalla si sigue imprimiendo.") else orderError(error)
        }
        order(BambuOrders.gateKey(machine.id, name, body), lost) { api.bambuOrder(machine.id, name, body); message = tr("Orden enviada.") }
    }

    /** Adjusts the laser job that runs on a machine, sent once: the screen checked the percents against the bounds of the server and the ceiling of the phone, and the server decides in the end. */
    fun laserAdjust(machine: WorkMachine, body: String) = order("laser ${machine.id} adjust") {
        val done = LiveAdjust.parseAnswer(api.laserAdjust(machine.id, body))
        message = if (done == null) tr("Orden enviada.") else trf("Trabajo ajustado: potencia %s %%, velocidad %s %%.", done.powerPct?.toString() ?: "-", done.speedPct?.toString() ?: "-")
    }

    /** Releases the latch of a machine of a plugin (an administrator; the screen has asked twice). */
    fun releaseWork(machine: WorkMachine) = order("release ${machine.id}") {
        val answer = api.releaseWorkReply(machine) ?: return@order
        val why = printerNotReset(answer)
        message = if (why != null) trf("El enclavamiento se ha soltado, pero la impresora NO se ha reiniciado: %s", why) else tr("Se ha soltado el enclavamiento.")
    }

    fun cancelWorkJob(id: String) = act { api.cancelWorkJob(id) }

    /** The last position read of each CNC machine, by id of the machine; read only and only when the person asks (nothing is polled). */
    var positions by mutableStateOf(emptyMap<String, CncPosition>()); private set

    /** Reads where a CNC machine is. An answer that is not a position says so; a login that ended signs out. */
    fun readPosition(machine: WorkMachine) {
        viewModelScope.launch {
            try {
                val read = CncPosition.parse(api.cncPosition(machine.id))
                if (read == null) message = tr("El servidor no ha dado la posición de la máquina.") else positions = positions + (machine.id to read)
            } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else message = errorText(error) }
        }
    }

    /** Switches one heater off, at once: no gate holds back a switch-off. */
    fun heaterOff(machine: WorkMachine, heater: String) {
        if (!canOperate) return
        viewModelScope.launch {
            val failed = tr("La orden de apagar NO se ha podido confirmar: mire la impresora y, si sigue caliente, córtele la corriente.")
            try {
                api.heaterOff(machine.id, heater)
                message = trf("Orden de apagar %s enviada. Mire la impresora.", heater)
            } catch (error: ApiException) {
                message = if (error.status == 0 || error.status >= 500) failed else failed + " " + errorText(error)
                if (error.unauthorized) signOutQuietly()
            }
            refreshNow()
        }
    }

    /** The restart of the server that waits for a person; only an administrator reads it. */
    var restartWaiting by mutableStateOf<RestartWaiting?>(null)
        private set
    private var restartReadAt: Long? = null

    /** Reads it at most every half minute; with no answer the last known stays. A login that ended (401) is for the caller. */
    private suspend fun readRestart() {
        if (!canAdmin) { restartWaiting = null; return }
        val last = restartReadAt
        if (last != null && clock() - last < RESTART_EVERY_MS) return
        restartReadAt = clock()
        restartWaiting = try { api.restartWaiting() } catch (error: ApiException) { if (error.unauthorized) throw error else if (error.status == 0) restartWaiting else null }
    }

    private fun forgetRestart() { restartWaiting = null; restartReadAt = null }

    /** Confirms the restart that was on the screen: sent once, never repeated by itself; what the server refuses is read again and shown again. */
    fun confirmRestart(shown: RestartWaiting) {
        if (!canAdmin || !orders.take("updates restart")) return
        viewModelScope.launch {
            var taken = false
            try {
                api.confirmRestart(shown)
                taken = true
                message = tr("Reinicio pedido. Compruebe en EH3D-STUDIO que se ha hecho: un trabajo en marcha lo impide.")
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly()
                else message = if (error.status == 0 && !error.neverSent) tr("El servidor no respondió: el reinicio puede haberse pedido. Compruébelo en EH3D-STUDIO antes de repetirlo.") else errorText(error)
            } finally { orders.done("updates restart", taken) }
            restartReadAt = null
            refreshNow()
        }
    }

    /** A new certificate of the server that waits for the person to accept it, and the one they turned down. */
    var renewedCertificate by mutableStateOf<RenewedCertificate?>(null)
        private set
    private var declinedCertificate: RenewedCertificate? = null

    fun acceptRenewedCertificate(shown: RenewedCertificate) {
        renewedCertificate = null
        if (ServerTrust.acceptRenewed(shown)) { message = null; refreshNow() }
    }

    fun declineRenewedCertificate() { declinedCertificate = renewedCertificate; renewedCertificate = null }

    /** Makes the server forget the certificate it remembered for a Bambu printer: an administrator only, sent once, and the screen has asked twice. */
    fun bambuForgetCertificate(machine: WorkMachine) {
        if (!canAdmin) return
        order("bambu ${machine.id} forget-certificate") {
            val forgotten = BambuCertificate.wasForgotten(api.bambuForgetCertificate(machine.id))
            message = if (forgotten) tr("El certificado se ha olvidado.") else tr("El servidor no tenía ningún certificado que olvidar.")
        }
    }

    /** Reads the switches of security of the server that the app explains; only an administrator is allowed to, and a server that does not have them shows none. */
    fun loadSwitches() {
        if (!canAdmin) { switches = emptyList(); return }
        viewModelScope.launch {
            try { switches = api.policySwitches() } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else if (error.status != 0) switches = emptyList() }
        }
    }

    private fun forgetLots() { lotAsk++; lots = LotBrowse() }

    private fun forgetNodeUpdates() { nodeUpdates = null; updateNodeInfos = emptyMap(); updateNodeReading = emptySet(); updateNodeErrors = emptyMap(); nodeFlash = null }

    /** Reads the nodes registered for firmware updates; only an administrator is allowed to, and a server without the route shows nothing. */
    fun loadNodeUpdates() {
        if (!canAdmin) { forgetNodeUpdates(); return }
        viewModelScope.launch {
            try {
                val list = api.nodeUpdates()
                if (login != null) { nodeUpdates = list; updateNodeInfos = emptyMap(); updateNodeErrors = emptyMap() }
            } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else if (error.status != 0) forgetNodeUpdates() }
        }
    }

    /** Asks one node, through the server, which version it runs. Nothing is written on the node. */
    fun readUpdateNode(id: String) {
        if (!canAdmin || id in updateNodeReading) return
        updateNodeReading = updateNodeReading + id
        updateNodeInfos = updateNodeInfos - id
        updateNodeErrors = updateNodeErrors - id
        viewModelScope.launch {
            try {
                val info = api.updateNodeInfo(id)
                if (login != null) updateNodeInfos = updateNodeInfos + (id to info)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else if (login != null) updateNodeErrors = updateNodeErrors + (id to errorText(error))
            } finally { updateNodeReading = updateNodeReading - id }
        }
    }

    /** Opens the update of one node, or closes it with null. Nothing is opened while an image is on its way. */
    fun chooseNodeUpdate(id: String?) {
        if (!canAdmin || nodeFlash?.busy == true) return
        nodeFlash = id?.let { NodeFlash(it) }
    }

    fun pickNodeImage(uri: android.net.Uri) = pickNodeFile(uri, MAX_FIRMWARE_BYTES) { flash, name, bytes -> flash.copy(imageName = name, image = bytes) }

    fun pickNodeSignature(uri: android.net.Uri) = pickNodeFile(uri, MAX_SIGNATURE_BYTES) { flash, name, bytes -> flash.copy(signatureName = name, signature = String(bytes, Charsets.UTF_8)) }

    /** Reads a file of the phone into the update that is open; a new file drops the check of the old ones. */
    private fun pickNodeFile(uri: android.net.Uri, limit: Int, put: (NodeFlash, String, ByteArray) -> NodeFlash) {
        val node = nodeFlash?.node ?: return
        viewModelScope.launch {
            val picked = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    var name = ""
                    resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0).orEmpty() }
                    name to resolver.openInputStream(uri)!!.use { readCapped(it, limit) }
                }.getOrNull()
            }
            val flash = nodeFlash?.takeIf { it.node == node && !it.busy } ?: return@launch
            val bytes = picked?.second
            nodeFlash = when {
                picked == null -> flash.copy(error = tr("No se pudo leer el archivo."))
                bytes == null -> flash.copy(error = tr("El archivo es demasiado grande."))
                else -> put(flash, picked.first, bytes).copy(checked = null, done = false, error = null)
            }
        }
    }

    /** Sends the two files to the server to be checked. Nothing is written on the node. */
    fun checkNodeImage() {
        val flash = nodeFlash ?: return
        val image = flash.image ?: return
        if (!canAdmin || flash.busy || flash.signature.isEmpty()) return
        nodeFlash = flash.copy(busy = true, checked = null, done = false, error = null)
        viewModelScope.launch {
            try {
                val checked = api.checkNodeImage(flash.node, image, flash.signature)
                if (login != null && nodeFlash?.node == flash.node) nodeFlash = flash.copy(busy = false, checked = checked, done = false, error = null)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else if (nodeFlash?.node == flash.node) nodeFlash = flash.copy(busy = false, checked = null, error = errorText(error))
            }
        }
    }

    /** Asks the server which certificate the node shows, for the person to compare it with the one of the panel of the node. */
    fun readNodeCertificate() {
        val flash = nodeFlash ?: return
        if (!canAdmin || flash.busy) return
        nodeFlash = flash.copy(busy = true, certificate = null, error = null)
        viewModelScope.launch {
            try {
                val shown = api.nodeCertificate(flash.node)
                if (login != null && nodeFlash?.node == flash.node) nodeFlash = flash.copy(busy = false, certificate = shown, error = null)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else if (nodeFlash?.node == flash.node) nodeFlash = flash.copy(busy = false, certificate = null, error = errorText(error))
            }
        }
    }

    /** Trusts the certificate that is on screen, with the password (and the code) typed for this one request. The list is read again afterwards. */
    fun confirmNodeCertificate(identity: Identity) {
        val flash = nodeFlash ?: return
        val shown = flash.certificate ?: return
        if (!canAdmin || flash.busy) return
        nodeFlash = flash.copy(busy = true, error = null)
        viewModelScope.launch {
            try {
                api.confirmNodeCertificate(flash.node, shown, identity)
                if (login != null) { nodeFlash = NodeFlash(flash.node); loadNodeUpdates() }
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else if (login != null) {
                    nodeFlash = flash.copy(busy = false, certificate = shown.takeIf { keepsCheckedImage(error.code) }, error = errorText(error))
                    if (error.code == "node_certificate_changed") loadNodeUpdates()
                }
            }
        }
    }

    /**
     * Confirms the checked image with the password (and the code) typed for this one request and dropped. Sent once: without an answer the screen says the node may be
     * updating and asks to read its version, it never sends it again by itself.
     */
    fun sendNodeImage(identity: Identity) {
        val flash = nodeFlash ?: return
        val checked = flash.checked ?: return
        if (!canAdmin || flash.busy) return
        nodeFlash = flash.copy(busy = true, error = null)
        viewModelScope.launch {
            try {
                api.sendNodeImage(flash.node, checked.sha256, identity)
                updateNodeInfos = updateNodeInfos - flash.node
                if (login != null) nodeFlash = NodeFlash(flash.node, done = true)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else if (login != null) {
                    val unknown = updateMayBeRunning(error.status, error.neverSent)
                    nodeFlash = flash.copy(
                        busy = false, checked = checked.takeIf { keepsCheckedImage(error.code) },
                        error = if (unknown) tr("No ha llegado respuesta: puede que el nodo se esté actualizando. Lea su versión antes de volver a enviar.") else errorText(error),
                    )
                }
            }
        }
    }

    /** One step of the page of the lot results. An answer that arrives after another step was asked for is dropped. */
    private fun lotStep(next: LotBrowse, work: suspend (LotBrowse) -> LotBrowse) {
        val ask = ++lotAsk
        lots = next.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val done = work(next)
                if (ask == lotAsk && login != null) lots = done.copy(loading = false, error = null)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else if (ask == lotAsk && login != null) lots = next.copy(loading = false, error = errorText(error))
            }
        }
    }

    fun lotOpenApp(app: String) = lotStep(LotBrowse(app = app)) { it.copy(projects = api.storeProjects(app)) }

    fun lotOpenProject(project: StoreProject) = lotStep(lots.copy(project = project, files = null, file = null, results = null)) { it.copy(files = api.storeEh3dFiles(it.app, project.id)) }

    fun lotOpenFile(file: String) {
        val project = lots.project ?: return
        lotStep(lots.copy(file = file, results = null)) { it.copy(results = api.lotResults(it.app, project.id, file)) }
    }

    private fun forgetRecords() { revisionsAsk++; revisions = RevisionsUi(); records = RecordsUi(); headOutputs = emptyMap(); printerFiles = emptyMap(); schedules = SchedulesUi(); bambuStates = emptyMap() }

    fun schedulesLoad() = scheduleStep(null)

    /** Sent once, after the person said yes; the list is read again to show what the server holds now. */
    fun scheduleRemove(id: String) {
        val item = schedules.list?.items?.firstOrNull { it.id == id } ?: return
        if (schedules.loading || !mayRemoveSchedule(canOperate, item)) return
        scheduleStep(id)
    }

    private fun scheduleStep(remove: String?) {
        schedules = schedules.copy(loading = true, error = null)
        viewModelScope.launch {
            var problem: String? = null
            var list = schedules.list
            try {
                if (remove != null) api.removeSchedule(remove)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else problem = errorText(error)
            }
            try {
                if (login != null) list = api.schedules()
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else { list = null; problem = problem ?: errorText(error) }
            }
            if (login != null) schedules = SchedulesUi(list, false, problem)
        }
    }

    /** Reads the state of a `bambu` machine, never sooner than the server said after the last reading. */
    fun bambuStateRead(machine: String) {
        val last = bambuStates[machine] ?: BambuStateUi()
        if (last.loading) return
        if (clock() < last.readyAtMs) { message = tr("Espere unos segundos antes de volver a leer."); return }
        bambuStates = bambuStates + (machine to last.copy(loading = true, error = null))
        viewModelScope.launch {
            val next = try {
                val reading = api.bambuState(machine)
                BambuStateUi(reading, readyAtMs = clock() + reading.waitS * 1000)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly()
                BambuStateUi(error = errorText(error), readyAtMs = clock() + BAMBU_MIN_WAIT_S * 1000)
            }
            if (login != null) bambuStates = bambuStates + (machine to next)
        }
    }

    /** One step of the page of the revisions. An answer that arrives after another step was asked for is dropped. */
    private fun revisionStep(next: RevisionsUi, work: suspend (RevisionsUi) -> RevisionsUi) {
        val ask = ++revisionsAsk
        revisions = next.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val done = work(next)
                if (ask == revisionsAsk && login != null) revisions = done.copy(loading = false, error = null)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else if (ask == revisionsAsk && login != null) revisions = next.copy(loading = false, error = errorText(error))
            }
        }
    }

    fun revisionsList() = revisionStep(RevisionsUi(showWithdrawn = revisions.showWithdrawn)) { it.copy(projects = api.sharedProjects()) }

    fun revisionsOpen(id: String) = revisionStep(revisions.copy(open = null)) { it.copy(open = api.sharedProject(id, it.showWithdrawn)) }

    fun revisionsShowWithdrawn(show: Boolean) {
        val open = revisions.open ?: return
        revisionStep(revisions.copy(showWithdrawn = show)) { it.copy(open = api.sharedProject(open.id, show)) }
    }

    /** Sent once, after the person said yes; the project is read again to show what the server holds now. */
    fun revisionChange(number: Long, withdraw: Boolean) {
        val open = revisions.open ?: return
        if (revisions.loading || !mayWithdraw(open, login?.name.orEmpty(), canOperate, canAdmin)) return
        revisionStep(revisions) {
            api.setRevisionWithdrawn(open.id, number, withdraw)
            it.copy(open = api.sharedProject(open.id, it.showWithdrawn))
        }
    }

    fun recordsLoad() {
        records = records.copy(loading = true, error = null)
        viewModelScope.launch {
            var problem: String? = null
            suspend fun <T> read(work: suspend () -> T): T? = try { work() } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else problem = errorText(error)
                null
            }
            val processes = read { api.boardProcesses() }
            val tests = read { api.materialTests() }
            if (login != null) records = RecordsUi(processes, tests, false, problem)
        }
    }

    private fun headNote(node: String, change: (HeadUi) -> HeadUi) { if (login != null) headOutputs = headOutputs + (node to change(headOutputs[node] ?: HeadUi())) }

    private fun headStep(node: String, order: (suspend () -> Unit)?) {
        // the verdict of a check is of the head as it was: another order takes it off the screen
        headNote(node) { it.copy(loading = true, error = null, check = if (order == null) it.check else null) }
        viewModelScope.launch {
            var problem: String? = null
            var read: HeadOutputs? = null
            try { order?.invoke() } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else {
                    problem = if (error.code == "phone_start_refused") tr("El servidor no deja encender salidas del cabezal desde el teléfono (ajuste «pnp_head_phone_outputs», apagado de serie).") else errorText(error)
                    message = problem
                }
            }
            try { read = api.headOutputs(node) } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else if (problem == null) problem = errorText(error) }
            headNote(node) { it.copy(outputs = read, loading = false, error = problem) }
        }
    }

    fun headRead(node: String) = headStep(node, null)

    /** Sent once, after the person confirmed and typed the password, which is not kept. The server decides whether a phone may. */
    fun headSwitchOn(node: String, password: String, order: HeadOn) {
        if (!canOrder || password.isEmpty() || headOutputs[node]?.loading == true) return
        headNote(node) { it.copy(check = null) }
        headStep(node) { api.headSwitchOn(node, password, order)?.let { result -> headNote(node) { it.copy(check = result) } } }
    }

    /** Sent once, after the person looked at the head, confirmed and typed the password, which is not kept. */
    fun headParked(node: String, password: String) {
        if (!canOrder || password.isEmpty() || node in parkedSending) return
        parkedSending = parkedSending + node
        viewModelScope.launch {
            try {
                api.confirmHeadParked(node, password)
                if (login != null) {
                    pnpNodes = pnpNodes.map { if (it.id == node) it.copy(needsParked = false) else it }
                    message = tr("El servidor ha anotado que las boquillas están aparcadas.")
                }
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly()
                else message = if (error.code == "phone_start_refused") tr("Este servidor no deja confirmar las boquillas desde el teléfono: actualícelo o confirme en el panel del cabezal.") else errorText(error)
            } finally { parkedSending = parkedSending - node }
        }
    }

    /** Switching off and stopping are sent at once, with no question: a stop is never asked. */
    fun headActuatorOff(node: String, actuator: Int) = headStep(node) { api.headActuatorOff(node, actuator) }

    fun headDispenserStop(node: String) = headStep(node) { api.headDispenserStop(node) }

    private fun filesNote(machine: String, value: PrinterFilesUi) { if (login != null) printerFiles = printerFiles + (machine to value) }

    fun printerFilesList(machine: String) {
        filesNote(machine, PrinterFilesUi(loading = true))
        viewModelScope.launch {
            try { filesNote(machine, PrinterFilesUi(files = api.printerFiles(machine))) }
            catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else filesNote(machine, PrinterFilesUi(error = errorText(error))) }
        }
    }

    /** Saves one file of the printer where the person chose; a download that fails leaves no half file behind. */
    fun printerFileSave(machine: String, file: PrinterFile, uri: android.net.Uri) {
        val shown = printerFiles[machine]?.files ?: return
        val resolver = getApplication<Application>().contentResolver
        val max = if (shown.maxBytes > 0) shown.maxBytes else PRINTER_FILE_FALLBACK_MAX
        viewModelScope.launch {
            var saved = false
            var problem: String? = null
            try {
                val out = withContext(Dispatchers.IO) { runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull() }
                if (out != null) out.use { api.downloadPrinterFile(machine, file.name, max, it) }
                saved = out != null
            } catch (error: ApiException) {
                // a copy that could not be written is told as that, by the words below
                if (error.unauthorized) signOutQuietly() else if (error.code != "local_write") problem = errorText(error)
            } catch (error: java.io.IOException) {
                problem = null
            } finally {
                if (!saved) withContext(NonCancellable + Dispatchers.IO) { runCatching { android.provider.DocumentsContract.deleteDocument(resolver, uri) } }
            }
            message = if (saved) tr("Archivo guardado.") else problem ?: tr("No se pudo guardar el archivo.")
        }
    }

    /**
     * Reads the settings of the server: the full contract for an administrator; for any other login (or an administrator whose token cannot read the contract) the values in force of the light view
     * with the labels of the copy of the app, read-only, asking again with the ETag of the last answer; when neither can be read, the copy alone with the reason.
     */
    fun loadSettings() {
        viewModelScope.launch {
            if (lightOwner != api.token) { lightCache.clear(); lightOwner = api.token }
            val readers = SettingsReaders(
                full = { try { api.settingsContract() } catch (error: ApiException) { if (error.unauthorized) signOutQuietly(); throw error } },
                light = { tag -> try { api.settingsValues(tag) } catch (error: ApiException) { if (error.unauthorized) signOutQuietly(); throw error } },
            )
            settingsView = readSettings(login?.role, readers, EmbeddedContract.get(), lightCache).loaded
        }
    }

    /**
     * Sends one change of a setting by the route its entry of the contract names (the screen has asked a second time when the risk is high). A value looser than recommended makes the server ask for
     * `confirm_weak`: [onWeak] is called so the screen asks again, and nothing is sent twice by itself. A change that lowers the security is refused until the password (and the code) come with it:
     * [onIdentity] is called so the screen asks for them and sends the same change once more.
     */
    fun changeSetting(setting: Setting, value: Any?, confirmWeak: Boolean, identity: Identity? = null, onIdentity: () -> Unit, onWeak: () -> Unit) {
        if (settingsBusy != null) return
        settingsBusy = setting.key
        settingsNotes = settingsNotes - setting.key
        viewModelScope.launch {
            try {
                when (val result = saveSetting({ method, path, body -> api.writeSetting(method, path, body) }, setting, value, confirmWeak, identity)) {
                    is SaveResult.Saved -> {
                        settingsNotes = settingsNotes + (setting.key to SettingNote(true, SettingsTexts.text(if (result.restartRequired) "ssc_saved_restart" else "ssc_saved", Tr.language)))
                        loadSettings()
                    }
                    SaveResult.NeedsWeakConfirm -> onWeak()
                    SaveResult.NeedsIdentity -> onIdentity()
                    is SaveResult.Refused -> if (result.error.unauthorized) signOutQuietly() else {
                        val unknown = mayHaveArrived(result.error.status, result.error.neverSent)
                        val text = if (unknown) tr("El servidor no respondió: el cambio puede haber llegado. Los ajustes se vuelven a leer.") else errorText(result.error)
                        settingsNotes = settingsNotes + (setting.key to SettingNote(false, text))
                        message = text
                        if (unknown) loadSettings()
                    }
                }
            } finally { settingsBusy = null }
        }
    }

    fun dismissMessage() { message = null }
    fun chooseConfirmStart(value: Boolean) { confirmStart = value; preferences.edit().putBoolean("confirm_start", value).apply() }

    /** Whether the app asks its server, when it is opened, for a newer version of itself. It only tells: nothing is installed unless the person accepts. */
    var checkServerApp by mutableStateOf(preferences.getBoolean("check_server_app", true)); private set
    fun chooseCheckServerApp(value: Boolean) { checkServerApp = value; preferences.edit().putBoolean("check_server_app", value).apply() }

    /** The client of the server the person is signed in to. */
    val serverClient: Eh3dApi get() = api
    fun chooseHoldSettings(value: es.electrohobby3d.eh3d.model.HoldSettings) {
        if (!value.valid()) return
        holdSettings = value
        val edit = preferences.edit()
        es.electrohobby3d.eh3d.model.HoldSettings.pairs(value).forEach { (k, v) -> edit.putString(k, v) }
        edit.apply()
    }
    fun chooseFilterObscured(value: Boolean) { filterObscured = value; preferences.edit().putBoolean(ObscuredTouchPolicy.SWITCH, value).apply() }
    /** The machines whose move by hand or test fire was confirmed and unlocked; forgotten when the app leaves the screen. */
    var handUnlocked by mutableStateOf(emptySet<String>()); private set
    fun unlockHand(machineId: String) { handUnlocked = handUnlocked + machineId }
    fun lockHand(machineId: String) { handUnlocked = handUnlocked - machineId }
    /** The order that waits for a confirmation on a phone with no screen lock, or null. */
    var withoutLock by mutableStateOf<(() -> Unit)?>(null); private set
    fun askWithoutLock(action: () -> Unit) { withoutLock = action }
    fun dismissWithoutLock() { withoutLock = null }
    fun lockNotConfirmed() { message = tr("No se ha confirmado el desbloqueo: no se ha hecho nada.") }
    fun chooseAskPhoneLock(value: Boolean) { askPhoneLock = value; preferences.edit().putBoolean(PhoneLock.SWITCH, value).apply() }
    fun chooseNoticesOnLockScreen(value: Boolean) { noticesOnLockScreen = value; preferences.edit().putBoolean(Notifier.LOCK_SCREEN_SWITCH, value).apply() }
    /** Asks the server now instead of waiting for the next try (the waits grow while the server is away). */
    fun retryNow() { if (phase == Phase.SignedIn) poll() }
    fun dismissStopNote(machineId: String) { stopNotes = stopNotes.filter { it.machineId != machineId } }
    private fun clock(): Long = android.os.SystemClock.elapsedRealtime()

    private var headAtMs by mutableStateOf(0L)
    private var headFailed by mutableStateOf(false)
    /** Whether the readings of the head on screen may no longer be shown as current, at [nowMs] of the steady clock. */
    fun headOld(nowMs: Long): Boolean = readingIsOld(headAtMs, headFailed, nowMs)
    fun headAgeS(nowMs: Long): Long = ((nowMs - headAtMs) / 1000).coerceAtLeast(0)
    fun setVisible(value: Boolean) { visible = value; nowMs = clock(); if (!value) { ticker?.cancel(); stopListening(); handUnlocked = emptySet(); withoutLock = null }; if (value && phase == Phase.SignedIn) poll() }

    // ---- the pages
    fun open(page: Page) {
        if (page == this.page) return
        stack.add(page)
        job = null; head = null; measure = null; quality = null; qualityLooked = false; spindle = null; spindleLooked = false; dollarAllowed = null; noHead = false
        refreshNow()
    }

    fun tab(page: Page) { stack.clear(); stack.add(Page.Home); if (page != Page.Home) stack.add(page); job = null; head = null; refreshNow() }

    /** Back one page; false when there is none (the app may close). */
    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack.removeAt(stack.size - 1)
        job = null; head = null; measure = null; quality = null; qualityLooked = false; spindle = null; spindleLooked = false; dollarAllowed = null; noHead = false
        refreshNow()
        return true
    }

    // ---- the watch: the fleet every second and a half while the app is in sight, and what the open page needs
    private fun poll() {
        poller?.cancel()
        ticker?.cancel()
        nowMs = clock()
        ticker = viewModelScope.launch { while (phase == Phase.SignedIn) { delay(1_000); nowMs = clock() } }
        if (visible) listen()
        poller = viewModelScope.launch {
            while (phase == Phase.SignedIn) {
                serverChanged = false
                if (visible) refresh()
                val pace = if (visible) LiveRules.paceMs(streamsUp.size, linkPolicy.retryDelayMs(link.failures)) else 10_000L
                var waited = 0L
                do { delay(LiveRules.STEP_MS); waited += LiveRules.STEP_MS } while (!LiveRules.due(waited, pace, visible && serverChanged))
            }
        }
    }

    /** The live events of the server, only while the app is in sight: each one makes the next question come at once. */
    private fun listen() {
        val server = api
        if (listening === server && listeners.any { it.isActive }) return
        stopListening()
        listening = server
        // a set of its own for these streams: one that was stopped and ends late changes nothing of the next ones
        val up = java.util.concurrent.ConcurrentHashMap.newKeySet<LiveKind>()
        streamsUp = up
        listeners = LiveKind.entries.map { kind ->
            viewModelScope.launch {
                keepListening({ onMessage -> server.listen(kind, onMessage) }, { answers -> if (answers) up.add(kind) else up.remove(kind) }, { serverChanged = true }, { delay(it) })
            }
        }
    }

    private fun stopListening() {
        listeners.forEach { it.cancel() }
        listeners = emptyList()
        listening = null
        streamsUp = emptySet()
    }

    private fun refreshNow() { if (phase == Phase.SignedIn) viewModelScope.launch { refresh() } }

    private suspend fun refresh() {
        val asked = clock()
        try {
            val now = api.fleet()
            raise(now)
            fleet = now
            if (stopNotes.isNotEmpty()) stopNotes = followStops(stopNotes, now, asked, clock())
            when (val p = page) {
                is Page.Machine -> {
                    val active = now.machine(p.id)?.job
                    if (active != null) { val j = api.job(active.id); if (page == p) job = j } else if (job?.summary?.machine != p.id) job = null
                    // every answer is kept only if the page is still this machine: a slow refresh of another one must not paint its data here
                    if (!noHead && !qualityLooked && !qualityBusy) { val q = try { api.lastInspection(p.id) } catch (error: ApiException) { null }; if (page == p) { qualityLooked = true; quality = q } }
                    if (!spindleLooked) {
                        val s = try { api.spindle(p.id) } catch (error: ApiException) { if (error.unauthorized) throw error else null }
                        val d = try { api.allowDollar(p.id) } catch (error: ApiException) { if (error.unauthorized) throw error else null }
                        if (page == p) { spindleLooked = true; spindle = s; dollarAllowed = d }
                    }
                    if (!noHead) try { val h = api.head(p.id); if (page == p) { head = h; headAtMs = clock(); headFailed = false } } catch (error: ApiException) { if (page == p) { if (error.code == "no_head") { noHead = true; head = null } else headFailed = true } }
                    val list = api.jobs(p.id)
                    if (page == p) jobs = list
                }
                is Page.JobPage -> job = api.job(p.id)
                Page.Jobs -> jobs = api.jobs()
                Page.Notices -> notices = readNotices()
                Page.Home -> {
                    readRestart()
                    var kept = false
                    // a list is emptied only when the answer says there is nothing to list; with any other refusal what was known stays and is told as old
                    suspend fun <T> list(before: List<T>, read: suspend () -> List<T>): List<T> = try { read() } catch (error: ApiException) {
                        if (error.unauthorized) throw error
                        if (pluginListGone(error.status)) emptyList() else { kept = true; before }
                    }
                    workMachines = list(workMachines) { api.workMachines() }   // a server without plugins has none
                    pnpNodes = if (workMachines.any { it.plugin == "pnp" }) list(pnpNodes) { api.pnpNodes() } else emptyList()   // 501 while the nodes are off
                    nodeVersions = if (workMachines.isNotEmpty()) list(nodeVersions) { api.nodeVersions() } else emptyList()
                    if (workMachines.isNotEmpty()) workJobs = list(workJobs) { api.workJobs() }
                    workStale = kept
                    if (!kept) raiseWork()
                    workChecks = readWorkChecks()
                    printers = try { PrinterListing(PrinterView.Listed, api.printers()) } catch (error: ApiException) { if (error.unauthorized) throw error else printersAfterFailure(printers, error.status, error.code) }
                    printerWords = if (printers.view == PrinterView.Listed) readPrinterWords(printers.printers) else emptyMap()
                }
                else -> Unit
            }
            link = link.succeeded(clock())
        } catch (error: ApiException) {
            if (error.unauthorized) { sessions.clear(); signOutQuietly() }
            else link = classifyFailure(error.status, error.code)?.let { link.failed(it, clock()) } ?: link.succeeded(clock())   // an answer of the server itself (a job that is gone) is a link that works
        }
    }

    /** Asks the view of the jobs not read yet; one that could not be read is asked again on the next look. A login that ended (401) is for the caller. */
    private suspend fun readWorkChecks(): Map<String, WorkCheck> {
        val out = LinkedHashMap<String, WorkCheck>()
        workMachines.flatMap { WorkChecks.wanted(workJobs, it.id) }.forEach { job ->
            val check = workChecks[job.id] ?: try { api.workCheck(job.id) } catch (error: ApiException) { if (error.unauthorized) throw error else null }
            if (check != null) out[job.id] = check
        }
        return out
    }

    /**
     * The plain words and the history of each printer of the list (at most 16), read only. A server that does not have the routes (an older one) gives nothing and is not asked again for the other printers;
     * a server that did not answer keeps what was read before; any other refusal leaves that printer without words. A login that ended (401) is for the caller.
     */
    private suspend fun readPrinterWords(list: List<es.electrohobby3d.eh3d.model.Printer>): Map<String, PrinterWords> {
        val out = LinkedHashMap<String, PrinterWords>()
        for (p in list.take(16)) {
            var absent = false
            val before = printerWords[p.key]
            val access = try { api.printerAccess(p.id, Tr.language) } catch (error: ApiException) {
                if (error.unauthorized) throw error
                if (accessMissing(error.status, error.code)) absent = true
                if (error.status == 0) before?.access else null
            }
            val history = if (absent) null else try { api.printerHistory(p.id) } catch (error: ApiException) {
                if (error.unauthorized) throw error
                if (accessMissing(error.status, error.code)) absent = true
                if (error.status == 0) before?.history else null
            }
            if (absent) return emptyMap()
            out[p.key] = PrinterWords(access, history)
        }
        return out
    }

    private fun signOutQuietly() { FleetWatch.cancel(getApplication()); LiveListen.stop(getApplication()); api.token = ""; forgetServerData(); phase = Phase.SignedOut; poller?.cancel(); stopListening() }

    /** A machine that stops, finishes or waits for the operator is told in a notice, once. */
    private fun raise(now: Fleet) {
        if (!LiveListen.running) for (n in fleetNotices(lastStates, now, lastJobs)) Notifier.showNotice(getApplication(), n)
        if (anyJobGoingOn(now)) LiveListen.start(getApplication())
        lastStates = fleetStates(now)
        lastJobs = fleetJobs(now)
    }

    private var lastWorkStates: Map<String, String> = emptyMap()
    /** The server did not give a list of the machines of the plugins: the one on screen is the one of before. */
    var workStale by mutableStateOf(false)
        private set

    /** The same as [raise] for the jobs and the alarms of the machines of the plugins. */
    private fun raiseWork() {
        if (workStale) return
        for (n in workNotices(lastWorkStates, workJobs, workMachines)) Notifier.showNotice(getApplication(), n)
        lastWorkStates = workStates(workJobs, workMachines)
    }

    // ---- what the buttons do
    private fun act(work: suspend () -> Unit) {
        viewModelScope.launch {
            try { work(); refresh() } catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else message = errorText(error) }
        }
    }

    private val orders = OrderGate(::clock)

    /** An order that sets a machine going: sent once, and one with no answer says that it may have arrived. */
    private fun order(key: String, onError: (ApiException) -> String = { orderError(it) }, work: suspend () -> Unit) {
        if (!orders.take(key)) return
        viewModelScope.launch {
            var taken = false
            try { work(); taken = true; refresh() }
            catch (error: ApiException) { if (error.unauthorized) signOutQuietly() else { message = onError(error); refresh() } }
            finally { orders.done(key, taken) }
        }
    }

    private fun orderError(error: ApiException): String = if (mayHaveArrived(error.status, error.neverSent)) unanswered() else errorText(error)

    private fun unanswered(): String = tr("El servidor no respondió: la orden puede haber llegado y la máquina puede estar moviéndose. Mire la máquina antes de repetirla.")

    fun delete(id: String) = act { api.delete(id); if (page is Page.JobPage) back() }

    /** The emergency stop of one machine: the server ends whatever is active on it at once, without waiting for the line it is sending; a stop that did not get there shows its error. */
    fun emergencyStop(machineId: String) = stopping(machineId) { api.stopMachine(machineId) }

    /** The report of the last stop of every machine; it stays on screen until the person closes it. */
    var stopAll by mutableStateOf<StopAllReport?>(null)
        private set
    /** A stop of every machine was sent and its report has not come yet. */
    var stopAllWaiting by mutableStateOf(false)
        private set
    /** The server gave no report: the machines were asked one by one and nothing is confirmed. */
    var stopAllFailed by mutableStateOf(false)
        private set
    /** Whether the failed stop of all had at least one machine to ask one by one. */
    var stopAllAskedEach by mutableStateOf(true)
        private set

    fun dismissStopAll() { stopAll = null; stopAllFailed = false }

    /**
     * Stops every machine the server drives, working or not, with one request whose answer says how each one ended. With no answer (or a server from before that route) every machine
     * the phone knows is asked one by one, and the screen says that nothing is confirmed.
     */
    fun emergencyStopAll() {
        val bench = fleet.machines
        val others = workMachines
        viewModelScope.launch {
            stopAll = null
            stopAllFailed = false
            stopAllWaiting = true
            try {
                val report = api.stopEverything()
                stopAll = report
                stopUnconfirmed = stopUnconfirmed - report.machines.filter { it.outcome == "stopped" }.map { it.id }.toSet() + report.machines.filterNot { it.fine }.map { it.id }
            } catch (error: ApiException) {
                bench.forEach { m -> emergencyStop(m.id) }
                others.forEach { w -> emergencyStopWork(w) }
                stopAllAskedEach = bench.isNotEmpty() || others.isNotEmpty()
                stopAllFailed = true
            } finally { stopAllWaiting = false }
            refreshNow()
        }
    }

    /** A stop: the note says what the server answered and follows the fleet; when it does not get there the person is told plainly that the machine was NOT stopped. */
    private fun stopping(machineId: String, work: suspend () -> StopAnswer) {
        val name = fleet.machine(machineId)?.name ?: machineId
        val slow = watchSlowStop(machineId, name)
        viewModelScope.launch {
            try {
                val answer = work()
                endSlowStop(slow, machineId, name)
                tellStop(machineId, name, answer)
                refresh()
            } catch (error: ApiException) {
                endSlowStop(slow, machineId, name)
                stopFailureLine(name, error.status, error.unauthorized, error.code)?.let { stopLost = stopLost + (machineId to it) }
                // A stop that did not get there is said plainly in every case, also when the session is the reason.
                stopNotes = stopNotes.filter { it.machineId != machineId }
                stopUnconfirmed = stopUnconfirmed + machineId
                message = if (error.unauthorized || error.status == 0 || error.status >= 500) tr("La orden de parada NO ha llegado al servidor. Use la parada física de la máquina.") else errorText(error)
                if (error.unauthorized) {
                    // the session ended: the stop is kept for a short time and sent again after the next sign-in
                    pendingStops = pendingStops.filter { it.machineId != machineId } + PendingStop(machineId, clock(), origin)
                    signOutQuietly()
                }
            }
        }
    }

    /** A pause with no answer is told like any other order: it may have arrived. */
    fun pause(id: String) = order("pause $id") { api.pause(id) }

    /** Goes on from a job that failed or was cancelled: the server made a new job from the request it kept (no file is asked for again), and it waits ready for a person to start it. */
    fun goOn(summary: JobSummary) {
        val key = "go-on ${summary.id}"
        if (!orders.take(key)) return
        resumeRefused = null
        viewModelScope.launch {
            var taken = false
            try {
                val next = api.resumeFrom(summary.id)
                taken = true
                message = tr("Se creó un trabajo nuevo a partir de este. Queda retenido: inícielo en Studio o en el panel de la máquina.")
                refresh()
                open(Page.JobPage(next.summary.id))
            } catch (error: ApiException) {
                val reason = resumeRefusal(error.status, error.code, error.message)
                if (reason != null) resumeRefused = summary.id to reason
                if (error.unauthorized) signOutQuietly() else message = reason?.let { trf("El servidor no continúa este trabajo por sí solo: %s. Deje la máquina en condiciones, prepare de nuevo el trabajo e indique por dónde empezar.", it) } ?: orderError(error)
            } finally { orders.done(key, taken) }
        }
    }

    // ---- preparing a job
    /** True when the text of the program that [id] ran is still known, so it can go on from its line without choosing the file again. */
    fun knowsProgram(id: String) = gcodeSources.containsKey(id)

    /** Opens the page that prepares a job on a machine, with the first work its connection takes. */
    fun openPrepare(machineId: String) {
        val connection = fleet.machine(machineId)?.connection.orEmpty()
        previewing?.cancel()
        open(Page.Prepare(machineId))
        prepare = PrepareUi(work = Prepare.works(connection).firstOrNull() ?: Work.Drill)
    }

    /** Goes on with a G-code job that failed or was stopped: the same program from the line it says (the text is asked for again when this session does not have it). */
    fun openResume(summary: JobSummary) {
        val source = gcodeSources[summary.id]
        val text = source?.second.orEmpty()
        previewing?.cancel()
        open(Page.Prepare(summary.machine))
        prepare = PrepareUi(work = Work.Gcode, gcodeName = source?.first.orEmpty(), gcode = text, skip = Prepare.resumeSkip(summary.line, if (text.isEmpty()) summary.line else Prepare.lineCount(text)))
        if (text.isNotEmpty()) previewGcode(summary.machine)
    }

    // ---- the settings of single objects of a laser job (an operator; the server only checks the changes: nothing is applied to a job or sent to a machine)
    /** Opens the page of the objects of a laser machine with the example job and nothing chosen. */
    fun openLaserObjects(machineId: String) {
        if (!canOperate) return
        open(Page.LaserObjects(machineId))
        laserObjects = LaserObjectsUi(machine = machineId)
    }

    /** The job as the person types or pastes it: what was listed and checked before is not of this text any more. */
    fun setObjectsDrawing(text: String) { laserObjects = laserObjects.copy(drawingText = text, loaded = null, edits = emptyMap(), checked = null, problem = "") }

    fun useObjectsExample() = setObjectsDrawing(LaserObjects.EXAMPLE_DRAWING)

    /** Asks the server for the objects of the job that is typed. A text that is not a job is said at once and nothing is sent. */
    fun listLaserObjects() {
        val ui = laserObjects
        if (ui.busy || !canOperate) return
        val parsed = LaserObjects.parseDrawing(ui.drawingText)
        val drawing = parsed.value
        if (drawing == null) {
            laserObjects = ui.copy(loaded = null, checked = null, problem = lo(if (parsed.reason == "syntax") "lo_bad_json" else "lo_bad_shape"))
            return
        }
        laserObjects = ui.copy(busy = true, checked = null, problem = "")
        viewModelScope.launch {
            try {
                val list = api.laserObjects(ui.machine, LaserObjects.listBody(drawing))
                // a list that comes back after the text was changed is of another job: thrown away
                if (laserObjects.drawingText == ui.drawingText) laserObjects = laserObjects.copy(loaded = LoadedObjects(drawing, list), edits = emptyMap(), excess = "reject", maxText = "", problem = if (list.objects.isEmpty()) lo("lo_no_objects") else "")
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly()
                laserObjects = laserObjects.copy(loaded = null, problem = objectsProblem(error))
            } finally { laserObjects = laserObjects.copy(busy = false) }
        }
    }

    /** What a person typed for one key of one object; the answer of an earlier check is not of this any more. */
    fun editObject(id: String, key: String, value: String) {
        val ui = laserObjects
        val e = ui.edits[id] ?: ObjectEdit()
        val next = when (key) {
            "power" -> e.copy(power = value)
            "speed" -> e.copy(speed = value)
            "passes" -> e.copy(passes = value)
            "mode" -> e.copy(mode = value)
            "layer" -> e.copy(layer = value)
            else -> return
        }
        laserObjects = ui.copy(edits = ui.edits + (id to next), checked = null)
    }

    fun setObjectsExcess(word: String) { laserObjects = laserObjects.copy(excess = word, checked = null) }
    fun setObjectsMax(text: String) { laserObjects = laserObjects.copy(maxText = text.filter { it.isDigit() }.take(5), checked = null) }

    /** Sends the changes to the server to be checked, only when the rules here find nothing wrong. */
    fun checkLaserObjects() {
        val ui = laserObjects
        val loaded = ui.loaded ?: return
        val preview = ui.preview ?: return
        if (!ui.canCheck || !canOrder) return
        val onExcess = LaserObjects.allowedExcess(loaded.list.limits, ui.excess)
        laserObjects = ui.copy(busy = true, problem = "")
        viewModelScope.launch {
            try {
                val checked = api.checkLaserObjects(ui.machine, LaserObjects.checkBody(loaded.drawing, loaded.list, preview, onExcess, ui.maxText))
                // an answer for changes that were edited meanwhile is not shown
                val now = laserObjects
                if (now.loaded === ui.loaded && now.edits == ui.edits && now.excess == ui.excess && now.maxText == ui.maxText) laserObjects = now.copy(checked = checked)
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly()
                laserObjects = laserObjects.copy(checked = null, problem = objectsProblem(error))
            } finally { laserObjects = laserObjects.copy(busy = false) }
        }
    }

    /** The sentence of a refusal of the routes of the objects: the rule that failed and the object when the server says them, else the usual sentence of the error. */
    private fun objectsProblem(error: ApiException): String {
        val refusal = LaserObjects.refusalOf(error.code, error.message.orEmpty())
        return if (refusal != null) lo("lo_preview_bad", mapOf("why" to LaserObjectsTexts.codeText(refusal.code, Tr.language), "id" to refusal.objectId)) else errorText(error)
    }

    fun setWork(work: Work) { prepare = prepare.copy(work = work) }
    fun setSkip(machineId: String, skip: Int) { prepare = prepare.copy(skip = skip.coerceAtLeast(0)); if (prepare.gcode.isNotEmpty()) previewGcode(machineId) }
    fun setRestoreOutputs(value: Boolean) { prepare = prepare.copy(restoreOutputs = value) }

    fun toggleToolOff(machineId: String, side: Side, tool: Int) {
        val st = prepare.side(side)
        val off = Prepare.toggleOff(st.off, tool)
        prepare = prepare.with(side, st.copy(off = off, startAt = if (tool in off && st.startAt == tool) null else st.startAt, trimmed = null, error = ""))
        trimPlan(machineId, side)
    }

    fun toggleStartAt(machineId: String, side: Side, tool: Int) {
        val st = prepare.side(side)
        prepare = prepare.with(side, st.copy(startAt = Prepare.toggleStartAt(st.startAt, tool, st.off), trimmed = null, error = ""))
        trimPlan(machineId, side)
    }

    /** Asks the server for the plan without the tools left out, so that what is read before sending is what will be done. */
    private fun trimPlan(machineId: String, side: Side) {
        val st = prepare.side(side)
        val order = st.view?.let { Prepare.toolOrder(it) } ?: return
        val skipped = sideSkipped(st)
        if (skipped.isEmpty() || Prepare.nothingLeft(order, skipped)) return
        val format = drillFormat
        fun stillAsked() = format == drillFormat && Prepare.samePlanInput(st, prepare.side(side)) && sideSkipped(prepare.side(side)) == skipped
        viewModelScope.launch {
            try {
                val view = api.preview(machineId, Prepare.fileBody(side, Prepare.jobName(st.fileName), st.text, st.tableText, skipped, format))
                if (stillAsked()) prepare = prepare.with(side, prepare.side(side).copy(trimmed = view, error = ""))
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly()
                if (stillAsked()) prepare = prepare.with(side, prepare.side(side).copy(trimmed = null, error = prepareError(error)))
            }
        }
    }

    private data class Picked(val name: String, val text: String)

    private suspend fun read(uri: android.net.Uri): Picked = withContext(Dispatchers.IO) {
        val resolver = getApplication<Application>().contentResolver
        var name = ""
        resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0).orEmpty() }
        val out = java.io.ByteArrayOutputStream()
        resolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > Prepare.MAX_FILE_BYTES) throw ApiException(0, "too_big", "too_big")
            }
        }
        Picked(name, String(out.toByteArray(), Charsets.UTF_8).replace("\r\n", "\n"))
    }

    /** The file of drilling (`.NCD`) or routing (`.PLT`): it is read, sent to the server to plan (nothing is created) and the tools it uses come back with their count. */
    fun pickFile(machineId: String, side: Side, uri: android.net.Uri) {
        viewModelScope.launch {
            prepare = prepare.copy(loading = true)
            try {
                val picked = read(uri)
                val old = prepare.side(side)
                prepare = prepare.with(side, SideState(fileName = picked.name, text = picked.text, tableName = old.tableName, tableText = old.tableText))
                planSide(machineId, side)
            } catch (error: ApiException) { prepare = prepare.with(side, prepare.side(side).copy(error = prepareError(error))) }
            catch (_: Exception) { prepare = prepare.with(side, prepare.side(side).copy(error = tr("No se pudo leer el archivo."))) }
            finally { prepare = prepare.copy(loading = false) }
        }
    }

    /** The tool table of a side (`.DTD` or `.RTD`), optional. */
    fun pickTable(machineId: String, side: Side, uri: android.net.Uri) {
        viewModelScope.launch {
            prepare = prepare.copy(loading = true)
            try {
                val picked = read(uri)
                prepare = prepare.with(side, prepare.side(side).copy(tableName = picked.name, tableText = picked.text))
                if (prepare.side(side).hasFile) planSide(machineId, side)
            } catch (error: ApiException) { prepare = prepare.with(side, prepare.side(side).copy(error = prepareError(error))) }
            catch (_: Exception) { prepare = prepare.with(side, prepare.side(side).copy(error = tr("No se pudo leer el archivo."))) }
            finally { prepare = prepare.copy(loading = false) }
        }
    }

    /** Chooses the format, remembers it and plans the drilling file again with it. */
    fun chooseDrillFormat(machineId: String, chosen: String) {
        val next = chosen.takeIf { it in Prepare.DRILL_FORMATS }.orEmpty()
        if (next == drillFormat) return
        drillFormat = next
        preferences.edit().putString("drill_format", next).apply()
        val st = prepare.drill
        if (!st.hasFile) return
        // the plan on screen was read with another format: Start stays off until the new one arrives
        prepare = prepare.with(Side.Drill, st.copy(view = null, error = ""))
        viewModelScope.launch {
            prepare = prepare.copy(loading = true)
            try { planSide(machineId, Side.Drill) } finally { prepare = prepare.copy(loading = false) }
        }
    }

    private suspend fun planSide(machineId: String, side: Side) {
        val st = prepare.side(side)
        val format = drillFormat
        try {
            val view = api.preview(machineId, Prepare.fileBody(side, Prepare.jobName(st.fileName), st.text, st.tableText, emptyList(), format))
            if (format == drillFormat && Prepare.samePlanInput(st, prepare.side(side))) {
                prepare = prepare.with(side, prepare.side(side).copy(view = view, trimmed = null, error = ""))
                trimPlan(machineId, side)
            }
        } catch (error: ApiException) {
            if (error.unauthorized) signOutQuietly()
            if (format == drillFormat && Prepare.samePlanInput(st, prepare.side(side))) prepare = prepare.with(side, prepare.side(side).copy(view = null, error = prepareError(error)))
        }
    }

    /** A file of the phone for a 3D printer: the server checks it and queues it held. Nothing is started here. */
    fun sendPrintFile(machineId: String, uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                val picked = read(uri)
                if (!isTextProgram(picked.text)) { message = tr("El archivo no es un programa de texto (G-code)."); return@launch }
                api.createHeldPrint(machineId, picked.name, picked.text)
                message = tr("El archivo está retenido en la cola. Solo se puede iniciar en Studio o en el panel de la máquina.")
                refresh()
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else { message = sendError(error); refresh() }
            } catch (_: Exception) { message = tr("No se pudo leer el archivo.") }
        }
    }

    /** A program file of the phone for a CNC or laser machine: the server checks it and keeps it held. Nothing here or on any phone starts it. */
    fun sendMachineFile(machineId: String, uri: android.net.Uri) {
        viewModelScope.launch {
            try {
                val picked = read(uri)
                if (!isTextProgram(picked.text)) { message = tr("El archivo no es un programa de texto (G-code)."); return@launch }
                api.sendPhoneFile(machineId, picked.name, picked.text)
                message = tr("El archivo está retenido en la cola. Solo se puede iniciar en Studio o en el panel de la máquina.")
                refresh()
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly() else { message = sendError(error); refresh() }
            } catch (_: Exception) { message = tr("No se pudo leer el archivo.") }
        }
    }

    /** The G-code program: its text is read and planned from the line [PrepareUi.skip]. */
    fun pickProgram(machineId: String, uri: android.net.Uri) {
        viewModelScope.launch {
            prepare = prepare.copy(loading = true)
            try {
                val picked = read(uri)
                // another program starts from its first line, with the coolant switch off again
                prepare = prepare.copy(skip = Prepare.lineAfterPick(prepare.gcode, prepare.skip), restoreOutputs = prepare.gcode.isEmpty() && prepare.restoreOutputs, gcodeName = picked.name, gcode = picked.text, gcodeView = null, gcodeError = "")
                previewGcode(machineId)
            } catch (error: ApiException) { prepare = prepare.copy(gcodeError = prepareError(error)) }
            catch (_: Exception) { prepare = prepare.copy(gcodeError = tr("No se pudo leer el archivo.")) }
            finally { prepare = prepare.copy(loading = false) }
        }
    }

    private fun previewGcode(machineId: String) {
        previewing?.cancel()
        // the plan on screen is of what was there before: Start stays off until the new one arrives
        prepare = prepare.copy(gcodeView = null, gcodeError = "")
        previewing = viewModelScope.launch {
            val p = prepare
            try {
                val view = api.preview(machineId, Prepare.gcodeBody(Prepare.jobName(p.gcodeName), p.gcode, p.skip, p.restoreOutputs))
                prepare = prepare.copy(gcodeView = view, gcodeError = "")
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly()
                prepare = prepare.copy(gcodeView = null, gcodeError = prepareError(error))
            }
        }
    }

    /** Creates the job (or the two of a drilling and routing pair) with the tools switched off and the tool to start at, and leaves it held. A phone never starts a job, answers its question or resumes it (the server refuses it): that is done in Studio or on the panel of the machine. */
    fun sendPrepared(machineId: String) {
        val p = prepare
        if (p.busy) return
        prepare = p.copy(busy = true)
        viewModelScope.launch {
            var made = 0
            try {
                if (p.work == Work.Gcode) {
                    val job = api.createJob(machineId, Prepare.gcodeBody(Prepare.jobName(p.gcodeName), p.gcode, p.skip, p.restoreOutputs))
                    gcodeSources[job.summary.id] = p.gcodeName to p.gcode
                    made++
                } else {
                    val sides = when (p.work) { Work.Drill -> listOf(Side.Drill); Work.Route -> listOf(Side.Route); else -> listOf(Side.Drill, Side.Route) }
                    for (side in sides) {
                        val st = p.side(side)
                        val skipTools = Prepare.skipTools(st.view?.let { Prepare.toolOrder(it) }.orEmpty(), st.off, st.startAt)
                        api.createJob(machineId, Prepare.fileBody(side, Prepare.jobName(st.fileName), st.text, st.tableText, skipTools, drillFormat))
                        made++
                    }
                }
                message = if (made > 1) tr("Los dos trabajos están retenidos en la cola. Solo se pueden iniciar en Studio o en el panel de la máquina.") else tr("El trabajo está retenido en la cola. Solo se puede iniciar en Studio o en el panel de la máquina.")
                if (page is Page.Prepare) back()
                refresh()
            } catch (error: ApiException) {
                if (error.unauthorized) signOutQuietly()
                else { message = sendError(error) + if (made > 0) " " + tr("Lo que ya se creó queda listo en la pestaña Trabajos.") else ""; refresh() }
            } finally { prepare = prepare.copy(busy = false) }
        }
    }

    /** A request that makes a job and got no answer may have made it: said as that, so the queue is looked at before it is repeated. */
    private fun sendError(error: ApiException): String =
        if (mayHaveArrived(error.status, error.neverSent)) tr("El servidor no respondió: el trabajo puede haberse creado. Mire la lista de trabajos antes de repetirlo.") else prepareError(error)

    private fun prepareError(error: ApiException): String = when (error.code) {
        "too_big" -> tr("El archivo es demasiado grande.")
        "bad_ncd" -> if (Prepare.needsDrillFormat(error.code, error.message.orEmpty())) tr("El archivo de taladrado no declara cómo están escritos sus números, o el formato elegido no le sirve, y la escala no se adivina. Elija el formato: mils (milésimas de pulgada enteras), inch-2.4-tz, inch-2.4-lz, metric-3.3-tz o metric-3.3-lz (tz: se omiten los ceros de delante; lz: se omiten los ceros del final).") else tr("El archivo de taladrado no se entiende.")
        "unknown_tool" -> trf("Una herramienta del archivo no está en la tabla de herramientas de la máquina: %s", error.message ?: "")
        "bad_tool" -> trf("Herramienta no válida: %s", error.message ?: "")
        "out_of_table" -> tr("Un agujero o un punto queda fuera del recorrido de la máquina.")
        "wrong_machine" -> tr("Esta máquina no admite esa clase de trabajo.")
        else -> errorText(error)
    }

    /** A measure that arrives late is shown only on the page that asked for it (the same for the inspection and the spindle). */
    fun measureTable(machineId: String) { val here = page; act { val found = api.measure(machineId); if (page == here) measure = found } }

    /** The ring of LEDs around the camera of the drill head: off (0) or on at a level. */
    fun setLight(machineId: String, level: Int) = act { api.setLight(machineId, level) }

    /** The quality check of the work through the camera: the verdict comes back and stays on screen until the next one. */
    fun inspect(machineId: String, light: Int, holeMm: Double) {
        if (qualityBusy) return
        qualityBusy = true
        val here = page
        viewModelScope.launch {
            try { val found = api.inspect(machineId, light, holeMm); if (page == here) quality = found; refresh() }
            catch (error: ApiException) {
                // the verdict of an earlier check is not the one of what is in front of the camera now
                if (page == here) { quality = null; qualityLooked = true }
                if (error.unauthorized) signOutQuietly() else message = errorText(error)
            }
            finally { qualityBusy = false }
        }
    }

    fun inspectPreset(machineId: String, index: Int) = act { api.inspectPreset(machineId, index) }

    fun inspectCalibrate(machineId: String) = act { api.inspectCalibrate(machineId); quality = null; qualityLooked = true }

    /** Chooses the spindle of the machine (`original`, `vfd` or empty for none) and/or what the server does with a job that asks for more (`reject` or `warn`). */
    fun setSpindle(machineId: String, spindle: String?, guard: String?) { val here = page; act { val found = api.setSpindle(machineId, spindle, guard); if (page == here) this.spindle = found } }

    fun chooseLanguage(code: String) { Tr.choose(getApplication(), code) }

    /** A refusal of a change of the settings: the sentence of the code in the language of the app, then the detail of the server, which names the key. */
    private fun policyErrorText(error: ApiException): String =
        listOfNotNull(ServerErrors.text(error.code, Tr.language), error.message?.takeIf { it != error.code }).joinToString(" ").ifBlank { error.code }

    private fun errorText(error: ApiException): String = when {
        error.status == 0 && es.electrohobby3d.eh3d.network.ServerTrust.takeUnpaired() -> tr("Empareje este servidor con el código QR de Studio: su certificado es de una autoridad propia y este teléfono aún no lo conoce.")
        error.status == 0 && es.electrohobby3d.eh3d.network.ServerTrust.takeMismatch() -> tr("El certificado del servidor no es el que se guardó la primera vez: no se conecta.")
        error.status == 0 -> tr("No se alcanza el servidor. Compruebe la dirección y que el teléfono está en la misma red.")
        error.code == "totp_required" -> tr("Introduzca el código de su aplicación de autenticación.")
        error.code == "totp_invalid" -> tr("Ese código no es correcto.")
        error.code == "totp_used" -> tr("Ese código ya se usó: espere al siguiente.")
        error.code == "bad_credentials" || error.code == "invalid_credentials" || error.status == 401 -> tr("Usuario o contraseña incorrectos.")
        error.code == "bad_setup" -> tr("El código de alta no es correcto.")
        error.code == "weak_password" -> tr("La contraseña debe tener de 8 a 128 caracteres.")
        error.code == "bad_name" -> tr("El nombre no es válido: letras, dígitos, punto, guion bajo y guion, hasta 32 caracteres.")
        error.code == "bad_json" -> tr("El servidor no respondió con JSON: compruebe que la dirección es la de EH3D-SERVER.")
        error.code == "throttled" -> tr("Demasiados intentos: espere un momento.")
        error.code == "machine_busy" -> tr("La máquina ya está trabajando.")
        error.code == "no_head" -> tr("Esta máquina no tiene nodo de cabezal.")
        error.code == "no_light" -> tr("Este nodo no tiene aro de luz.")
        error.code == "no_inspection" -> tr("Verifica primero un agujero: la escala sale de su ancho.")
        error.code == "no_hole" -> tr("La última verificación no encontró ningún agujero con el que medir la escala.")
        error.code == "outside_course" -> tr("Los pasos exactos del plan sacan un eje de su recorrido. Mueva el trabajo en la mesa, o ponga dry_run = warn en el ajuste de la máquina si sabe lo que hace.")
        error.code == "spindle_limit" -> tr("El trabajo pide más de lo que da el husillo de la máquina.")
        error.code == "bad_spindle" -> tr("Husillo o límites no válidos.")
        error.code == "not_pausable" -> tr("Este trabajo no se puede pausar. Deténgalo con Cancelar.")
        error.code == "not_in_state" -> tr("El trabajo ya no está en un estado que permita eso.")
        error.code == "not_stopped" -> tr("Solo se puede seguir desde un trabajo cancelado o fallido.")
        error.code == "no_work" -> tr("No queda nada por hacer: todas las herramientas están desactivadas o el trabajo ya está hecho.")
        error.code == "head_unreachable" -> tr("El nodo del cabezal no responde.")
        error.code == "bad_policy" || error.code == "weak_confirm_required" || error.code == "forbidden_scope" -> policyErrorText(error)
        ErrorTexts.phrase(error.code) != null -> ErrorTexts.phrase(error.code).orEmpty().let { if (keepsDetail(error.code)) withDetail(it, error.code, error.message) else it }
        ServerErrors.text(error.code, Tr.language) != null -> ServerErrors.text(error.code, Tr.language).orEmpty().let { if (keepsDetail(error.code)) withDetail(it, error.code, error.message) else it }
        error.status == 403 -> tr("Su usuario solo puede ver: no puede hacer esto.")
        else -> trf("El servidor respondió: %s", error.message ?: error.code)
    }
}
