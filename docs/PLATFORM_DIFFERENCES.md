# Differences between the Android and the iPhone app

The iPhone app (EH3D-IOS-CONTROL) is a port of this one: whatever one app learns, the other learns too. This page lists what the two systems make different, so a difference is a decision and not a slip.

## What is the same

* The rules live in plain code with no screen in it: the summary before a job starts (`model/Summary.kt`), the state of the link (`model/ServerLink.kt`), what became of a stop (`model/Stop.kt`) and what is told when a machine changes (`fleetNotices`). The iPhone app has the same files in `Sources/Eh3dCore`.
* Both apps walk the same case files (`app/src/test/resources/shared-cases` here, `Tests/Eh3dCoreTests/Cases` there): the summary, the link, the failures, the stops, the notices, the addresses and the fields of the answers that are read. The files are identical in both repositories; when one changes, copy it to the other.
* The test of the fields fails when an example of the server carries a field that the app neither reads nor lists as ignored, and when a field listed as read is nowhere in the code.
* The safety of the machines of the plugins is the same logic in both apps (`model/WorkSafety.kt` here, the same rules in `Sources/Eh3dCore` there): the SIMULATOR ONLY badge, the interlocks, who may stop, release, start and cancel, the queue of a machine and the switches of the server. Nothing in them depends on the system.
* The 3D printers the server watches are read the same way in both apps (`model/Printers.kt` on Android, `Sources/Eh3dCore/Printers.swift` on the iPhone) and walk the same file of cases (`printer_cases.json`): read only, with `GET /printers` each time the home page is refreshed; what a printer did not say is unknown, never zero; a list that is switched off (501), missing (404) or not allowed (403) shows nothing; a server that does not answer keeps the last list, marked as old; the access code, the address and the serial number are never read.
* The attachments of an `.eh3d` project are read by the same rules in both apps (`model/Attachments.kt` on Android, `Sources/Eh3dCore/Attachments.swift` on the iPhone), the same as EH3D-STUDIO, and walk the same file of cases (`attachment_cases.json`, with small projects written by another ZIP writer): the file is chosen on the phone, the server is not asked, HTML and SVG are never drawn, a PDF is only saved, a dangerous or unknown file asks first, names with `..` or absolute paths refuse the file, and entries and sizes are limited (60000 entries, 1 MiB of text, 32 MiB of picture, 256 MiB of copy, 64 MiB per part).
* The texts are the same Spanish phrases in the same tables of the eight languages (7 files: Spanish is the source and has none) (`app/src/main/assets/i18n` here, `Sources/Eh3dCore/Resources/i18n` there).
* The jobs of the generic queue are shown the same way in both apps: each job of a machine shows the first twelve characters of its `toolpath_sha256` with a badge (not authorized, authorized, expired when the authorized hash is not the present one). Neither app authorizes or starts a job: there is no button for it, the screen says that it is done in EH3D-STUDIO or on the panel of the machine, and the cancel and the emergency stop stay.
* Two-step sign-in works the same way in both apps (`model/TwoStep.kt` on Android, `Sources/Eh3dCore/TwoStep.swift` on the iPhone) and walks the same file of cases (`totp_cases.json`): the code is asked after `totp_required`, sent once and never stored; the card in *More* turns it on and off and makes recovery codes. Neither app draws a QR code or takes it off another person (EH3D-STUDIO does).

## What the system makes different

| Subject | Android | iPhone |
|---|---|---|
| The summary before a job starts | A dialog | A sheet |
| The warning in the question of a stop when there is no connection | In red | Added to the text of the dialog (the system does not colour it) |
| The clock of the link and of the stops | `SystemClock.elapsedRealtime` | `DispatchTime.now().uptimeNanoseconds` |
| Where the setting of the summary is kept | `SharedPreferences` | The preference store of the app |
| Notices with the app closed | A periodic job (WorkManager, every 15 minutes at best) | Only while the app is in sight |
| An address with a path after the host (`http://192.168.0.5:8080/x`) | The path is dropped | The address is refused |
| Two addresses for one installation (at home and away) | Not there | `DualEndpoint` |
| The search for the server on the local network (`_eh3d._tcp`, off by default) | `NsdManager` (`ServerDiscovery.kt`), IPv4 addresses only; the person chooses what it found | Bonjour (`NWBrowser`) needs the permission of the local network (`NSLocalNetworkUsageDescription`) and is to be tried on an iPhone: not there until then |
| Updates | Downloads the APK and hands it to the installer | Tells that a version exists and links to it |
| A new version offered by your own server (`app_update_offer`) | Asks when it is opened (a switch, on by default), tells, and only when you accept downloads it, checks the size, the SHA-256, the version code and the signer and opens the installer of Android | None: an iPhone cannot install an app by itself |
| Certificate of a secure server | The key is pinned the first time (the issuer of the leaf for a public chain, the installation's own authority once paired); only the system's authorities, never one a person installed on the phone (`network/CertificatePins.kt`) | The same rules (`Trust.swift`, `TrustDelegate.swift`); the same phrase when the certificate changes |
| A touch through an overlay of another app | Dropped while the switch in Settings is on (on by default), except on the stop buttons, in the screens and in every dialog (each dialog is a window of its own and has its own filter, except the stop question); from Android 12 the overlays are also hidden; two phrases only this app has | Not needed: no app can draw over another |
| The phone's lock before a release, a move by hand, a test fire, a change of safety and the Bambu orders | Fingerprint, face, PIN, pattern or password (before Android 11: PIN, pattern or password), on by default; a phone with no screen lock is warned and asked to confirm on the screen; a stop is never asked | The unlock of the iPhone: its passcode, or Face ID / Touch ID when the person uses them (the system's own question), on by default; a phone with no passcode is warned and asked to confirm on the screen; a stop is never asked |
| What a notice shows on the locked screen | The machine and what happened by default; a switch shows only that a machine needs attention; three phrases only this app has | Chosen in the settings of the system |
| The checks of a downloaded update | The SHA-256 the release publishes is required, the APK is at most 200 MB, the signer must be read and match (and match the certificate of the releases when the build names it); four phrases only this app has | No download |
| The stream of the head camera | Also stops while the app is out of sight and can decode at a smaller size for the grid | Read with `URLSession` and stops with its screen |
| Reading the plain words of a printer aloud (only when the person presses the button; no sound by itself) | `TextToSpeech`, made at the first press and shut with the card | `AVSpeechSynthesizer`, made at the first press and stopped with the card |
| Notices through the system's push service | Firebase, off by default, in a build with the owner's project | The same code, prepared and off (`App/Push.swift` is compiled only in a build that carries the Firebase SDK; the push key of the paid Apple developer account is uploaded to the owner's Firebase project and never read by the app or kept in the repository); the server sends only data, so a visible notice with the app closed still needs an Apple alert in the message, to be decided and not tried |
| Listening while a job runs (off by default) | A foreground service asks the server every few seconds and stops by itself | Not there: the system does not let an app go on asking in the background |
| Choosing an `.eh3d` file and saving a copy of an attachment | The document picker; the copy goes to the place chosen with "create document"; a provider that cannot seek in the file is refused | The Files importer; the copy is moved to the folder chosen with the Files mover |
* The camera that reads the QR code of Studio for the pairing: on Android an activity of the library ZXing Android Embedded (the app asks for the camera only when the person presses the button, and a phone without a camera pastes the text); on the iPhone the scanner of the system (VisionKit, `DataScannerViewController`, where the phone supports it). In both the code only fills the box, and Emparejar still checks that it names this server. The steps and feed of a jog and the power and length of a test fire are settings of both apps (More), 0.1 / 1 / 10 mm, 600 mm/min and 1 % for 0.2 s by default; the server keeps its own tops.

## Not there in either app yet

* Anything about the 3D printers but reading them: registering, changing and removing them is done on the server, nothing can be sent to a printer, there is no notice when a print finishes or fails, and the list is not updated by the `printer` event of the websocket.
* Registering, changing and removing the nodes of the pick-and-place machines, asking a node now, and the update of the list by the `pnp_node` event of the websocket: the apps only read `GET /pnp/nodes` (read only, no token) each time the home page is refreshed, and show nothing while the server has the nodes switched off.
* A stop of a machine of a plugin that the server refused because the session had ended is not sent again after signing in (the stops of the drilling and routing machines are): the person is told at once that it did not arrive and to use the physical stop.
* Jog (moving an axis by hand) and a live progress stream of a job: the server has no route for jog and sends progress only in the job (`percent`, `items_done`, `holes_done`, `estimate_s`), which both apps already show; they will follow when the server offers the route.

## Not run yet

The Swift tests and the screens of the iPhone app were written without a Mac: the first run is the CI of that repository.
