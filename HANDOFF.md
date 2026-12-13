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
- Runtime behaviour (swipe nav, auto-read): **never measured on device.** Both the nav
  `currentMatches=0` and the read-aloud `stop=0 read=0` numbers came from runs that did not
  touch a real ChatGPT UI, so neither is a reproducible result yet.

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
