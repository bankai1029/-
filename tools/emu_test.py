#!/usr/bin/env python3
"""가상 폰(에뮬레이터)에서 앱을 실제로 눌러 보고 화면을 찍는 검사.
사용법: python3 tools/emu_test.py <apk> <결과 폴더>
앱이 한 번이라도 죽으면 실패로 끝난다."""
import os, re, subprocess, sys, threading, time

APK, OUT = sys.argv[1], sys.argv[2]
P = "com.bankai.claudechan"; W, H = 720, 1560   # 갤럭시와 같은 비율(384dp 폭)
os.makedirs(OUT, exist_ok=True); n = 0


def adb(*a, t=90, raw=False):
    r = subprocess.run(["adb", *a], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=t)
    return r.stdout if raw else r.stdout.decode("utf-8", "replace")
def sh(c, t=90): return adb("shell", c, t=t)
def shot(name, wait=0.0):
    global n
    time.sleep(wait); n += 1; b = subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=subprocess.PIPE, timeout=60).stdout
    open(f"{OUT}/{n:02d}_{name}.png", "wb").write(b); print("찍음", n, name, len(b), flush=True)
def tap(x, y): sh(f"input tap {int(x)} {int(y)}")
def nodes():
    for _ in range(4):
        sh("uiautomator dump /sdcard/u.xml"); x = adb("exec-out", "cat", "/sdcard/u.xml")
        if "<hierarchy" in x: break
        time.sleep(1.5)
    r = []
    for m in re.finditer(r"<node [^>]*>", x):
        g = lambda k: (re.search(k + r'="([^"]*)"', m[0]) or ["", ""])[1]
        b = [int(v) for v in re.findall(r"-?\d+", g("bounds"))]
        if len(b) == 4: r.append((g("text"), g("content-desc"), g("resource-id"), b))
    return r
def press(*names, wait=1.0, must=True):
    ns = nodes()
    for nm in names:
        for t, d, i, b in ns:
            if nm == t or nm == d or (nm.startswith("~") and (nm[1:].lower() in t.lower() or nm[1:].lower() in d.lower())):
                tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(wait); return True
    print("못 찾음", names, [x[0] or x[1] for x in ns if x[0] or x[1]][:40], flush=True)
    if must: shot("못찾음_" + re.sub(r"\W", "", names[0]))
    return False
def during(cmd, name, after):
    th = threading.Thread(target=lambda: sh(cmd)); th.start(); shot(name, after); th.join()


subprocess.run(["adb", "wait-for-device"], timeout=400)
for _ in range(200):
    if sh("getprop sys.boot_completed").strip() == "1": break
    time.sleep(3)
api = int(sh("getprop ro.build.version.sdk").strip()); print("API", api, flush=True)
sh(f"wm size {W}x{H}"); sh("wm density 300"); sh("settings put system screen_off_timeout 1800000"); sh("svc power stayon true"); sh("settings put global development_settings_enabled 1")
adb("root"); time.sleep(3); subprocess.run(["adb", "wait-for-device"], timeout=60); time.sleep(20)
sh("input keyevent 82"); sh("wm dismiss-keyguard"); print(adb("install", "-r", APK, t=240), flush=True)
sh(f"appops set {P} SYSTEM_ALERT_WINDOW allow"); sh("logcat -c")
if api >= 33: sh(f"pm grant {P} android.permission.POST_NOTIFICATIONS")

# 앱 화면
print(sh(f"am start -W -n {P}/.MainActivity"), flush=True); shot("home_first", 9); shot("home_idle", 12)
ppm = 0
tap(W * .36, H * .25); shot("tap_head", 3.0)
during(f"input swipe {int(W*.30)} {int(H*.20)} {int(W*.44)} {int(H*.20)} 3500", "pat", 2.2); shot("pat_after", 2.5)
press("신발 벗기"); shot("shoes_off", 3); press("신발 신기", must=False)
press("대화하려면 Gemini 키 넣기", "~Gemini"); shot("key_sheet", 1.5)
press("여기에 키 붙여넣기"); sh("input text test-key-not-real"); time.sleep(1); shot("key_typing", .5); press("확인하고 저장"); shot("key_bad", 6)
sh("input keyevent 4"); time.sleep(1); sh("input keyevent 4"); time.sleep(1)
sh(f"am start -n {P}/.MainActivity"); time.sleep(2)

# 설정
press("설정"); shot("settings1", 1.5); sh(f"input swipe 360 1300 360 400 400"); shot("settings2", 1.2); sh("input swipe 360 1300 360 400 400"); shot("settings3", 1.2); sh("input swipe 360 1300 360 300 300"); shot("settings4", 1.2)
press("메뉴에 넣을 앱"); shot("app_picker", 4); press("~Settings", "~설정", must=False); press("~Clock", "~Phone", must=False); shot("app_picked", .5); press("완료"); shot("settings5", 1.5); sh("input keyevent 4"); shot("home_apps", 2)

# 배경화면 자리 정하기
press("배경화면"); shot("place_ask", 6); press("사진 없이 할게요"); sh(f"input swipe {int(W*.5)} {int(H*.6)} {int(W*.36)} {int(H*.63)} 700"); shot("place_moved", 2)
press("배경화면으로 설정"); shot("wall_preview", 8)
press("Set wallpaper", "~set wallpaper", "Apply", "~set", must=False); shot("wall_menu", 2); press("Home screen", "~home screen", "~home", must=False); time.sleep(3)
sh("input keyevent 3"); shot("wall_home", 5); tap(W * .36, H * .42); shot("wall_tap", 3)

# 화면에 띄우기
sh(f"am start -n {P}/.MainActivity"); time.sleep(3); press("화면에 띄우기"); shot("float_on", 7); shot("float_on2", 9)
size = 250 * 300 / 160; fx, fy = W * .84, H * .86; m = size / 1.8
tap(fx, fy - 1.0 * m); shot("float_menu", 2.2)
press("신발 벗기", must=False); shot("float_shoes", 3)
during(f"input swipe {int(fx)} {int(fy-.55*m)} {int(W*.30)} {int(H*.55-.55*m)} 2600", "float_drag", 1.6); shot("float_dropped", 2.5)
fx, fy = W * .30, H * .55
tap(fx, fy - 1.0 * m); shot("float_menu_left", 2.2); press("말 걸기", must=False); shot("float_talk_nokey", 2.5)

# 시험용 키를 넣어 입력칸 확인 (가짜 키라서 답은 오류 대사가 정상)
f = f"/data/data/{P}/shared_prefs/claudechan.xml"; x = sh(f"cat {f}")
if "<map" in x:
    sh(f"am force-stop {P}"); x = x.replace("</map>", '<string name="key">test-key-not-real</string></map>'); open("/tmp/p.xml", "w").write(x)
    own = sh(f"stat -c %u:%g {f}").strip(); adb("push", "/tmp/p.xml", f); sh(f"chown {own} {f}; restorecon {f}")
    sh(f"am start -n {P}/.MainActivity"); shot("home_key", 6)
    press("클로드짱에게 할 말"); shot("home_keyboard", 3); sh("input text hello"); press("보내기"); shot("home_asking", .3); shot("home_answer", 5)
    if press("화면에 띄우기", must=False): pass
    time.sleep(5); tap(fx, fy - 1.0 * m); time.sleep(1.5); press("말 걸기", must=False); shot("float_input", 3); sh("input text hi"); press("보내기", must=False); shot("float_answer", 5)

# 배터리·가로 화면
sh("dumpsys battery unplug"); time.sleep(1); sh("dumpsys battery set level 9"); shot("float_low", 4); sh("dumpsys battery reset")
sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1"); sh("am start -a android.settings.SETTINGS"); shot("landscape_hidden", 5); sh("settings put system user_rotation 0"); shot("portrait_back", 4); sh("input keyevent 3"); time.sleep(2)

mem = sh(f"dumpsys meminfo {P}"); open(f"{OUT}/meminfo.txt", "w").write(mem); print("\n".join(l for l in mem.splitlines() if re.search(r"TOTAL|Graphics|Native Heap|EGL|GL ", l)), flush=True)
open(f"{OUT}/top.txt", "w").write(sh("top -b -n 2 -d 3 | head -60")); open(f"{OUT}/windows.txt", "w").write(sh("dumpsys window windows"))
log = adb("logcat", "-d", t=60); open(f"{OUT}/logcat.txt", "w").write(log); crash = adb("logcat", "-d", "-b", "crash"); open(f"{OUT}/crash.txt", "w").write(crash)
mine = [l for l in log.splitlines() if "claudechan" in l and re.search(r" [EWF] ", l)]; print("\n".join(mine[-60:]), flush=True)
if re.search(P + r"|libchara", crash) or re.search(r"ANR in " + P, log): print(crash[-6000:]); sys.exit("앱이 죽었거나 멈췄음")
print("끝: 문제없음")
