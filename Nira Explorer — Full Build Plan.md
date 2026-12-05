# Nira Explorer — Full Build Plan

*A modern, dual-pane Android file manager with MT Manager's full feature set, rebuilt in Compose with fluid, physics-based animation throughout.*

Check off each box as a feature is actually built and working — this doc is meant to be your live progress tracker, not just a spec.

## Build Status

- **Built:** 2026-12-03 — `./gradlew :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.
- **Toolchain:** local SDK + Gradle live in `tooling/` (git-ignored); no Android Studio or system SDK was present.
- **Verified:** Kotlin compiles, Hilt/KSP code generation passes, resources link, APK packages. Installed on a OnePlus CPH2159 (Android 13) with `adb install -r` and cold-launched via `am start -W` in ~2.4 s with no crash in the crash buffer; All-Files-Access granted through `appops` for testing. Layout and interactions have not had a full visual review.
- **Icon set:** all UI and file-type icons are Coolicons (line/regular, MIT, Kryston Schwarze), generated into `CoolIcons.kt` as tintable Compose `ImageVector`s; no Material icons remain in the UI (see `THIRD_PARTY_NOTICES.md`).
- **Modern reference pass:** lavender gradient canvas with soft radial blobs; bold top app bar with dark logo tile, title/subtitle and search/grid/overflow icons; frosted glass path bar with home button, `volume › folder` trail and single/dual-pane toggle pill; panes are white shadowed 26 dp cards with a 40 dp storage tile, capacity line and gradient usage ring, highlight-only selected rows with plain colored file icons (no checkboxes; long-press or the row menu selects), `N items` sublabels and trailing dates; white floating bottom bar with labels and hairline dividers between New/Copy/Move/Delete (Share, Rename and Compress live in the header overflow Selection section, and each pane restores its persisted folder between launches with no single-pane switcher chips); the pane split handle is a 1.5 dp hairline in a 2 dp drag target; the top bar has a rounded `panel-left-open` drawer button (only when the drawer is enabled) and an optional 3-dot menu button (off by default); both the 3-dot dropdown and the drawer render the same shared option list (Interface: drawer + top bar menu toggles; View; Selection; Appearance; Recycle Bin; Refresh; About), and at least one of the two entry points always stays enabled; side drawer is a floating 30 dp-rounded card inset 12 dp below the status bar with an About row; the new-folder/file sheet is fully custom (segmented type switch, autofocus name field, helper copy, custom buttons).
- **UI pass:** all dropdowns (pane header menu, per-file menu) are custom rows with the shared rounded surface and custom switch; the storage card shows usage ring and opens a per-pane volume picker; back/refresh are rounded-rect icon buttons with nothing between them (breadcrumbs removed); the header menu has "Two panes" and "Action bar" toggles (single mode shows a pane selector); the action bar is an icon-only floating glass capsule (translucent gradient, hairline light border, soft shadow, rounded-rect press highlight) modelled on iOS 26's floating bar; panes stretch almost to the bottom; the per-pane tab strip was removed and pane two starts in Download when no SD card is mounted.
- **Known gaps inside ticked areas:** search is capped at 300 results; the Recycle Bin lives in app-private storage, so uninstalling the app discards it; tab state exists in the view model but the tab strip was removed from the pane UI at your request; spring motion is used for the divider, selection, execution bar and dialogs but not yet app-wide.

## Vision \& Design Language

- Pure Jetpack Compose (Material 3), no XML views, no WebView/Tauri shim — matches your Click and dialer projects' approach of fully custom components, nothing stock.
- Carry the same design family you've used on Click: Pinterest-style layout rhythm, Solar **linear** icon pack, monochrome base with an optional Monet dynamic-color accent, light mode by default with a sun/moon toggle for dark, no heavy borders or shadows.
- Every surface change animates with spring physics, not linear fades: list items reflow into place when files are added/removed/sorted, folders open with a shared-element zoom instead of a hard cut, swipe-to-delete follows the finger with elastic resistance and snaps back or commits, the active pane's divider glides rather than jumps.
- Floating, rounded bottom bar for primary actions (Copy/Move/Delete/Rename/Compress/Share — same slots MT Manager uses), with a moving selected-indicator like Click's navbar.

## Architecture \& Tech Stack

- Kotlin + Compose, MVVM, Kotlin Flow/StateFlow for state, Hilt for DI.
- **Storage access:** Storage Access Framework (SAF) for scoped-storage-safe access on Android 11+, the "All files access" (MANAGE\_EXTERNAL\_STORAGE) permission for true full-disk browsing, MediaStore for fast media indexing instead of raw directory walks.
- **Root layer:** libsu for su-shell commands and root file I/O; Shizuku as a no-root privileged-access fallback for people who won't root.
- **Archive engine:** Commons Compress + zip4j (zip), junrar (rar), XZ/7-Zip-JBinding (7z) — archives are exposed as a virtual filesystem node so you browse/preview *inside* them without fully extracting first.
- **Network:** SMBJ (SMB2/3 client for LAN shares), JSch (SFTP), Commons Net (FTP client), an embedded Apache MINA FTP server so the phone itself can act as a host.
- **Database tools:** a raw SQLite driver (not Room) so any .db file on disk opens directly as a spreadsheet-like grid.
- **App/APK tools:** PackageManager + PackageInstaller APIs; since an APK *is* a zip, the same archive engine reads its manifest/resources, plus apksig for re-signing.
- **Security:** Android Keystore-backed AES for the built-in encryptor, BiometricPrompt for the app lock.

---

## 1. Dual-Pane Explorer (the core)

How it runs: two independent browser instances share one screen, each with its own back-stack, path bar, selection set and sort order — exactly like Internal Storage vs SD Card in your screenshot. A draggable divider resizes the split; on narrow phones it collapses to one pane with a swipe or tab switch and re-expands on rotation or on tablets/foldables. Whatever's selected on one side becomes the source for an operation that targets wherever the other side is pointed, so a left→right copy never needs a folder-picker dialog.

- \[x\] Two independent panes with separate back-stacks \& path bars
- \[x\] Draggable, spring-animated divider (snaps to 50/50, remembers last ratio)
- \[ \] Auto-collapse to one pane + swipe/tab switch on narrow screens — intentionally removed: both panes stay visible at every width, with a compact layout on phones
- \[x\] Active-pane highlight, tap anywhere to switch focus
- \[ \] Cross-pane copy/move with a "flying file" transition between panes — copy/move works, transition pending
- \[ \] Optional synced-scroll mode for comparing mirrored folders
- \[ \] Multiple tabs per pane — tab state + VM actions exist, but the per-pane tab strip was removed at your request

## 2. Storage \& Permissions

How it runs: on launch the app requests All-Files-Access where available and falls back to a SAF document-tree pick per volume (needed for SD cards on most OEMs); a root toggle switches the active I/O backend from normal file APIs to libsu shell calls, which is what unlocks /system, /data and other protected paths.

- \[x\] Internal storage browsing
- \[ \] SD card / external volume browsing via SAF — volumes are detected and browsed through file APIs; SAF document-tree fallback pending
- \[x\] USB-OTG drive detection \& browsing (any micro-USB or USB-C mass-storage drive; volumes come from `StorageManager` with the drive's own label, e.g. "SanDisk Ultra", and hot-plug refreshes the list)
- \[ \] Root mode toggle (full filesystem, protected paths)
- \[ \] Shizuku fallback for privileged ops without root
- \[x\] Per-volume space-used ring (like the 41%/94% rings in MT Manager)

## 3. File Operations

How it runs: every copy/move/delete is queued as a background job with its own progress item (not a blocking dialog), so you can start a big copy and keep browsing; conflicts pop an inline resolve-card (skip/overwrite/rename/merge) instead of stacking alert dialogs. Deletes move to the Recycle Bin rather than being erased and offer a Restore snackbar.

- \[x\] Copy / move / delete / rename, single and batch
- \[x\] Background operation queue with per-job progress \& cancel
- \[x\] Conflict resolution (skip, overwrite, rename, merge folders)
- \[x\] Undo for delete (soft-delete, see Recycle Bin below)
- \[ \] Multi-select with long-press + drag-select gesture
- \[ \] New file / new folder from template — creation dialog is live; template presets pending
- \[ \] Checksum (MD5/SHA-1/SHA-256) + file compare

## 4. Archive Engine

How it runs: a zip/rar/7z/tar is mounted as a read-through virtual folder — opening it pushes a new path-bar entry and lets you navigate, preview and extract individual entries on demand, rather than unpacking the whole thing to a temp folder first.

- \[ \] Browse zip/rar/7z/tar in place, no full extraction required
- \[ \] Compress selection to zip/7z/tar.gz with password option
- \[ \] Extract here / extract to / extract each-to-own-folder
- \[ \] Partial extraction of selected entries only
- \[ \] Split-archive support (multi-volume zip/7z)

## 5. APK \& App Manager

How it runs: since an APK is a zip, the archive engine already reads its AndroidManifest and resources for the info panel; install/uninstall go through PackageInstaller, while "freeze" (disable without uninstalling) and batch actions use the root/Shizuku backend on apps you don't own.

- \[ \] Installed-apps list (user + system), sorted by name/size/install date
- \[ \] App info panel: permissions, signature, APK size breakdown
- \[ \] Export/backup APK (+ split APKs for App Bundles)
- \[ \] Batch install / batch uninstall
- \[ \] Freeze/disable \& re-enable (root/Shizuku)
- \[ \] Re-sign APK with a custom key

## 6. Built-in Editors

How it runs: text and hex editors operate on a memory-mapped chunked view so multi-MB files don't freeze the UI; the SQLite editor opens the raw .db file directly and renders each table as an editable grid with inline SQL query support.

- \[ \] Text/code editor with syntax highlighting \& line numbers
- \[ \] Find/replace, including regex
- \[ \] Hex editor with live ASCII column
- \[ \] SQLite database viewer/editor (browse tables, run raw SQL, edit cells)
- \[ \] Large-file streaming (no full load into memory)

## 7. Root Toolkit

How it runs: a permissions/owner editor reads and writes via `chmod`/`chown` through libsu; the process manager lists running processes from `/proc` (or `ps` via root) with kill/force-stop actions; a remount toggle flips `/system` between read-only and read-write for protected-partition edits.

- \[ \] File permission (rwx) \& owner/group editor
- \[ \] Running-process manager with kill/force-stop
- \[ \] /system remount read-write toggle
- \[ \] Bootloader/recovery-partition browsing (advanced, clearly warned)

## 8. Network \& Remote Access

How it runs: client connections (FTP/SFTP/SMB/WebDAV) are added once and saved, then appear as a mountable location in the path bar like any local folder; "local FTP server" spins up the embedded server so a desktop can connect to the phone over Wi-Fi without cables.

- \[ \] FTP client (connect to remote servers)
- \[ \] SFTP client
- \[ \] SMB/LAN share browsing (other phones/PCs on the network)
- \[ \] WebDAV client
- \[ \] Built-in local FTP server (phone as host, QR code to connect)
- \[ \] Saved-connections manager

## 9. Search, Bookmarks \& Tabs

How it runs: filename search is instant (indexed as you browse); content search streams through files in the background with a cancellable progress bar and jumps straight to the first match.

- \[x\] Filename search, scoped to current folder or whole volume — volume-wide recursive search with a result count and live progress
- \[ \] Content/text-inside-files search
- \[ \] Bookmarks / favorites bar
- \[ \] Recent files \& recent locations
- \[ \] Multiple tabs with drag-to-reorder
- \[x\] Sort by name/size/date/type, list and grid view toggle

## 10. Storage Analyzer \& Cleaner

How it runs: a coroutine-parallel recursive scan builds a size tree per folder, rendered as a tappable treemap you can drill into; the cleaner cross-references known cache/residual-file patterns (orphaned app cache, empty folders, thumbnails, .nomedia leftovers) and lists them for one-tap removal — nothing is auto-deleted without confirmation.

- \[ \] Treemap/pie visualizer of what's using space
- \[ \] Residual \& cache-file scanner with one-tap clean
- \[ \] Duplicate-file finder (by hash)
- \[ \] Empty-folder finder

## 11. Media \& Preview

How it runs: thumbnails come from MediaStore where possible (fast, cached) and fall back to on-device decoding for formats MediaStore skips; preview opens in a lightweight in-app viewer (pinch-zoom images, seekable video/audio) so you're not bounced to another app for a quick look.

- \[ \] Image preview with pinch-zoom
- \[ \] Video preview with scrubber
- \[ \] Audio preview with mini-player
- \[ \] Grid thumbnails for photo/video folders
- \[ \] "Open with" external-app fallback

## 12. Security

How it runs: the app lock gates the whole app (or just sensitive folders) behind BiometricPrompt; encryption wraps files in AES-256 via Android Keystore so the key never leaves secure hardware; deleted files move to an in-app Recycle Bin folder (a hidden storage location) before any real deletion, with an auto-purge-after-N-days setting.

- \[ \] Biometric/PIN app lock, optional per-folder lock
- \[ \] File/folder encryption \& decryption (AES-256)
- \[x\] Recycle Bin with restore + auto-purge timer
- \[ \] Hide/unhide files (.nomedia-aware)

## 13. Animation \& Interaction System (the "fluid" layer)

This is the part that makes it feel different from MT Manager rather than just a clone:

- \[x\] `LazyColumn`/`LazyVerticalGrid` with `animateItemPlacement` for every list — items slide into their new slot instead of popping when sorted/filtered/deleted
- \[ \] Shared-element transition when opening a folder/file (thumbnail or icon morphs into the detail view)
- \[ \] Spring-based (not linear) motion specs app-wide — selection scale bounce, FAB morph, bottom-bar reveal
- \[ \] Swipe gestures with elastic drag-resistance and velocity-based commit/cancel (delete, archive-shortcut)
- \[ \] Predictive back-gesture support (Android 14+) so back-swipe previews the parent folder before committing
- \[x\] Animated storage rings (like the 41%/94% circles) that count up on load
- \[ \] Haptic feedback tied to key gesture thresholds (selection, swipe-commit, drag-drop)

## 14. Settings \& Customization

- \[x\] Theme: light/dark toggle + Monet dynamic color
- \[ \] Icon pack swap (Solar linear as default)
- \[ \] Default start location, default view (list/grid)
- \[ \] Operation-queue notification preferences
- \[ \] Language/locale

---

## Suggested Build Phases

1. **MVP** — single-pane explorer, basic copy/move/delete/rename, internal + SD storage, list/grid view, dark/light theme, animated list.
2. **Dual-pane + queue** — second pane, draggable divider, background operation queue, bookmarks/tabs, search.
3. **Power tools** — archive engine, APK/app manager, text/hex editors, root toolkit.
4. **Network + database** — FTP/SFTP/SMB/WebDAV, local FTP server, SQLite editor.
5. **Polish** — storage analyzer, cleaner, duplicate finder, recycle bin, encryption, full animation/haptics pass, predictive back.

Each numbered feature section above doubles as that phase's checklist — tick items off in place as you land them, and this doc stays an accurate live status of the build.
