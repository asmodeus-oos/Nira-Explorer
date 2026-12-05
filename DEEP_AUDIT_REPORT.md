# Nira Explorer — Verified Deep Audit

> Scope: the entire `app/src/main` source tree (Kotlin/Compose, ~11.8k LOC) plus Gradle,
> manifest, and resource XML. Every finding below was checked against source; line
> numbers refer to the current files. This report is analysis-only — no source files
> were changed.

---

## Severity legend

| Level | Meaning |
|---|---|
| **Critical** | Silent data loss, or trivially exploitable remote code/data compromise. |
| **High** | Serious security weakness / feature-breaking bug / large data-loss risk. |
| **Medium** | Real bug, privacy leak, OOM/jank on common paths, or policy risk. |
| **Low** | Correctness edge case, minor leak, polish. |
| **Info** | Observation / maintainability. |

---

## Executive summary

The app is feature-rich and the architecture (Hilt, repository, operation queue, StateFlow)
is reasonable. The most serious problems are **not** in the file browser itself but in the
2nd-tier tools that were bolted on:

1. **Critical — text editor truncates files > 2 MB.** Only the first 512 KB is loaded, but
   Save writes that buffer back over the original file. Editing a large file destroys all
   content after 512 KB.
2. **High — Recycle Bin can delete the only copy of data.** If the move-to-bin rename fails
   and the recursive copy partially fails, the source is still deleted and an incomplete
   blob is recorded as a successful recycle.
3. **High — saved network credentials are stored in plaintext**, and SFTP disables host-key
   verification, so credentials can be harvested by a MITM.
4. **High — remote FTP/SFTP listing filename is used to build the local download path**
   without sanitisation, allowing a malicious server to write outside the current directory.
5. **High — APK install is likely broken on Android 14+** because the result
   `BroadcastReceiver` is registered without `RECEIVER_EXPORTED`/`RECEIVER_NOT_EXPORTED`.
6. **High — archive extraction / preview loads whole entries into memory** (`readBytes`),
   causing OOM on large entries.
7. **Medium — several operations do delete-then-rename** (`updateZipEntry`, APK manifest
   rewrite) with no backup, so a rename failure loses the original.

Two findings in the pre-existing `AUDIT_REPORT.md` are **stale/incorrect** (see §8).

---

## 1. Security findings

### S1 — Saved FTP/SFTP/WebDAV credentials stored in plaintext — **High**
**Where:** `ui/ExplorerScreen.kt:5146`, `5154`, `5158–5163`

```kotlin
val prefs = context.getSharedPreferences("nira_network", Context.MODE_PRIVATE)
...
val entry = "$host|$port|$user|$pass"      // password included, unescaped
prefs.edit().putStringSet("conns", set).apply()
```

`nira_network` is a normal world-private `MODE_PRIVATE` prefs file, **not** encrypted and
**not** `EncryptedSharedPreferences`. Passwords are stored verbatim and the `|` delimiter is
not escaped, so a password/host containing `|` also corrupts the record.
**Impact:** any backup, root shell, adb backup (where enabled), or malware with app-data
access recovers all network passwords.
**Non-breaking fix:** keep the same API but store secrets with
`androidx.security:security-crypto` `EncryptedSharedPreferences` (or Android Keystore-wrapped
values), and percent/base64-encode fields. Keep the old prefs as a one-time migration source.

### S2 — SFTP host-key checking disabled — **High**
**Where:** `ui/ExplorerScreen.kt:5207`, `5314`

```kotlin
session.setConfig("StrictHostKeyChecking", "no")
```

**Impact:** MITM on any SFTP connection; the plaintext password (S1) is exposed and file
contents can be swapped. JSch 0.1.55 is also old and has known CVEs; upgrade to
`com.github.mwiede:jsch` or `sshj` is advisable.
**Non-breaking fix:** default to `StrictHostKeyChecking=yes`, persist `known_hosts`, and show
a one-time "fingerprint changed / unknown host" confirmation instead of silently trusting.

### S3 — Remote listing filename used as local path (path traversal / arbitrary write) — **High**
**Where:** `ui/ExplorerScreen.kt:5308` (download), source names at `5199` / `5316`

```kotlin
val out = java.io.File(currentPath, name)   // `name` comes from the remote server
...
java.io.FileOutputStream(out).use { os -> channel.get(name, os) }
```

A malicious/compromised FTP or SFTP server can return names such as
`../../../../data/data/com.nira.explorer/...` (or an absolute-looking name), causing the app
to write outside `currentPath`. There is also no size limit and no overwrite prompt, so a
remote file can clobber a same-named local file.
**Non-breaking fix:** compute `val target = File(currentPath, File(name).name)` (or reject
names containing `/`, `\`, `..`), verify
`target.canonicalPath.startsWith(File(currentPath).canonicalPath + separator)`, and confirm
before overwriting. This preserves normal downloads.

### S4 — Local FTP server serves the current folder anonymously over the LAN — **Medium/High**
**Where:** `ui/ExplorerScreen.kt:5281`, `5286–5294`

```
ftpserver.user.anonymous.homedirectory=$currentPath
ftpserver.user.anonymous.userpassword=
ftpserver.user.anonymous.enableflag=true
ftpserver.user.anonymous.writepermission=false   // read-only, not write
```

It starts on port `2121`, bound to all interfaces, with a blank anonymous password, and
exposes whatever folder is currently open. The user is not warned. (The prior audit claimed
anonymous **write**; the current code sets `writepermission=false`, so it is anonymous
**read**.)
**Non-breaking fix:** start on loopback by default, require a generated one-time password,
show the URL + password in the dialog, and add an explicit warning/confirmation before
binding to the LAN.

### S5 — WebDAV Basic auth over an unvalidated URL — **Medium**
**Where:** `ui/ExplorerScreen.kt:5219–5227`

```kotlin
conn.setRequestProperty("Authorization", "Basic $auth")
```

Credentials are base64 (not encryption). Cleartext HTTP is blocked by the platform for
`targetSdk 35`, but nothing enforces `https://` or validates the host, so a redirect could
still downgrade/leak. No certificate pinning.
**Non-breaking fix:** require `https` for WebDAV, follow redirects only within the same host,
and redact the password from error messages/status text.

### S6 — Root shell wrapper: raw `exec` is public; parsing is fragile — **Medium (latent)**
**Where:** `data/RootShell.kt:46–51` (`exec` public/unsanitised), `53–57` (`listNames`),
`59–68` (`listDetailed`), `70–73` (`safePath`)

The convenience wrappers (`chmod`, `chown`, `killPid`) are well validated, and most paths are
inserted **inside double quotes**, which neutralises `;`, `&`, `|`, `>`, `<`. So the prior
audit's "trivial root command injection" claim is overstated for the current callers.
Real residual risks:
- `exec(command)` is `public` and accepts any string; any future caller can introduce an
  injection. Make it `internal`/`private` and expose only validated operations.
- `listNames` only blocks `"`, `$`, `` ` ``, `\n`; a filename containing `|`, `\r`, or a
  newline can corrupt the `|`-separated parsing in `listDetailed` (data confusion, not code
  execution). Use `\u0000`-separated output or `find -print0`-style parsing.
- `RootShell.isAvailable()` blocks on `su -c id` without a timeout; a root manager prompt can
  hang the calling thread.

### S7 — APK install result receiver is misconfigured — **High (feature-breaking on API 34+)**
**Where:** `ui/ApkInstaller.kt:76`, `81–83`

```kotlin
context.registerReceiver(receiver, filter)                 // no exported flag
PendingIntent.getBroadcast(..., FLAG_UPDATE_CURRENT or FLAG_MUTABLE)
```

With `compileSdk/targetSdk 35`, Android 14+ requires
`RECEIVER_EXPORTED` or `RECEIVER_NOT_EXPORTED` for non-system broadcasts; omitting it throws
`SecurityException`, so **installing APKs can fail outright on modern devices**. The app
already uses `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)` elsewhere
(`ExplorerScreen.kt:367–372`), so this is an inconsistency.
The mutable `PendingIntent` also uses an implicit action
(`com.nira.explorer.INSTALL_RESULT_<id>`) with no package restriction.
**Non-breaking fix:** `context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)`,
add `Intent(action).setPackage(context.packageName)`, and keep `FLAG_MUTABLE` (required for
the installer to fill extras) with `FLAG_UPDATE_CURRENT`.

### S8 — Folder PIN is plaintext, unthrottled, and largely cosmetic — **Medium**
**Where:** `data/AppPreferences.kt:82–84`, `ui/ExplorerScreen.kt:1123–1129`, `5610`, `5629`,
`data/AppPreferences.kt:74–76`, `ExplorerScreen.kt:1534`, `1608–1610`

- PIN stored as a plain string in `nira_settings` (`KEY_FOLDER_PIN`).
- Unlock compares `folderPinInput == pin` with no rate limit, no constant-time compare, and an
  empty stored PIN means "any input is accepted" (`pin.isEmpty() || ...`).
- The lock is enforced only at `ExplorerPane` open (`ExplorerScreen.kt:1534`); navigating to a
  child path, restoring a tab, or using search results can reach the same directory without
  passing the check.
**Non-breaking fix:** store a salted HMAC of the PIN (Keystore key), enforce a small delay /
attempt counter, and check the lock in `ExplorerViewModel.load` (so all navigation paths are
covered) while leaving the normal open flow unchanged.

### S9 — FileProvider exposes very broad roots — **Medium**
**Where:** `res/xml/file_paths.xml:3–6`

```xml
<external-path name="external" path="." />
<external-files-path name="external_files" path="." />
<files-path name="files" path="." />
<cache-path name="cache" path="." />
```

Any component granted a URI can read the whole of shared storage, the app's private `files/`
(recycle blobs, settings), and `cache/` (extracted APKs, thumbnails). This is wider than the
share/open features need.
**Non-breaking fix:** narrow to the specific share subdirectories, or copy the single item
being shared into a dedicated `cache/share/` folder and expose only that root.

### S10 — Play-policy-sensitive permissions — **Medium (distribution)**
**Where:** `AndroidManifest.xml:12–13`
`MANAGE_EXTERNAL_STORAGE` and `QUERY_ALL_PACKAGES` require a Play declaration;
`QUERY_ALL_PACKAGES` is only justified for the "installed apps" exporter. Keep functionality,
but scope `QUERY_ALL_PACKAGES` (or use `getInstalledApplications` only when the feature is
opened) and document the all-files use case.

### S11 — Encryption/decryption robustness — **Medium**
**Where:** `data/FileRepository.kt:1253–1295`

- `decryptFile` reads the 16-byte salt and 12-byte IV with single `fis.read(...)` calls, which
  are allowed to return fewer bytes; a short read silently produces a wrong key.
- No check for truncated files; a GCM tag failure throws after `out` has already been
  partially/fully written, leaving a garbage output file.
- `out = File(parent, outName)` truncates an existing same-named file without confirmation.
- `encryptFile` leaves the plaintext original in place (arguably intentional) and does not
  refuse to overwrite an existing `.enc`.
**Non-breaking fix:** `readFully` the header, write to a temp file and atomically rename only
after `doFinal()` succeeds, and prompt before overwriting the output. Keep the same format.

### S12 — APK rewrite / updateZipEntry delete first, then rename — **High (data loss)**
**Where:** `ui/ApkEditor.kt:250–251`, `data/FileRepository.kt:1129–1130`

```kotlin
if (!src.delete()) throw IOException(...)
if (!tmp.renameTo(src)) throw IOException(...)   // original already gone
```

If the rename fails (cross-filesystem/cache eviction/permission), the original APK/zip is
already deleted and the temp copy is orphaned. There is no backup.
**Non-breaking fix:** write temp next to the original (`File(src.parentFile, src.name + ".tmp")`),
`Files.move(tmp, src, ATOMIC_MOVE, REPLACE_EXISTING)` where possible, and only delete the
original after a successful move.

### S13 — Notification posting ignores permission/preference — **Low**
**Where:** `data/OperationQueue.kt:201`; `AppPreferences.notificationsEnabled` (`86–88`) is
never consulted; `MainActivity` asks for `POST_NOTIFICATIONS` (`74–80`) but the queue posts
regardless. On API 33+ the system drops it (no crash) but it is wasted work; if the pref is
meant to disable notifications it currently does nothing.

### S14 — Password fields are not masked — **Low**
**Where:** `ui/ExplorerScreen.kt:5186` (network), `1141`/`1158` (encrypt/decrypt). Use
`PasswordVisualTransformation()` so passwords aren't shoulder-surfable.

---

## 2. Correctness / data-loss bugs

### B1 — **Critical: text editor truncates files larger than 2 MB**
**Where:** `ui/ExplorerScreen.kt:3456–3467` (load) and `3529–3533` (save)

```kotlin
if (f.length() > 2 * 1024 * 1024) {
    com.nira.explorer.data.FileRepository.readChunk(f, 0, 512 * 1024)...  // only 512 KB
} else f.readText()
...
withContext(Dispatchers.IO) { runCatching { File(file.path).writeText(text) } }
```

Opening a >2 MB file shows only the first 512 KB; pressing **Save** writes only that buffer
back, **truncating the file to 512 KB**. This is silent, irreversible data loss for logs,
JSON, SQL dumps, etc.
**Non-breaking fix:** open large files read-only (disable Save) or load/save through a
streaming paged editor; at minimum refuse to save when the loaded length != original file
length and show "read-only preview".

### B2 — **High: Recycle Bin can destroy the only copy**
**Where:** `data/RecycleBin.kt:71–86` (`recycle`), `116–128` (`restore`)

`recycle`:
```kotlin
val moved = runCatching { file.renameTo(blob) }.getOrDefault(false)
if (!moved) {
    runCatching { copyRecursive(file, blob) }      // failure swallowed
    if (blob.exists()) file.deleteRecursively()    // deletes source even if copy was partial
}
```
If the copy fails partway (I/O error, full disk, cancellation, permission), `blob.exists()`
is still true, the source is deleted, and the partial blob is recorded as successfully
recycled — the remainder is gone.

`restore` has the mirror bug: if `renameTo` fails and `copyRecursive` partially writes
`target`, `target.exists()` is true, the code deletes the blob and bin dir, and leaves only
a partial restored file.

**Non-breaking fix:** treat copy as success only if it completes without exception and the
copied size matches; on failure keep the source/blob and surface the error. Do the recursive
copy with an explicit completion flag, not `runCatching { ... }` followed by `exists()`.

### B3 — `readChunk` ignores a short `skip()` — **Medium**
**Where:** `data/FileRepository.kt:1217–1230`
`InputStream.skip(offset)` may skip fewer than `offset` bytes; the code ignores the return
value, so hex/editor reads return data from the wrong offset for some providers/streams.
**Fix:** loop until `offset` bytes are skipped or use `RandomAccessFile.seek` for local files;
fall back to read-and-discard.

### B4 — Archive preview/extract loads whole entries into memory — **High (OOM)**
**Where:** `data/FileRepository.kt:1030–1091` (`readArchiveEntry` uses `.readBytes()` at
1038, 1043, 1073; `extractEntry` at 1084–1090), plus `minizip`/7z/rAR buffers.

A single large entry (e.g. a 1 GB file in a zip) is read fully into a `ByteArray`; OOM /
`OutOfMemoryError` is not caught by the `runCatching` in callers. The archive *extract* path
(821–967) correctly streams, but preview/drag-out of an entry does not.

### B5 — `updateZipEntry` loses metadata and can corrupt archives — **Medium**
**Where:** `data/FileRepository.kt:1112–1131`
It rebuilds the zip with `ZipOutputStream`/`ZipEntry(entryName)`, dropping the original
compression method, timestamps, extra fields, and alignment. For APKs this can break
signing/alignment; combined with S12 it can also lose the original.

### B6 — Disk list cache keyed by `path.hashCode()` — **Medium**
**Where:** `data/FileRepository.kt:69–99`
`String.hashCode()` collisions make two different directories share a cache file, so the
wrong listing can be shown. The tab-delimited format also breaks on names containing `\t`
or `\n`. TTL is 5 minutes and not invalidated by other apps' changes.
**Fix:** use a hash of the full path (SHA-256) + a version, or URL-encode each field / use
JSON. Keep the existing TTL.

### B7 — `RecycleBin.restore` is O(n²) and re-scans per item — **Medium**
**Where:** `data/RecycleBin.kt:103–113` (`val entry = scan().firstOrNull { ... }` inside the
loop). `deletePermanently` (134–140) also calls `scan()` after each batch. `scan()` reads a
properties file per entry. For a large bin this is very slow.
**Fix:** `val snapshot = scan().associateBy { it.id }` once, then loop.

### B8 — `RecycleBin` ignores `RETENTION_MS` — **Low**
**Where:** `data/RecycleBin.kt:220–223`; purge uses `prefs.recyclePurgeDays` (151). The
constant is dead code. Fine functionally; remove or use it.

### B9 — ViewModel load/refresh race (stale results) — **Medium**
**Where:** `ui/ExplorerViewModel.kt:395–460` (`load`), `472–519` (`refresh`)
Each call launches an independent `viewModelScope.launch` with no job cancellation or
generation token. Rapid navigation (e.g. double-tap a folder, then back) can apply an older
result over a newer pane, and `previous` (captured before the suspend) can produce a wrong
`backStack`. `refresh` can similarly overwrite a newer directory's listing.
**Fix:** keep a `loadJobs[index]` and `cancel()` the previous before starting, or tag each
request with an incrementing generation and ignore results whose generation is stale. This
does not change normal behavior.

### B10 — `awaitCompletion` can hang — **Low/Medium**
**Where:** `ui/ExplorerViewModel.kt:1432–1439`
`operations.operations.first { ... finished == true }` waits forever if the operation was
already removed by `dismissFinished()` (which keeps only running ops, `OperationQueue.kt:116–118`)
before collection starts, or if the job id never appears. The coroutine leaks (not the
thread), and `onDone()` never runs (e.g. refresh after transfer missing).
**Fix:** check the current list first, and combine `first { finished }` with a timeout or a
`finished` marker that survives dismissal.

### B11 — `OperationQueue.jobs` is an unsynchronised mutable map — **Medium**
**Where:** `data/OperationQueue.kt:48`, `112–114`, `173–174`
`cancel()` is called from the main thread while the IO coroutine writes/removes entries; plain
`mutableMapOf` is not thread-safe. Use `ConcurrentHashMap` or confine all access to the IO
scope.

### B12 — Notification posted on every progress tick — **Medium (jank/battery)**
**Where:** `data/OperationQueue.kt:133–141`, `178–209`
Every chunk update calls `notificationManager.notify(...)`; for a large copy this is hundreds
of binder calls and can stutter the UI. Throttle progress to ~4–10 Hz and keep a final update.

### B13 — `childCounts` spawns one coroutine per directory, unbounded — **Medium**
**Where:** `data/FileRepository.kt:305–316`
For a folder with thousands of subdirectories this creates thousands of `async` coroutines
and `listFiles()` calls at once, causing I/O storms and jank. Use `Semaphore`/`Dispatchers.IO.limitedParallelism`
or chunk the paths. Also `listCache.put` of the parent happens after the counts, causing a
second recomposition.

### B14 — Search content matching reads whole files and is not cancellable mid-file — **Medium**
**Where:** `data/FileRepository.kt:567–579` (`file.readText()` for every file ≤2 MB;
regex recompiled per file) and `478–565`.
`readText` has no `ensureActive`, so cancellation only happens between files. Regex
compiled per file adds overhead. Use a streaming `BufferedReader` with periodic
`ensureActive()` and precompile the regex once. (Search is already limited to 300 results and
2 MB per file, which is good — document that limit in the UI.)

### B15 — `volumes()` does blocking I/O on the caller thread — **Low/Medium**
**Where:** `data/FileRepository.kt:105–150`
`File("/storage").listFiles()` and `StorageManager` calls are not inside `withContext(IO)`.
If `refreshVolumes` is called from a main-thread collector it can jank. Wrap in IO.

### B16 — Back handler doesn't close most dialogs — **Medium (UX)**
**Where:** `ui/ExplorerScreen.kt:467–482`
`BackHandler` only handles drawer/menu/operations/bin/about/selection/navigation. If
`showNetwork`, `showSecurity`, `showStorageAnalyzer`, `showInstalledApps`, `showRootToolkit`,
etc. are open, system Back falls through to pane navigation instead of closing the dialog
(many dialogs also handle `onDismissRequest`, so behavior is inconsistent).
**Fix:** add all dialog flags to `enabled` and the `when`.

### B17 — Installed-apps list built on the main thread — **Medium (jank)**
**Where:** `ui/ExplorerScreen.kt:4635–4638`
`pm.getInstalledApplications(GET_META_DATA)` + `loadLabel` run inside `remember { }` during
composition (main thread). With many packages this freezes the dialog for hundreds of ms.
Move to `LaunchedEffect` + `Dispatchers.IO`, keep a loading state.

### B18 — Storage analyzer walks the tree 3× and hashes only the first 1 MB — **Medium**
**Where:** `ui/ExplorerScreen.kt:5356–5378`, `5381–5415`
- `analyzeOverview` runs `walkTopDown()` once per child for sizes, then again for empty
  folders, then again for cache files (3 full traversals), with no cancellation.
- Duplicate detection hashes only the first 1 MB (`5397`), so two different files sharing a
  1 MB prefix are reported as duplicates. It only lists them (no delete), so this is a
  correctness/UX issue, not data loss.
- The "Clean" action (`5535–5541`) deletes every file whose parent folder is named
  `cache|tmp|temp` or whose name ends in `.tmp/.log` under the current path — it can delete
  user logs. Add a preview/confirmation with the actual list (already shown) and restrict to
  known cache dirs.

### B19 — Video preview never stops/releases the `VideoView` — **Low/Medium**
**Where:** `ui/ExplorerScreen.kt:5556–5573`
No `onRelease`/`onDispose` `pause()`/`stopPlayback()`. Audio can continue after the dialog is
dismissed and the surface is retained. Add `DisposableEffect` to stop and release.

### B20 — Thumbnails decode full-size then scale — **High (memory/jank)**
**Where:** `ui/PaneView.kt:821–840`
```kotlin
val bmp = BitmapFactory.decodeFile(item.path)?.let { Bitmap.createScaledBitmap(it, 120, 120, true) }
```
A 48 MP JPEG is fully decoded (hundreds of MB) before scaling to 120 px. `LruCache` is only
20 entries (`787`), and PNG thumbnails under `cacheDir/thumbs` (`821`) are never cleaned, so
cache grows without bound. The cache key is `item.path.hashCode()` for the file name
(collision risk).
**Fix:** `BitmapFactory.Options.inJustDecodeBounds` + `inSampleSize`, store the scaled bitmap,
cap/clear the thumbnail dir on startup, and key by a hash of the full path.

### B21 — Syntax highlighting recomputes regex over the whole text per keystroke — **Medium**
**Where:** `ui/ExplorerScreen.kt:5102–5141`, applied at `3506`
Rebuilds an `AnnotatedString` from scratch on every edit and caches by `text.hashCode()`
(collisions). For a 512 KB buffer this is visible typing lag.
**Fix:** highlight only visible lines, or cache by `(lang, text.length, text.hashCode())` and
debounce; disable live highlighting above a size threshold.

### B22 — `formatModified` allocates a `SimpleDateFormat` per call — **Low**
**Where:** `ui/Format.kt:39–40`; called per visible row. `SimpleDateFormat` is expensive and
not thread-safe. Use a `ThreadLocal` or a `DateTimeFormatter`. (`formatDate` at 26 is already
lazy — good.)

### B23 — `formatSize` duplicates `formatBytes` and uses default locale — **Low**
**Where:** `ui/ExplorerScreen.kt:5548–5554`; `Format.kt:7–21`. On locales with comma decimals
it prints `1,5 MB`; consolidate.

### B24 — `formatCount` pluralisation is naive — **Low**
**Where:** `ui/Format.kt:23–24`. `"$count ${singular}s"` yields `storys`, `matchs`, etc. Not
currently user-visible for irregular nouns, but use a resource plural if generalized.

### B25 — `collectApks` can bloat cache / zip-bomb — **Low/Medium**
**Where:** `ui/ApkInstaller.kt:92–114`. Extracted `.apk` entries are written to
`cacheDir/apkinstall_<ts>` with no size cap and never cleaned. Add a limit and delete after
install.

### B26 — Install polling has magic status and races — **Low**
**Where:** `ui/ApkInstaller.kt:43–66`. `status == -1` is an undocumented sentinel; the 120 s
poll may report success if the same version was already installed, and captures
`context`/`ctx` across activity destruction. Reasonable fallback, but document and add a
timeout message.

### B27 — `openExternally` and intent handling — **Info**
There are no `VIEW`/`GET_CONTENT` intent filters in `AndroidManifest.xml`, so Nira cannot be
chosen as a file handler from other apps. If that is desired, add `ACTION_VIEW` filters with
the right MIME categories; it does not affect existing in-app behavior.

### B28 — Manifest/UX defaults — **Low**
- `AndroidManifest.xml:37` locks the activity to portrait; this avoids rotation bugs but is a
  UX limitation.
- `MainActivity.kt:45` initializes theme from `preferences.darkTheme` (default `false`) rather
  than `isSystemInDarkTheme()`, so a fresh install ignores the system dark-mode setting.
- `MainActivity.kt:82–93` requests legacy storage only ≤API 32 and never prompts
  `MANAGE_EXTERNAL_STORAGE`; the in-app banner does. Fine, but first-run UX depends on finding
  the banner.

### B29 — Duplicate import compile warning — **Info**
`ui/ExplorerScreen.kt:145–146` imports `graphicsLayer` twice; harmless but indicates the file
is not warning-clean.

---

## 3. Performance / lag / memory hot spots

| # | Location | Issue | Suggested non-breaking change |
|---|---|---|---|
| P1 | `PaneView.kt:821–840` | Full-size bitmap decode per thumbnail; 20-item LRU; unbounded PNG cache | `inSampleSize` + larger LRU (e.g. `Runtime.maxMemory()/8`) + startup cache clean |
| P2 | `OperationQueue.kt:133–141` | Notification per progress tick | Throttle to ≥250 ms |
| P3 | `FileRepository.kt:305–316` | Unbounded `async` per directory | `limitedParallelism`/semaphore |
| P4 | `FileRepository.kt:1030–1091` | `readBytes()` for archive entries | Stream to temp/`FileOutputStream` |
| P5 | `ExplorerViewModel.kt:395–519` | No load cancellation → duplicated work + stale UI | cancellable per-pane jobs |
| P6 | `RecycleBin.kt:103–140` | `scan()` per item | one snapshot |
| P7 | `ExplorerScreen.kt:5356–5378` | 3 full tree walks, no cancellation | single walk, cooperative cancel |
| P8 | `ExplorerScreen.kt:5102–5141` | Whole-buffer regex per keystroke | visible-line highlight / debounce |
| P9 | `ExplorerScreen.kt:4635–4638` | `getInstalledApplications` on main thread | IO + loading state |
| P10 | `FileRepository.kt:567–579` | `readText()` up to 2 MB, regex per file | streaming + precompiled regex |
| P11 | `AppPreferences` | every property writes prefs with `apply()` (async, fine) but many reads on main | cache values in memory if profiling shows jank |
| P12 | `build.gradle.kts:73–82` | jadx/smali/dex2jar/ftpserver/jsch/jcifs always on classpath, `isMinifyEnabled=false` (23) | enable R8/shrinking for release, split optional decompiler deps into a dynamic feature/`compileOnly` where possible |

Additional memory notes:
- `FileRepository.listCache` is an `LruCache<String, List<FileItem>>(128)`; lists of huge
  directories (tens of thousands of `FileItem`s) can be large. Consider limiting by bytes.
- `SyntaxHighlightTransformation` holds an `AnnotatedString` per text; on large buffers this
  doubles memory.
- `BitmapFactory.decodeFile` + `createScaledBitmap` temporarily holds two bitmaps.

---

## 4. Functional / UX gaps (non-breaking)

- **No cancellation UI for the storage analyzer / duplicate scan.** The dialog can only be
  closed, not stopped; the IO job keeps running.
- **Network dialog is labelled "Network (FTP)"** but offers SFTP/SMB/WebDAV; SMB and SFTP
  download exist, but `Text("SFTP/SMB/WebDAV/local server pending")` at `5338` is stale
  (SFTP is implemented at `5309–5319`).
- **Remote file list is not cleared** when host/protocol changes, so stale names can be
  downloaded from the new server (`5304`).
- **No progress/overwrite confirmation for remote downloads** (`5308–5327`); a failed
  download leaves a truncated local file because `FileOutputStream` creates it first.
- **Local FTP server stop** (`5274–5279`) does not delete the temporary `userFile` config or
  guarantee the server thread is stopped; portrait lock hides lifecycle issues.
- **Folder lock bypass** via search/restored tabs/child navigation (S8).
- **Back button** doesn't close most dialogs (B16).
- **No "open with" registration** (B27).
- **Theme** ignores system dark mode on first run (B28).

---

## 5. Build / maintainability observations

- `build.gradle.kts:23` `isMinifyEnabled = false` in release. With jadx, smali, dex2jar,
  guava, ftpserver, jsch, jcifs, zip4j, junrar, commons-compress, zxing, apksig, axml, Hilt,
  Compose, this produces a very large, slow APK and exposes more code. Enable R8 with the
  existing `proguard-rules.pro` and keep the decompiler classes via targeted keep rules.
- Dependencies are pinned but some are old (`jsch:0.1.55`, `commons-compress:1.21`,
  `commons-net:3.11.1`). Review CVEs; `jsch` in particular is unmaintained.
- `ExplorerScreen.kt` is ~5.7k lines and mixes UI, network, root toolkit, storage analyzer,
  APK tools, editors, and camera/QR. Splitting into feature files would reduce compile times
  and make the dialog `BackHandler`/state management tractable. This is a refactor, not a
  behavior change.
- No tests are present for file operations, crypto, archive handling, or the recycle bin;
  those are exactly the risky areas.
- No `networkSecurityConfig` / certificate pinning for the network tools.
- No `android:localeConfig`, no `values-night` override (theme is runtime-switched), and
  strings are partly hard-coded in Compose instead of `strings.xml`.

---

## 6. Corrections to the pre-existing `AUDIT_REPORT.md`

| Prior claim | Reality |
|---|---|
| "`allowBackup=true`" (High) | **Stale.** `AndroidManifest.xml:27` already sets `android:allowBackup="false"`. |
| "`requestLegacyExternalStorage=true`" | **Stale.** The attribute is absent from the manifest; only legacy permissions with `maxSdkVersion` are declared. |
| "Root command injection via arbitrary user input" | **Overstated for current callers.** Wrappers quote paths and validate `chmod`/`chown`/`killPid`; the residual risk is the public raw `exec` and fragile `listNames` parsing (S6). |
| "FTP server allows anonymous **write**" | **Incorrect.** `writepermission=false` (`ExplorerScreen.kt:5281`); it is anonymous **read** (still a LAN exposure). |
| "AES/decrypt uses `readBytes()`" | **Incorrect for file crypto.** `decryptFile` streams via `CipherInputStream` (`1278–1295`). The `readBytes()` OOM risk is in **archive entry** reads (B4). It does have a short-read header bug (S11). |
| "Date formatter cached" | Partly: `formatDate` is cached (`Format.kt:26`), but `formatModified` is not (`39–40`). |
| "LRU thumbnail cache exists" | It exists but is tiny (20) and still decodes full-size first (B20). |

Keep the prior report for history, but treat the rows above as superseded.

---

## 7. Prioritised, non-breaking remediation roadmap

### P0 — fix before any release (data loss / broken feature)
1. **B1** make >2 MB text files read-only (or stream-save). This is a one-line guard that
   prevents catastrophic truncation.
2. **B2** make recycle/restore verify copy completion before deleting the source/blob.
3. **S7** register the install receiver with `RECEIVER_NOT_EXPORTED` and scope the
   `PendingIntent` to the package.
4. **S12** replace delete-then-rename with temp-in-same-dir + atomic move.

### P1 — security hardening (no behavior removed)
5. **S1** encrypted credential storage + field escaping/migration.
6. **S2** re-enable host-key verification with a trust-on-first-use prompt.
7. **S3** sanitise remote names and enforce canonical containment + overwrite prompt.
8. **S4/S5** loopback-by-default local server with a password; HTTPS-only WebDAV.
9. **S8/S9** hashed PIN + enforcement in `load`; narrow FileProvider roots.

### P2 — stability / performance
10. **B4** stream archive preview/extract entries.
11. **B9/B10** cancellable loads + non-hanging `awaitCompletion`.
12. **B6** collision-free disk cache encoding.
13. **B7** single-scan recycle operations.
14. **B11/B12** `ConcurrentHashMap` + throttled notifications.
15. **B13/B14** bounded `childCounts`, streaming search.
16. **B20/B21** sampled thumbnails, visible-line highlighting.
17. **B16/B17** BackHandler completeness, IO off the main thread for installed apps.
18. **B18** single-pass storage analyzer with cancel; full-file duplicate hash or label as
    "prefix match".

### P3 — polish / maintainability
19. Release R8 + dependency CVE review.
20. Split `ExplorerScreen.kt` into feature files; add tests for `FileRepository`,
    `RecycleBin`, `RootShell`, `ApkInstaller`.
21. Consolidate `formatBytes`/`formatSize`; cache `formatModified`.
22. Add `networkSecurityConfig`, password visual transformation, system dark-mode default.

---

## 8. Verification checklist for the maintainer

Run these on a device/emulator (they map directly to the findings):

1. **Text editor truncation:** create a 3 MB text file, open it in Nira, press Save, check the
   file size (expected bug: 524,288 bytes). *B1*
2. **Recycle bin copy path:** recycle a folder from a filesystem where `renameTo` fails (e.g.
   cross-volume) while the destination is nearly full; confirm the source survives. *B2*
3. **APK install on Android 14+:** install an APK and capture logcat for
   `SecurityException: One of RECEIVER_EXPORTED or RECEIVER_NOT_EXPORTED...`. *S7*
4. **SFTP:** connect to a host whose key changed; confirm no warning today. *S2*
5. **Malicious FTP listing:** return a filename containing `../`; confirm the write lands
   outside `currentPath`. *S3*
6. **Large archive entry:** preview/extract a >200 MB entry and watch for OOM. *B4*
7. **Rapid navigation:** double-tap folders quickly; confirm the final listing matches the
   final path. *B9*
8. **Rotation/back:** open the Network dialog and press system Back; confirm it closes (today
   it navigates the pane instead). *B16*
9. **Installed apps:** open the exporter on a device with 300+ packages and measure first-frame
   jank. *B17*
10. **Storage analyzer:** open on `/storage/emulated/0`, measure time and memory; try to cancel
    (no cancel today). *B18*
11. **Thumbnail memory:** scroll a folder of 48 MP photos and watch `Bitmap` allocation. *B20*
12. **Pin bypass:** lock a folder, then reach it via search result / restored tab / child
    navigation; confirm it opens without the PIN. *S8*

---

## 9. Bottom line

- **Do not ship** until B1 (text truncation), B2 (recycle data loss), S7 (install receiver),
  and S12 (delete-before-rename) are fixed — these are silent/irreversible.
- The file-browsing core is in better shape than the prior audit suggested; the highest-risk
  code is the **network tools**, **APK tooling**, **archive preview**, and **recycle bin**.
- Every recommendation above is additive/hardening: no feature needs to be removed. Where a
  behavior must change (e.g. read-only large-file editor, host-key prompt), it is called out
  explicitly and preserves the existing feature for normal cases.
