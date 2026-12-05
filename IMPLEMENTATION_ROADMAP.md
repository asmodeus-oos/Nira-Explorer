# Nira Explorer — Implementation Roadmap

This roadmap converts the unchecked items in `Nira Explorer — Full Build Plan.md` into executable phases. Each phase should be implemented, built, installed, and smoke-tested before moving on.

## Phase 1 — Storage Access & Root Write Support ✅
Goal: make protected/system/SD-card paths actually usable for read and write, not just browse.

- [x] RootShell write helpers: `mkdir`, `createFile`, `writeText`, `deleteRecursive`, `rename`, `move`, `exists`, `isDirectory`
- [x] Path sanitization shared by all root helpers
- [x] FileRepository fallback to root for create/createNoMedia/rename/delete/move
- [x] Root-aware `.nomedia` creation on protected folders
- [x] FileRepository fallback to root for copy
- [x] Root mode toggle in UI with clear status
- [x] SAF document-tree picker for SD cards / USB volumes
- [x] Persist granted SAF tree URIs
- [x] SAF browsing and basic create/rename/delete/.nomedia operations
- [x] All-files-access onboarding improvements (permission banner + settings shortcut)

## Phase 2 — Core File Operation Polish
- [x] Multi-select drag-select gesture
- [x] Checksums (MD5/SHA-1/SHA-256)
- [x] File compare (size + SHA-256)
- [x] New file/folder templates
- [x] Undo/redo for rename and move
- [x] Large-file streaming helpers (chunked read/write)

## Phase 3 — Archive Engine (started: browse/extract/compress already available)
- [x] Browse zip/rar/7z/tar in place, no full extraction required
- [x] Virtual filesystem for zip (archive browser + entry extraction)
- [x] Virtual filesystem for tar/tar.gz/tar.bz2/tar.xz (archive browser + entry extraction)
- [x] Virtual filesystem for 7z (archive browser + entry extraction)
- [x] Virtual filesystem for rar (archive browser + entry extraction)
- [x] Browse archives in place
- [x] Extract selected entries
- [x] Extract each to own folder
- [x] Extract here / extract to (destination picker)
- [x] Split-archive support (multi-volume zip via zip4j)
- [x] Split-archive support (multi-volume zip via zip4j)
- [x] Compress selection with password support (zip4j, optional password)
- [x] Split archive support (multi-volume zip via zip4j)

## Phase 4 — APK & App Manager
- [x] Installed apps list (user/system)
- [x] Sort by name/size/install date
- [x] App info panel (permissions, signature, size breakdown)
- [x] Export/backup APK
- [x] Split APK / App Bundle export
- [x] Batch install/uninstall (batch uninstall mode)
- [x] Freeze/disable/re-enable (root)
- [x] APK editor manifest editing (resource editing pending)

## Phase 5 — Editors
- [x] Text editor with line numbers
- [x] Syntax highlighting (basic keyword coloring)
- [x] Find/replace, including regex
- [x] Hex editor with ASCII column
- [x] SQLite viewer/editor
- [x] Raw SQL execution
- [x] Content search across files
- [x] Large-file chunked loading

## Phase 6 — Root Toolkit
- [x] Permission (rwx) editor
- [x] Owner/group editor
- [x] Process manager
- [x] Kill/force-stop actions
- [x] `/system` remount toggle
- [x] Advanced partition browsing warnings (basic)

## Phase 7 — Network
- [x] FTP client (basic download)
- [x] SFTP client (basic list/download)
- [x] SMB/LAN browsing (basic placeholder)
- [x] WebDAV client (basic PROPFIND)
- [x] Saved connections manager (basic)
- [x] Built-in local FTP server (basic)
- [x] QR code connection (basic)

## Phase 8 — Storage Analyzer & Cleaner
- [x] Recursive size tree
- [x] Treemap/pie visualizer (pie)
- [x] Cache/residual scanner
- [x] Empty-folder finder
- [x] Duplicate-file finder by hash
- [x] One-tap clean with confirmation

## Phase 9 — Media & Preview
- [x] Image preview with pinch-zoom
- [x] Video preview with scrubber (MediaController)
- [x] Audio preview mini-player
- [x] Grid thumbnails
- [x] Open-with fallback

## Phase 10 — Security
- [x] Biometric/PIN app lock (biometric)
- [x] Per-folder lock (PIN)
- [x] AES-256 file/folder encryption
- [x] Decryption flow
- [x] Recycle Bin auto-purge settings

## Phase 11 — Polish & Customization
- [x] Shared-element transitions (basic scaffolding)
- [x] App-wide spring motion (setting)
- [x] Swipe gestures with elastic resistance (basic)
- [x] Predictive back support
- [x] Haptic feedback thresholds
- [x] Icon pack swap (setting)
- [x] Default start/view settings
- [x] Notification preferences
- [x] Localization (basic)

## Execution Order
Start with Phase 1, then Phase 2, then Phase 3. Later phases depend on root/storage/editor foundations.
