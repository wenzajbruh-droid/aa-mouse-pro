# Recon map: "Nebula Mouse Pro" (Android mouse/keyboard mapper)

Sources: two screen recordings supplied by the user (their own device, app v1.2.8, Android 13).
- Video A (landscape, 76 s): in-game overlay: keymap editor, settings dialogs, resolution scale, monitoring info.
- Video B (portrait recording of a rotated landscape UI, 119 s): permissions, main app, add game, activation (Shizuku / Wireless Debugging), account/plans, settings.
No account, code, network traffic or private API was touched. Frames kept as reference only in `replica/screens/` (never shipped).

## 1. Scope
- **App / platform:** Nebula Mouse Pro, Android. Lets you play touch games with mouse + keyboard by overlaying a keymap on the game and injecting touch events through a privileged service (Shizuku or Wireless Debugging).
- **Core loop:** add a game -> activate the service -> start the game -> edit keymap on top of it (joystick, FPS look, tap, keyboard typing) -> play with mouse/keyboard.
- **Who for:** the user's own use / niche product (decision still open, see Next step).

## 2. Screens
| ID | Screen | How you get there | Purpose | Key components | States seen |
|---|---|---|---|---|---|
| S01 | Permission gate: overlay | first launch | ask "display over other apps" | vertical card, "Berikan Izin" button | pending |
| S02 | Permission gate: notifications | after S01 | ask notification permission | same card | pending |
| S03 | OS: display-over-apps / modify-system-settings | from S01 | system page (not app UI) | app list, toggles | off / on |
| S04 | Home: Mulai Game (empty) | tab "Mulai Game" | list of added games | side rail, "Tambah Game", empty message, 2 status chips ("Tidak tersambung"), credit chip, device-id chip | empty |
| S05 | Add game | "Tambah Game" | pick an installed game | search, installed-game list | list, search |
| S06 | Home with game | after add | game tile + start | game tile (icon, name) | filled |
| S07 | Game launch panel | tap tile | start the game | package name, tabs Home / Grafis, slide-to-start control | Home, Grafis "device not supported (needs ANGLE)" |
| S08 | Activation (Aktivasi) | chip / status | start the privileged service | "Mulai via Wireless Debugging" (Start / Pairing / Instruksi), "Mulai via Shizuku", connecting spinner | idle, connecting, error "Failed to load status", connected (timer, PID, UID, VER) |
| S09 | Pairing helper | Pairing | enter 6-digit pairing code from OS notification | notification inline reply, success message | searching, found, entering, success |
| S10 | Account (Akun Saya) | tab | device info, license, plans | device info (model, Android, ABI), license "Free", 3 plan cards, feature list, "Beli sekarang", credit 0/100 | loaded, load-failed |
| S11 | Settings (Pengaturan) | tab | app settings | Pengaturan Input, Setelan dasar, Pengaturan Tambahan, Dukung Kami (WhatsApp / Discord / TikTok), Bahasa | default |
| S12 | Input settings | S11 | choose input mode | mode list: Kompatibilitas / Virtual / Hybrid, on/off, "Reset Normal" | each mode |
| S13 | In-game overlay menu | floating button in game | quick tools | tiles: Edit Keymap, Profil Keymap, Pengaturan Mouse, Macro (locked), Pengaturan Keymap, Skala Resolusi, + more | open |
| S14 | Keymap editor | Edit Keymap | place and tune controls on top of the game | top bar + / x / check, element picker, inspector (name, delete, gear, nudge arrows, size slider), crosshair guides with live coordinates | empty, placing, selected |
| S15 | Element picker | "+" | choose control type | Joystick, FPS Look, Lihat Bebas, Mengetik Keyboard, Sentuh, Macro (locked) | open |
| S16 | Joystick settings | gear on joystick | size, position | Analog 1, size slider -/+ | default |
| S17 | FPS Look settings | gear | camera by mouse | trigger "Assign", Sensitivity Y, Sensitivity X, Akselerasi, Tutup / Simpan | unassigned, listening ("Tekan tombol sekarang"), assigned |
| S18 | Typing keyboard settings | gear | open the OS keyboard with a key | Assign, "Mengetik Otomatis" toggle, Tutup / Simpan | unassigned, listening |
| S19 | Tap target settings | gear on Sentuh | tap behaviour | trigger, mode chips Hold / Tap / Repeat Tap / Double Tap / Release Tap, Interval Tap ms, Duration Tap ms, VIP-limit note, Batal / Simpan | one layout per mode |
| S20 | Resolution scale | overlay tile | change device resolution/DPI for the game | width, height, DPI (400), "use recommended DPI" toggle, Reset / Batal / Simpan, numeric keypad | default, editing |
| S21 | Monitoring info | settings | on-screen performance overlay | master toggle, style chips, refresh rate (Rendah / Sedang / Tinggi), CPU toggle, RAM toggle, Batal; FPS readout on the game | on |

## 3. Flows
- **F01 First run:** S01 -> S03 -> S02 -> S04. Edge: user denies permission (card stays).
- **F02 Add and start a game:** S04 -> S05 (search) -> S06 -> S07 -> start. Edge: service not connected -> S08. Happy path: 5 taps.
- **F03 Activate service:** S08 -> pick Wireless Debugging -> Start -> (OS developer options) -> Pairing -> S09 enter code -> "Pairing berhasil". Edge: pairing not found, wrong code, status load failure. Shizuku branch: S08 -> Mulai via Shizuku.
- **F04 Build a keymap:** S13 -> S14 -> "+" -> S15 -> place control -> nudge/size -> gear -> assign key (S17 / S18 / S19) -> Simpan -> check to save. Edge: key already used, cancel with x.
- **F05 Tune resolution:** S13 -> S20 -> type numbers -> Simpan / Reset.
- **F06 Turn on monitoring:** S11 or S13 -> S21 -> toggles.
- **F07 Choose input mode:** S11 -> S12.
- **F08 Upgrade plan:** S10 -> pick plan -> "Beli sekarang".

## 4. Components
Side-rail tabs (vertical, active = filled green), mint pill primary button, ghost button, round icon button, toggle, chips/segmented control (3 to 5 options), slider with -/+ steppers, key-assign button with listening state, dialog panel with title + Batal/Simpan, floating toolbar (+ / x / check), tile grid (icon + label, locked variant with lock badge), status chip (Tidak tersambung / Tersambung), info chip (credit, device id), plan card (selectable), game tile, search field, empty state, list rows with toggle, numeric field, toast / inline error with retry, on-screen FPS badge, crosshair guide lines.

## 5. Inferred data model
- **Game:** id, package_name, name, icon, active_profile_id, created_at. *(evidence S05-S07, high)*
- **Keymap profile:** id, game_id, name, elements[], resolution_ref. *(S13 "Profil Keymap", medium)*
- **Element:** id, type (joystick | fps_look | free_look | keyboard_type | tap | macro), x, y, size, trigger_key, params json. *(S14-S19, high)*
  - fps_look params: sens_x, sens_y, acceleration. tap params: mode, interval_ms, duration_ms. keyboard_type params: auto_type. joystick: size.
- **ResolutionScale:** width, height, dpi, use_recommended_dpi. *(S20, high)*
- **Settings:** input_mode (compat | virtual | hybrid), language, monitoring {enabled, style, refresh, cpu, ram}. *(S11, S12, S21, medium)*
- **Service state:** connected, uptime, pid, uid, version. *(S08, high)*
- **Account/License:** plan (free | 1m | 3m | 1y), credit (0/100), device_id, device_info. *(S10, medium)*
Guesses: macro block format, profile sharing, how credit is earned.

## 6. Feature matrix
See `replica/features.csv`.

## 7. What cannot be cloned
- Injecting real touch events into other apps and overlaying other apps (needs a native privileged Android service: Shizuku / ADB). A web page cannot do this.
- Changing the device resolution / DPI of the phone.
- The original brand, logo, icon, name, "By Hempeex" credit, copy text, and any game art or game icons shown in the videos (third-party licensed).
- The paid-plan backend, credit system and licence checks (needs the owner's server and payment partner).
- The game list from the phone's installed apps (a web page cannot read it).

## 8. Size
- Screens: 21 (3 are Android OS pages, so 18 to build). Flows: 8. Entities: 7.
- Hard parts: (1) privileged input injection + overlay (native only); (2) activation via Wireless Debugging pairing; (3) low-latency mouse-to-touch mapping with FPS look.
- **Size:**
  - Web prototype of the whole UI + a working keymap editor and mouse/keyboard tester in a browser: **S-M**.
  - Real Android app (Kotlin + Shizuku, overlay service): **L**.
