# ChatGPT Flow – English Edition

Based on upstream 1.0.33-lg.3. English settings, descriptions, status messages, presets, accessibility labels, and module metadata. Original hooks, scope, settings keys and compatibility checks are unchanged.

Builds: GitHub Actions → Build ChatGPT Flow → ChatGPT-Flow-English-debug artifact. Debug APK uses the upstream development signing certificate; export settings before replacing the upstream APK if signatures differ. The upstream package ID is retained. Do not enable two copies of the same module. Android 17 and newer ChatGPT builds remain unverified.

Upstream: https://github.com/dx101625/ChatGPT-Flow-LiquidGlass (MIT). Preserve upstream license and attribution.

## Experimental conversation extras (en2)

Both default off under Appearance. Two-finger horizontal swipe uses the native sidebar and only selects an adjacent row when collection metadata explicitly identifies the selected chat and its neighbor. Auto read uses an observed stop-generation control followed by one newly available native Read aloud action stable across polls. Existing messages are not intentionally played. No conversation content is stored or transmitted. These adapters are independent of visual settings and Compose symbol allowlisting; accessibility metadata and hidden virtual-child lookup may be unavailable on some versions. They have not been device-tested. If a swipe cannot locate a row, it may leave the sidebar open. No claims of preserved scroll positions or drafts beyond refusing a detected draft.

## en3 settings connection repair

Provider is no longer exported; the module app explicitly grants ChatGPT read access only to /config when opened or before Restart ChatGPT. This uses Android URI grants, which also confer provider package visibility. Open module settings once after installation and after reboot if necessary. Distinct control IDs and non-content connection diagnostics added. Visual Compose mapping for 2634214 is still unavailable. Device validation required.

## en4

Fix restart ordering: renew the scoped URI grant only after force-stop completes, and attach the read-only configuration URI as ClipData to the explicit ChatGPT launch intent. Independent authenticated conversation settings heartbeat and action diagnostics. No change to the visual allowlist. The force-stop grant-revocation hypothesis remains subject to device verification. If a manual stop is needed, stop ChatGPT, return to the module settings to reissue its grant, then launch ChatGPT normally.

## en5

Conversation toggle settings now use libxposed native remote preferences (service/interface 102.0.1). Only two booleans and an initialization marker are mirrored; the existing URI mechanism is a fallback. Open the module to sync after update. Native service availability, gesture and native read actions still require device verification. Visual mapping is unchanged. libxposed service/interface are Apache-2.0 (see docs/licenses/Apache-2.0.txt; https://github.com/libxposed/service).

## en6

Diagnostic build only: logs bounded UI tree counts, whitelisted control descriptions/action labels and bounds, and sidebar action result. No chat messages, titles, draft text or arbitrary labels logged. Existing navigation and playback matching policies are unchanged pending real device evidence. Native remote settings preserved.

## en7

Fix observed navigation menu label mismatch on build 2634214. Wait for both fingers to lift before navigating; resolve a small clickable ancestor or tap the actual bounds of the uniquely labeled navigation icon. Log structural sidebar row evidence without titles or messages. Adjacent row matching and auto-read remain unverified and unchanged; no visual mapping or settings changes.

## en8 — ChatGPT 1.2026.342 (2634214)

Ported the exact upstream base mapping from NorthWolf8192/ChatGPT-Flow PR #31, commit 884538255644c082ef5dc91ec001e2c788efbb42 (MIT). Added 342 IME scrim signature. Retained Liquid Glass renderer, background, opt-in gesture/read features, and build allowlist. Fork-specific unmapped legacy composer fade and shadow backend hooks are omitted on 342; optional surface, path, gradient and popup adapters are isolated and report results. Device verification of actual rendering remains required. Appearance settings now mirror an explicit allowlist into native Xposed remote preferences; existing URI fallback remains. No claim of full visual equivalence to 335 until device testing. en7 navigation fix included.

## en9 (staged, not built)

WindowManager evidence on 2634214 shows a full-screen attached dialog above MainActivity when the sidebar is open. Use Android WindowInspector's in-process roots and require matching application window token, visible attached sub-window type, and Chats section. Do not treat bottom tabs as history. Select only a uniquely identified current row (selected semantics or matching toolbar title), and its visible neighbor; do not assume the first row is current. Added parent action resolution for explicitly labeled playback controls and additional exact generation labels. Actual row semantics and playback still require device validation. No appearance renderer changes. Development branch pushes no longer trigger Actions; use workflow_dispatch only for consolidated builds.

## en10 (source prepared, runtime verification pending)

Device reports ChatGPT 1.2026.342 build 2634222, which en9 did not support. Ported BUILD_2634222 verbatim from NorthWolf8192/ChatGPT-Flow commit 3489fdd1b1988ad9bcf8aae03e4da9931576d52a, added explicit allowlist and 342 signature classification; retained every existing mapping and the fork's appearance renderer. Added logcat visibility for visual initialization and version mismatch. The glass_enabled=false preference is intentional for the Apple Liquid Clear preset (fallback frosted glass off); do not reset it. en9 sidebar root discovery is verified (2 roots, 9 visible history rows); currentMatches=0 remains unresolved, as does automatic read aloud. No navigation logic changes in this compatibility patch. No Actions build triggered.

## en11 — experimental device-test build

Version code 72; target native extras mapping ChatGPT 1.2026.342 build 2634222. Consolidates native ordered-history matching and fresh registered row actions, inline Read Aloud completion gate, four appearance modes, static theme preview and tonal panels. Full compile-only validation passed before version bump. Test APK uses the existing development-signing path. Ordinary source pushes do not trigger packaging. This is not a verified finished release: swipe still uses a live sidebar, offscreen rows may be unavailable, Read Aloud requires an observed successful native transition, independent host light/dark and complete bubble styling are not implemented. Verify native and static modes on device before re-enabling optical effects. Settings manager tone is independent; host tone remains ChatGPT's own.

## en12 — adaptive native swipe candidate

Version code 73. Prioritizes swipe navigation. Includes upstream 2634224 visual aliases and a new on-device DEX-native sidebar resolver for the supported 342 family. Resolves a unique renderer/list/selection/click call graph from the installed APK, rather than guessing new obfuscated row names. Swipe left selects the next (older) chat; swipe right selects the previous (newer) chat, using the exact registered row action from a fresh native sidebar transaction. First launch with swipe enabled performs a one-time background scan. The sidebar can still briefly open; an unavailable/offscreen row or ambiguous mapping is refused. This is a test candidate, not a claim of a working physical-device swipe. Native Read Aloud remains unchanged and is not ported to 2634224. GitHub workflow runs all twelve tests, signs the debug APK and retains one artifact for two days.

## en13 — in-window sidebar correction

Version code 74. Device confirmed adaptive resolver on 2634224. Accepts native close-navigation-menu control as evidence of a live main-window drawer; attached-window count is no longer required. Two-finger gesture is reserved before host drawer drag, with the same horizontal threshold and final-lift dispatch. Only registered native neighbor callbacks may switch chats. Diagnostic counters contain no conversation data. Native switching remains a device-test candidate, not a finished release.

## en14 — automatic sidebar recovery

Version code 75. If a swipe starts with the drawer open or opening, dismiss the existing drawer using its uniquely identified native close action, wait for the original open control and re-open once with a fresh native transaction. Removes the manual close-and-swipe-again message. Native neighbor dispatch still requires fresh verified callbacks and live sidebar. Physical-device success not yet verified.

## en15 — native active-conversation identity

Version code 76. Addresses real en13 counters showing 222 ordered history rows and 13–16 row calls but no selected index or captured callback. Active conversation resolution no longer requires rendered row reference identity. Reconcile copied native models by unique native selection predicate, and optionally identify the live context field from native capped-history bytecode. Do not guess a current conversation when the native ID is absent or outside history. Includes prior drawer recovery fixes and expanded regression fixtures. Native dispatch still requires physical validation; en14 is not a prerequisite.
