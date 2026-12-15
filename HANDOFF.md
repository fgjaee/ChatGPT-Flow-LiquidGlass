# HANDOFF — Conversation Extras (auto-read + two-finger swipe nav)

Branch: `conversation-extras`. Last commit before this file: `15442975a`.
Target app version under study: ChatGPT `1.2026.342/2634222`, module `1.0.33-lg.3.en9`.
Written because privileged host access could not be restored in this session.

## 1. Current execution environment (verified this session)

The shell tool is **not** an isolated container. It runs on the real Android host, as the
harness app's own UID:

```
$ id
uid=10468(u0_a468) ... context=u:r:untrusted_app_34:s0:c212,c257,c512,c768
$ getprop ro.build.version.sdk
37
$ ls -l /system/bin/setsid /system/bin/cmd /system/bin/pm
lrwxrwxrwx ... /system/bin/setsid -> toybox
-rwxr-xr-x ... /system/bin/cmd
-rwxr-xr-x ... /system/bin/pm
```

So the phone is reachable; what is lost is the **privileged** channel, not the device.
Consequence: `untrusted_app_34` cannot use the package manager or read other apps' data.

## 2. Environment paths that work (recovered, do not re-download)

- Platform jar already on device, from the earlier successful API 36 build:
  `/data/user/0/com.androidharness.app.debug/files/linux/home/android-sdk/platforms/android-36/android.jar`
- Pass it explicitly to the existing build script:
  `python build.py --android-jar /data/user/0/com.androidharness.app.debug/files/linux/home/android-sdk/platforms/android-36/android.jar`
- Writable exec scratch for ad-hoc `javac`/`java` runs: `$HARNESS_SCRATCH`
  (`/data/user/0/com.androidharness.app.debug/files/.harness-scratch`).
  Do **not** use `/tmp` — `mkdir /tmp/...` fails with `Permission denied`.
- Built APK from the last good build: `dist/1.0.33-lg.3.en9/ChatGPT-Flow-1.0.33-lg.3.en9-debug.apk`.
- Partial APK decode for the v342 audit: `apk342/` (`base.apk`, `baseres.txt`, `en/`, `apktool.log`, `reserr.txt`).

## 3. Verified findings (carry forward, do not re-audit)

- Navigation/test layer compiles and passes on the host JVM:
  ```
  mkdir -p $HARNESS_SCRATCH/cnt && javac -d $HARNESS_SCRATCH/cnt \
    src/app/chatgpt/flow/ChatNavigation.java tests/ChatNavigationTest.java && \
    java -cp $HARNESS_SCRATCH/cnt app.chatgpt.flow.ChatNavigationTest
  # output: ChatNavigationTest: all checks passed   (rc=0)
  ```
- Targeting strings exist in the v342 resources (`apk342/baseres.txt`):
  `"Read aloud"`, `"Navigation menu"`, `"Close navigation menu"`.
  `READ_LABELS` in `src/app/chatgpt/flow/ConversationExtras.java` already contains `read aloud`,
  so label drift is *not* an established cause of `currentMatches=0`.
- From the previous session's audit: `ReadAloudPlaybackService` is declared `exported=false`;
  the earlier `stop=0 read=0` result is unexplained by that alone.

### Correction to an earlier session conclusion

The earlier claim "ChatGPT is not installed (`pm path` rc=1)" is **invalid**. As
`untrusted_app_34` the `pm`/`cmd package` calls print nothing and return 1 regardless of whether
the package exists. `/proc` is also restricted (6 PIDs visible), so process scanning cannot
confirm or deny installation either. Package state must be read from a privileged shell.

## 4. Build vs runtime status

- Source/tests: committed and green (see above).
- Runtime behaviour: **measured on the physical device independently of AH, via GPT Debug.** en9 (70) on ChatGPT build 2634222 reported roots=2, History rows=9, currentMatches=0, currentIndex=-1, stop=0, read=0 (Dec 12, 16:47 EST). Physical two-finger swipe recognition and sidebar opening are verified; adjacent selection and automatic playback are not. The absence of stop/read controls in sampled snapshots does not prove the native controls never exist.

## 5. Blocker: no working privileged execution backend

Tried, in this order, all exhausted:

1. **Shizuku (UID 2000, reported Ready)** — every call fails at launch:
   ```
   failed to launch: Cannot run program "/system/bin/setsid"
   (in directory ".../ChatGPT-Flow-LiquidGlass-68e254f2"): error=13, Permission denied
   ```
   The bootstrap exec happens in the app process, and SELinux `untrusted_app_34` denies
   executing `/system/bin/toybox`. Retried once with a different command; identical failure.
   Not retried again on purpose.
2. **Root** — `Root is not allowed for this project or its temporary allowance has ended`.
3. **Wireless ADB** — not paired (`env_status`: "needs action — Not paired").
4. **App UID shell** — works, but cannot query packages or read other apps' data.

Restore requires user action on the phone, any one of:

- Re-pair Wireless ADB in Settings → Environment → Wireless debugging (gives a real ADB shell), or
- Enable the root allowance for this project, or
- Update/repair the Shizuku route so the privileged launcher avoids the app-process `setsid` exec
  (for example launching the command through the Shizuku UserService with a shell-domain exec,
  or the "Privileged shell in app workspace" setting).

Verification command to run once a privileged shell exists:
`pm path com.openai.chatgpt` and `pm path com.androidharness.app.debug` — both must print an
`package:` line, unlike the app-UID attempt.

## 6. Outstanding implementation tasks

1. With privileged access, confirm both packages are installed, then capture the live UI tree of
   ChatGPT 1.2026.342 while a conversation is open (`uiautomator dump` via the privileged shell).
2. Explain nav `currentMatches=0`: compare `ChatNavigation` matchers against the real dumped node
   text/content-descriptions from step 1; fix the rule layer, keep `ChatNavigationTest` green.
3. Trace auto-read in 342: find where the "Read aloud" action is gated (enablement/auth/plan) using
   the `apk342` smali and the dumped tree; adjust `ConversationExtras` action resolution.
4. Rebuild only when a code change exists, install via the privileged shell, and record actual
   `currentMatches`, `stop` and `read` counters from logcat.

## 7. Constraints for the next session

- Commit source and tests only; runtime artifacts (`apk342/`, `dl.html`, `dl2.html`, `.harness/`)
  stay untracked.
- Push with `[skip ci]`; do not trigger GitHub Actions.
- Do not download SDKs or APKs, do not reinstall ChatGPT, do not rebuild without a code change,
  do not repeat the completed audits or the completed `ChatNavigationTest` verification.
- Preserve existing UI and settings; no refactors or reverts of committed work.

## 8. Dec 13 device ANR evidence and current priorities

- User restored AH project root permission. Do not repeat SDK discovery or Shizuku recovery absent new evidence.
- en10 source at 9c2cde269c4cc1aced742fb3a64b17d3ad6bc487 ports the 2634222 mapping; source compilation/test pass reported at 1544297. The 3db3340 refactor did not change current-conversation identification or the generation transition itself.
- AH subsequently edited ten files (including FlowModule, ConversationExtras, build.py and synthetic gesture test tools) and reportedly rebuilt/installed locally. Those edits are not present on the remote conversation-extras branch as of this review. Preserve them separately for inspection, do not merge unreviewed input interception. User reports swipe recognized but still no verified adjacent chat, with ANR popups. Avoid further synthetic gesture experiments.
- GPT Debug log b698c97a50da85e5, Dec 13: two MotionEvent 5000ms input timeouts at 09:22:47 and 09:36:05 EST. Per-touch instrumentation logs every ACTION_MOVE even when swipe=false; remove before any release. This is not established as the ANR cause.
- GPT Debug trace 38fe7bdf2548f46d: 09:36 main thread Runnable, Compose drawing stack through fko0.d/a, i0b0.c, NodeCoordinator.i1/j1, otg0.b and GlassHooks.lambda$new$4 at line 249 (chain.proceed). This implicates an active rendering path but does not prove recursive hooks or establish exact causality. The 09:22 main thread is in nativePollOnce/vsync and is inconclusive. The existing remote GlassHooks.java contains the same draw interception at lines 242–250, predating AH's recent local experiments.
- Existing settings evidence Dec 12: performance_mode=false, high_refresh_rate=false, sensor_tilt=true, liquid_glass_independent=true, glass_enabled=false (intentional fallback setting for Apple Liquid Clear). First isolate with both extras disabled, Performance mode enabled, High refresh rate off and Sensor tilt off; restart ChatGPT, test ordinary scrolling and manual sidebar opening. If ANRs persist, temporarily disable Liquid Glass independently to compare. No source renderer changes until isolation evidence; no claim this resolves ANRs.
- Stability is the next release gate. Keep the proven Activity.dispatchTouchEvent gesture path as baseline; no raw input hooks unless justified by actual physical-device evidence. Prioritize real conversation identity and completion callback rather than synthetic swipes or broad accessibility scans. Preserve the visual renderer; any performance changes must be validated. No GitHub Actions or incremental APK build.

## Dec 13 — Native manual-switch trace and targeted smali audit

- Physical-device capture chat_navigation_trace.txt (12:19:51–12:20, PID 16067): repeated sidebar dialog surface creation and closure with manual selections; MainActivity instance/task/process unchanged across snapshots. No native conversation ID or selection callback logged. Per-MotionEvent logging remains active even with swipe=false in the installed experimental build. Do not treat predictive-back registration or the ART missing-inline-cache warning as navigation callbacks.
- GPT Debug 7c3c168803a64594 confirms existing local decode: /data/user/0/com.androidharness.app.debug/files/github-projects/ChatGPT-Flow-LiquidGlass-68e254f2/apk342/smali. No need to decode again.
- Reviewed full chat_navigation_source.txt (six smali classes). n3r0 implements Android OnBackAnimationCallback and delegates to nzo0; not conversation selection. x1n0.t(rt4,String):eoc1 transforms metadata (not navigation); rt4/eoc1 are metadata models. The inline-cache warning is not a navigation mapping.
- Six candidate sidebar files returned by the exact tag/name search: asu, bsu, squ, pqu, wqu (smali/smali), ayf0 (smali/smali_classes2). Their actual bodies have not yet been exported, so no selection mapping is claimed. Next inspect tag-containing methods and their callback construction, follow the exact native selection event and state/list owner, then verify on a manual A→B→A selection. No synthetic touch work.
- Read Aloud: w0n0.invoke checks k1n0.g(qot,Z), then constructs mxt(c30,vw6,Function1,bpm0,s0z0), casts to Function0 and supplies it to native action construction (k1n0.a with tag read_aloud, or b3n0 via rg3 wrapper). Resource choice 0x7f130d20 versus 0x7f130d1f depends on bpm0.O2:gyr.c:bx7 nonnull. yb70 chooses those same icon strings. mxt implementation and k1n0.g eligibility logic not yet available; do not infer completion from replay state or invoke unverified callbacks. Next export mxt and k1n0.g plus the relevant sidebar methods. Keep native availability checks; no APK builds or AH credits for this static analysis.

## Dec 13 — Selectable Miuix / Material / Native appearance foundation

User approved Miuix and Material 3 inspired modes in addition to the existing Glass and Native options. Source milestone, not a release. Default remains the saved legacy optical style for existing installs. UI adds four selectable modes, manager System/Light/Dark and Material wallpaper-color toggle; settings are backed up and mirrored via native Xposed preferences. Glass-only controls are hidden outside that mode, not erased. Manager navigation uses static pill selection outside Glass. Mode and dynamic-color changes require a ChatGPT process restart. Native skips all appearance hooks; Miuix/Material install a separate static adapter instead of GlassHooks/SceneBackdrop/animation/touch hooks. The static adapter changes mapped scaffold backgrounds and eligible neutral opaque rectangle/round-rectangle backing paints, restores original paint in finally, preserves native text and semantic colors and checks actual target build. Host light/dark follows ChatGPT's own theme to preserve readability; independent tone selector currently affects manager only. Not a complete recreation of generated mockups; shaped paths, all chat bubbles and all sidebar controls are not yet guaranteed recolored. Full runtime verification required, especially Fold layout, Compose aliases, startup remote settings availability, dynamic color, host contrast and ANR stability. Native extras install before appearance selection and are untouched; swipe and auto-read are still unresolved. No speculative navigation callbacks, no APK or CI build. Added pure appearance policy test to test suite; execution/Android compilation not claimed until performed.

Follow-up: non-optical Overview omits the optical sandbox, animation toggle and optical statistics; the legacy appearance heartbeat is not shown as evidence of active Native/Miuix/Material mode. Backup round-trip assertions include all three new preferences. Android compilation and tests remain pending; version bump deferred until release build.

## Dec 13 — Native callbacks export audit (2634222)

Reviewed native_callbacks.txt (42,896 physical lines, asu/bsu/squ/pqu/wqu/ayf0/mxt/k1n0). Static evidence only, not a runtime-confirmed mapping.

- asu.a obtains a view-model using wy61.class (wq80.E), binds processIntent via ok1(a2a, ...) and observes a2a.Z:hh91 through hd51.x/ kg91.getValue, cast to nx61 (lines 2573–2757, 3052–3111, 3531–3595). nx61 is the concrete sidebar state. wy61 is the sidebar VM candidate; verify its superclass and reducers. jx61.a:String is read at entry; its meaning (active conversation vs other ID) remains unverified. No title or guessed index should be treated as conversation identity.
- asu.a constructs sru (branch byte 0), tru(Function0,Function1,Z), llqu(nhv,tlq0,su61,Function0,Z) and calls asu.c(nx61,su61,jx61,Function0,Function1,Function1,List,Function1,slj1,Set,y3o0,baq,int,int) at line 4231. The zero-based argument 4 is the tru wrapper; argument 5 is the processIntent reference; argument 7 is llqu. Follow bodies to determine which dispatches native row selection. asu.c passes p4/p7/p6 into squ, whose invoke calls pbo0.t (lines 20396–20454); wqu also calls that same renderer (21513–21577). asu.c also constructs pqu for alternate UI. bsu.a reads mn6.O:xi40 -> cs60 -> wg7.w -> is.a, a workspace-specific sidebar binding. ayf0.c is tagged ConversationSidebarLayout, not verified selection.
- mxt(c30,vw6,Function1,bpm0,s0z0) sets discriminator a=1. invoke branch :pswitch_2 checks c30.a:xf8 instanceof tf8, then emits rpm0(bpm0,s0z0) via captured Function1. Else it dispatches doy through vw6.c. Preserve this eligibility/routing logic; do not call raw rpm0 or alter c30. k1n0.g(qot,Z) gets qot.j():bpm0, selects npt.h:i2s or bpm0.i:i2s, then delegates to jcn1.r(i2s,bpm0,Z). This is availability, not yet a verified generation completion signal (lines 35402–35495 and 42837–42896). Need exact completion fields and message identity before automatic invocation.
- Next focused local export: jx61, nx61, wy61, tru, llqu, sru, ok1, pbo0 (method t and related selection methods), gos, a8k1, bpm0, s0z0, qot, jcn1 (method r), rpm0. Prefer exporting complete small classes and relevant methods of large classes, plus callers constructing rpm0 or tru where needed. No device builds or speculative runtime hooks. No need to repeat earlier class exports or gesture diagnostics.
- Appearance commits caac98e and da23415 are preserved. No navigation or playback code changed in this audit. Need native state/selection and completion verification, compile/tests and real A→B→A test before release.

## Dec 13 — Native identity adapter milestone (native_state.txt)

Export contains 14 actual classes (llqu absent, despite requested export). pbo0.s calls pbo0.i(w3c0,Set,Function1,Function1,String,boolean,y3o0,boolean,ub,j9,boolean,baq,int,int), passing jx61.a as String arg4. pbo0.i invokes kv31.G(w3c0,String) for the row's selected state. pbo0.u0 uses the same predicate to retain current conversation in capped lists. w3c0.a is row ID, b displayed title (pbo0.i passes both into sl1.I); pbo0.g constructs SidebarConversation_ + row ID. tru.invoke casts to ct61, optionally closes sidebar based on asu.r(ct61), then dispatches ct61 to captured Function1. wy61 extends a2a. jx61.a is now supported as native current identity for ordinary sidebar rows, not guessed from a title. Native ordering across all pages not yet mapped; visible Chats order remains the boundary. pbo0.g sends native click callbacks into foundation.c.e; direct invocation intentionally deferred until callback and ordered-list lifetime verified.

Implemented NativeSidebarHooks (exact build 2634222 runtime gate in extras), observing only within a fresh user swipe transaction, resolving exact pbo0.i descriptor and native kv31.G; no input hooks, no IDs/titles logged. NativeHistory validates one matching native ID, uses exact sidebar semantics tag when exposed or unique title-to-ID join, rejects duplicate/stale/ambiguous mappings, and requires adjacent target to map to a distinct native row. Existing semantic click retained; no direct callback or hidden sidebar claim. Legacy fallback retained if no native rows were observed. Source compile/runtime not yet verified. Added JVM tests for duplicate labels, exact tags and invalidated identity. Corrected direction comments. No change to appearance code or user settings.

Read Aloud: jcn1.r checks nonempty usable bpm0.e, ki21 role constraints, N2 true, A/P2 false, r3o0.d not true, then nonempty text or existing playback/eligible content. bpm0.i() checks g==ki21.c && N2. These are concrete eligibility signals but not proof of a fresh completion event or assistant role semantics. s0z0 enum names Inline/Overflow/ContextMenu confirmed. rpm0 holds bpm0 and s0z0. Need reliable in-session generation transition and current conversation association before invoking mxt automatically; preserve native gating. No speculative playback changes. No APK, CI or AH credits.

## Dec 14 — Native Read Aloud source milestone, compile-only validation

Reopened all three original smali exports and checked exact descriptors. Correction: bpm0.i() returns true when g == ki21.c AND N2 is FALSE (previous entry incorrectly described it as true). N2 is derived from s:rwm0 non-null; it alone is not proof of successful generation. bpm0.l() covers P2 or Q2. k1n0.e is the native message action-row composition, calls qot.j(), constructs w0n0; w0n0 invokes k1n0.g(qot,Z) using its actual i flag. The inline k1n0.a action tagged read_aloud carries resource 0x7f130d1f (Read aloud), as distinct from 0x7f130d20 (Replay). mxt fields a=1, c=c30, d=vw6, b=Function1, e=bpm0, f=s0z0; c30.a must be tf8 for actual rpm0 dispatch rather than alternate routing. NativeSidebarHooks pbo0.i and pbo0.s descriptors independently checked against native_state.txt; pbo0.g sends its arg1 Function0 as foundation.c.e final click callback and arg2 as alternate action. Direct swipe without a sidebar remains unresolved: nx61.A0/B0 are candidate native ordered lists, but their item types, selection event construction and view-model lifetime require evidence; do not retain disposed sidebar callbacks.

Implemented NativeReadHooks and NativeReadGate: version-scoped, foreground-only, observe the same ordinary gpt assistant message through native bpm0.i incomplete -> native eligible Read Aloud. Require stable message a + context e strings, unchanged native action object/message, inline source, actual tf8 context, native readiness recheck and successful terminal enum name. Success enum class rwm0 was NOT exported, so FinishedSuccessfully normalized name is a strict allow condition, not a verified mapping; unrecognized status logs enum name only and never plays. This is intentionally fail-closed. No historical or replay activation; one pending message, ambiguity cancellation, expiration, manual read cancellation, per-process deduplication, reset on pause/toggle/swipe/scope switch. No synthetic tap, TTS substitute, or extra periodic scanning. For build 2634222, legacy accessibility read polling is disabled even if native mapping cannot resolve. Other builds retain existing behavior. Inline only; overflow-only actions, aggregate/tool/image rows, fast responses whose pending state never renders, missing success enum spelling or absent/changed native callbacks will not auto-play. No claim of runtime verification. NativeReadGate and NativeReadGateTest were compiled and run on plain JVM; expected Git blob hashes e247e1034d3710164c5c9d377b9b410906b0c2e7 and ba27585189fb620e319b569a11a4d7668d99acce. Full Android compile remains pending: no Android SDK jar locally. Added build.py --compile-only, which downloads only pinned Xposed AAR dependencies, compiles into a temporary directory, runs all regression tests and exits before APK packaging/signing. No version bump, no CI or AH requests. Appearance refinement and verified device tests remain outstanding.

## Dec 14 — Native ordered history and theme preview refinement

Static source confirmation from native_state.txt: nx61 constructor stores C0 as an ArrayList filtered from B0 by instanceof w3c0, retaining iteration order (lines 4615–4655); A0 is the separate sidebar section data. pbo0.t takes jx61, nx61 and consumes B0/A0, called by squ.invoke(Object,Object) and wqu.invoke(Object,Object). wy61.G handles br61 via br61.f():w3c0, picks row.c or row.a, builds kky through eky.c, then routes through wy61.W(kky,puy,Long). Native state S:jx61 and kv31.G are used for the active row. br61 constructor and retained view-model ownership are absent; do not fabricate events or cache disposed callbacks. Existing rwm0 references in exports do not establish enum names; playback successful-status allowlist remains unverified.

Replaced per-row identity capture with one exact native pbo0.t state-list observation per composition during a swipe transaction. C0 provides native order and all ordinary history row IDs; the existing semantic action is only issued if the actual adjacent native row is uniquely visible below Chats. No skipped offscreen neighbor or title-only guessing for 2634222; no synthetic coordinate fallback on that build. Duplicate row IDs, missing/ambiguous active ID, unsupported/missing snapshots and missing adjacent visible row fail closed. Legacy behavior preserved on older builds. Direct switching with sidebar closed and selecting an offscreen target remain pending. NativeHistoryTest expanded for actual ordering, absent current visible row, invisible neighbor, duplicate target/ID, invalid directions and boundaries. Tests not executed in this commit; Android compile and runtime pending.

Appearance: added selectable per-mode palette swatches, static chat/composer sample for non-optical modes using actual light/dark and Monet palette, and style-aware primary action button. Existing Liquid Glass sandbox preserved; preview is illustrative and not a claim of full host styling. Host light/dark remains controlled by ChatGPT; no unsafe contrast inversion of foreground content. No APK/version bump/CI/AH requests.

## Dec 14 — Source hardening and release-validation boundary

Reviewed actual native_state.txt (125,038 lines), native_callbacks.txt and chat_navigation_source.txt again. pbo0.g passes its arg1 to foundation.c.e arg10 with default mask 0x19c at native_state.txt 37843–37862; nonclickable rows skip this branch. The pbo0.g callback is now captured only when that exact native clickable registration occurs during the swipe transaction. NativeHistory registers the action only against a unique, current ordered history snapshot and discards duplicate registrations. ConversationExtras tries that exact adjacent row action while the attached history surface is active, with no title lookup required; it never dispatches a second action after a native callback attempt. The existing uniquely mapped semantic row click is retained when no fresh callback is registered. No reuse after the transaction, no fabricated br61 event, no assumption that a disposed sidebar callback is safe. Fully closed-sidebar navigation and uncomposed offscreen rows remain unsupported until native event construction and owner lifetime are confirmed. Native hooks are now installed lazily only on actual build 2634222, when the corresponding feature is enabled; ordinary Native appearance no longer deoptimizes those classes if extras are disabled.

NativeReadGate now requires explicit observed pending-to-terminal transition, rejects reopened message IDs, expires terminal candidates after 8 seconds, and lets a new pending response replace a completed-but-unplayed candidate. Callback checks use the actual w0n0 captured bpm0 and recheck current row status, identity, and native eligibility. Window focus loss cancels pending playback. NativeCompletionStatus resolves one unique semantic success constant via Enum.name, runtime SerialName or native Kotlin serializer descriptor names, never a guessed status ordinal. This reduces reliance on an unobfuscated enum name, but actual rwm0 runtime resolution has not been observed. Inline-only path remains; short or aggregate responses whose pending state never renders are intentionally not guessed. New JVM assertions cover expiry, duplicate registration, terminal-transition enforcement, manual playback, focus reset, ambiguity and semantic enum resolution.

Static theme adapter now also recolors verified convex opaque panel paths with the existing GlassPolicy geometry checks, includes HistoryListItem, excludes non-SRC_OVER paint blends and restores original paint. No claim of full chat bubble styling or independent host tone; original ChatGPT foreground colors and its light/dark preference remain preserved. Manager loads preference migration before choosing style. No full Android build or phone verification in this commit. Tests must be executed and recorded separately; no Actions runs or AH/DeepSeek requests initiated. 

### Validation performed on 1ae4170 (not an APK release)

- Compiled the exact committed NativeHistory.java, NativeReadGate.java, NativeCompletionStatus.java, NativeHistoryTest.java and NativeReadGateTest.java with local javac --release 8. Independently recomputed Git blob SHA-1 of each local source and matched the connector's fetched blob hashes: ece0e305ae49981e3895f202f0a23430eecc1918, d61f4be2af09c0201e1d778c3b6da5e9fd9c80f9, f4f7deae82f501875af4a011d32fc49df39a7e59, 5f2f3074b44377e9924a3a21523e3d4f0a7288e7, 031d2d261d13f8b9689c2c276d47206cf29fd1f1. Both tests actually executed and passed. These are JVM logic tests, not Android integration tests. Other regression classes not rerun in this session.
- Programmatic comparison against the three original smali exports matched 29 native method/field declarations (pbo0, squ, wqu, k1n0, w0n0, qot, bpm0, mxt, nx61, jx61, s0z0) and exact foundation.c.e invocation descriptor. Runtime class resolution is not proven. Missing class bodies: br61, rwm0, w3c0, a2a, uw3, tf8, c30. The genuine br61 event is dispatched through native processIntent: asu.a constructs ok1 with byte 0x0f, whose invoke branch casts to rya1 and calls a2a.H(iqf0). This identifies the entry point, but does not prove br61 constructor parameters, live closed-sidebar owner lifetime, or reliable foreground conversation identity. No fabricated event added.
- Full Android compile blocked in local environment: no Android SDK android.jar located, and direct git clone failed DNS resolution. Existing build.py --compile-only is the appropriate single next validation command in the user's already-configured AndroidHarness Linux environment, without packaging. No device session/control tool available here. No APK built, no version bump, no Actions run, no DeepSeek request.
- Release gates: actual compilation of all Android classes and all remaining regression suites; device verification of row action dispatch and A→B→A, status resolver and fresh response playback (including very short/overflow-only cases), appearance contrast/Fold layout and ANR comparison. Direct closed-sidebar switching, independent host tone override and complete chat-bubble styling remain unimplemented; do not mark en11 complete or represent the current snapshot as a finished release. Preserve source and prior test evidence rather than repeat broad smali exports.

## Dec 15 — Return to GitHub validation

User requested moving back to GitHub rather than AndroidHarness. Branch still at 874a313 before this change; no AH fixes were pushed. Added .github/workflows/validate-extras.yml: compile-only, 8-minute job timeout, pinned existing checkout/setup-java actions, Android API 36, full Java compilation and all build.py regression suites; no APK, signing, artifact upload or release. Push trigger restricted to changes to this workflow file on conversation-extras (ordinary source commits do not trigger it); manual dispatch defined for future use when available. This commit deliberately omits [skip ci] for one validation run. Existing release workflow untouched. Actual run result must be checked; no passing compilation claimed yet. Remaining runtime and feature gates above are unchanged.

### Dec 15 — Full Android compile-only validation PASSED

GitHub Actions run 49646657344 (https://github.com/fgjaee/ChatGPT-Flow-LiquidGlass/actions/runs/49646657344) completed successfully for commit 60c742c1e203afb808a143d7e8141622e9a62dfa on conversation-extras. Verified job step conclusions: Android API 36 setup success, Compile Android Java and run regression tests success, Confirm no packages were created success. All ten regression entry points registered in build.py therefore exited successfully. This supersedes earlier full-compile blocker for this exact source snapshot; no AndroidHarness or DeepSeek requests, no APK built/uploaded, one compile-only Actions run. This validates compilation and JVM policy logic, not device hook resolution or behavior. Outstanding: real device verification, successful rwm0 mapping at runtime, direct closed-sidebar switching, independent host tone and complete bubble styling. No version bump. Next source changes require their own compilation verification before en11 release.

## Dec 15 — en11 consolidated device test candidate

User approved proceeding after compile-only pass. Bumped versionCode 71→72 and versionName 1.0.33-lg.3.en10→1.0.33-lg.3.en11 in apktool metadata and settings label. No new native hooks since successfully compiled source. Included HANDOFF.md and ENGLISH.md in bundled source archive. Dedicated device-test-extras workflow triggers only on its own file change on conversation-extras; manual dispatch available when supported. Builds with existing --debug development signing path, reruns all ten regression suites, verifies APK signature and checksum, uploads only APK and checksum for two days. One consolidated Actions build authorized by user's next-step approval; no main/release branch changes, no AH or DeepSeek requests. Signature compatibility with installed en10 not independently checked; export existing settings before replacement if necessary. Do not report APK ready until job and artifact exist. Device test order: (1) verify installed ChatGPT version and en11 module code; disable other duplicate modules; (2) Native style with both extras off, restart and ordinary scrolling; (3) swipe on, two-finger A→B→A with empty composer; (4) read on, generate a fresh response and ensure one native playback, no historic replay; (5) Miuix and Material styles with restart, test light/dark in host, unfolded and folded; (6) Glass comparison only if desired, battery saver/tilt off initially. Record logs and observations, not conversation contents. Direct closed-sidebar switching, host tone override, complete bubble styling, fast/overflow playback and ANR verification remain unresolved. Candidate, not completed release.

## Dec 15 — en11 device failure and 2634224 visual compatibility port

User reports en11 displays Visuals unsupported and two-finger swipe returns No verified adjacent chat. This supersedes any inference that compilation proved functionality. Current ChatGPT session reports build 2634224, whereas en11 stopped at 2634222; confirm installed version with package manager if needed. Upstream parent NorthWolf8192/ChatGPT-Flow commit 5355f8bc9d07435b5ccd9719953bd81e909bef59 (2026-12-14, Adapt ChatGPT build 2634224) provides exact new visual aliases. Ported its BUILD_2634224 table without replacing existing fork-specific code, added supported build and 342 signature branch, selected before older maps, updated manager version display. This supports attempting the fork visual adapter; upstream parent does not prove Liquid Glass-specific renderer runtime coverage. Important changed aliases include pib0→ptg0, b600→wp40, ec60→j0b0, y d01 (yd01)→xx61 rather than nx61, tpb0→b0h0 rather than a0h0, j3c1→nlj1 rather than slj1. The native extras adapters still intentionally require 2634222; these changes establish native sidebar state drift, NOT proof of new callback/row/Read Aloud descriptors. Added host build and native mapping diagnostic plus explicit 2634224 navigation failure message. Do not just relax exact build checks. Need focused export of installed 2634224 native state/render/callback declarations, or existing matching upstream native source, before porting extras. No APK build or workflow triggered for this source-only correction; keep one consolidated corrective build after mapping. Preserve existing prior exports as 2634222 evidence only.

## Dec 15 — Prioritize swipe navigation: adaptive DEX-native sidebar resolver

User requests getting swipe working first. Reviewed original 2634222 native_state.txt and native_callbacks.txt directly: pbo0.t(jx61,nx61,a0h0,Function1,ub,Function0,float,y3o0,gur0,gur0,ax61,Function0,Function1,List,baq,int,int,int) is called by squ/wqu; asu.c(nx61,su61,jx61,Function0,Function1,Function1,List,Function1,slj1,Set,y3o0,baq,int,int) receives native state before rendering. pbo0.i row renderer invokes kv31.G(w3c0,String):boolean and pbo0.g; g registers arg1 as foundation.c.e arg10 with mask 0x19c. nx61 constructor filters B0 via instanceof w3c0, ArrayList.add, then stores C0. These are fingerprints, not proven aliases on 2634224. Prior device report establishes unsupported visuals and failed swipe, not an independently measured installed version; 2634224 is the likely update given upstream mapping.

New NativeSwipeDex scans installed sourceDir/splitSourceDirs DEX metadata off the main thread, keyed by exact upstream ComposeSymbols anchors. Finds unique history signature, row renderer, native selection predicate, draw callback registration and row dispatcher through actual static call references; identifies ordered-list field in state constructor by instance-of/add/store pattern. No fixed pbo0, nx61, w3c0, kv31 or obfuscated member names for the 342-family native swipe adapter. NativeSidebarHooks resolves actual methods/field and installs on main only after all structural checks pass. NativeSwipeSession keeps row object identity and fresh registered click callback in one swipe transaction; actual current ID comes from native row renderer arg4, predicate applied to native ordered list. Skips title and accessibility matching on modern builds. Calls only uniquely registered callback in live sidebar; attached windows allow direct native action before a tree scan. No coordinate row taps, no persisted conversation IDs or titles, no cached callbacks across transactions. Legacy older-build semantic path preserved. New gesture cancels prior pending transaction; unknown, ambiguous, changed or offscreen neighbor fails with specific non-content reason. The sidebar still opens briefly; fully closed-sidebar navigation not claimed. Auto Read Aloud unchanged. Added JVM session/fingerprint tests and registered suite. This is a source implementation requiring Android compile and actual device validation on 2634224; DEX fingerprint matches on installed build have not been observed. No APK build or CI trigger on this commit.

### Adaptive resolver validation follow-up

Added a synthetic DEX table/code fixture to exercise the full ZIP discovery path, actual method references, static renderer/predicate/action call graph and constructor list-field detection. Tests reject conflicting list-field mappings, invalid click fingerprint and malformed DEX. This fixture is not an actual device APK. Also tolerate initial empty history while loading, tighten the filtered-list store window and reset registration when the row-draw callback changes. Code-only mapping diagnostics log resolved member names (no chat data). Added both swipe suites to build.py; total 12 regression entry points. Test execution and physical runtime result remain pending until verified. 

## Dec 15 — en12 consolidated swipe-first device test candidate

Bump 72→73 / 1.0.33-lg.3.en11→1.0.33-lg.3.en12, update existing dedicated device-test workflow to package only en12. New implementation and parser fixture commits 32190e7 and 5022350. Previous visual port d458dc9 included. Exactly one workflow-triggering commit; no routine source push build or release branch change. Full Android compilation, all twelve test entry points and signature verification must pass before the APK is uploaded. No actual test result assumed until run is checked. Runtime target: enable two-finger swipe, restart ChatGPT, allow one-time native DEX mapping scan, swipe horizontally with empty composer in ordinary chat history. Mapping success logs “Native swipe fingerprints resolved for <build>”; failure logs discovery/binding or specific transaction reason under ConversationExtras/ChatGPT Flow. Do not ask for another broad smali dump unless targeted evidence is insufficient. Native sidebar must still be live and adjacent action composed. Direct closed-sidebar/offscreen switching remains unresolved. No claim that visual port or swipe works on device until verified.

## Dec 15 — en12 device report and menu transaction correction

GitHub Actions run 49664873050 completed successfully: Java compilation, all twelve regression entry points, APK signing, checksum and artifact upload passed. User reports swipes open the sidebar but do not switch conversation, sometimes displaying “Chat navigation unavailable on this screen.” That exact notice is emitted in navigate() when the menu lookup or reported click fails; it does not establish whether the native resolver matched or whether history/row callbacks were captured. Identified a definite source bug: a false semantic click result immediately cleared native capture even if the provider asynchronously opened the sidebar. Now arm navigation before calling the menu action, retain capture through delayed recheck, and only retry a fresh uniquely labeled main-window icon once when no attached window, sidebar heading or native history observation is present. Older builds retain existing bounded labeled-icon fallback. Explicit already-open sidebar message and transaction exception logging. No invented row identity, no speculative native descriptor changes. Added observation assertions to existing JVM suite; this correction is not yet compiled or packaged. User device log needed to distinguish mapping readiness, menu lookup/action result, missing ordered history, selection predicate, and adjacent callback capture. Request only existing filtered logcat and installed versions; do not repeat smali exports or force-stop. No new workflow initiated; preserve Actions credits until evidence for the row-selection failure.

## Dec 15 — en13: device-confirmed mapping, in-window sidebar fix

GPTDebug GPTD-8da293e7efc43e2f confirms installed ChatGPT 2634224 and en12/73. Actual runtime resolver succeeded twice: history Ltw61;#m, row g, selected Lkz61;#i, order C0. Native preference sync and visual adapter mapping=2634224 initialized. Legacy composer fade/shadow remains unmapped; not a full visual verification. Swipe logs at 17:50:20 and 17:50:36 show native menu semantic click accepted at depth 1, followed by sidebar roots=1, all main-window nodes, with enabled clickable “close navigation menu” (743,0–2076,2152). en12 dispatch gated on roots>1 or an attached-window Chats heading, so the observed single-root drawer could never pass either condition. Other attempts began while drawer was already open/animating, with no open navigation control. New touch events could cancel pending transactions before final diagnostics. These are directly supported by the supplied logs; actual active row, callback readiness and current conversation identity are not yet proven.

Changed modern sidebar visibility gate to unique enabled clickable close-navigation-menu/close-sidebar/close-drawer control or legacy attached heading, independent of root count. All modern dispatches require live sidebar evidence and fresh native action; removed generic multiple-root bypass. Reserve opted-in two-finger gesture at second pointer down by cancelling original host gesture, then qualify existing 105dp horizontal threshold and invoke on final lift, avoiding competing drawer drag. This intentionally reserves two-finger input (including nonqualifying pinch/vertical gestures) when swipe is enabled and IME hidden; one-finger behavior preserved. No change to the successful DEX fingerprint or native action mask. Added one bounded per-transaction summary (order/row/draw/click/registered counts, selected index, actions and invalid flag), cancellation and final reason; no chat contents or IDs. Added regression assertions for same-window and attached sidebar visibility. Existing asynchronous menu correction bf47275 included. Version 74/en13, one consolidated debug build with existing twelve suites, artifact retention two days. No claim of physical switching until tested; use existing ordinary chat with empty composer (not home/new chat), close drawer first, perform one two-finger swipe then allow the transaction to complete before further touches. If failure, existing logs now isolate native capture vs visibility. No repeated smali exports or AH credits.

## Dec 15 — en14 automatic drawer recovery

User reports exact en13 message “Close the sidebar and swipe again from the chat.” This identifies navigate() already-visible-sidebar branch; no additional native row or callback evidence was supplied. Remove modern hard rejection. Arm one transaction, click uniquely identified native drawer-dismiss control, wait for both disappearance of sidebar and presence of uniquely identified open control, recheck draft/generation and reopen with fresh native capture. One bounded recovery cycle, no unbounded toggling, no stale row callback, no new obfuscated mappings. Existing ordinary closed-drawer path uses the shared openSidebar function. Older-build selection behavior unchanged. Added pure drawer recovery decision tests (wait during closing/ambiguous transition, reopen only when closed and labeled open control returns, stop on timeout). Version 75/en14; one dedicated device-test workflow invocation. Actual row-switch dispatch remains unverified; no claim that native list or callback capture is successful from this toast alone. If recovery proceeds but dispatch fails, use en13/en14 bounded transaction summary lines rather than repeating verbose UI dumps. No AH or DeepSeek requests.

### Follow-up: drawer opening is not a switching milestone

User clarifies that swiping even with drawer closed opens/reopens it without selecting a conversation. Do not treat en14 recovery as a solution to native selection or assume which installed candidate generated this report. en14 Actions run 49669586696 succeeded; that proves packaging/compilation, not navigation. The prior device logs already establish native resolver success for build 2634224 and semantic menu opening. Remaining question is whether a fresh native transaction observes C0/order, active row, draw and click registration, or whether new touch cancels it. Existing en13/en14 logs include exactly these counters; request only those existing filtered lines and module version, not another full export or diagnostic APK. If counters show absent callbacks, investigate actual native history/callback lifecycle and direct native event route rather than more close/open timing changes. No new functional commit, APK or workflow triggered by this report.

## Dec 15 — native active identity correction after real en13 counters

GPTDebug GPTD-85ffa48babc0b890 confirms en13/74 (not en14), 2634224 resolver succeeds. Repeated native transactions report sidebarVisible=true, orderCalls=4, rows=222, rowCalls=13–16, selectedIndex=-1, drawCalls=0, clickCalls=0, registeredCalls=0, availableActions=0, invalid=false. New touch cancels transactions. This conclusively moves the failure before row drawing/registration: NativeSwipeSession.current previously returned before testing selection when the rendered object was not reference-identical to a C0 item OR current arg4 was empty. Logs do not distinguish those two causes. No evidence yet that callback mask is wrong.

Decoupled active selection from rendered row membership. Observe native current ID against entire ordered list even when the rendered row is not in C0. Reconcile copied row models with the host's own selection predicate: only String fields for which the native predicate identifies the rendered model itself can be candidates; match unique authoritative C0 row, reject conflicting/ambiguous keys; no title/equals/field-name guess. Frame tracks rendered and canonical object separately. Added optional active-context field discovery from actual native capped-history helper (List,int,context)->ArrayList using the same selection predicate and direct iget-object/null-test/check-cast pattern. Old source verified pbo0.u0 at lines 98–105, jx61.a; new field only used if current-build DEX pattern is unique. Read live outer/history context directly; no cached or guessed previous ID. Row arg4 remains supported, disagreement fails closed, empty IDs can reuse only current transaction's verified selection. More specific counters: currentCalls/missingCurrent/foreignRows/reconciledRows and selected index; distinguish absent current vs outside native list. Added regression tests for copied row identities, foreign rendered model not blocking current selection, missing current, later valid current, conflicting keys, current outside history. Source-only commit; compile and actual device dispatch remain to verify. User did not test en14 based on supplied installed version. Retain existing drawer fixes, do not cycle builds for those again. No AH credits.

### en15 consolidated identity test

Added synthetic DEX fixture covering optional live context field discovery through capped-history helper and made optional decode failure nonfatal. Version 76/en15; one build of all accumulated fixes. en14 was not installed in GPTDebug report; skip it and test en15 once available. Device result remains unverified. Test one horizontal two-finger swipe from an existing ordinary chat, empty composer, no further touch until either switch or toast. If it fails, capture only native swipe transaction/final reason lines; new counters distinguish missing native ID, foreign/copied rows and callback stage. If live current ID is genuinely absent, next step is targeted evidence of actual current route, not guessing a history entry or further drawer changes. All 12 JVM suites are required by workflow. No AH/DeepSeek. No release branch changes.
