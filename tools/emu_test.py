#!/usr/bin/env python3
"""가상 폰(에뮬레이터)에서 앱을 실제로 눌러 보고 화면을 찍는 검사.
사용법: python3 tools/emu_test.py <apk> <결과 폴더>
앱이 한 번이라도 죽으면 실패로 끝난다."""
import io, json, os, re, subprocess, sys, threading, time, urllib.request
from PIL import Image, ImageDraw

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
    open(f"{OUT}/{n:02d}_{name}.png", "wb").write(b); print("찍음", n, name, len(b), flush=True); return Image.open(io.BytesIO(b)).convert("RGB")
bad = []
def seen(im, name, box):
    """머리카락 색이 보이는지로 캐릭터가 그려졌는지 확인"""
    c = im.crop([int(v) for v in box]); px = c.getdata(); k = sum(1 for r, g, b in px if 165 < r < 235 and 85 < g < 150 and 60 < b < 120 and r - b > 70) / max(1, len(px)); print("보임" if k > .03 else "안 보임!", name, f"{k:.3f}", flush=True)
    if k <= .03: bad.append(name)
def window(title):
    """떠 있는 창의 자리 [x0, y0, x1, y1]"""
    x = sh("dumpsys window windows")
    for m in re.finditer(r"Window #\d+ Window\{\S+ \S+ ([^}]*)\}:(.*?)(?=\n  Window #|\Z)", x, re.S):
        if m[1] == title and "mViewVisibility=0x0" in m[2]:
            q = re.search(r"(?:mFrame|\bframe)=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", m[2])
            if q: return [int(v) for v in q.groups()]
def menu(i):
    """메뉴의 i번째 단추를 누름"""
    b = window("클로드짱 메뉴")
    if not b: print("메뉴 없음", flush=True); return False
    c = 42 * 300 / 160; cols = max(1, round((b[2] - b[0] - 15) / c)); tap(b[0] + 7.5 + (i % cols + .5) * c, b[1] + 7.5 + (i // cols + .5) * c); time.sleep(1); return True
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
def body():
    """떠 있는 클로드짱의 발 위치"""
    b = window("클로드짱") or [0, 0, W, H]; return (b[0] + b[2]) / 2, b[3] - .07 * m
def head(): x, y = body(); return (x - .2 * m, y - 1.8 * m, x + .2 * m, y - 1.35 * m)
def prefs(**kv):
    """앱을 끄고 설정 파일을 직접 고침"""
    f = f"/data/data/{P}/shared_prefs/claudechan.xml"; sh(f"am force-stop {P}"); x = sh(f"cat {f}")
    if "<map" not in x: print("설정 파일을 못 읽음", x[:200], flush=True); return False
    for k, v in kv.items():
        x = re.sub(rf'\s*<(?:string|int|float|boolean|long) name="{k}"(?:[^>]*/>|>[^<]*</string>)', "", x)
        t = f'<string name="{k}">{v}</string>' if isinstance(v, str) else f'<{"boolean" if isinstance(v, bool) else "int" if isinstance(v, int) else "float"} name="{k}" value="{str(v).lower()}" />'
        x = x.replace("</map>", t + "</map>")
    open("/tmp/p.xml", "w").write(x); own = sh(f"stat -c %u:%g {f}").strip(); adb("push", "/tmp/p.xml", f); sh(f"chown {own} {f}; restorecon {f}"); return True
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

# 배경으로 쓸 사진 하나 만들어 넣기
im = Image.new("RGB", (W, H)); d = ImageDraw.Draw(im)
for y in range(H): d.line((0, y, W, y), fill=(int(120 + 110 * y / H), int(170 + 40 * y / H), int(215 - 30 * y / H)))
d.ellipse((470, 220, 610, 360), fill=(255, 246, 220)); d.polygon([(0, H), (0, 1050), (260, 900), (520, 1080), (W, 960), (W, H)], fill=(96, 138, 118)); d.polygon([(0, H), (0, 1250), (380, 1130), (W, 1290), (W, H)], fill=(70, 104, 92))
im.save("/tmp/bg.png"); sh("mkdir -p /sdcard/Pictures"); adb("push", "/tmp/bg.png", "/sdcard/Pictures/bg.png"); sh("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/bg.png")

# 앱 화면
print(sh(f"am start -W -n {P}/.MainActivity"), flush=True); i = shot("home_first", 9); seen(i, "앱 화면", (W * .16, H * .14, W * .56, H * .40)); shot("home_idle", 12)
tap(W * .36, H * .25); shot("tap_head", 3.0)
during(f"input swipe {int(W*.30)} {int(H*.20)} {int(W*.44)} {int(H*.20)} 3500", "pat", 2.2); shot("pat_after", 2.5)
press("신발 벗기"); shot("shoes_off", 3); press("신발 신기", must=False)
press("대화하려면 Gemini 키 넣기", "~Gemini"); shot("key_sheet", 1.5)
press("여기에 키 붙여넣기"); sh("input text test-key-not-real"); time.sleep(1); shot("key_typing", .5); press("확인하고 저장"); shot("key_bad", 6)
sh("input keyevent 4"); time.sleep(1); sh("input keyevent 4"); time.sleep(1)
sh(f"am start -n {P}/.MainActivity"); time.sleep(2)

# 설정
press("설정"); shot("settings1", 1.5); sh(f"input swipe 360 1300 360 400 400"); shot("settings2", 1.2); sh("input swipe 360 1300 360 400 400"); shot("settings3", 1.2); sh("input swipe 360 1300 360 300 300"); time.sleep(1)
press("도시"); time.sleep(1); press("예: 서울", must=False); sh("input text Seoul"); time.sleep(1); shot("city", .5); press("저장"); shot("weather", 6)
press("메뉴에 넣을 앱"); time.sleep(3); press("~Clock", must=False); press("~Camera", must=False); shot("app_picked", .5); press("완료"); time.sleep(1); sh("input keyevent 4"); shot("home_apps", 2)

# 배경화면 자리 정하기
press("배경화면"); shot("place_ask", 6); press("사진 고르기"); shot("photo_picker", 5); (press("~Photo taken", must=False, wait=3) if api >= 33 else (sh(f"input swipe {int(W*.12)} {int(H*.49)} {int(W*.12)} {int(H*.49)} 90"), time.sleep(3)))
if any("RECENT IMAGES" in x[0] for x in nodes()): print("옛 파일 고르기 창에서 못 골라서 사진 없이 진행", flush=True); sh("input keyevent 4"); time.sleep(2)
i = shot("place_photo", 2); seen(i, "자리 정하기", (W * .3, H * .30, W * .7, H * .55)); sh(f"input swipe {int(W*.5)} {int(H*.6)} {int(W*.36)} {int(H*.63)} 700"); shot("place_moved", 2)
press("배경화면으로 설정"); shot("wall_preview", 8)
press("Set wallpaper", "~set wallpaper", "Apply", "~set", must=False); time.sleep(2); press("Home screen", "~home screen", "~home", must=False); time.sleep(3)
sh("input keyevent 3"); i = shot("wall_home", 6); seen(i, "배경화면", (W * .14, H * .34, W * .60, H * .52)); tap(W * .36, H * .42); shot("wall_tap", 3)

# 화면에 띄우기
sh(f"am start -n {P}/.MainActivity"); time.sleep(3); press("화면에 띄우기"); i = shot("float_on", 6); m = 250 * 300 / 160 / 1.8; seen(i, "띄우기", head()); print("창", window("클로드짱"), window("클로드짱 말풍선"), flush=True); shot("float_on2", 9)
fx, fy = body(); tap(fx, fy - 1.25 * m); shot("float_menu", 2.2); menu(4); shot("float_shoes", 3)
during(f"input swipe {int(fx)} {int(fy-.55*m)} {int(W*.30)} {int(H*.55-.55*m)} 2600", "float_drag", 1.6); shot("float_dropped", 2.5)
fx, fy = body(); print("옮긴 자리", int(fx), int(fy), "목표", int(W * .30), int(H * .55), flush=True)
if abs(fx - W * .30) > 20 or abs(fy - H * .55) > 20: bad.append("끌어 옮긴 자리")
tap(fx, fy - 1.25 * m); shot("float_menu_left", 2.2); menu(0); shot("float_talk_nokey", 2.5); sh("service call statusbar 1"); shot("notification", 3); sh("service call statusbar 2"); time.sleep(6)
tap(fx, fy - 1.25 * m); time.sleep(2); menu(1); shot("open_claude", 1.2); shot("open_claude2", 6); sh("input keyevent 3"); time.sleep(2)
sh("dumpsys battery unplug"); time.sleep(1); sh("dumpsys battery set level 19"); shot("float_low", 4); sh("dumpsys battery reset"); time.sleep(2)
sh("am start -a android.settings.SETTINGS"); time.sleep(3); sh("cmd window user-rotation lock 1; wm user-rotation lock 1; settings put system user_rotation 1"); shot("landscape_hidden", 5); sh("cmd window user-rotation lock 0; wm user-rotation lock 0; settings put system user_rotation 0"); shot("portrait_back", 5); sh("input keyevent 3"); time.sleep(2)
mem1 = sh(f"dumpsys meminfo {P}")

# 시험용 키를 넣어 입력칸 확인 (가짜 키라서 '키가 거절당했다'는 대사가 정상), 폰을 새로 켠 것처럼 자동으로 뜨는지도 확인
if prefs(key="test-key-not-real", boot=True, floating=True, shoes=True):
    sh("input keyevent 3"); time.sleep(2); print(sh(f"am broadcast -f 32 -a android.intent.action.BOOT_COMPLETED -p {P}")[-200:]); i = shot("boot", 8); seen(i, "켜질 때 자동", head())
    fx, fy = body(); tap(fx, fy - 1.25 * m); time.sleep(2); menu(0); shot("float_input", 3); seen(shot("float_input2", 1), "입력칸 위", head()); tap(W * .60, H * .765); time.sleep(1); shot("float_key", 1); sh("input text hi"); b = window("클로드짱 입력"); print("입력칸", b, flush=True)
    if b: tap(b[2] - 60, (b[1] + b[3]) / 2)
    else: bad.append("입력칸")
    shot("float_asking", .3); shot("float_answer", 5)
    sh(f"am start -n {P}/.MainActivity"); shot("home_key", 6); press("클로드짱에게 할 말"); shot("home_keyboard", 3); sh("input text hello"); press("보내기"); shot("home_asking", .3); shot("home_answer", 5)

    # 대화 기록 화면 (시험용 대화를 넣어서 확인)
    t0 = int(time.time() * 1000) - 86400000; T = [(True, "오늘 뭐 먹지?"), (False, "점심 메뉴는 세 가지로 좁혔습니다. 국밥, 파스타, 그리고… 두 가지였습니다."), (True, "국밥 ㄱㄱ"), (False, "탁월한 선택입니다. 제가 고른 거나 다름없군요. 뜨거우니 조심하십시오.")]
    prefs(floating=False); open("/tmp/t.json", "w").write(json.dumps([{"me": a, "t": b, "at": t0 + i * 60000} for i, (a, b) in enumerate(T)])); d = f"/data/data/{P}/files"; own = sh(f"stat -c %u:%g {d}").strip(); adb("push", "/tmp/t.json", d + "/talk.json"); sh(f"chown {own} {d}/talk.json; restorecon {d}/talk.json")
    sh(f"am start -n {P}/.MainActivity"); time.sleep(6); press("대화 기록"); shot("history", 1.5)

    # 시간대와 날씨에 따른 방 모습: 지금 실제로 눈과 비가 오는 도시를 찾아서 확인
    C = {"Reykjavik": (64.15, -21.94), "Tromso": (69.65, 18.96), "Sapporo": (43.06, 141.35), "Anchorage": (61.22, -149.9), "Oslo": (59.91, 10.75), "Helsinki": (60.17, 24.94), "Seattle": (47.61, -122.33), "Vancouver": (49.28, -123.12), "Bergen": (60.39, 5.32), "London": (51.51, -.13),
         "Singapore": (1.35, 103.82), "Kuala Lumpur": (3.14, 101.69), "Jakarta": (-6.21, 106.85), "Manila": (14.6, 120.98), "Bogota": (4.71, -74.07), "Quito": (-.18, -78.47), "Montreal": (45.5, -73.57), "Moscow": (55.76, 37.62), "Yakutsk": (62.03, 129.7), "Akita": (39.72, 140.1)}
    code = {}
    for _ in range(4):
        if code: break
        try: now = json.load(urllib.request.urlopen("https://api.open-meteo.com/v1/forecast?latitude=" + ",".join(str(v[0]) for v in C.values()) + "&longitude=" + ",".join(str(v[1]) for v in C.values()) + "&current=weather_code", timeout=30)); code = {n: d["current"]["weather_code"] for n, d in zip(C, now)}
        except Exception as e: print("날씨 조회 실패", e); time.sleep(5)
    print(code, flush=True); snow = next((n for n, c in code.items() if 71 <= c <= 77 or c in (85, 86)), None); rain = next((n for n, c in code.items() if 51 <= c <= 67 or 80 <= c <= 82), None)
    sh("settings put global auto_time 0")
    for name, clock, city in (("scene_night", "2230", None), ("scene_dusk", "1740", None), ("scene_dawn", "0640", None), ("scene_snow", "1100", snow), ("scene_rain", "1500", rain)):
        if city is None and name in ("scene_snow", "scene_rain"): continue
        kv = dict(floating=False, weather=2 if city else 0)
        if city: kv.update(lat=C[city][0], lon=C[city][1], city=city)
        if city == "": continue
        prefs(**kv); sh(f"date 1226{clock}2026.00"); sh(f"am start -n {P}/.MainActivity"); shot(name, 18 if city else 9)

mem = mem1; open(f"{OUT}/meminfo.txt", "w").write(mem); print("\n".join(l for l in mem.splitlines() if re.search(r"TOTAL|Graphics|Native Heap|EGL|GL ", l)), flush=True)
open(f"{OUT}/top.txt", "w").write(sh("top -b -n 2 -d 3 | head -60")); open(f"{OUT}/windows.txt", "w").write(sh("dumpsys window windows"))
log = adb("logcat", "-d", t=60); open(f"{OUT}/logcat.txt", "w").write(log); crash = adb("logcat", "-d", "-b", "crash"); open(f"{OUT}/crash.txt", "w").write(crash)
mine = [l for l in log.splitlines() if "claudechan" in l and re.search(r" [EWF] ", l)]; print("\n".join(mine[-60:]), flush=True)
if re.search(P + r"|libchara", crash) or re.search(r"ANR in " + P, log): print(crash[-6000:]); sys.exit("앱이 죽었거나 멈췄음")
if bad: sys.exit("캐릭터가 안 보임: " + ", ".join(bad))
print("끝: 문제없음")
