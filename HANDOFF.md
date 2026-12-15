# Project handoff — ChatGPT Flow Liquid Glass

Last updated: 2026-12-15
Repository: `fgjaee/ChatGPT-Flow-LiquidGlass`
Working/default branch: `liquid-glass`
Latest documented baseline: `a722dc7` (stability follow-up); previous code/build baseline `49d900ca`.

## Handoff convention

This root-level `HANDOFF.md` is the canonical starting point for any developer or AI provider continuing this project. Read it before making changes. Maintain it after meaningful milestones, investigations, changes of direction, and before handing work to another provider. Keep existing detailed notes and changelogs; link to them here rather than renaming or duplicating them. Distinguish implemented, verified, proposed, and blocked work. Record branch/commit, test/build state, outstanding issues, and exact next actions. Do not claim a build or test passed without evidence.

## Project and current state

- Android LSPosed/libxposed API 102 visual enhancement module scoped to `com.openai.chatgpt`; it is not a repackaged official ChatGPT APK.
- Existing features include dynamic background, AGSL liquid glass, floating tab bar, appearance configuration, and rendering performance/lifecycle protections. See [README](README.md) and [CHANGELOG](CHANGELOG.md).
- Existing README/changelog describe compatibility through ChatGPT 1.2026.335 (2633521). The user's current target is 1.2026.342 (2634224 per device context); do not treat compatibility as established without checking version-specific symbols and tests.
- The user disabled Liquid Glass on December 13 and reports crashes continued days later (December 15 follow-up). Visual work is deprioritized; stability and photo attachments are current investigation areas.
- Previous build infrastructure change pins Ubuntu 24.04 for Android SDK discovery; no new build or device test was performed for this documentation handoff.

## Current investigation: ChatGPT memory stability

Full evidence and proposed implementation: [ChatGPT 1.2026.342 heap investigation](docs/compat/chatgpt-1.2026.342-memory.md).

Confirmed:
- Repeated OOMs at a 256 MiB Java heap limit, including Dec 14 05:26 and 06:27 after the reported module disable.
- Device supports a 512 MiB large heap; official app package flags do not include LARGE_HEAP.
- Crash frames implicate conversation refresh/deserialization and ViewModel processing as investigation leads. Exact retained objects/root cause are not established.
- Module disable/restart state has not been independently audited; the evidence does not specifically implicate active Liquid Glass visual hooks.

December 15 follow-up: crashes continue despite Liquid Glass being disabled for days. Long-conversation processing is a leading hypothesis; root/other modules remain unverified confounders. No new crash traces supplied. Do not assume all new crashes share the same cause.

Proposed, not implemented:
- An independently controlled, opt-in stability feature, scoped only to the ChatGPT process, investigating ART VMRuntime.clearGrowthLimit() early in process lifecycle.
- Verify actual runtime max memory and graceful failure; do not change global heap properties or the official APK.
- Treat the larger heap as a mitigation, not a root-cause fix. Investigate bounded conversation parsing and state retention before invasive changes.
- Use existing logs and normal usage; do not ask the user to intentionally reproduce a crash.

## Separate issue: direct photo uploads

- User reports direct photo uploads fail again; selecting the image through Files works.
- Root cause unknown. Do not conflate with Java heap crashes or attribute to Liquid Glass/root without evidence.
- Investigate photo-picker versus Files callbacks, URI grants/provider, MIME type, image decode and upload preparation on a naturally occurring failure; collect sanitized error metadata only. Files remains the working workaround.
- See the [December 15 follow-up in the investigation notes](docs/compat/chatgpt-1.2026.342-memory.md#follow-up--2026-12-15).

## Development entry points

- `src/app/chatgpt/flow/ComposeSymbols.java` — version-specific symbol mappings.
- `src/app/chatgpt/flow/GlassHooks.java`, `GlassPolicy.java` — visual hooks and policy.
- `src/app/chatgpt/flow/ConfigBackup.java`, `PreferenceMigration.java` — configuration.
- `docs/compat/` — detailed version-specific notes.
- `tests/` — existing Java test suites.
- `build.py` — local build; see README for SDK/JDK requirements.
- `.github/workflows/build-enhanced.yml` and `build.yml` — existing CI workflows.

## Next actions

1. When development resumes, inspect actual branch HEAD and version mappings against the exact target APK before editing.
2. Review the linked memory investigation and determine the supported target-process lifecycle hook and independent preference wiring.
3. Implement and validate the mitigation separately from visual work only when authorized; record actual device evidence and rollback behavior.
4. Investigate the direct-photo attachment route independently of memory stability when development resumes.
5. Update this handoff with results, commit references and outstanding tasks. Avoid unnecessary builds for documentation-only changes (use `[skip ci]`).

## Detailed references

- [Compatibility and investigation notes](docs/compat/)
- [Changelog](CHANGELOG.md)
- [Project README](README.md)

This handoff adds documentation only. No implementation, build, or device verification is claimed.
