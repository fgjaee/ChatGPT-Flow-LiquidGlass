# ChatGPT 1.2026.342 — Java heap exhaustion investigation

Date: 2026-12-14. Status: documented, not implemented.

## Observed behavior

The user disabled Liquid Glass on the evening of December 13. ChatGPT continued to crash the following morning, in different process IDs. Active Liquid Glass visual hooks are therefore less likely to be responsible; the exact module disable/restart state has not been independently audited. This is not proof that all module interactions are excluded.

Device properties:
- `dalvik.vm.heapgrowthlimit=256m`
- `dalvik.vm.heapsize=512m`
- Installed target package `com.openai.chatgpt` does not report `LARGE_HEAP`.
- Approximately 4.4 GiB system memory available in a diagnostic snapshot.

Crash records (local time):
- Dec 13 18:11:39: `ConversationCoroutineScope`, allocation of 16 bytes failed.
- Dec 13 21:30:51–53: Binder callbacks failed with OOM in the same process; not three independent root causes.
- Dec 14 05:26:28: `ConversationCoordinator/observeForegroundRefreshes`, allocation of 24 bytes failed, 95 KiB remaining. Recursive `kag0.a` and `fx91` deserialization frames.
- Dec 14 06:27:46: main thread, `ViewModel:jz61`, allocation of 80 bytes failed, 1978 KiB remaining. Frames include `x3c0.c/e`, `mt61.o`, `xx61.<init>`.

All reported OOMs use a 268435456-byte growth limit and report less than 1% heap free after GC. The later crash traces share R8 map ID `828e719bbd9b3691e8ff722e530c39e171004a847d5f3607def88b02f9dd24cf`; the older traces use a different map ID. Do not assume obfuscated symbols match across versions.

Two subsequent samples from the same process:

| Metric (KiB) | 06:34:38 | 06:36:09 |
|---|---:|---:|
| Dalvik heap size | 262144 | 262144 |
| Dalvik heap allocated | 50965 | 52873 |
| Java heap PSS | 77272 | 118180 |
| Native heap PSS (summary) | 136840 | 147252 |
| Total PSS | 429857 | 479147 |

Conversation database size was approximately 295.6 MiB. Database size is not equivalent to in-memory allocation. The PSS change alone does not establish a leak. Conversation refresh/deserialization and ViewModel object construction are investigation leads, not proven root causes. The unrelated system QNS crash is excluded.

## Follow-up — 2026-12-15

User reports crashes continued days after Liquid Glass was disabled on December 13. This further weakens the hypothesis that active Liquid Glass hooks cause the recurring crashes. No new stack traces were supplied with this follow-up; do not classify every subsequent crash as OOM without evidence. Long-conversation processing remains a leading hypothesis given the earlier OOM traces. Root and other active modules remain possible confounders, not demonstrated causes. Keep Liquid Glass disabled while investigating if the user prefers; do not require a deliberate crash reproduction or a device reset.

A separate recurring issue was reported: direct photo uploads fail, but selecting the photo through **Files** works. Track as a distinct attachment-picker/upload-path regression, not as an established consequence of root, heap exhaustion, or Liquid Glass. The exact failure stage, source URI/provider, MIME type, permissions, and upload error have not been captured. On a future naturally occurring failure, compare the direct photo route against the working Files route using sanitized diagnostics; investigate picker callbacks, content URI read grants, MIME handling, image decoding and upload preparation before proposing any change. Preserve Files as the working workaround. Do not collect photo contents, account identifiers, or authentication tokens.

### Additional screenshot evidence — December 15, 16:05 local

App Errors Record shows 101 total records across apps, including three recent ChatGPT crash entries: 2 minutes earlier (OutOfMemoryError, 72-byte allocation), 53 minutes earlier (OutOfMemoryError, 9320-byte allocation), and 2 hours earlier (native crash with truncated message referencing java.lang.OutOfMemoryError). User reports Liquid Glass remains disabled. This corroborates continuing heap-related failures; the screenshot does not expose complete stack traces or the current heap ceiling, and the native crash's precise mechanism is unknown. Do not interpret 101 as the number of ChatGPT crashes. Prioritize the independent heap mitigation investigation; no implementation or new build authorized by this evidence alone.

## Proposed independent stability feature

Evaluate an opt-in, target-process-only heap workaround for `com.openai.chatgpt`, independent of all visual hooks/settings. The existing LSPosed module architecture is the relevant integration path, not a change to the module APK's own manifest.

- Investigate calling ART `dalvik.system.VMRuntime.clearGrowthLimit()` early in the target app process using the available LSPosed runtime. Verify method availability, timing and actual runtime max memory on supported Android versions; do not assume success.
- Expected device-specific ceiling is 512 MiB rather than 256 MiB, subject to runtime verification.
- Keep feature independently toggleable, default off until validated, with package/process checks, graceful failure and no global property changes. Do not change the official target APK or its signature.
- Record only aggregate diagnostics (runtime max/used heap, process lifecycle, success/failure); never record conversation contents or account/session identifiers.
- Validate on normal use, with visual features disabled and enabled; compare actual heap limit, crash recurrence and memory use. Do not require the user to intentionally reproduce a crash.
- Increasing the ceiling is a mitigation, not a leak fix. If memory still grows to the new limit, investigate bounded deserialization, conversation refresh/cache lifetime and ViewModel retention with version-matched symbols and evidence before introducing invasive hooks.

## Read-only GPTDebug diagnostic

```sh
#!/system/bin/sh
#title=ChatGPT Memory Monitor
#desc=Reports ChatGPT heap consumption.
#tags=chatgpt,memory,debug
su -c '
/system/bin/dumpsys meminfo com.openai.chatgpt | grep -E "Native Heap|Dalvik Heap|Java Heap|TOTAL PSS"
/system/bin/getprop dalvik.vm.heapgrowthlimit
/system/bin/getprop dalvik.vm.heapsize
/system/bin/dumpsys package com.openai.chatgpt | grep "pkgFlags="
/system/bin/pidof com.openai.chatgpt
'
```

Documentation only. No runtime hooks, builds or APK modifications are part of this note.
