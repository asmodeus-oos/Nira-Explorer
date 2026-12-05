# Nira Explorer — Deep Audit Report

## Scope
- Kotlin/Compose Android app (18 source files, ~20k LOC)
- Areas reviewed: security, correctness bugs, memory/RAM, performance, optimization

## 1. Security Findings

### High
1. **Root command injection via RootShell.exec arbitrary commands**
   - `RootShell.exec(command)` does not sanitize input.
   - Callers pass unsanitized user input: chmod mode, chown owner, target path, kill PID, remount commands.
   - Risk: shell injection / privilege abuse when root is available.
   - Fix: validate/whitelist inputs; use `safePath`/numeric validation for all root operations; avoid interpolating user strings into shell commands.

2. **SQLite table name injection**
   - `ExplorerScreen.kt`: `db.rawQuery("SELECT * FROM \"$name\" ...")` interpolates table name.
   - Risk: SQL injection if a crafted table name exists.
   - Fix: validate table names against `sqlite_master` whitelist.

3. **allowBackup=true**
   - Manifest enables backup, potentially exporting app-private recycle bin / settings / cached credentials.
   - Fix: set `android:allowBackup="false"` or configure backup rules.

4. **requestLegacyExternalStorage=true (deprecated)**
   - Legacy storage mode is discouraged; can bypass scoped storage expectations.
   - Fix: remove and rely on SAF/all-files access flows.

5. **AES key derivation uses PBKDF2 with 65536 iterations but password handling in UI**
   - Passwords are passed in plain strings and stored nowhere, but no strength checks.
   - Fix: enforce minimum password length; clear password fields; consider Keystore-backed keys.

6. **FTP server allows anonymous write access**
   - Local FTP server enables write permission for anonymous user.
   - Risk: any local network client can modify served folder.
   - Fix: disable anonymous write by default or require credentials.

7. **Biometric/device credential fallback**
   - App lock uses BIOMETRIC_WEAK | DEVICE_CREDENTIAL; acceptable but should ensure strong auth for sensitive operations.
   - Fix: prefer BIOMETRIC_STRONG where available.

### Medium
8. **FileProvider paths may expose sensitive directories**
   - Ensure `file_paths.xml` does not include root or private app dirs.

9. **Zip extraction path safety**
   - Most paths use containment checks, but verify all archive extractors (zip, rar, 7z, tar, gz) use canonical path checks.

10. **Recycle bin stores original paths and metadata in app-private storage**
    - Reasonable, but retention and purge should be enforced; currently purge uses configurable days.

## 2. Bugs / Correctness Issues

1. **Unsupported file open flow changed to dialog**
   - Previously called external open; now shows internal tools. Ensure `viewModel.open` fallback still works.

2. **Root tool dialog chmod/chown inputs are not validated**
   - Invalid octal/mode can fail silently.

3. **Volume label color fixed**
   - Explicit `onSurface` color added to VolumeCard title for dark mode.

4. **Image preview pinch-zoom state resets per page**
   - Scale/offset are local to each pager page; okay.

5. **Large file operations load entire file into memory**
   - `decryptFile`, `encryptFile` stream partially but `decryptFile` uses `readBytes()`; can OOM on large files.
   - `duplicate finder` hashes whole files; can be slow/memory heavy.

6. **Text editor syntax highlighting runs regex over entire text on every recomposition**
   - Can cause jank on large files.

7. **Process list parsing assumes PID in column 2**
   - `ps -A` output format varies by device; kill may target wrong PID.

## 3. RAM / Memory Usage

1. **Image thumbnails decode 120x120 bitmaps per grid item**
   - Lazy grid recycles but bitmaps may accumulate; consider LRU cache.

2. **Archive preview reads entries into memory (`readBytes`)**
   - Large entries can OOM.

3. **Storage analyzer recursively walks entire tree on IO thread**
   - Heavy CPU/IO; should be cancellable and show progress.

4. **Duplicate finder groups by size then hashes full files**
   - O(n) hashing; can be slow but memory okay if streamed.

5. **Hex/SQLite editors load up to 200 rows / 64KB chunks**
   - Reasonable.

6. **MediaPlayer/VideoView not always released on rotation (portrait locked)**
   - Portrait lock avoids rotation; okay.

## 4. Performance / Optimization

1. **Compose recomposition**
   - `visualFor` is now `@Composable`; okay.
   - Syntax highlighting rebuilds AnnotatedString on every filter; cache by text hash.

2. **File listing child counts computed in parallel**
   - Good, but `listFiles()` on root can be expensive.

3. **Date formatter cached**
   - Good.

4. **Notifications and operations**
   - OperationQueue uses coroutines; good.

5. **APK tooling (jadx/smali) is heavy**
   - Large memory footprint; consider on-demand loading.

## 5. Recommendations (Priority)

### Immediate
- Sanitize all root shell inputs.
- Disable allowBackup or configure rules.
- Remove legacy storage flag.
- Fix SQLite table name validation.
- Stream decrypt/encrypt fully (avoid readBytes).

### Short-term
- Add LRU image thumbnail cache.
- Make storage analysis cancellable with progress.
- Cache syntax highlighting results.
- Harden FTP server (no anonymous writes).

### Medium-term
- Add automated tests for file operations and root fallback.
- Add crash reporting/monitoring.
- Profile memory with Android Studio Profiler.
- Reduce APK size by splitting heavy decompiler deps.

## 6. Overall Assessment
- Feature set is broad and mostly functional.
- Security needs hardening around root command execution and backup.
- Memory risks are concentrated in archive handling and large-file operations.
- Performance is acceptable for typical use but can degrade on very large directories.
