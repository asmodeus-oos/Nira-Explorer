# Nira Explorer — Generic Components Report

Inventory of shared UI building blocks, their API and where they are used. Updated after the Coolicons migration, floating drawer, About page and custom create dialog.

## 1. Design tokens

| Token | Location | Notes |
|---|---|---|
| Colour schemes (light/dark) | `ui/theme/Theme.kt` | Lavender light canvas `#E9EDFB`, white surfaces, indigo primary `#4B5CF5`, violet secondary; dark scheme separate. Optional Monet via `dynamicColor`. |
| Typography | `ui/theme/Theme.kt` | SansSerif; title 22 sp, titleMedium 16 sp, body 15/13 sp, label 11 sp. |
| Shapes | `ui/theme/Theme.kt` | 10/14/20/26/32 dp rounded corners. |
| Backdrop | `ExplorerScreen.kt → NiraBackdrop` | Vertical lavender wash + three radial colour blooms. |
| Icon set | `ui/icons/CoolIcons.kt` | 41 Coolicons line icons as tintable `ImageVector`s, generated from the MIT SVG set. |

## 2. Public reusable components

### `ui/components/Menus.kt` — custom menu system

| Component | Signature / purpose |
|---|---|
| `NiraMenu(expanded, onDismissRequest, content)` | Rounded 22 dp elevated popup; no stock DropdownMenu styling. Used by the header overflow and every per-file 3-dot menu. |
| `NiraMenuHeader(text)` | Small uppercase section label inside a menu. |
| `NiraMenuItem(label, icon, enabled, destructive, onClick)` | 44 dp row with icon tile, label, optional red destructive tint. |
| `NiraMenuToggle(label, icon, checked, onToggle)` | Menu row with icon plus `NiraSwitch`. |
| `NiraMenuDivider()` | Hairline separator with vertical padding. |
| `NiraSwitch(checked, onCheckedChange)` | Custom spring-animated switch (no Material Switch) with sliding thumb and track colour animation. |

Used in: header overflow (view/appearance/selection/about), file menus, volume picker.

### `ui/components/Controls.kt` — shared controls

| Component | Signature / purpose |
|---|---|
| `StorageRing(fraction, diameter, strokeWidth, modifier)` | Sweep-gradient usage ring with percentage label, animated fraction via spring. |
| `SelectionCircle(selected, onClick, modifier, size)` | Animated circular checkbox used in rows, grid cards and the list header. |
| `visualFor(item): FileVisual` | Maps extension → Coolicon + colour (folder/image/video/audio/archive/apk/pdf/code/text/file). |
| `FileTypeBadge(item, size)` | Tinted rounded square with the file-type icon. |
| `ActionSpec(label, icon, enabled, onClick)` | Data class describing one bottom-bar action. |
| `BottomActionBar(actions, modifier)` | White floating 26 dp capsule, equal-width slots, icon + label, hairline dividers, spring press highlight. Currently New / Copy / Move / Delete. |
| `ActionItem` (private) | One bottom-bar slot: press scale, fill highlight, icon + caption. |

### `ui/icons/CoolIcons.kt`

`object CoolIcons` with lazy `ImageVector` properties: `Menu`, `Search`, `GridView`, `ViewList`, `MoreVert`, `DarkMode`, `Palette`, `Refresh`, `ArrowBack`, `Home`, `Smartphone`, `VerticalSplit`, `Storage`, `SdCard`, `Folder`, `FolderOpen`, `FolderZip`, `ContentCopy`, `DriveFileMove`, `DeleteOutline`, `Edit`, `Share`, `Add`, `Close`, `Check`, `CheckCircle`, `ArrowDropDown`, `ArrowUpward`, `ArrowDownward`, `Restore`, `ErrorOutline`, `ExpandMore`, `Image`, `Movie`, `MusicNote`, `Android`, `PictureAsPdf`, `Description`, `InsertDriveFile`, `Code`, `Info`.

All paths are black strokes so `Icon(tint = …)` recolours them.

## 3. Pane components (`ui/PaneView.kt`)

| Component | Visibility | Purpose |
|---|---|---|
| `PaneView(pane, active, …callbacks)` | public | Whole pane card: shadowed 26 dp surface, breadcrumb row, storage card, list header, content. |
| `FileAction` enum | public | RENAME / COMPRESS / SHARE / DELETE / TOGGLE_SELECT dispatched from file menus. |
| `BreadcrumbRow(onBack, onRefresh)` | private | Back and Refresh square icon bubbles with empty middle. |
| `IconBubble(icon, description, onClick)` | private | 30 dp tinted rounded-rect icon button. |
| `VolumeCard(pane, compact, onClick)` | private | Storage tile, volume name, chevron, used/total, gradient ring; opens volume picker. |
| `SearchStatusBar(pane, onClear)` | private | Search inbox/result counter with Clear. |
| `ListHeader(pane, compact, onSort, onSelectAll)` | private | Select-all circle + Name/Size sort labels. |
| `SortLabel(label, selected, ascending, onClick)` | private | Sort header label with direction arrow. |
| `PaneContent(…)` | private | Loading / error / empty / list / grid switcher with bottom content padding. |
| `FileRow(item, selected, selectionMode, compact, …)` | private | Check circle, coloured file icon, name, item count/size, date, 3-dot menu, selected tint. |
| `FileGridCard(item, selected, compact, …)` | private | Grid tile with badge, selection overlay and two-line name. |

## 4. Screen-level components (`ui/ExplorerScreen.kt`)

| Component | Purpose |
|---|---|
| `ExplorerScreen` | Root: drawer, header, path bar, panes, action bar, dialogs, snackbars. |
| `ExplorerPane` | Wires a `PaneState` + callbacks to `PaneView`. |
| `PathBar` | Frosted path trail (home → volume › folders) and single/dual pane toggle pill. |
| `PaneModeToggle` | One thumb in the pane-mode pill. |
| `Header` | Logo tile, title/subtitle, search, list/grid, overflow menu (view, selection actions, appearance, bin, refresh, about). |
| `PermissionBanner` | All-Files-Access prompt card. |
| `PaneDivider` | Draggable 8 dp hit area with a 2 dp centre handle for split resizing. |
| `SelectionPill` | “N selected · size” chip with clear action. |
| `OperationsPill` | First running operation with spinner; opens operations sheet. |
| `OperationsSheet` | Modal bottom sheet listing queued/running/finished transfers with cancel. |
| `OperationRow` | One transfer row with progress and cancel. |
| `VolumeDrawer` | Floating drawer content: volumes, theme switches, About, version. |
| `DrawerSetting` | Label + `NiraSwitch` row. |
| `CreateDialog` + `CreateTypeTab` | Custom new file/folder sheet: icon-led header, folder/file segmented control, inline name field with autofocus, helper text, cancel/create buttons. |
| `TextPromptDialog` | Rename prompt (still Material AlertDialog). |
| `AboutDialog` + `AboutFeature` | Custom About page: gradient header, version, feature list, credits, close button. |

## 5. Dialog inventory

| Dialog | Style | Notes |
|---|---|---|
| `CreateDialog` | Fully custom | New folder/file, no Material chips or text fields. |
| `AboutDialog` | Fully custom | Full-width page-style dialog. |
| `TransferConflictDialog` + `ConflictOption` | Custom sheet + custom option cards | Keep both / Skip / Overwrite / Merge, applied to the whole batch. |
| `RecycleBinDialog` + `BinRow` | Custom | Restore / permanent delete / empty; 30-day purge note. |
| `VolumePickerDialog` | Custom | Per-pane Internal/device-root/SD picker. |
| `TextPromptDialog` | Material `AlertDialog` | Candidate for restyling to match `CreateDialog`. |
| `OperationsSheet` | Material `ModalBottomSheet` | Hosts `OperationRow`s. |

## 6. Gaps / extraction candidates

1. `IconBubble`, `DrawerSetting`, `CreateTypeTab`, `AboutFeature` are private duplicates-in-waiting; move them into `ui/components` if reused.
2. `TextPromptDialog` still uses stock Material components while create/about are custom.
3. `FileTypeBadge` and `visualFor` share colours hard-coded in `Controls.kt`; could move to theme tokens for Monet-aware file colours.
4. `NiraBackdrop` blobs are static; could accept a strength parameter for other screens.
