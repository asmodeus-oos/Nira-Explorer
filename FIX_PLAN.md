# Nira Explorer — Multi-Phase Remediation Plan

> **Status:** Phases 1–4 implemented and building — see progress log at the bottom.
> **Next:** Phase 5 (Medium performance/jank) when approved.

> **Companion to:** `DEEP_AUDIT_REPORT.md`
> **Rule:** every change must preserve existing features. Where behavior must change to
> prevent data loss (e.g. large-file editor becomes read-only), it is called out explicitly.
> **Build command (from repo root):**
> ```bash
> GRADLE_USER_HOME=/Users/vlad/Desktop/Nira/tooling/gradle-home ./gradlew :app:compileDebugKotlin
> GRADLE_USER_HOME=/Users/vlad/Desktop/Nira/tooling/gradle-home ./gradlew :app:assembleDebug
> ```
> **Status key:** `[ ]` todo · `[~]` in progress · `[x]` done · `[!]` blocked

---

## Execution order (severity-first)

| Phase | Theme | Severity band | Items |
|---|---|---|---|
| **1** | Critical data-loss + broken release path | Critical / High | B1, B2, S7, S12 |
| **2** | High security & credential safety | High | S1, S2, S3, S4, S11 |
| **3** | High stability: OOM, cache corruption, archive integrity | High | B4, B20, B5, B6 |
| **4** | Medium correctness / concurrency / data integrity | Medium | B9, B10, B11, B7, B3, B12, B13 |
| **5** | Medium performance, jank & memory | Medium | B14, B15, B17, B18, B21, B16, B19 |
| **6** | Medium security hardening & policy | Medium | S5, S6, S8, S9, S10, B25 |
| **7** | Low polish, UX & edge cases | Low / Info | S13, S14, B8, B22, B23, B24, B26, B27, B28, B29 |
| **8** | Build hardening, tests, final regression | Info | R8/minify, tests, docs |

---

## Phase 0 — Baseline & safety net (do before each phase)

- [ ] `GRADLE_USER_HOME=… ./gradlew :app:assembleDebug` succeeds before edits.
- [ ] Record current APK size and `git`-less backup: `cp -R app/src app/src.bak.<phase>` (repo is not under git).
- [ ] Run the 12-step device checklist from `DEEP_AUDIT_REPORT.md §8` for the areas touched.
- [ ] After edits: `./gradlew :app:compileDebugKotlin` must be warning-clean for touched files.

> Note: the workspace is **not** a git repo. Before each phase, copy the touched source
> directories to a timestamped backup so a change can be reverted without git.

---

# Phase 1 — Critical data-loss & broken release path

**Goal:** nothing in this phase may lose user data, and APK install must work on Android 14+.
**Exit criteria:** all four items fixed, project compiles, each has a concrete verification
step, no feature removed.

## Task 1.1 — B1: stop the text editor from truncating files > 2 MB

- **Severity:** Critical (silent, irreversible data loss)
- **Files:** `app/src/main/java/com/nira/explorer/ui/ExplorerScreen.kt`
  - load: `3456–3467`
  - save: `3529–3533`
- **Root cause:** files >2 MB load only the first 512 KB, but Save writes the buffer back with
  `File(file.path).writeText(text)`, truncating the original to 512 KB.
- **Change (preserves the reading feature):**
  1. Add `var truncated by remember { mutableStateOf(false) }`.
  2. In the loader, set `truncated = true` when `f.length() > 2 MiB`; keep the 512 KB preview.
  3. Show a small warning row: “Large file — read-only preview (first 512 KB).”
  4. Disable Save when `truncated`; do not run the write lambda.
  5. Optionally keep “Replace all” disabled too (it only edits the preview).
- **Why non-breaking:** viewing still works exactly as before; only the destructive partial
  save is blocked. A future streaming editor can re-enable saving.
- **Acceptance test:**
  - 3 MB text file → open → note shown → Save disabled → file size unchanged.
  - 100 KB text file → edit → Save works and content is written.
- **Rollback:** revert the two blocks.
- **Risk:** low.

## Task 1.2 — B2: make Recycle Bin recycle/restore copy-safe

- **Severity:** High (can delete the only copy)
- **Files:** `app/src/main/java/com/nira/explorer/data/RecycleBin.kt`
  - `recycle`: `61–101` (copy/delete at `71–86`)
  - `restore`: `103–132` (copy/delete at `116–128`)
  - helper: `copyRecursive` `191–201`
- **Root cause:** `runCatching { copyRecursive(...) }` swallows failures; `blob.exists()` /
  `target.exists()` is then treated as success and the source/blob is deleted even when the
  copy was partial.
- **Change:**
  1. Make `copyRecursive(source, target, depth = 0): Boolean` return `false` on any failure,
     `false` when `listFiles()` is null for a directory, and guard `depth > 64` to avoid
     symlink cycles. Do not swallow inside; return `false`.
  2. `recycle`: only delete `file` when copy returned `true`; if copy failed, delete the
     partial `blob`/`dir` and leave the source untouched.
  3. `restore`: only delete the blob/bin dir when copy returned `true`; if copy failed, delete
     the partial `target` and keep the blob for retry.
  4. Verify final size for files (`expected == actual`); for directories rely on the boolean
     result plus depth guard.
- **Why non-breaking:** successful recycle/restore behavior is identical; failures now keep
  data instead of losing it.
- **Acceptance test:**
  - Recycle a folder across volumes with destination nearly full → source still exists,
    no bin entry, error surfaced.
  - Restore into a full destination → blob still in bin, partial target removed.
  - Normal recycle/restore of a folder tree → works, entry/restore counts unchanged.
- **Rollback:** revert `RecycleBin.kt`.
- **Risk:** medium (touches core delete flow) — test both single files and folders.

## Task 1.3 — S7: fix APK-install result receiver on Android 14+

- **Severity:** High (feature broken on modern devices + mutable-PendingIntent hygiene)
- **Files:** `app/src/main/java/com/nira/explorer/ui/ApkInstaller.kt`
  - `76` `context.registerReceiver(receiver, filter)`
  - `81–83` `PendingIntent.getBroadcast(... FLAG_MUTABLE)`
- **Change:**
  1. Register with `ContextCompat.registerReceiver(context, receiver, filter,
     ContextCompat.RECEIVER_NOT_EXPORTED)` (add import).
  2. Build the intent explicitly: `Intent(action).setPackage(context.packageName)`.
  3. Keep `FLAG_UPDATE_CURRENT or FLAG_MUTABLE` (PackageInstaller must fill extras).
  4. Keep the 120 s fallback for OEMs that never deliver a result.
- **Why non-breaking:** same receiver/action; only the registration flags and package scoping
  change, which is what Android 14+ requires.
- **Acceptance test:**
  - Android 14/15 device: install a normal APK → success callback; no
    `SecurityException` in logcat.
  - Cancel the install → failure/cancel path, no crash.
  - Split APK (`.apks`/`.xapk`) still installs.
- **Rollback:** revert registration line and intent construction.
- **Risk:** low–medium; verify OEM behavior.

## Task 1.4 — S12: replace delete-then-rename with atomic replace

- **Severity:** High (original lost if rename fails)
- **Files:**
  - `app/src/main/java/com/nira/explorer/data/FileRepository.kt` `updateZipEntry` `1112–1131`
  - `app/src/main/java/com/nira/explorer/ui/ApkEditor.kt` `rewriteApkManifest` `226–252`
- **Root cause:** `archive.delete()` / `src.delete()` runs before `renameTo`; a failed rename
  leaves no original.
- **Change:**
  1. Add a private helper (in each file or a small shared util):
     ```kotlin
     private fun replaceFile(temp: File, target: File) {
         try {
             java.nio.file.Files.move(
                 temp.toPath(), target.toPath(),
                 java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                 java.nio.file.StandardCopyOption.ATOMIC_MOVE
             )
         } catch (e: Exception) {
             // Fallback that still never destroys the original.
             val backup = File(target.parentFile, target.name + ".nira.bak")
             if (!target.renameTo(backup)) throw IOException("Could not replace ${target.name}", e)
             if (!temp.renameTo(target)) {
                 backup.renameTo(target)
                 throw IOException("Could not finalize ${target.name}", e)
             }
             backup.delete()
         }
     }
     ```
  2. In `updateZipEntry`, keep `temp` in the **same directory** as `archive`
     (`File(archive.parentFile, archive.name + ".nira.tmp")`) and call `replaceFile`.
  3. In `rewriteApkManifest`, write `tmp` in `src.parentFile`
     (`File(src.parentFile, ".${src.name}.${System.currentTimeMillis()}.nira.tmp")`) and call
     `replaceFile`; delete temp on failure.
  4. Do not change zip entry compression/timestamps in this task (that is B5, Phase 3).
- **Why non-breaking:** successful replace is identical; failure now restores the original.
- **Acceptance test:**
  - Edit a text entry inside a zip → archive still opens, entry updated.
  - Edit an APK manifest → APK still valid, can be re-signed/installed.
  - Simulate rename failure (read-only parent) → original intact.
- **Rollback:** revert both functions.
- **Risk:** medium (archive/APK writers); test with copies of real files first.

### Phase 1 definition of done
- [x] 1.1 B1 text editor guard
- [x] 1.2 B2 recycle/restore copy safety
- [x] 1.3 S7 install receiver
- [x] 1.4 S12 atomic replace
- [x] `./gradlew :app:compileDebugKotlin` succeeds
- [x] `./gradlew :app:assembleDebug` succeeds
- [~] Phase 1 verification checklist run and recorded in `FIX_PLAN.md` progress log
  (static verification done; on-device checks pending — see Phase 1 evidence below)

---

# Phase 2 — High security & credential safety

## Task 2.1 — S1: encrypt saved network credentials + escape fields
- **Files:** `ui/ExplorerScreen.kt:5146–5163`, `data/AppPreferences.kt` (add accessor),
  `app/build.gradle.kts` (add `androidx.security:security-crypto`).
- **Change:** move `nira_network/conns` into `EncryptedSharedPreferences` via a small
  `SecureStore`; encode host/port/user/pass (Base64 or JSON) instead of `|`. One-time migration
  reads old plaintext set, re-encrypts, clears old entry. Keep saved-connection UI identical.
- **Acceptance:** save/reload a connection after process death; inspect prefs → ciphertext;
  old entries migrate.
- **Risk:** medium (crypto dependency, migration). Test upgrade path.

## Task 2.2 — S2: re-enable SFTP host-key verification
- **Files:** `ui/ExplorerScreen.kt:5207`, `5314`.
- **Change:** default `StrictHostKeyChecking=yes`; add `known_hosts` persistence under
  `filesDir/ssh/known_hosts`; on unknown/changed key show a confirmation dialog with the
  fingerprint; only set `ask`/accept after explicit user action for that session.
- **Acceptance:** first connect prompts; second connects silently; changed key warns; cancel
  aborts.
- **Risk:** medium (UX change); keep “trust once” option so no capability is lost.

## Task 2.3 — S3: sanitise remote download names + containment
- **Files:** `ui/ExplorerScreen.kt:5304–5332`.
- **Change:** `val safeName = File(name).name`; reject blank/`.`/`..`; verify canonical
  containment under `currentPath`; prompt before overwrite; write to a `.part` file and rename
  on success; delete `.part` on failure. Same for SFTP and FTP.
- **Acceptance:** server returns `../evil` → rejected; normal file downloads; truncated
  download leaves no partial final file.
- **Risk:** low.

## Task 2.4 — S4: local FTP server safety
- **Files:** `ui/ExplorerScreen.kt:5270–5300`.
- **Change:** bind loopback (`127.0.0.1`) by default; generate a random password and show it;
  add “Expose to LAN” toggle with a warning; keep anonymous read only if the user explicitly
  enables it. Stop/cleanup `userFile` on dispose.
- **Acceptance:** default cannot be reached from another host; LAN toggle works; password
  required.
- **Risk:** low–medium (changes default; feature retained behind toggle).

## Task 2.5 — S11: robust file crypto
- **Files:** `data/FileRepository.kt:1253–1295`.
- **Change:** `readFully` salt/IV; decrypt to `<name>.part` and atomically rename after
  `doFinal`; refuse overwrite unless confirmed; zero password `CharArray` after use; keep
  PBKDF2/AES-GCM format. Add a file header magic/version byte for future-proofing.
- **Acceptance:** round-trip small/large files; wrong password leaves no output; existing
  `.enc` files still decrypt.
- **Risk:** medium (crypto compatibility) — add a version/magic prefix and keep legacy path.

---

# Phase 3 — High stability: OOM, cache corruption, archive integrity

## Task 3.1 — B4: stream archive entries (no `readBytes`)
- **Files:** `data/FileRepository.kt:1030–1091`.
- **Change:**
  - Rewrite `extractEntry` to stream per format (zip4j, zip, 7z, rar, tar) directly to the
    destination `OutputStream`, with `ensureActive()` in the loop.
  - Keep `readArchiveEntry` for in-app text preview but add `maxBytes = 2 MiB`; stream and stop
    at the cap, returning a truncation flag or `ByteArray` capped.
  - Update `ExplorerViewModel.readArchiveEntry` to surface “preview truncated”.
- **Acceptance:** preview/extract a >200 MB entry without OOM; text preview caps at 2 MiB;
  all archive types still list/extract.
- **Risk:** medium (many formats); test each.

## Task 3.2 — B20: sampled thumbnails + bounded cache
- **Files:** `ui/PaneView.kt:787–845`.
- **Change:** decode bounds first, compute `inSampleSize` for ~120 px, `inJustDecodeBounds`;
  scale with `createScaledBitmap`; LRU sized to `maxMemory/8`; clear
  `cacheDir/thumbs` older than N days on startup; key by SHA-256 of path.
- **Acceptance:** scroll 48 MP photos without jank/OOM; cache dir stays bounded.
- **Risk:** low.

## Task 3.3 — B5: preserve zip entry metadata
- **Files:** `data/FileRepository.kt:1112–1131`.
- **Change:** copy `method`, `time`, `extra`, `comment`, and (for APKs) keep `STORED` entries
  stored and aligned where feasible; use `ZipEntry(e)` copy constructor or set fields
  explicitly. Hand off finalization to the Phase-1 atomic replace helper.
- **Acceptance:** edited APK remains installable/signable; zip entry timestamps/compression
  retained.
- **Risk:** medium.

## Task 3.4 — B6: collision-free disk cache
- **Files:** `data/FileRepository.kt:69–101`.
- **Change:** filename = SHA-256(path) hex prefix; serialize via length-prefixed or escaped
  (Base64/JSON) fields so `\t`/`\n` in names survive; include a cache schema version. Keep TTL
  and `LruCache`.
- **Acceptance:** two paths with known `hashCode` collision don't share a file; names with
  tabs/newlines round-trip.
- **Risk:** low (invalidate old cache on version bump).

---

# Phase 4 — Medium correctness / concurrency / data integrity

## Task 4.1 — B9: cancellable per-pane loads
- **Files:** `ui/ExplorerViewModel.kt:395–519`.
- **Change:** `loadJobs[index]` / `refreshJobs[index]` with `cancel()`; add a generation
  counter so stale results are ignored; capture `previous` inside the coroutine right before
  applying. Keep `persistPane` order.
- **Acceptance:** rapid navigation always ends on the last path; back-stack correct; no flicker
  of an older listing.
- **Risk:** medium.

## Task 4.2 — B10: non-hanging `awaitCompletion`
- **Files:** `ui/ExplorerViewModel.kt:1432–1439`.
- **Change:** first check `operations.operations.value`; then `withTimeoutOrNull` or keep a
  terminal-id set in `OperationQueue` that survives dismissal. Ensure `onDone()` runs once.
- **Acceptance:** dismiss the operations sheet while a transfer finishes → refresh still runs;
  no leaked coroutine.
- **Risk:** low.

## Task 4.3 — B11: thread-safe operation job map
- **Files:** `data/OperationQueue.kt:48`, `112–114`, `173–174`.
- **Change:** `ConcurrentHashMap<Long, Job>`; keep `invokeOnCompletion` removal.
- **Acceptance:** cancel during copy works under stress; no `ConcurrentModificationException`.
- **Risk:** low.

## Task 4.4 — B7: O(n) recycle-bin operations
- **Files:** `data/RecycleBin.kt:103–140`.
- **Change:** snapshot `scan().associateBy { it.id }` once per batch; reuse for restore/delete.
- **Acceptance:** restore/delete 1000 entries is linear; counts unchanged.
- **Risk:** low.

## Task 4.5 — B3: correct `readChunk` skip
- **Files:** `data/FileRepository.kt:1217–1230`.
- **Change:** loop `skip` until offset consumed or use `RandomAccessFile.seek`; fallback to
  read-discard.
- **Acceptance:** hex/editor offset reads match `dd`/`xxd` output.
- **Risk:** low.

## Task 4.6 — B12: throttle progress notifications
- **Files:** `data/OperationQueue.kt:133–141`, `178–209`.
- **Change:** only post when ≥250 ms since last post or progress jumped ≥1%; always post
  final. Keep UI StateFlow updates as-is (cheap) or also throttle.
- **Acceptance:** large copy shows smooth progress, far fewer `notify` calls.
- **Risk:** low.

## Task 4.7 — B13: bound `childCounts`
- **Files:** `data/FileRepository.kt:305–316`.
- **Change:** `Dispatchers.IO.limitedParallelism(8)` or a `Semaphore(8)`; chunk large lists;
  don't block the listing.
- **Acceptance:** 5k-subdirectory folder loads without I/O storm.
- **Risk:** low.

---

# Phase 5 — Medium performance, jank & memory

## Task 5.1 — B14: streaming, cancellable content search
- `data/FileRepository.kt:478–579`: buffer-read, `ensureActive()` every N bytes, precompile
  regex once, document 2 MiB/300-result limits in the search dialog.
## Task 5.2 — B15: move `volumes()` I/O off caller thread
- `data/FileRepository.kt:105–150`: wrap in `withContext(Dispatchers.IO)`.
## Task 5.3 — B17: installed-apps scan off main thread
- `ui/ExplorerScreen.kt:4635–4638`: `produceState`/`LaunchedEffect` + IO + loading indicator.
## Task 5.4 — B18: single-pass, cancellable storage analyzer
- `ui/ExplorerScreen.kt:5356–5545`: one traversal collecting sizes/empties/cache; cooperative
  cancel; full-file or clearly-labelled prefix hash; restrict cleaner to known cache dirs.
## Task 5.5 — B21: visible-line syntax highlighting
- `ui/ExplorerScreen.kt:5102–5141`: debounce, cache by `(lang,len,hash)`, skip live highlight
  above a size threshold; keep colors identical.
## Task 5.6 — B16: complete BackHandler
- `ui/ExplorerScreen.kt:467–482`: include every dialog flag; close top-most first.
## Task 5.7 — B19: release VideoView
- `ui/ExplorerScreen.kt:5556–5573`: `DisposableEffect` pause/stop/release.

---

# Phase 6 — Medium security hardening & policy

## Task 6.1 — S5: WebDAV HTTPS enforcement + host validation
- `ui/ExplorerScreen.kt:5219–5227`: require `https`, same-host redirects, redact secrets.
## Task 6.2 — S6: RootShell hardening
- `data/RootShell.kt:46–73`: make `exec` internal/private, add `su` timeout, robust
  null/newline-safe listing, keep wrappers’ validation.
## Task 6.3 — S8: hashed folder PIN + enforcement in load
- `data/AppPreferences.kt:82–84`, `ui/ExplorerScreen.kt:1123–1129`, `1534`,
  `ui/ExplorerViewModel.kt:395`: salted hash in Keystore, attempt delay, check in `load` so
  search/tab/child navigation cannot bypass.
## Task 6.4 — S9: narrow FileProvider roots
- `res/xml/file_paths.xml:3–6`: expose only share/cache subdirs; update share code if needed.
## Task 6.5 — S10: scope `QUERY_ALL_PACKAGES` / document all-files
- `AndroidManifest.xml:12–13`: keep functionality, minimize package visibility, add policy
  notes.
## Task 6.6 — B25: cap/clean APK extraction cache
- `ui/ApkInstaller.kt:92–114`: size cap, cleanup after install, reject zip-bomb entries.

---

# Phase 7 — Low polish, UX & edge cases

## Task 7.1 — S13: respect notification permission/preference
## Task 7.2 — S14: password visual transformation
## Task 7.3 — B8: remove/use `RETENTION_MS`
## Task 7.4 — B22: cache `formatModified`
## Task 7.5 — B23: consolidate `formatBytes`/`formatSize`, locale-safe
## Task 7.6 — B24: proper plurals if generalized
## Task 7.7 — B26: document/clean install polling
## Task 7.8 — B27: optional `VIEW` intent filters
## Task 7.9 — B28: system dark default; keep portrait (document)
## Task 7.10 — B29: remove duplicate import; warning-clean

---

# Phase 8 — Build hardening, tests, final regression

- [ ] Enable R8/minify for release with keep rules for jadx/smali/dex2jar/apksig/axml.
- [ ] Add unit tests: `RecycleBin` copy-failure, `FileRepository.readChunk`/cache, crypto
  round-trip, archive streaming, `RootShell` validation.
- [ ] Add instrumented smoke test for install receiver and text editor guard.
- [ ] Re-run full 12-step device checklist.
- [ ] Update `DEEP_AUDIT_REPORT.md` statuses and `FIX_PLAN.md` progress log.

---

# Cross-cutting rules (apply to every task)

1. **Never remove a feature.** If a behavior is unsafe (large-file save), gate it behind a
   read-only state and document it.
2. **Preserve file formats.** Crypto/zip changes must keep backward compatibility; bump a
   version/magic only with a legacy read path.
3. **No new main-thread I/O.** Any new scan/parse runs on `Dispatchers.IO` with `ensureActive`.
4. **No silent catch.** `runCatching` around destructive work must produce a boolean + user
   message; never interpret “file exists” as “copy succeeded”.
5. **One task = one commit-sized change**; compile after each task.
6. **Record evidence**: command, result, device/API, before/after.

---

# Progress log

| Date | Phase | Task | Result | Evidence |
|---|---|---|---|---|
| 2026-12-05 | 0 | Baseline build | PASS | `:app:compileDebugKotlin` BUILD SUCCESSFUL before edits; backup in `tooling/backups/phase1-*` |
| 2026-12-05 | 1 | 1.1 B1 text editor guard | DONE | `ExplorerScreen.kt` loader returns `(text, truncated)`; warning surface; Save disabled + guarded when `truncated` |
| 2026-12-05 | 1 | 1.2 B2 recycle/restore copy safety | DONE | `RecycleBin.kt`: `copyRecursive` returns `Boolean` with depth guard; size check; source/blob kept on failure; blob kept if source delete is partial |
| 2026-12-05 | 1 | 1.3 S7 install receiver | DONE | `ApkInstaller.kt`: `ContextCompat.registerReceiver(... RECEIVER_NOT_EXPORTED)`; action intent `.setPackage(context.packageName)` |
| 2026-12-05 | 1 | 1.4 S12 atomic replace | DONE | `FileRepository.updateZipEntry` + `ApkEditor.rewriteApkManifest` use same-dir temp + `Files.move(ATOMIC_MOVE, REPLACE_EXISTING)` with backup fallback |
| 2026-12-05 | 1 | Build verification | PASS | `:app:compileDebugKotlin` and `:app:assembleDebug` BUILD SUCCESSFUL (warnings only, pre-existing deprecations) |
| 2026-12-05 | 1 | On-device verification | PENDING | Needs Android 14+ device for S7 and real storage for B1/B2/S12 (see checklist below) |

## Phase 1 evidence / device checklist (to run when a device is available)

- [ ] B1: 3 MB text file → open shows “read-only preview”, Save disabled/Read-only; file size unchanged.
- [ ] B1: 100 KB text file → edit + Save works.
- [ ] B2: recycle a folder where copy/rename fails (full destination) → source intact, no bin entry.
- [ ] B2: restore into a full destination → blob stays in bin, partial target removed.
- [ ] S7: Android 14/15 install a normal APK and a split APK → success; no `SecurityException` in logcat.
- [ ] S12: edit an entry inside a zip and an APK manifest → originals still valid; simulated rename failure leaves original intact.

---

## Phase 2–4 progress log

| Date | Phase | Task | Result | Evidence |
|---|---|---|---|---|
| 2026-12-05 | 2 | 2.1 S1 encrypted credentials | DONE | New `data/SecureStore.kt` (Android Keystore AES/GCM); `NetworkDialog` stores `enc1:` entries, migrates legacy plaintext, base64-encodes fields (no `\|` delimiter) |
| 2026-12-05 | 2 | 2.2 S2 SFTP host-key pinning | DONE | New `data/SftpHostKeys.kt` TOFU SHA-256 pins; both SFTP paths use `StrictHostKeyChecking=yes` + pinned repository |
| 2026-12-05 | 2 | 2.3 S3 safe remote downloads | DONE | `NetworkDialog` sanitises `File(name).name`, rejects traversal, canonical containment check, unique destination, `.part` file + rename; FTP checks login/retrieve result |
| 2026-12-05 | 2 | 2.4 S4 local FTP safety | DONE | Binds `127.0.0.1` by default, random per-session password shown in UI, explicit “Expose to LAN” opt-in, creds file deleted on stop |
| 2026-12-05 | 2 | 2.5 S11 crypto robustness | DONE | `decryptFile` uses `DataInputStream.readFully` for salt/IV; encrypt/decrypt write `.part` and atomically replace; `PBEKeySpec.clearPassword()` |
| 2026-12-05 | 3 | 3.1 B4 streaming archives | DONE | `readArchiveEntry` streams with a 2 MiB preview cap; `extractEntry` streams straight to a `.part` file (no `readBytes`) |
| 2026-12-05 | 3 | 3.2 B20 thumbnails | DONE | `inJustDecodeBounds` + `inSampleSize`, RGB_565, scaled to ≤120 px; SHA-256 cache names, LRU 128, cache pruned above 400 files |
| 2026-12-05 | 3 | 3.3 B5 zip metadata | DONE | `updateZipEntry` and `rewriteApkManifest` preserve time/comment and STORED method/size/CRC for untouched entries |
| 2026-12-05 | 3 | 3.4 B6 disk cache | DONE | SHA-256 file names, `v2` header, Base64 name/path fields (tabs/newlines safe) |
| 2026-12-05 | 4 | 4.1 B9 cancellable loads | DONE | Per-pane `paneJobs` cancel + generation guard; stale load/refresh results are dropped before UI update and child counts |
| 2026-12-05 | 4 | 4.2 B10 awaitCompletion | DONE | Treats a dismissed/absent operation as complete and bounds the wait with `withTimeoutOrNull` |
| 2026-12-05 | 4 | 4.3 B11 job map | DONE | `OperationQueue.jobs` is a `ConcurrentHashMap` |
| 2026-12-05 | 4 | 4.4 B7 recycle restore | DONE | `restore` snapshots `scan().associateBy { it.id }` once instead of scanning per id |
| 2026-12-05 | 4 | 4.5 B3 readChunk | DONE | Uses `RandomAccessFile.seek` for accurate offsets |
| 2026-12-05 | 4 | 4.6 B12 notification throttle | DONE | Progress notifications throttled to 250 ms / 1% jumps, final update always posted |
| 2026-12-05 | 4 | 4.7 B13 childCounts | DONE | Bounded to 8 concurrent IO jobs via `limitedParallelism(8)` |
| 2026-12-05 | 2–4 | Build verification | PASS | `:app:compileDebugKotlin` and `:app:assembleDebug` BUILD SUCCESSFUL (only pre-existing deprecation warnings) |

## Phase 2–4 evidence / device checklist

- [ ] S1: save two connections (one with `|` in the password), restart the process, reload → values intact; `nira_network` prefs show `enc1:` ciphertext.
- [ ] S1: legacy plaintext `conns` entries migrate on first open without losing values.
- [ ] S2: first SFTP connection succeeds and pins; changing the server key makes the next connection fail with a host-key-changed error.
- [ ] S3: a server returning `../evil` or an absolute path cannot write outside the current folder; existing files are never overwritten; a failed transfer leaves no partial file.
- [ ] S4: default server is unreachable from another device; LAN toggle makes it reachable; random user/password required; stop deletes the creds file.
- [ ] S11: encrypt/decrypt a large file round-trips; wrong password leaves no output and no `.part` file.
- [ ] B4: preview/extract a >200 MB archive entry without OOM; text preview caps at 2 MiB.
- [ ] B20: scroll a folder of 48 MP photos without OOM/jank; `cache/thumbs` stays bounded.
- [ ] B5: edit an APK manifest and a stored zip entry → APK remains installable and entry compression is retained.
- [ ] B6: paths whose `hashCode` collides no longer share a cache file; names with tabs/newlines round-trip.
- [ ] B9: rapid pane navigation always settles on the last path; no stale listing flash.
- [ ] B10: dismiss the operations sheet while a copy finishes → pane still refreshes.
- [ ] B12: large copy shows smooth progress with far fewer notification updates.
- [ ] B13: a folder with thousands of subdirectories no longer floods the IO pool.
