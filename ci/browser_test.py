#!/usr/bin/env python3
"""Uji AA Browser di emulator: halaman, bilah alamat, pencarian, overlay (geser, ketik, perkecil, tutup), suara."""
import json, re, subprocess, sys, time, glob, wave, struct, math
PKG = "aa.projek.browser"
RESULTS = []
def run(cmd, timeout=90):
    try:
        r = subprocess.run(cmd, shell=True, capture_output=True, text=True, timeout=timeout)
        return (r.stdout or "") + (r.stderr or "")
    except subprocess.TimeoutExpired:
        return "TIMEOUT"
def sh(cmd, timeout=90): return run("adb shell " + json.dumps(cmd), timeout)
def check(n, ok, d=""):
    RESULTS.append((n, ok)); print(f"RESULT {'PASS' if ok else 'FAIL'} | {n} | {d}", flush=True)
def info(m): print("INFO", m, flush=True)
def log(): return run("adb logcat -d -s AABR:I", 30)
def wait_log(pat, secs=25):
    end = time.time() + secs
    while time.time() < end:
        l = log()
        if re.search(pat, l): return True
        time.sleep(1.5)
    return False
def crashes():
    out = run("adb logcat -d -b crash", 30)
    return [l for l in out.splitlines() if "FATAL EXCEPTION" in l or (PKG in l and "Exception" in l)][:10]
def overlay_frame():
    dw = run("adb shell dumpsys window windows", 40)
    for m in re.finditer(r"Window\{[0-9a-f]+ u0 " + re.escape(PKG) + r"\}:(.*?)(?=\n  Window #|\Z)", dw, re.S):
        blk = m.group(1)
        f = re.search(r"\bframe=\[(\d+),(\d+)\]\[(\d+),(\d+)\]", blk)
        if f and "APPLICATION_OVERLAY" in blk: return tuple(int(f.group(i)) for i in range(1, 5))
    return None
def tone():
    w = wave.open("ci/site/tone.wav", "w"); w.setnchannels(1); w.setsampwidth(2); w.setframerate(22050)
    w.writeframes(b"".join(struct.pack("<h", int(12000 * math.sin(2 * math.pi * 440 * i / 22050))) for i in range(22050 * 2))); w.close()
tone()

run("adb root"); time.sleep(2); run("adb wait-for-device")
for k in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"): sh(f"settings put global {k} 0")
sh("settings put global hide_error_dialogs 1"); sh("input keyevent 3"); sh("input keyevent 82")
time.sleep(25); run("adb logcat -c")
print("INFO reverse:", run("adb reverse tcp:8080 tcp:8080").strip(), flush=True)
apk = glob.glob("app/build/outputs/apk/release/*.apk")[0]
info("ukuran APK (3 ABI tidak relevan, tanpa native): %s byte" % run(f"stat -c %s {apk}").strip())
check("APK terpasang", "Success" in run(f"adb install -r {apk}", 180), "")
sh(f"appops set {PKG} SYSTEM_ALERT_WINDOW allow"); sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
dens = int(re.search(r"(\d+)", sh("wm density")).group(1)) / 160.0
def dp(v): return int(v * dens)

# 1. buka halaman lewat intent VIEW (seperti dibuka dari aplikasi lain)
sh(f"am start -a android.intent.action.VIEW -d http://localhost:8080/index.html -n {PKG}/.MainActivity"); time.sleep(3)
check("Halaman web terbuka di browser", wait_log(r"PAGE_FINISHED http://localhost:8080/index.html"), "")
check("JavaScript halaman berjalan", wait_log(r"JS PAGE_OK index", 10), "")
check("Suara halaman diputar otomatis", wait_log(r"JS AUDIO_PLAYING", 15), "")

# 2. bilah alamat: ketuk kolom, ketik alamat, Enter
W, H = [int(x) for x in re.search(r"(\d+)x(\d+)", sh("wm size")).groups()]
urly = dp(4) + dp(20) + 40   # perkiraan tengah vertikal bilah alamat (di bawah status bar)
dump = run("adb shell uiautomator dump /sdcard/ui.xml", 40); run("adb pull /sdcard/ui.xml /tmp/ui.xml")
ux = open("/tmp/ui.xml", errors="replace").read() if True else ""
m = re.search(r'class="android.widget.EditText"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', ux)
if m: cx, cy = (int(m.group(1)) + int(m.group(3))) // 2, (int(m.group(2)) + int(m.group(4))) // 2
else: cx, cy = W // 2, urly
info(f"kolom alamat ditemukan={bool(m)} di {cx},{cy}")
run("adb logcat -c")
sh(f"input tap {cx} {cy}"); time.sleep(1.5)
sh("input keyevent KEYCODE_MOVE_HOME"); sh("input keyevent --longpress KEYCODE_DEL"); time.sleep(.5)
sh("input text localhost:8080/two.html"); time.sleep(1); sh("input keyevent 66")
check("Bilah alamat: ketik alamat lalu buka", wait_log(r"PAGE_FINISHED http://localhost:8080/two.html"), "")

# 3. teks biasa = pencarian
sh(f"input tap {cx} {cy}"); time.sleep(1.5)
sh("input keyevent KEYCODE_MOVE_HOME"); sh("input keyevent --longpress KEYCODE_DEL"); time.sleep(.5)
sh("input text foo%sbar"); time.sleep(1); sh("input keyevent 66"); time.sleep(3)
check("Teks biasa dianggap pencarian Google", "NAV https://www.google.com/search?q=foo+bar" in log(), "")

# 4. jendela overlay: buka tab baru lewat service
run("adb logcat -c")
sh(f"am start-foreground-service -n {PKG}/.OverlayService -a aa.projek.browser.SHOW --es url http://localhost:8080/index.html"); time.sleep(5)
check("Jendela overlay tampil", wait_log(r"OVERLAY_ADDED"), log()[-300:])
check("Halaman tetap termuat di dalam overlay", wait_log(r"PAGE_FINISHED http://localhost:8080/index.html", 20), "")
fr = overlay_frame(); info(f"frame overlay: {fr}")
check("Overlay terdaftar sebagai jendela sistem", fr is not None, "")
def saved():
    try: return json.loads(sh(f"cat /data/data/{PKG}/files/browser.json"))["ov"]
    except Exception as e: return {}
before = saved()
if fr:
    cx0, cy0 = fr[0] + dp(60), fr[1] + dp(17)
    sh(f"input swipe {cx0} {cy0} {cx0 - 120} {cy0 + 150} 500"); time.sleep(2)
after = saved(); info(f"geser: {before.get('x')},{before.get('y')} -> {after.get('x')},{after.get('y')}")
check("Overlay bisa digeser & posisinya tersimpan", bool(fr) and (abs(after.get("x", 0) - before.get("x", 0)) > .02 or abs(after.get("y", 0) - before.get("y", 0)) > .02), "")

# 5. mengetik alamat di overlay (jendela jadi fokus sementara)
fr = overlay_frame() or fr
run("adb logcat -c")
if fr:
    ux_, uy_ = fr[0] + dp(34) * 3 + dp(70), fr[1] + dp(34) + dp(18)
    sh(f"input tap {ux_} {uy_}"); time.sleep(2)
    editing = "OV_EDITING true" in log()
    sh("input keyevent KEYCODE_MOVE_HOME"); sh("input keyevent --longpress KEYCODE_DEL"); time.sleep(.5)
    sh("input text localhost:8080/two.html"); time.sleep(1); sh("input keyevent 66")
    check("Ketik alamat di overlay (jendela fokus lalu kembali tak-fokus)", editing and wait_log(r"PAGE_FINISHED http://localhost:8080/two.html") and wait_log(r"OV_EDITING false", 8), f"editing={editing}")
else:
    check("Ketik alamat di overlay (jendela fokus lalu kembali tak-fokus)", False, "tidak ada frame")

# 6. perkecil jadi gelembung, lalu kembalikan
fr = overlay_frame() or fr
run("adb logcat -c")
if fr:
    sh(f"input tap {fr[2] - dp(100)} {fr[1] + dp(17)}"); time.sleep(2)
    mini = "OV_MIN" in log(); f2 = overlay_frame(); info(f"frame gelembung: {f2}")
    small = bool(f2) and (f2[2] - f2[0]) < dp(80)
    check("Perkecil jadi gelembung", mini and small, f"mini={mini} small={small}")
    if f2: sh(f"input tap {(f2[0]+f2[2])//2} {(f2[1]+f2[3])//2}"); time.sleep(2)
    f3 = overlay_frame()
    check("Ketuk gelembung mengembalikan jendela besar", "OV_RESTORE" in log() and bool(f3) and (f3[2] - f3[0]) > dp(200), str(f3))
else:
    check("Perkecil jadi gelembung", False, ""); check("Ketuk gelembung mengembalikan jendela besar", False, "")

# 7. tutup overlay dari tombol ✕ -> kembali ke aplikasi, tidak crash
fr = overlay_frame() or fr
run("adb logcat -c")
if fr: sh(f"input tap {fr[2] - dp(20)} {fr[1] + dp(17)}"); time.sleep(3)
check("Tombol ✕ menutup overlay", "OV_CLOSED" in log() and overlay_frame() is None, "")
check("Tidak ada crash", not crashes(), "; ".join(crashes()))
fails = [n for n, ok in RESULTS if not ok]
print(f"TOTAL {len(RESULTS)} pemeriksaan, {len(RESULTS)-len(fails)} lulus, {len(fails)} gagal")
for n in fails: print("GAGAL:", n)
sys.exit(1 if fails else 0)
