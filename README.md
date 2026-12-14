# MinkLauncher OpenSource

A focused, keyboard-first Android home-screen launcher and digital assistant built with Kotlin and Jetpack Compose.

Current version: **Open 4.0.2** (`4.0.2`). Feature releases show existing users a one-time in-app update notice covering new behavior, privacy impact, and any optional permissions; the onboarding tutorial is updated alongside each release.

## Download

- [Download the latest GitHub build](https://github.com/katoaapps/openminilaunch/releases/latest/download/MinkLauncher-OpenSource.apk)
- [Download from F-Droid](https://f-droid.org/packages/com.katoaapps.openminilaunch/) *(May be unstable, have fatal bugs, and be several versions behind)*
- Google Play: coming soon

GitHub and F-Droid builds currently use different signing keys. Android cannot
update one distribution channel with the other; switching requires uninstalling
the existing app first and clears MinkLauncher OpenSource's local data.

### How to install the GitHub APK

1. Download `MinkLauncher-OpenSource.apk` from the latest GitHub release above.
2. Open the downloaded file and approve installation from that source if Android asks.
3. Launch MinkLauncher OpenSource and complete onboarding.
4. Press the device Home button and select **MinkLauncher OpenSource** as the home app.
5. If you want to use **Conversations**, follow the notification-access steps below.

> [!IMPORTANT]
> **GitHub APK and Conversations on Android 13 or newer:** Android may block
> Notification access for apps installed outside an app store. Open Android
> **Settings → Apps → MinkLauncher OpenSource**, open the top-right menu, and tap
> **Allow restricted settings**. Confirm with your device lock if requested, then
> return to MinkLauncher OpenSource and open **Settings → Permissions →
> Conversations** to enable Notification access. Menu names can vary by device.
> Only allow restricted settings when you trust the APK source. See
> [Google's restricted-settings guidance](https://support.google.com/android/answer/12623953?hl=en).

## Included

- A cutout-aware Home header that keeps its date, time, battery, Conversations, and Settings controls on the same top row whenever the display has usable space around a centered or side camera cutout; the date remains tappable and opens the system clock
- First-run onboarding for the launcher, Magic Box, to-dos, search, and permissions, followed by a dedicated shortcut-app setup step
- Replayable onboarding from Settings, including permission setup and a guided Home spotlight tour for folders, MinkSpace, Magic Box, keyboard controls, header actions, and page gestures
- A responsive raised Home panel with a two-thirds to-do area and a one-third icon-only shortcut grid
- A responsive, horizontally snapping preview of up to five to-dos with unfinished tasks first
- **MinkSpace Mini-Apps** inside the Home pill. Swipe vertically between visible mini-apps and horizontally within the active mini-app:
  - To-dos retain their snapping pages and full manager when enabled
  - Calculator supports physical-keyboard number entry, implicit multiplication, and a local, clearable history
  - Memories displays user-selected images, animated GIFs, and video thumbnails without copying the source files; tapping an item opens its original URI in an installed app
  - Adrift turns Memories photos and animated GIFs into an immersive, orientation-aware ambient collage with an OLED-black background, centered clock, independently fading frames, and a Favorite-conversation attention control. Each session shuffles its starting sequence; selected videos are intentionally excluded.
  - Music reads Android’s active media session with optional Notification access, shows provider artwork and metadata, and sends only playback, seek, skip, or shuffle actions advertised by that provider
  - Quick Widget hosts one widget from an installed app. Tap it to enter interaction mode so lists, buttons, and provider gestures stay inside the widget; press Back or close to return to vertical mini-app navigation
  - Mini-app order and visibility are managed in Settings and included in portable backups; Android widget bindings, calculator history, selected media references, and active media sessions remain device-bound
- Optional two-panel layouts on tablets and unfolded foldables, pairing Mink’s Day with Home or Home with Widgets while preserving the active page and Magic Box draft across display changes. Settings uses the same large-display mode with its section list beside one active detail page.
- An eight-position **App Grid**: seven configurable Home slots can hold one app, an app-published shortcut, or a folder, while the fixed eighth slot opens the **Quick Drawer** navigation surface
- An encrypted on-device **Virtual Contact Card** mini-app with an optional contact photo, reusable contact/social/payment links, and a standards-based vCard QR. Its compact view keeps the essentials in MinkSpace, while the expanded view reveals the QR code; without a selected photo, the Mink icon is used. An optional display setting can include selected link names and values. vCard content is never uploaded.
- Folder names, colors, grid or stacked indicators, entrance animations, and persistent drag reordering from Settings. Regular folders hold up to 16 items; Quick Apps remains limited to eight.
- A separate **Work Apps** drawer shows accessible work-profile apps with a work badge and Android-owned pause/resume controls. Work apps remain searchable and pinnable when available; Mink’s Day measurements and launcher barriers remain limited to personal-profile apps.
- A separate **Privacy Space** keeps Android 15 Private Space apps outside Magic Box, the App Grid, Quick Drawer, and regular See All. Android owns lock/unlock authentication. On devices with manufacturer-specific private areas, Mink can store and open an optional OEM gateway without inspecting its contained apps.
- Android Add to Home screen requests use a full-page picker to create or extend an App Grid folder or add the item to Quick Drawer, with legacy shortcut requests supported for older apps and devices
- An active-only **Conversations** space opened from Home:
  - Android-standard message and email notifications are included; other notification categories are ignored
  - Messages and email updates are grouped into conversation timelines and ordered newest first
  - One-to-one conversations can merge across apps when Android exposes a shared contact identity; ambiguous identities remain separate
  - Each mini conversation shows its source apps and can open the latest provider's full conversation
  - Inline reply appears only when a provider supplies a compatible Android `RemoteInput` action
  - Successful reply handoff is acknowledged with `Sent`; MinkLauncher OpenSource does not claim delivery or read status
  - Conversation contents and replies remain transient in memory, are not retained as history, and are never sent to Katoa Apps
  - Conversation reconciliation compares the active Android notification set with locally acknowledged items so dismissed, read, or superseded messages do not return as false Favorite alerts
  - GitHub APK installs on Android 13 or newer may require **Allow restricted settings** on MinkLauncher OpenSource's Android App info page before Notification access can be enabled; see [How to install the GitHub APK](#how-to-install-the-github-apk)
  - A reorderable Favorites tab combines starred Android Contacts with Mink-created integrated contacts for providers that may not map cleanly to Android Contacts. Integrated Favorites keep provider shortcut avatars and follow provider name changes unless the user supplied a custom name.
  - Each Favorite can inherit the launcher defaults or use a per-person messaging and calling route; unavailable providers can be reinstalled or safely reconnected. Portable Android Favorite attention colors use export-scoped opaque matching tokens rather than copying names, numbers, email addresses, or contact IDs.
- A horizontally adjacent widget page for up to 64 Android app widgets, including an app-grouped visual picker, system binding/configuration, drag reordering, removal, and portable restore placeholders
- A dedicated **Mink’s Day** page to the left of Home:
  - Six illustrated Mink states reflect the time of day and, when optional Usage Access is enabled, foreground time and launch counts only for the apps the user chooses to include
  - A compact Mink icon in the Home header opens the page and shows an attention dot only when something is actionable
  - Set a collective daily limit from 0 to 23 whole hours for the selected apps
  - Choose whether selected apps are paused in MinkLauncher all the time, only after their collective daily limit, or never
  - Paused apps are hidden from Magic Box app search, the compact drawer, and See All; assigned shortcut tiles stay visible with a red block badge and an explanatory dialog
  - This is a launcher barrier, not a system app suspension or parental-control feature; it does not prevent opening an app through Android Settings, a link, another launcher, or another route
  - Android’s Social category is the visible default; selecting custom apps replaces it, and Restore defaults returns to Android’s category
  - Selected apps stay pinned in a fixed section at the top of the picker for quick review and removal
  - Top-app activity and short, non-judgmental observations are calculated only while the app is open
  - MinkLauncher OpenSource stores the goal and category choices, but does not create a separate usage-history database
  - Activity is refreshed only while MinkLauncher OpenSource is visible; other apps can end a session but never enter the trail or totals
  - Usage insights remain on-device and are never included in the app's GitHub release check
  - Without Usage Access, the page remains available as a time-of-day companion
- Weather opens a user-selected app, with Weather.com as the browser fallback
- Seven configurable App Grid slots accept installed apps, app-published shortcuts, or folders; Android monochrome icons follow the Home panel theme when available
- Clearing a configurable slot restores its original built-in action and icon
- A **Quick Drawer** whose **Quick Apps** row opens the same focused folder surface used on Home; its plus button opens the eight-item picker. The two-column navigation grid keeps MinkPad Lite, All Apps, Private Space, and Work Space available when applicable. Quick Apps remain drag-reorderable and appear in the otherwise-empty Magic Box when Mink Assistant opens.
- Optional **Classic Home** presents Conversations, mini-apps, Widgets, seven configurable folder pages, and Quick Apps as a BlackBerry-inspired horizontal Home. Its page rail, corner destinations, gestures, folder editing, and onboarding remain launcher-native rather than replacing Mink Home.
- **Mink Games** includes 33 playable games behind 17 launcher entries: twelve focused games, a ten-game Card Games collection, Snakes & Ladders, Ludo, Scaffold, and eight motion-controlled Tilt Games. Games require no separate installation, remain searchable and folder-compatible, and open as independent Android recent-app tasks. Users can add any game to a Home folder when they want it there.
- An update check reads GitHub release metadata at most twice a day. When a newer release exists, a focused update card shows the installed and available versions, offers the GitHub and F-Droid release routes, and explains that F-Droid publication can arrive later. A persistent Home header icon lets the user reopen it, while **Remind me later** snoozes the automatic card for 24 hours. GitHub receives ordinary connection metadata but no launcher content. The check can be disabled in **Settings → About**, where either release page can also be opened directly. MinkLauncher OpenSource never downloads or installs an APK itself.
- The all-apps browser uses a three-app, one-at-a-time carousel and a draggable A–Z arc with M at its center; the focused app supplies the screen's gradient color
- Swipe up from Home to open See All and swipe down there to close it; keyboard-first `?` search and Quick Drawer remain available
- Real installed-app icons and an alphabetical jump rail in both app pickers
- A native Home keyboard for touch-only devices, with eight key layouts, six visual styles, three snapped portrait heights, optional haptics, and an automatic split layout on wide displays. **Settings → Magic Box → Keyboard** can instead use the system keyboard inside Magic Box while preserving Mink's hot-key actions.
- A searchable Magic Box:
  - Physical-keyboard instant typing: press any printable key from the home screen to reveal the already-focused Magic Box with the first character preserved
  - Plain text: search locally accessible file names, then open valid web addresses directly or search other text with Android's system browser or a user-selected browser discovered through Android's standard browser and web-search entry points
  - Plain text can also be handed to a user-selected app that accepts shared text, for review and submission there
  - `@`: open a recent conversation published locally by an applicable messaging app; typing a name filters recent conversations alongside Android contacts
  - `@name message`: choose a regular Android contact, or explicitly try a phone number or username that is not in contacts or recent chats, then send carrier SMS now or hand the recipient and text to an Android-compatible messaging app. Raw recipients are marked BETA because the receiving app decides whether it accepts that address.
  - `#name`: choose a contact or explicitly try an unsaved phone number or username. Phone-like values retain the confirmed carrier-call option; usernames go directly to Android’s compatible calling-app chooser.
  - `-task`: save an internal to-do
  - `/text`: enter a multiline note; prefer Android's dedicated create-note action, use the chosen Notes app when compatible, and use Samsung Notes' text handoff on Samsung devices
  - `+text`: preview a locally parsed calendar draft before handoff. The English reference parser understands today/tomorrow, weekdays, named and numeric dates, `in N days/weeks/months`, `first weekday after the Nth`, common 12/24-hour times, and explicit numeric durations. Unsupported or conflicting date wording requires review instead of silently becoming a current-day event.
  - `?app`: search and launch any installed app
  - `*text`: hand a multiline prompt to the selected AI provider using the same review-first route as the AI action
  - **App bubbles (Beta):** on Android 11 or newer, long-press a regular `?` app result to try it in Android’s notification bubble stack. **Settings → Magic Box → App bubbles (Beta)** manages apps that should use this route automatically. The first beta supports personal-profile launcher activities; work-profile apps and developer-published shortcuts continue to open normally, and incompatible apps may still open full screen.
- **Mink Assistant** integration: invoke the same keyboard-first Magic Box over the current app using the phone's system assistant gesture
- Direct SMS is available only while MinkLauncher OpenSource is the active assistant handler. Android may grant Send SMS access automatically as part of that role; MinkLauncher OpenSource uses it only after the user approves a specific recipient and message. If it is not role-granted, it is requested on first use or from Settings.
- Message behavior applies only to one-time `@` messages from the Magic Box, not replies in Conversations. **Settings → Messaging** lets the user choose System Messages or an installed integrated app and decide whether Mink acts automatically or asks which app to use for each message.
- Recent conversations come from Android shortcuts published on-device by messaging apps and are never sent to Katoa Apps. Automatic mode shows the chosen provider (or the OS default SMS/RCS app for System Messages); ask-each-time mode can show shortcuts from every installed integrated provider plus the OS default SMS/RCS app. For providers with a verified Android Direct Share contract, selecting a conversation creates an app-labeled chip and pressing Send opens that exact chat with the Magic Box text as a draft. Signal and Molly also support phone-addressed contact drafts. Unsupported, changed, and work-profile shortcut contracts fall back to opening the conversation normally. Neither path is added to query history.
- With **Send automatically** enabled, System Messages sends carrier SMS directly; another integrated app receives the message through its supported deep link or Android handoff. With it disabled, Mink shows installed supported apps plus **See more options** for Android’s share sheet.
- The integrated-app picker distinguishes providers that can receive both the contact and message from providers that require the recipient to be chosen again. Installed integrations with an unverified route remain selectable and are marked BETA; uninstalled catalog entries remain disabled. The receiving app remains responsible for its own account, address handling, delivery method, and final send behavior.
- Signal and Molly handoffs use their installed system-contact entry point to carry an E.164 phone number and draft text directly into the matching conversation. If that entry point is unavailable, Mink falls back to the app's text share flow and asks the user to choose the recipient there.
- Direct carrier SMS may incur carrier charges, but it does not disable RCS or change any setting in the user’s messaging app. Conversation replies continue through the reply action supplied by their source app. After an app handoff or dismissed picker, Mink keeps the selected contact and message until the user sends or clears it.
- Mink Assistant deliberately ignores assist context and requests no microphone, call-log, screen-reading, or screen-context access; selecting it replaces the current default digital assistant until the user changes it back
- The five most recent successful query handoffs and `?` app launches are stored locally, with controls to reuse, delete, or clear them; other hot-key actions are never added
- Direct calling uses Android's Call permission; emergency numbers and failed direct-call attempts fall back to the system dialer. **Choose calling app** sends the number through Android’s dial intent, so only apps that publicly support telephone dialing appear.
- AI setup includes a visible catalog of Mink-reviewed providers: ChatGPT, Claude, Perplexity, Microsoft Copilot, DeepSeek, Meta AI, Google Gemini, and Lumo. Installed providers use their Android label and icon; unavailable providers use bundled identification artwork and link to the provider's own website instead of assuming Google Play is the only installation source. An explicit fallback list also exposes other installed apps accepting shared text.
- Android exposes the selected system assistant role, but not a universal "AI app" capability. Most AI handoffs therefore use Android's `ACTION_SEND` text-sharing contract. Lumo's Play and no-GMS builds do not expose that contract, so Mink clearly labels them as copy-and-paste providers: tapping AI copies the query to Android's system clipboard and opens Lumo for the user to paste it manually.
- AI handoff does not call AI APIs, submit prompts silently, or render responses inside MinkLauncher OpenSource
- A versioned local JSON backup can move portable settings, App Grid folders and ordering, app choices, icon and launcher-keyboard preferences, MinkSpace order and visibility, Mink’s Day configuration, vCard details/links, and Mink-created integrated Favorites between F-Droid and GitHub installs. MinkBoard boards, statuses, cards, subtasks, and focus state are stored in a passphrase-encrypted envelope inside that backup. The readable portions may contain names, phone numbers, usernames, provider routes, and vCard details. Android Contacts and photos are not copied. Widget restore recipes preserve provider identity and layout position without copying Android widget IDs, live contents, or provider-specific configuration; existing widgets on the receiving device are not cleared. Calculator history, selected MinkSpace media and URI grants, active media sessions, Work/Privacy Space state, device-specific private-area gateways, active bubble notifications, Android permissions and roles, accessibility or notification access, and document-folder grants remain device-bound.
- Full to-do management: add, check, edit, delete, reorder, send to a notes app, or save as PDF through Android’s document picker
- Delete confirmation to protect against accidental taps and back-swipe gestures
- Animated Magic Box to-do delivery into the newest widget page
- System, light, and dark appearance modes
- Independent date, clock, 12/24-hour time, and live battery-percentage controls for the Home header
- Home themes pair a bundled wallpaper with coordinated background and pill colors, while Device wallpaper preserves the user's last chosen photo for restoration after trying a theme. The default Mink Theme uses Mink's brown-and-green palette. Foreground, system-bar, launcher-keyboard, and secondary-caption colors are derived from the active visible background for legibility, while semantic action and attention colors retain their intended meaning. Wallpaper image files are not included in portable JSON backups.
- Mink-themed icons, original system icons, or an installed Nova/ADW-compatible icon pack selected from a visual preview in Appearance settings. Icon-pack mappings are read locally; unsupported apps fall back to their original icon.
- A default-on **Hide Status Bar** option for Home; swipe down to reveal Android's notification shade
- An optional **Align Pill to Bottom** setting keeps the Home panel within easier reach on tall slab phones, directly above the Magic Box
- Swipe down anywhere on the home screen to expand notifications
- Optionally enable the minimal **Double-tap screen lock** accessibility service, then double-tap empty home-screen space to lock like the power button. The service cannot read screen content, subscribe to accessibility events, perform gestures, or collect data.
- Local persistence uses private app storage; vCard contact details, links, and the optional contact photo are additionally protected with Android Keystore-backed encryption. No account is required. Network access is used only for the optional GitHub release-metadata check, which sends no launcher data.
- Android per-app language support offers 15 launcher languages on Android 13 or newer and follows the system language by default. Calendar phrases use the same language selection rather than a separate preference.
- Calendar input is marked beta and currently parses US English, UK English, Spanish, Simplified Chinese, and Arabic entirely on-device. Unsupported or conflicting wording stops for review instead of silently creating an incorrect event.
- Privacy-first file search through Android's MediaStore and user-selected document folders; filenames never leave the device
- Document search uses only folders the user explicitly selects through Android's system folder picker, with an in-search setup reminder until one is selected
- File results are grouped as Photos, Videos, Documents, and Audio, with locally generated thumbnails where Android provides them
- App results from `?` launch immediately when tapped
- Contact results distinguish Mobile, Work, Home, and custom phone-number labels

## Run

### MinkPad

MinkPad turns the phone into a native Bluetooth keyboard and trackpad for one connected host.
Open **Settings → MinkPad** or search `?minkpad`. It can also be assigned to a configurable
Home shortcut or the drawer. Start a session and pair from the receiving device's Bluetooth
settings using **Pro Controller - MinkPad**. MinkPad temporarily applies that compatibility name
while its session is active and restores the phone's original Bluetooth name when the session
ends. **Start 2-minute pairing** opens Android's system discoverability prompt. MinkPad registers
one native keyboard-and-mouse profile and does not create a second custom BLE identity. Saved
receiving devices can be switched from the connected trackpad dock or reconnected from the session
notification. MinkPad never removes Android pairings automatically.

- Android 9 or newer and an OEM Bluetooth stack with HID Device support are required.
- The native profile uses one combo HID descriptor for keyboard, relative mouse, horizontal and
  vertical scrolling, and media controls. The outgoing L2CAP QoS matches Android's CTS HID-device
  baseline: an 800-byte/sec token rate, 9-byte bucket, and 11.25 ms latency target. The temporary
  compatibility identity also lets Android receiving devices apply their responsive HID timing.
- Android 12 and newer ask for Nearby devices access only when you start MinkPad. There is no
  scanning, location permission, accessibility capture, account, or network service.
- Keyboard mode sends physical key presses, modifiers, arrows, and live software-keyboard text.
  Software text supports a US host layout and rejects unsupported characters rather than
  replacing them. IME composition is held only in memory; input is not saved or uploaded.
- The trackpad supports pointer movement, tap/double-tap clicks, two-finger scrolling and
  right-click, stationary hold-to-drag, and double-tap-and-hold dragging. Pinch sends discrete
  app-zoom shortcuts, not native precision-trackpad gestures.
- Hardware-keyboard phones type through a visually hidden editor, retaining IME Alt/Sym support.
  Touch-only phones use Type to reveal the software input field. A top toggle switches between
  Traditional and TV remote without changing the Bluetooth connection. The remote sends keyboard
  navigation and host-enabled volume/playback reports; phone volume buttons keep their normal behavior.
- The connected view is a full-screen trackpad with expandable top and bottom controls. The top
  dock switches receiving devices, pairs a new device, selects Trackpad or Remote mode, and shows
  the saved or inferred host-system preset. The bottom tray provides a 4×3 keyboard-control grid.
  Unsupported gesture mappings send no command and are explained in Help.
- A user-started foreground session provides Open, Reconnect, and Stop notification actions.
  Stop releases held input, unregisters the native HID app, and ends the service. Leaving
  the controller releases held input, without capturing keys from other phone apps.
- Controller preferences are included in portable backups. Bluetooth addresses, paired-host
  history, per-host system presets, active sessions, and typed text are excluded. Android owns the pairing records.
- Gaming mode is not included. Host behavior still varies across Apple, Windows, Android, TV, and
  phone Bluetooth stacks.

Open the folder in Android Studio or build from the terminal:

```shell
./gradlew assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

After installing, press the device Home button and select **MinkLauncher OpenSource** as the home app. Contact permission is requested for `@` and `#` search. Notification access is optional special access granted on Android's dedicated settings screen after MinkLauncher OpenSource explains that it powers transient Conversations and authorizes access to Android’s active media sessions for the Music mini-app. The App bubbles beta separately uses Android’s ordinary notification permission only to publish user-requested local bubbles; it does not require draw-over-other-apps or accessibility access. A user-started MinkBoard focus timer uses a foreground-service notification, alarm scheduling, reboot restoration, vibration, and a short wake lock; when exact alarms are unavailable, Mink uses an inexact alarm and explains that the alert may arrive late. Usage Access is separately optional and is used only for local Mink’s Day calculations; app activity and insights are never sent to Katoa Apps. Direct SMS is optional and requires MinkLauncher OpenSource to be the active assistant handler; Android may grant Send SMS access with that role. The normal Android wallpaper permissions are used only after the user chooses and applies an image in Appearance, and affect the Home wallpaper rather than the lock screen. Android 15’s normal hidden-profile permission is used only while MinkLauncher OpenSource is the active Home app to provide the separate Privacy Space container. Advanced permission controls are also linked from Settings.

On first launch, MinkLauncher OpenSource explicitly opens Android's default Home-app prompt. If it is dismissed, it can be reopened from **Settings → More → Permissions → Default home app**.

After onboarding and its initial permission prompts, a separate setup dialog shows all six generic shortcut slots. The user can assign any installed app or tap **Keep built-in defaults for remaining**; assigning an app makes that slot a direct app launcher and replaces its Home icon, while resetting restores its original default. Shortcut assignments never change how Magic Box commands hand content to Android.

## Test contacts

The repository includes a development-only contact fixture with three plausible fictional names for every first-name initial A–Z. Twelve contacts have an additional Home or Work number for multi-number testing. All 78 entries use numbers from the reserved `202-555-01xx` fictional range and are not packaged in the app.

Regenerate and import the fixture into a running emulator with:

```shell
ruby tools/generate_test_contacts.rb
tools/import_test_contacts.sh emulator-5554
```

Android's Contacts importer opens so the developer can confirm the destination account. This is never run by the app, Gradle, or Android Studio. The script verifies Android's emulator flag and refuses physical devices even if their serial is supplied. It also exits without reopening the importer when the fixture is already staged on the emulator.

## Source layout

- `ui/launcher/home/` and `ui/launcher/layout/`: Home, gestures, responsive single/two-panel layouts, shortcuts, and wallpaper presentation
- `ui/magic/` and `features/magic/`: shared Home/Assistant Magic Box UI, input interpretation, result actions, and app-bubble flow
- `ui/minkspace/` and `features/minkspace/`: mini-app shell plus focused Todo, Calculator, Media, Music, and optional Widget packages
- `ui/apps/`, `features/apps/`, `features/workprofile/`, and `features/privatespace/`: personal, work, and private app discovery and drawers
- `ui/settings/` and `data/`: adaptive Settings pages and focused preference stores
- `ui/onboarding/`: first-run setup, feature update notice, and replayable tutorial
- `features/backup/`: versioned portable backup models, JSON codec, migration, and restore boundaries
- `features/profile/` and `ui/profile/`: encrypted Virtual Contact Card storage, editor, vCard generation, and QR presentation
- `features/conversations/` and `ui/conversations/`: transient notification conversations and provider-owned replies
- `features/widgets/` and `ui/widgets/`: shared Android widget hosting, binding, configuration, lifecycle, and full-page presentation
- `features/wellbeing/` and `ui/wellbeing/`: local Mink’s Day usage analysis and presentation
- `features/games/`: launcher-facing Mink Games catalog, search, folder, icon, and launch adapters
- `sable-design/`, `sable-games-runtime/`, and `sable-games-console/`: reusable game UI, the reviewed built-in game collection, and the closed Tilt Games console
- `third_party/sablegames/` and `sablegames-source.properties`: source provenance, retained licenses, and third-party asset notices for the embedded games
- `platform/DeviceActions.kt`: Android intents and device integrations that do not belong to a focused feature repository

## Privacy

MinkLauncher OpenSource has no accounts, ads, analytics, trackers, or application server. Search, to-dos, settings, conversations, widget configuration, and usage insights stay local. See [PRIVACY.md](PRIVACY.md) for permission details and the boundaries of Android intent handoffs.

## Terms of use

The official application and project resources are governed by the [MinkLauncher Terms of Use](TERMS.md). Those terms do not reduce the source-code rights granted by Apache License 2.0.

## License

Copyright 2026 Katoa Apps. Source code and bundled artwork are released under the [Apache License 2.0](LICENSE). The license does not grant unrestricted use of the MinkLauncher name or branding.
