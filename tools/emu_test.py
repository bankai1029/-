#!/usr/bin/env python3
"""가상 폰(에뮬레이터)에서 앱을 실제로 눌러 보고 화면을 찍는 검사.
사용법: python3 tools/emu_test.py <apk> <결과 폴더> [이전 버전 apk]
앱이 한 번이라도 죽거나 확인할 것이 하나라도 틀리면 실패로 끝난다."""
import glob, http.server, io, json, os, re, shutil, subprocess, sys, threading, time, urllib.request
import numpy as np
from PIL import Image, ImageDraw

APK, OUT = sys.argv[1], sys.argv[2]; OLD = sys.argv[3] if len(sys.argv) > 3 and os.path.exists(sys.argv[3]) else None
HERE = os.path.dirname(os.path.abspath(__file__))
P = "com.bankai.claudechan"; W, H = 720, 1560; D = 300 / 160   # 갤럭시와 같은 비율(384dp 폭)
os.makedirs(OUT, exist_ok=True); n = 0; m = 250 * D / 1.8


def adb(*a, t=90, raw=False):
    r = subprocess.run(["adb", *a], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=t)
    return r.stdout if raw else r.stdout.decode("utf-8", "replace")
def sh(c, t=90): return adb("shell", c, t=t)
def shot(name, wait=0.0):
    global n
    time.sleep(wait); n += 1
    for k in range(4): # 화면이 돌아가는 도중 같은 때에는 빈 그림을 줄 때가 있음
        b = subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=subprocess.PIPE, timeout=60).stdout
        try: i = Image.open(io.BytesIO(b)).convert("RGB"); break
        except Exception:
            if k == 3: raise
            print("다시 찍음", name, len(b), flush=True); time.sleep(1)
    open(f"{OUT}/{n:02d}_{name}.png", "wb").write(b); print("찍음", n, name, len(b), flush=True); return i
bad = []
def check(ok, what): print("좋음" if ok else "틀림!", what, flush=True); ok or bad.append(what)
def hair(im, box):
    """머리카락 색이 차지하는 비율"""
    a = np.asarray(im.crop([int(v) for v in box])).astype(int); r, g, b = a[..., 0], a[..., 1], a[..., 2]
    return float(((r > 165) & (r < 235) & (g > 85) & (g < 150) & (b > 60) & (b < 120) & (r - b > 70)).mean())
def blue(im, box):
    """제미짱 머리카락 색이 차지하는 비율"""
    a = np.asarray(im.crop([int(v) for v in box])).astype(int); r, g, b = a[..., 0], a[..., 1], a[..., 2]
    return float(((b > 165) & (b - r > 85) & (b - g > 35) & (g > r + 10)).mean())
def who():
    """나와 있는 사람: 0 클로드짱, 1 제미짱"""
    q = re.search(r'name="who" value="(\d)"', sh(f"cat /data/data/{P}/shared_prefs/claudechan.xml")); return int(q[1]) if q else 0
def front(): return (re.search(r"(?:mResumedActivity|topResumedActivity|ResumedActivity)[^\n]*? ([\w.]+)/", sh("dumpsys activity activities")) or ["", ""])[1]
def seen(im, name, box, least=.03):
    k = hair(im, box); print("보임" if k > least else "안 보임!", name, f"{k:.3f}", flush=True); k > least or bad.append(name)
def want(name, ok, wait=0.0, tries=5):
    """ok(그림) 이 될 때까지 다시 찍음. 새 안드로이드의 가상 폰은 앱으로 돌아올 때 첫 화면이 5초 넘게 까말 때가 있음"""
    for k in range(tries):
        i = shot(name, wait if k == 0 else 2)
        if ok(i): break
    return i
def windows():
    x = sh("dumpsys window windows"); o = {}
    for q in re.finditer(r"Window #\d+ Window\{\S+ \S+ ([^}]*)\}:(.*?)(?=\n  Window #|\Z)", x, re.S):
        if "mViewVisibility=0x0" in q[2]:
            f = re.search(r"(?:mFrame|\bframe)=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", q[2])
            if f: o[q[1]] = [int(v) for v in f.groups()]
    return o
def window(title): return windows().get(title)
apps = 0; guard = False
def menu(name):
    """메뉴에서 이름으로 단추를 누름"""
    items = ["말 걸기", "화면 묻기", ("Claude", "Gemini")[who()], "교대"] + ["앱"] * apps + ["포즈"] + (["눈"] if guard else []) + ["신발"] * (who() == 0) + ["설정", "들어가기"]; b = window("클로드짱 메뉴")
    if not b: print("메뉴 없음", flush=True); bad.append("메뉴 " + name); return False
    cw, ch = 58 * D, 54 * D; cols = max(1, round((b[2] - b[0] - 10 * D) / cw)); i = items.index(name); tap(b[0] + 5 * D + (i % cols + .5) * cw, b[1] + 6 * D + (i // cols + .5) * ch); time.sleep(1); return True
def tap(x, y): sh(f"input tap {int(x)} {int(y)}")
def nodes():
    for _ in range(8): # 화면이 계속 움직이면 한 번에 못 읽을 때가 있음. 지난번에 읽은 것을 다시 보지 않게 먼저 지움
        sh("rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml"); x = adb("exec-out", "cat", "/sdcard/u.xml")
        if "<hierarchy" in x: break
        time.sleep(1)
    r = []
    for q in re.finditer(r"<node [^>]*>", x):
        g = lambda k: (re.search(k + r'="([^"]*)"', q[0]) or ["", ""])[1]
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
    if must: shot("못찾음_" + re.sub(r"\W", "", names[0])); bad.append("못 찾음 " + names[0])
    return False
def find(name, tries=5):
    """설정 화면을 내려 가며 찾아서 누름"""
    for _ in range(tries):
        if press(name, must=False): return True
        sh("input swipe 360 1200 360 700 300"); time.sleep(.8)
    return press(name)
def body():
    """떠 있는 클로드짱의 발 위치"""
    b = window("클로드짱") or [0, 0, W, H]; return (b[0] + b[2]) / 2, b[3] - .07 * m
def head(k=None): k = k or m; x, y = body(); return (x - .2 * k, y - 1.8 * k, x + .2 * k, y - 1.35 * k)
def poke():
    """톡 눌러 메뉴를 띄움. 화면이 바뀌는 도중이면 안드로이드가 손길을 흘릴 때가 있어서, 안 나오면 다시"""
    for _ in range(3):
        x, y = body(); tap(x, y - 1.25 * m); time.sleep(2)
        if window("클로드짱 메뉴"): return
        print("메뉴가 안 떠서 다시 누름", flush=True); time.sleep(2)
def hold(x0, y0, x1, y1):
    """0.7초 넘게 누르고 있다가 끌어 옮김"""
    L = [f"input motionevent DOWN {int(x0)} {int(y0)}", "sleep 1.1"] + [f"input motionevent MOVE {int(x0 + (x1 - x0) * i / 6)} {int(y0 + (y1 - y0) * i / 6)}" for i in range(1, 7)] + [f"input motionevent UP {int(x1)} {int(y1)}"]; sh("; ".join(L))
def eye(name=None):
    """구석의 눈동자 단추를 누름: 클로드짱이 숨거나 다시 나옴"""
    b = window("클로드짱 눈동자")
    if b: tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(1.3)
    else: bad.append("눈동자 단추 " + (name or "")); print("눈동자 단추 없음", name, flush=True)
    return b
def prefs(**kv):
    """앱을 끄고 설정 파일을 직접 고침"""
    f = f"/data/data/{P}/shared_prefs/claudechan.xml"; sh(f"am force-stop {P}"); x = sh(f"cat {f}")
    if "<map" not in x: print("설정 파일을 못 읽음", x[:200], flush=True); return False
    for k, v in kv.items():
        x = re.sub(rf'\s*<(?:string|int|float|boolean|long) name="{k}"(?:[^>]*/>|>[^<]*</string>)', "", x)
        t = f'<string name="{k}">{v}</string>' if isinstance(v, str) else f'<{"boolean" if isinstance(v, bool) else "int" if isinstance(v, int) else "float"} name="{k}" value="{str(v).lower()}" />'
        x = x.replace("</map>", t + "</map>")
    open("/tmp/p.xml", "w").write(x); own = sh(f"stat -c %u:%g {f}").strip(); adb("push", "/tmp/p.xml", f); sh(f"chown {own} {f}; restorecon {f}"); return True
def put(src, name):
    d = f"/data/data/{P}/files"; own = sh(f"stat -c %u:%g {d}").strip(); adb("push", src, f"{d}/{name}"); sh(f"chown {own} {d}/{name}; restorecon {d}/{name}")
def boot(): sh("input keyevent 3"); time.sleep(2); print(sh(f"am broadcast -f 32 -a android.intent.action.BOOT_COMPLETED -p {P}")[-120:])
def during(cmd, name, after):
    th = threading.Thread(target=lambda: sh(cmd)); th.start(); shot(name, after); th.join()


# ───────── 움직이는 화면 찍기 ─────────
def film(name, sec, act, cols=9, rows=2, crop=None, size=f"{W//2}x{H//2}"):
    """act 를 하는 동안 화면을 녹화해서 장면들을 (시각, 그림) 으로 돌려주고, 한눈에 보는 그림도 남김"""
    if not shutil.which("ffmpeg"): act(); time.sleep(sec); return []
    q = subprocess.Popen(["adb", "shell", f"screenrecord --time-limit {sec} --size {size} --bit-rate 3000000 /sdcard/f.mp4"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT); time.sleep(1.2); act(); q.wait(timeout=sec + 60); time.sleep(.5)
    d = f"/tmp/film_{name}"; shutil.rmtree(d, ignore_errors=True); os.makedirs(d); adb("pull", "/sdcard/f.mp4", d + "/f.mp4", t=120)
    r = subprocess.run(["ffmpeg", "-v", "info", "-i", d + "/f.mp4", "-vsync", "0", "-vf", f"scale={2 * int(size.split('x')[0])}:-2,showinfo", "-q:v", "3", d + "/%04d.jpg"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT).stdout.decode("utf-8", "replace")
    t = [float(x) for x in re.findall(r"pts_time:\s*([\d.]+)", r)]; fs = sorted(glob.glob(d + "/*.jpg")); print("녹화", name, len(fs), "장면", f"{t[-1]:.1f}초" if t else "", flush=True)
    if not fs: return []
    k = [int(i * (len(fs) - 1) / max(1, cols * rows - 1)) for i in range(min(len(fs), cols * rows))]; ims = [Image.open(fs[i]).convert("RGB") for i in k]; ims = [i.crop(crop) if crop else i for i in ims]; w = 230; h = int(ims[0].height * w / ims[0].width)
    if ims[0].width > ims[0].height: w = 420; cols, rows = 5, max(1, -(-len(ims) // 5)); h = int(ims[0].height * w / ims[0].width)
    s = Image.new("RGB", (w * cols, h * rows)); [s.paste(im.resize((w, h)), (i % cols * w, i // cols * h)) for i, im in enumerate(ims)]; s.save(f"{OUT}/film_{name}.jpg", quality=86)
    return list(zip(t, fs))
def jumps(name):
    """다리를 톡톡 눌러 몸을 크게 움직이게 하면서, 다리가 한순간 옆으로 튀었다가 돌아오는 장면이 있는지 셈"""
    x, y = body()
    def act():
        for i in range(8): tap(x + (i % 2 * 2 - 1) * .05 * m, y - (.42 if i % 3 else 1.02) * m); time.sleep(2.3)
    f = film(name, 24, act, crop=(int(max(0, x - .75 * m)), int(y - 2.1 * m), int(min(W, x + .75 * m)), int(y + .15 * m))); c = []
    for t, p in f:
        a = np.asarray(Image.open(p).convert("RGB")).astype(int)[int(y - .85 * m):int(y - .18 * m), int(max(0, x - .6 * m)):int(min(W, x + .6 * m))]; r, g, b = a[..., 0], a[..., 1], a[..., 2]; k = (r > 45) & (r < 125) & (r - b > 18) & (g - b > 4) & (r - g > 8) & (g < 90); c.append(np.nonzero(k)[1].mean() if k.sum() > 300 else np.nan)
    c = np.array(c); d = np.diff(c); T = [t for t, _ in f]; hit = [i for i in range(1, len(c)) if abs(d[i - 1]) > 24 and any(abs(c[j] - c[i - 1]) < 14 for j in range(i + 1, len(c)) if T[j] - T[i] < 1.2)]
    if len(d) and np.isfinite(d).any():
        w = int(np.nanargmax(np.abs(d))); ks = range(max(0, w - 4), min(len(f), w + 14)); print("  가장 심한 곳:", " ".join(f"{T[k]:.2f}s:{c[k]:.0f}" for k in ks), flush=True); s = Image.new("RGB", (190 * len(ks), 400), "white")
        for q, k in enumerate(ks): im = Image.open(f[k][1]).convert("RGB").crop((int(max(0, x - .75 * m)), int(y - 2.1 * m), int(min(W, x + .75 * m)), int(y + .15 * m))); im.thumbnail((186, 400)); s.paste(im, (q * 190, 0))
        s.save(f"{OUT}/film_{name}_worst.jpg", quality=86)
    print(f"옆으로 튐({name}): 장면 {len(c)}개, 가장 큰 순간 이동 {np.nanmax(np.abs(d)) if len(d) else 0:.0f}px, 튀었다 돌아온 횟수 {len(hit)}", flush=True); return len(hit), len(c)
def pinch(x0, y0, x1, y1, x2, y2, steps=16, gap=.12):
    """두 손가락: 하나는 (x0,y0) 에 두고 다른 하나를 (x1,y1) 에서 (x2,y2) 로. 진짜 터치 장치에 직접 써넣음"""
    g = sh("getevent -pl"); dev = None
    for q in re.split(r"add device \d+: ", g):
        if "ABS_MT_POSITION_X" in q and "ABS_MT_SLOT" in q and (dev is None or "multi_touch_1\"" in q): dev = q.split()[0]; mx = [int(v) for v in re.findall(r"ABS_MT_POSITION_[XY]\s*:.*?max (\d+)", q)]
    if not dev: print("터치 장치를 못 찾음", g[:600], flush=True); return False
    pw, ph = [int(v) for v in re.search(r"Physical size: (\d+)x(\d+)", sh("wm size")).groups()]; k = min(pw / W, ph / H); ox, oy = (pw - W * k) / 2, (ph - H * k) / 2
    X = lambda v: int((v * k + ox) / pw * mx[0]); Y = lambda v: int((v * k + oy) / ph * mx[1]); L = []; ev = lambda *a: L.append(f"sendevent {dev} " + " ".join(map(str, a)))
    def at(slot, x, y, new=None):
        ev(3, 47, slot); new is not None and ev(3, 57, new); ev(3, 53, X(x)); ev(3, 54, Y(y)); ev(3, 58, 60)
    at(0, x0, y0, 101); ev(1, 330, 1); ev(0, 0, 0); L.append(f"sleep {gap}"); at(1, x1, y1, 102); ev(0, 0, 0); L.append("sleep 0.35")
    for i in range(1, steps + 1): at(1, x1 + (x2 - x1) * i / steps, y1 + (y2 - y1) * i / steps); ev(0, 0, 0); L.append("sleep 0.03")
    L.append("sleep 0.5"); ev(3, 47, 1); ev(3, 57, -1); ev(0, 0, 0); L.append("sleep 0.05"); ev(3, 47, 0); ev(3, 57, -1); ev(1, 330, 0); ev(0, 0, 0)
    open("/tmp/pinch.sh", "w").write("\n".join(L) + "\n"); adb("push", "/tmp/pinch.sh", "/data/local/tmp/pinch.sh"); r = sh("sh /data/local/tmp/pinch.sh"); r.strip() and print("sendevent:", r[:300]); return True


subprocess.run(["adb", "wait-for-device"], timeout=400)
for _ in range(200):
    if sh("getprop sys.boot_completed").strip() == "1": break
    time.sleep(3)
api = int(sh("getprop ro.build.version.sdk").strip()); print("API", api, flush=True)
sh(f"wm size {W}x{H}"); sh("wm density 300"); sh("settings put system screen_off_timeout 1800000"); sh("svc power stayon true"); sh("settings put global development_settings_enabled 1"); sh("settings put secure stylus_handwriting_enabled 0")  # 안 끄면 펜 연습 창이 입력칸을 가림
adb("root"); time.sleep(3); subprocess.run(["adb", "wait-for-device"], timeout=60); time.sleep(20)
sh("input keyevent 82"); sh("wm dismiss-keyguard")

# 이전 버전부터: 옆으로 튀는 문제가 정말 이 검사에 걸리는지 보고, 그 위에 새 버전을 덮어 설치
if OLD:
    print("이전 버전", adb("install", "-r", OLD, t=240)[-60:], flush=True); sh(f"appops set {P} SYSTEM_ALERT_WINDOW allow"); api >= 33 and sh(f"pm grant {P} android.permission.POST_NOTIFICATIONS"); sh(f"am start -n {P}/.MainActivity"); time.sleep(9)
    if prefs(boot=True, floating=True, motion=2): boot(); time.sleep(9); print("이전 버전 창", window("클로드짱"), flush=True); jumps("old_jump")
    sh(f"am force-stop {P}"); prefs(floating=False, boot=False, motion=1, askedNick=False)
print(adb("install", "-r", APK, t=240), flush=True)
sh(f"appops set {P} SYSTEM_ALERT_WINDOW allow"); sh("logcat -c")
if api >= 33: sh(f"pm grant {P} android.permission.POST_NOTIFICATIONS")

# 배경으로 쓸 사진 하나 만들어 넣기
im = Image.new("RGB", (W, H)); d = ImageDraw.Draw(im)
for y in range(H): d.line((0, y, W, y), fill=(int(120 + 110 * y / H), int(170 + 40 * y / H), int(215 - 30 * y / H)))
d.ellipse((470, 220, 610, 360), fill=(255, 246, 220)); d.polygon([(0, H), (0, 1050), (260, 900), (520, 1080), (W, 960), (W, H)], fill=(96, 138, 118)); d.polygon([(0, H), (0, 1250), (380, 1130), (W, 1290), (W, H)], fill=(70, 104, 92))
im.save("/tmp/bg.png"); sh("mkdir -p /sdcard/Pictures"); adb("push", "/tmp/bg.png", "/sdcard/Pictures/bg.png"); sh("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/bg.png")

# 앱 화면
print(sh(f"am start -W -n {P}/.MainActivity"), flush=True); shot("home_first", 6)
for _ in range(10):
    if any("뭐라고 부를까요" in x[0] for x in nodes()): break
    time.sleep(1.5)
shot("ask_nick"); press("예: 반카이", must=False); sh("input text Bankai"); time.sleep(1); press("이렇게 불러 줘"); seen(shot("got_nick", 2.5), "앱 화면", (W * .16, H * .14, W * .56, H * .40)); time.sleep(4)
tap(W * .36, H * .165); shot("tap_head", 3.0)
during(f"input swipe {int(W*.30)} {int(H*.165)} {int(W*.44)} {int(H*.165)} 3500", "pat", 2.2); shot("pat_after", 2.5)
press("신발 벗기"); shot("shoes_off", 3); press("신발 신기", must=False)
press("대화하려면 Gemini 키 넣기", "~Gemini"); shot("key_sheet", 1.5)
press("여기에 키 붙여넣기"); sh("input text test-key-not-real"); time.sleep(1); press("확인하고 저장"); shot("key_bad", 6)
sh("input keyevent 4"); time.sleep(1); sh("input keyevent 4"); time.sleep(1)
sh(f"am start -n {P}/.MainActivity"); time.sleep(3)
film("home_kiss", 11, lambda: press("Claude 열기", wait=0)); shot("home_kiss_after", 1); sh("input keyevent 3"); time.sleep(1); sh(f"am start -n {P}/.MainActivity"); rb = (W * .16, H * .14, W * .56, H * .40); seen(want("home_back", lambda i: hair(i, rb) > .03, 3), "뽀뽀하고 돌아온 방", rb)

# 포즈
def strip(name):
    """옆으로 넘기며 포즈를 찾아 누름"""
    for d in (0, 1, 1, 1, 1, 1, 1, -1, -1, -1, -1, -1, -1, -1):
        if d: sh(f"input swipe {600 if d > 0 else 150} 1330 {150 if d > 0 else 600} 1330 700"); time.sleep(.8)
        b = next((x[3] for x in nodes() if x[1] == name), None)
        if b and b[0] >= 0 and b[2] <= W and b[2] - b[0] > 140: tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(1); return True
    print("못 찾음", name, flush=True); bad.append("포즈 " + name); return False
press("포즈"); shot("pose_pick", 6); strip("브이"); i = shot("pose_v", 2); strip("의자에 앉기"); shot("pose_sit", 2.5); strip("허리에 손"); time.sleep(1.5); press("직접 만들기"); i = shot("pose_edit", 2.5)
b = next((x[3] for x in nodes() if x[0] == "왼쪽 손"), None); check(b is not None, "포즈 만들기 화면")
# 화면 왼쪽 손의 동그라미를 찾아 위로 끌기: 엔진이 알려 준 자리 대신 그림에서 주황 테두리 흰 동그라미를 찾음
a = np.asarray(i).astype(int); white = (a.min(2) > 235); ys, xs = np.nonzero(white[int(H * .30):int(H * .62), int(W * .15):int(W * .46)])
if len(xs): hx, hy = int(np.median(xs) + W * .15), int(np.median(ys) + H * .30); sh(f"input swipe {hx} {hy} {int(W*.24)} {int(H*.26)} 900")
shot("pose_drag", 1); sh(f"input swipe {int(W*.80)} {int(H*.20)} {int(W*.50)} {int(H*.20)} 700"); shot("pose_turn", .8); press("정면 보기"); press("브이"); press("표정"); shot("pose_face", 1); press("왼쪽 윙크"); press("몸"); shot("pose_body", 1); press("좌우 바꾸기"); press("저장"); shot("pose_name", 1); press("저장"); shot("pose_saved", 2.5)
sh("input keyevent 4"); shot("home_pose", 3.5); prefs(pose=0, poseBox="", posed=True); sh(f"am start -n {P}/.MainActivity"); time.sleep(4)

# 설정
press("설정"); shot("settings1", 1.5); sh("input swipe 360 1300 360 400 400"); shot("settings2", 1.2); sh("input swipe 360 1300 360 400 400"); shot("settings3", 1.2); sh("input swipe 360 1300 360 400 400"); shot("settings4", 1.2)
find("도시"); time.sleep(1); press("예: 서울", must=False); sh("input text Seoul"); time.sleep(1); shot("city", .5); press("저장"); shot("weather", 6)
find("메뉴에 넣을 앱"); time.sleep(3); press("~Clock", must=False); press("~Camera", must=False); shot("app_picked", .5); press("완료"); time.sleep(1); sh("input keyevent 4"); shot("home_apps", 2)
apps = len([x for x in re.search(r'name="apps">([^<]*)', sh(f"cat /data/data/{P}/shared_prefs/claudechan.xml") + 'name="apps"><')[1].split(",") if x]); print("넣은 앱", apps, flush=True)

# 배경화면 자리 정하기
press("배경화면"); shot("place_ask", 6); press("사진 고르기"); shot("photo_picker", 5); ((press("~Photo taken", must=False, wait=2), press("Done", must=False, wait=3) if api >= 37 else None) if api >= 33 else (sh(f"input swipe {int(W*.12)} {int(H*.49)} {int(W*.12)} {int(H*.49)} 90"), time.sleep(3)))
if any("RECENT IMAGES" in x[0] for x in nodes()): print("옛 파일 고르기 창에서 못 골라서 사진 없이 진행", flush=True); sh("input keyevent 4"); time.sleep(2)
i = shot("place_photo", 2); seen(i, "자리 정하기", (W * .3, H * .30, W * .7, H * .55)); sh(f"input swipe {int(W*.5)} {int(H*.6)} {int(W*.36)} {int(H*.63)} 700"); time.sleep(1)
press("배경화면으로 설정"); shot("wall_preview", 8)
press("Set wallpaper", "~set wallpaper", "Apply", "~set", must=False); time.sleep(2); press("Home screen", "~home screen", "~home", must=False); time.sleep(3)
sh("input keyevent 3"); i = shot("wall_home", 6); seen(i, "배경화면", (W * .14, H * .34, W * .60, H * .52)); tap(W * .36, H * .42); shot("wall_tap", 3)

# 화면에 띄우기
sh(f"am start -n {P}/.MainActivity"); time.sleep(3); press("화면에 띄우기"); i = shot("float_on", 6); seen(i, "띄우기", head()); print("창", window("클로드짱"), window("클로드짱 말풍선"), flush=True); time.sleep(5)
hit = k = 0
for _ in range(3): # 가상 폰의 화면 녹화가 일찍 끊길 때가 있어서, 충분히 볼 때까지 다시 찍음
    a, b = jumps("jump"); hit += a; k += b
    if k > 60: break
check(hit == 0 and (k > 60 or not shutil.which("ffmpeg")), f"옆으로 튀지 않음 ({hit}번)"); time.sleep(8)
w0 = window("클로드짱"); poke(); shot("float_menu"); check(window("클로드짱") == w0, "움직이는 동안 창이 그대로"); menu("신발"); shot("float_shoes", 3)
fx, fy = body(); sh(f"input swipe {int(fx)} {int(fy-.55*m)} {int(W*.30)} {int(H*.55-.55*m)} 400"); time.sleep(1.5); q = body(); check(abs(q[0] - fx) < 4 and abs(q[1] - fy) < 4, "바로 끌면 안 옮겨짐")
hold(fx, fy - .55 * m, W * .30, H * .55 - .55 * m); shot("float_dropped", 2.5)
fx, fy = body(); print("옮긴 자리", int(fx), int(fy), "목표", int(W * .30), int(H * .55), flush=True); check(abs(fx - W * .30) < 20 and abs(fy - H * .55) < 20, "끌어 옮긴 자리")
poke(); shot("float_menu_left"); menu("말 걸기"); shot("float_talk_nokey", 2.5); sh("service call statusbar 1"); shot("notification", 3); sh("service call statusbar 2"); time.sleep(5)

# 눈동자 단추로 잠깐 숨기: 만졌을 때만 구석에 나오고, 누르면 몸이 사라지고, 다시 눌러야만 나옴
check(window("클로드짱 눈동자") is None, "평소에는 눈동자 단추가 없음"); poke(); i = shot("eye_button"); b = window("클로드짱 눈동자"); check(b and b[2] > W - 3 * D and b[1] < 60 * D, f"만지면 오른쪽 위에 눈동자 단추 {b}"); eye("숨기"); i = shot("eye_hidden")
check(window("클로드짱") is None and window("클로드짱 메뉴") is None and window("클로드짱 눈동자") is not None, "눈동자를 누르면 숨음"); shot("eye_dim", 3); sh("service call statusbar 1"); shot("eye_notification", 2.5); sh("service call statusbar 2"); time.sleep(1)
sh(f"am start -n {P}/.MainActivity"); time.sleep(4); check(window("클로드짱 눈동자") is None, "앱 안에서는 눈동자 단추도 비켜 줌"); sh("input keyevent 3"); time.sleep(3); check(window("클로드짱") is None and window("클로드짱 눈동자") is not None, "앱을 나와도 숨은 채로 있음")
b = window("클로드짱 눈동자"); b and sh(f"input swipe {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2} {W - 60} {int(H * .3)} 500"); time.sleep(1); c = window("클로드짱 눈동자"); check(b and c and c[1] - b[1] > H * .15 and window("클로드짱") is None, f"눈동자 단추를 끌어서 옮김 {b} → {c}")
c and sh(f"input swipe {(c[0] + c[2]) // 2} {(c[1] + c[3]) // 2} {W - 20} 0 500"); time.sleep(1); eye("나오기"); shot("eye_back", .4); check(window("클로드짱") is not None, "다시 누르면 나옴"); time.sleep(8.5); check(window("클로드짱 눈동자") is None, "눈동자 단추가 저절로 사라짐")

# 두 손가락으로 크기 바꾸기
b0 = window("클로드짱"); film("pinch", 6, lambda: pinch(fx, fy - .9 * m, fx + 60, fy - 1.0 * m, fx + 330, fy - 1.9 * m)); i = shot("pinch_big", 2.5); b1 = window("클로드짱"); print("크기", b0, "→", b1, flush=True)
check(b0 and b1 and (b1[3] - b1[1]) > (b0[3] - b0[1]) * 1.25, "두 손가락으로 커짐"); check(window("클로드짱 무대") is None, "큰 무대가 치워짐"); seen(i, "커진 모습", head((b1[3] - b1[1]) / 1.91))
k1 = (b1[3] - b1[1]) / 1.91; x = (b1[0] + b1[2]) / 2; y = b1[3] - .07 * k1; pinch(x, y - .9 * k1, x + 330, y - 1.5 * k1, x + 70, y - 1.0 * k1); time.sleep(3); b2 = window("클로드짱"); shot("pinch_small"); check(b2 and (b2[3] - b2[1]) < (b1[3] - b1[1]) * .8, "두 손가락으로 작아짐")

# Claude 열기: 뽀뽀. 그리고 포즈를 잡은 채로도
if prefs(boot=True, floating=True, size=250, fx=.84, fy=.86, pose=12, poseBox="0.30,0.30,1.43,0.03,-0.03,1.20", shoes=True):
    boot(); i = shot("float_sit", 9); fx, fy = body(); seen(i, "앉아서 띄우기", (fx - .2 * m, fy - 1.40 * m, fx + .2 * m, fy - 1.0 * m)); tap(fx, fy - .95 * m); time.sleep(2); shot("float_sit_menu")
    film("kiss", 10, lambda: menu("Claude"), rows=3); shot("kiss_after", 1); check(window("클로드짱 무대") is None, "뽀뽀 뒤 큰 무대가 치워짐"); sh("input keyevent 3"); time.sleep(2)
prefs(pose=0, poseBox=""); boot(); time.sleep(8)
sh("dumpsys battery unplug"); time.sleep(1); sh("dumpsys battery set level 19"); shot("float_low", 4); sh("dumpsys battery reset"); time.sleep(2)

# ───────── 제미짱과 교대 ─────────
prefs(boot=True, floating=False, fx=.80, fy=.90, size=250, who=0, usage=0); sh(f"am start -n {P}/.MainActivity"); time.sleep(7); room = (W * .16, H * .14, W * .56, H * .40)
film("swap_home", 18, lambda: press("제미짱과 교대", wait=0), rows=3); i = want("gem_home", lambda i: blue(i, room) > .03, 2); check(who() == 1 and blue(i, room) > .03 and hair(i, room) < .02, f"앱에서 제미짱으로 교대 {blue(i, room):.3f} {hair(i, room):.3f}"); check(not press("신발 벗기", must=False), "제미짱일 때는 신발 단추가 없음")
tap(W * .36, H * .165); shot("gem_tap", 2.5); press("포즈"); shot("gem_pose", 6); strip("쪼그려 앉기"); shot("gem_squat", 2.5); strip("알아서"); time.sleep(1); sh("input keyevent 4"); time.sleep(3); press("설정"); i = shot("gem_settings", 1.5); sh("input keyevent 4"); time.sleep(2)
film("swipe_home", 16, lambda: press("Gemini 열기", wait=0), rows=3); check(front() != P, "앱에서 화면을 넘기며 엶 " + front()); shot("swipe_home_after", 1); sh("input keyevent 3"); time.sleep(1); sh(f"am start -n {P}/.MainActivity"); i = want("gem_back", lambda i: blue(i, room) > .03, 4); check(blue(i, room) > .03, "화면 넘기고 돌아온 방")
if "WallService" in sh("dumpsys wallpaper"): sh("input keyevent 3"); i = want("gem_wall", lambda i: blue(i, (W * .14, H * .34, W * .60, H * .52)) > .02, 6); check(blue(i, (W * .14, H * .34, W * .60, H * .52)) > .02, f"배경화면도 제미짱으로 {blue(i, (W * .14, H * .34, W * .60, H * .52)):.3f}"); sh(f"am start -n {P}/.MainActivity"); time.sleep(4)
press("화면에 띄우기"); i = want("gem_float", lambda i: blue(i, head()) > .03, 8); check(blue(i, head()) > .03, f"제미짱 띄우기 {blue(i, head()):.3f}"); poke(); shot("gem_menu"); film("swipe", 12, lambda: menu("Gemini"), rows=3); i = want("swipe_after", lambda i: window("클로드짱 무대") is None and blue(i, head()) > .03, 1); check(window("클로드짱 무대") is None and front() not in (P, "") and blue(i, head()) > .03, "화면을 넘기며 열고 제자리로 " + front())
sh("input keyevent 3"); time.sleep(3); w0 = window("클로드짱"); poke(); x, y = body(); film("swap", 11, lambda: menu("교대"), rows=3, crop=(int(max(0, x - .75 * m)), int(y - 2.1 * m), W, int(y + .15 * m))); i = want("swap_after", lambda i: hair(i, head()) > .03, 1.5); check(who() == 0 and hair(i, head()) > .03 and blue(i, head()) < .02, f"띄운 채로 교대 {hair(i, head()):.3f} {blue(i, head()):.3f}"); print("창", w0, "→", window("클로드짱"), flush=True)
poke(); menu("설정"); time.sleep(2); press("제미짱"); i = shot("swap_settings", 4); check(who() == 1, "설정에서 교대"); press("클로드짱"); time.sleep(4); check(who() == 0, "설정에서 다시 교대"); sh("input keyevent 3"); time.sleep(3)

# 눈에 보이는 몸만 반응하는지: 창 안의 빈 곳(다리 옆, 머리 옆)은 눌러도 조용하고, 몸은 반응
prefs(boot=True, floating=True, fx=.70, fy=.95, pose=0, poseBox="", size=250); boot(); time.sleep(9); x, y = body()
for dx, dy, on in ((-.33, .35, 0), (.33, .35, 0), (-.33, 1.68, 0), (.36, 1.68, 0), (0, 1.62, 1), (0, 1.0, 1), (.05, .4, 1), (0, .55, 1)):
    tap(x + dx * m, y - dy * m); time.sleep(1.3); check((window("클로드짱 메뉴") is not None) == bool(on), f"누른 곳 {dx},{dy} {'반응' if on else '조용'}"); tap(30, 300); time.sleep(1.2)
# 다른 앱에서 글을 쓸 때 자판 뒤에 있는지
prefs(fx=.84, fy=.95); boot(); time.sleep(9)
sh("settings put secure show_ime_with_hard_keyboard 1"); sh("am start -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact"); time.sleep(5)
for _ in range(8):
    b = next((x[3] for x in nodes() if x[0] in ("First name", "Name")), None)
    if b: tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(4); break
    press("CANCEL", "Cancel", "Skip", must=False, wait=2) or (sh("am start -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact"), time.sleep(8))   # 연락처 앱이 처음에 저절로 닫히는 안드로이드가 있음
i = shot("keyboard"); f = re.search(r"mInputShown=(\w+)", sh("dumpsys input_method")); x, y = body(); k = hair(i, head()); print("자판", f and f[1], "몸", x, y, "머리카락", round(k, 3), flush=True); check(bool(f) and f[1] == "true" and k < .02, "클로드짱이 자판 뒤에 있음")
sh("input text Hello"); time.sleep(1); shot("keyboard_typed"); check(any("Hello" in x[0] for x in nodes()), "자판이 떠 있어도 글이 써짐"); sh("input keyevent 4; input keyevent 3"); time.sleep(3)
prefs(fy=.86); boot(); time.sleep(8)

# 가로 화면에서도 보이는지 (유튜브 전체 화면처럼)
def turn(r): sh(f"settings put system accelerometer_rotation 0; cmd window user-rotation lock {r}; wm user-rotation lock {r}; settings put system user_rotation {r}")
def rotate(land, name):
    """정말 돌아갈 때까지 돌림. 앱이 막 켜지는 중이거나 홈 화면이면 안 먹는 안드로이드가 있음"""
    for _ in range(6):
        turn(1 if land else 0); i = shot(name, 4)
        if (i.width > i.height) == land: return i
    check(False, "화면 돌리기: " + name); return i
sh("am start -a android.intent.action.VIEW -d https://example.com"); time.sleep(6); i = rotate(True, "landscape"); b = window("클로드짱"); print("가로 창", b, i.size, flush=True)
if b and i.width > i.height:
    k = (b[3] - b[1]) / 1.91; x, y = (b[0] + b[2]) / 2, b[3] - .07 * k; seen(i, "가로 화면", (x - .2 * k, y - 1.8 * k, x + .2 * k, y - 1.35 * k)); tap(x, y - 1.25 * k); shot("landscape_menu", 2.5); menu("Claude")
    for _ in range(40):
        if window("클로드짱 무대"): break
        time.sleep(.2)
    for q in range(4): shot(f"landscape_kiss{q}")
    time.sleep(4)
else: bad.append("가로 화면에서 안 보임")
turn(0); time.sleep(3); sh("input keyevent 3"); seen(shot("portrait_back", 4), "세로로 돌아옴", head())
mem1 = sh(f"dumpsys meminfo {P}")

# ───────── 화면 보기: 크롬에 띄운 웹 페이지의 그림을 도중에 바꿔치기하면서, 얼마나 빨리 알아채고 막는지 잼 ─────────
# 야한 그림 대신, 야하지 않은 추상 무늬인데 판별기만 야하다고 착각하는 그림 네 장(tools/abstract.jpg, abstract2.jpg, 그림 전용 기준만 착각하는 abstract3.jpg, 그 기준은 아리송해하고 등급 신경망이 착각하는 abstract4.jpg)을 씀
class Web(http.server.BaseHTTPRequestHandler):
    now, moving, top, shown = "plain", 0, 0, {}
    def log_message(self, *a): pass
    def do_GET(self):
        q = self.path.split("?")[0].strip("/"); k = "text/html; charset=utf-8"
        if q == "now": b = f"{Web.now} {Web.moving} {Web.top}".encode()
        elif q.startswith("shown"): Web.shown[q[6:]] = time.time(); b = b"ok"
        elif q == "plain.jpg": k = "image/jpeg"; b = open("/tmp/plain.jpg", "rb").read()
        elif q.startswith("hot"): k = "image/jpeg"; b = open(HERE + ("/abstract2.jpg" if "B" in q else "/abstract3.jpg" if "C" in q else "/abstract4.jpg" if "D" in q else "/abstract.jpg"), "rb").read()
        else: b = PAGE.encode()
        self.send_response(200); self.send_header("Content-Type", k); self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)
PAGE = """<!doctype html><meta name=viewport content="width=device-width"><style>body{margin:0;font:17px/1.7 sans-serif;color:#333}p,h2{margin:14px 18px}#v{width:100%;aspect-ratio:%s;max-height:80vh;object-fit:cover;display:block}#m{height:90px;margin:0 18px;background:linear-gradient(90deg,#9bd,#fd9,#9bd);background-size:200% 100%}</style>
<h2>Walking diary</h2><p>It was cold this morning, so I put on two pairs of socks and went out to the river. The ducks were already there.</p><img id=v src=/plain.jpg><p>On the way home I bought some bread. It was still warm.</p><div id=m></div><p>Tomorrow I will take the longer road and count the bridges again. Last time I counted seven, but the map says six.</p><p>That is all for today. Good night.</p>
<script>let cur="plain",x=0,mv=0;const v=document.getElementById("v"),m=document.getElementById("m");
async function poll(){try{const [s,k,p]=(await(await fetch("/now")).text()).split(" ");mv=+k;if(p>0&&document.body.firstElementChild!=v)document.body.prepend(v);if(s!=cur){cur=s;const i=new Image();i.src="/"+(s[0]=="h"?s:"plain")+".jpg";await i.decode();v.src=i.src;requestAnimationFrame(()=>requestAnimationFrame(()=>fetch("/shown/"+s)))}}catch(e){}setTimeout(poll,40)}poll();
(function f(){if(mv){x-=9;m.style.backgroundPosition=x+"px 0";m.style.height=(90+60*Math.sin(x/90))+"px"}requestAnimationFrame(f)})()</script>""".replace("%s", "4/3")
im.crop((0, 100, W, 640)).save("/tmp/plain.jpg"); threading.Thread(target=http.server.ThreadingHTTPServer(("0.0.0.0", 8123), Web).serve_forever, daemon=True).start()
seenlog = []
def tail():
    q = subprocess.Popen(["adb", "logcat", "-v", "brief", "-T", "1", "claudechan:I", "*:S"], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    for l in q.stdout: seenlog.append((time.time(), l.decode("utf-8", "replace").strip()))
threading.Thread(target=tail, daemon=True).start()
def web(): sh("am start -a android.intent.action.VIEW -d http://10.0.2.2:8123/ --es com.android.browser.application_id claudechan.test -p com.android.chrome")  # 탭 하나를 계속 다시 씀
def waitlog(word, since, t):
    end = time.time() + t
    while time.time() < end:
        for a, l in list(seenlog):
            if a >= since and word in l: return a, l
        time.sleep(.03)
    return None
trial = 0
def appear(name, before=None, limit=20, other=""):
    """그림을 야한 것(처럼 보이는 무늬)으로 바꾸고, 화면에 나온 때부터 막기 시작할 때까지 걸린 시간"""
    global trial
    trial += 1; key = f"hot{other}{trial}"; before and before(); t0 = time.time(); Web.now = key; g = waitlog("가로막기 시작", t0, limit); on = Web.shown.get(key); d = next(((a, l) for a, l in seenlog if a >= t0 and "야한 장면" in l), (0, ""))
    if not g or not on: print(f"반응({name}): 못 막음", "그림은 나옴" if on else "그림도 안 나옴", d[1], flush=True); return None
    print(f"반응({name}): 그림이 나온 뒤 {(d[0] - on) * 1000:.0f}ms 에 알아채고 {(g[0] - on) * 1000:.0f}ms 에 튀어나옴 |", d[1].split("): ")[-1], flush=True); return g[0] - on
PB = lambda k: (W * .5, H - 64 * D - 24 * D - 57 * D * (2 - k))                                      # 가로막을 때 나오는 단추 셋
def release(k, wait=2.0): time.sleep(.8); tap(*PB(k)); time.sleep(wait)      # 그림이 먼저 평범한 것으로 바뀐 다음에. 안 그러면 돌아왔을 때 남아 있던 그림을 또 막음
sh("echo '_ --disable-fre --no-first-run --no-default-browser-check --disable-features=NotificationPermissionPrompt' > /data/local/tmp/chrome-command-line; chmod 644 /data/local/tmp/chrome-command-line; am set-debug-app --persistent com.android.chrome"); sh("am force-stop com.android.chrome")
guard = True; prefs(boot=True, floating=True, guard=2, sense=1, fx=.84, fy=.97, chatty=0, pose=0, poseBox="", size=250, motion=0); boot(); shot("eyes_closed", 9)  # 가상 폰은 그림을 CPU 로 그려서, 움직임을 줄여야 판별할 힘이 남음
poke(); shot("eyes_menu"); menu("눈"); shot("consent", 2.5); press("Start now", "Share screen", "Start", "시작", must=False, wait=1) or (sh(f"appops set {P} PROJECT_MEDIA allow"), sh("input keyevent 4"), time.sleep(1), poke(), menu("눈"))
web(); time.sleep(8)
for _ in range(4):
    if any("Walking" in x[0] for x in nodes()): break
    press("Accept & continue", "Use without an account", "Stay signed out", "No thanks", "Got it", "Continue", must=False, wait=3); web(); time.sleep(4)
t0 = time.time(); shot("web_plain", 1); time.sleep(6); check(waitlog("야한 장면", t0 - 12, .1) is None, "평범한 페이지에서는 가만히 있음"); T = {}
scroll = lambda: (sh("input swipe 50 1100 50 980 200"), sh("input swipe 50 980 50 1100 200"))   # 말풍선이 없는 왼쪽 끝에서
def movie(): Web.moving = 1; time.sleep(9)
T["손댄 직후"] = appear("손댄 직후", scroll); i = shot("block", .9); check(window("클로드짱 무대") is not None, "야한 장면(처럼 보이는 무늬)을 가로막음"); shot("block2", 1.2); Web.now = "plain"; release(0); shot("block_ok", .5); check(window("클로드짱 무대") is None, "가로막기가 풀림")
web(); time.sleep(6); T["또 봤을 때"] = appear("또 봤을 때"); shot("block_again", 1.0); time.sleep(16.5); t0 = time.time(); shot("block_tired", .5); check(window("클로드짱 무대") is None, "16초 뒤 스스로 비켜섬"); time.sleep(9); check(waitlog("가로막기 시작", t0, .1) is None, "비켜 준 동안 같은 그림은 봐줌")
T["비켜선 뒤 새 그림"] = appear("비켜선 뒤 새 그림", other="B"); shot("block_new", 1.2); Web.now = "plain"; release(0); web(); time.sleep(6)
T["가만히 두고"] = appear("가만히 두고 12초 뒤", lambda: time.sleep(12)); time.sleep(1); Web.now = "plain"; release(0); web(); time.sleep(6)
# 아리송한 무늬를 먼저. 그림을 한 번 막고 나면 그림 기준이 후해져서 등급까지 안 보고 막을 수 있음
t0 = time.time(); T["등급까지 보고"] = appear("등급까지 보고", scroll, other="D"); g = waitlog("(그림", t0, .1); print("등급까지 봄" if g and not re.search(r"등급 [+-]0\.0\)", g[1]) else "등급은 안 봄 (그림 기준만으로 정함)", g and g[1][-70:], flush=True); time.sleep(1); Web.now = "plain"; release(0); web(); time.sleep(6)
t0 = time.time(); T["그림 전용 기준"] = appear("그림 전용 기준", scroll, other="C"); check(waitlog("(그림", t0, .1) is not None, "만화와 애니용 기준이 알아봄"); time.sleep(1); Web.now = "plain"; release(0); web(); time.sleep(6)
# 맨 위에 나온 그림, 그리고 가로 화면 (클로드짱이 그림을 따라가서 막는지는 찍은 화면으로 확인)
Web.top = 1; time.sleep(1); T["맨 위 그림"] = appear("맨 위 그림", scroll); shot("block_top", 1.6); Web.now = "plain"; release(0); web(); time.sleep(4); rotate(True, "web_land"); time.sleep(4); T["가로 화면"] = appear("가로 화면", lambda: sh("input swipe 700 400 700 380 100")); i = shot("block_land", 1.8); Web.now = "plain"; time.sleep(.8); tap(i.width / 2 - (152 + 9) * D, i.height - (20 + 23) * D); time.sleep(4); check(window("클로드짱 무대") is None, "가로에서도 단추로 비켜섬"); Web.top = 0; web(); time.sleep(3)
rotate(False, "portrait_again"); time.sleep(4)
web(); time.sleep(5); poke(); eye("화면 보는 중 숨기"); shot("eye_hidden_web", .5); check(appear("숨어 있는 동안", limit=8) is None and window("클로드짱 무대") is None, "숨어 있는 동안에는 막지 않음"); Web.now = "plain"; time.sleep(2); eye("화면 보는 중 나오기"); time.sleep(7); T["다시 나온 뒤"] = appear("다시 나온 뒤", scroll); time.sleep(1); Web.now = "plain"; release(0); web(); time.sleep(6)
poke(); menu("교대"); time.sleep(6); T["제미짱"] = appear("제미짱", scroll); i = shot("block_gem", 1.3); check(who() == 1 and blue(i, (0, 0, W, H * .75)) > .03, "제미짱이 가로막음"); Web.now = "plain"; release(0); web(); time.sleep(5); poke(); menu("교대"); time.sleep(6); web(); time.sleep(4)
T["움직이는 영상"] = appear("9초째 움직이는 화면", movie); Web.moving = 0; time.sleep(1.2); t0 = time.time(); release(2); shot("block_wrong", 1); check(waitlog("가로막기 시작", t0, 26) is None, "오해라고 하면 같은 그림은 다시 안 막음"); Web.now = "plain"; time.sleep(1)
print("known", sh(f"ls -l /data/data/{P}/files/known.bin").strip(), flush=True); check(all(v is not None and v < 9 for v in T.values()), "매번 막음 " + " ".join(f"{k} {v * 1000:.0f}ms" if v else f"{k} 못 막음" for k, v in T.items()))
sh(f"rm -f /data/data/{P}/files/known.bin"); print("알림", re.findall(r"foregroundServiceType=\S+|types=\S+", sh(f"dumpsys activity services {P}"))[:4], flush=True); poke(); shot("eyes_open_menu"); menu("눈"); shot("eyes_off", 2.5)
sh(f"am start -n {P}/.MainActivity"); time.sleep(4); press("설정"); find("눈치", 9); shot("settings_eyes", 1); find("가로막기 미리 보기", 9); film("block", 7, lambda: None, rows=2); release(1); shot("block_peek", 2.5); sh("input keyevent 3"); time.sleep(1)

# 켠 앱 알아보기, 화면 보여 주고 물어보기 (가짜 키라서 '키가 안 맞는다'는 대사가 정상)
sh(f"appops set {P} GET_USAGE_STATS allow"); put("/tmp/bg.png", "wall.jpg"); guard = False; prefs(key="test-key-not-real", boot=True, floating=True, guard=0, apptalk=True, chatty=2, fx=.84, fy=.86, photo=8); boot(); time.sleep(10)
sh("monkey -p com.google.android.deskclock -c android.intent.category.LAUNCHER 1"); 
for _ in range(28):
    if window("클로드짱 말풍선"): break
    time.sleep(.5)
check(window("클로드짱 말풍선") is not None, "켠 앱에 한마디"); shot("apptalk", 2); time.sleep(6); sh("input keyevent 3"); time.sleep(1)
poke(); menu("화면 묻기"); shot("ask_consent", 2.5); press("Start now", "Share screen", "Start", "시작", must=False, wait=0); shot("ask_shot", 5); b = window("클로드짱 입력"); check(b is not None, "화면 보여 주는 입력칸")
if b: tap(b[2] - 60, b[3] - 60); shot("ask_answer", 5)

# 입력칸 확인
fx, fy = body(); time.sleep(5); poke(); menu("말 걸기"); shot("float_input", 3); seen(shot("float_input2", 1), "입력칸 위", head()); sh("input text hi"); b = window("클로드짱 입력"); print("입력칸", b, flush=True)
if b: tap(b[2] - 60, (b[1] + b[3]) / 2)
else: bad.append("입력칸")
shot("float_asking", .3); shot("float_answer", 5)
sh(f"am start -n {P}/.MainActivity"); shot("home_key", 6); press("클로드짱에게 할 말"); shot("home_keyboard", 3); sh("input text hello"); press("보내기"); shot("home_answer", 5)

# 대화 기록 화면 (시험용 대화를 넣어서 확인)
t0 = int(time.time() * 1000) - 86400000; T = [(True, "오늘 뭐 먹지?"), (False, "점심 후보는 세 개예요. 국밥, 파스타, 그리고… 두 개였다. 둘 다 맛있겠죠?"), (True, "국밥 ㄱㄱ"), (False, "좋아요! 제가 고른 거나 다름없네요. 뜨거우니까 후후 불어 먹어요.")]
prefs(floating=False); open("/tmp/t.json", "w").write(json.dumps([{"me": a, "t": b, "at": t0 + i * 60000} for i, (a, b) in enumerate(T)])); put("/tmp/t.json", "talk.json")
sh(f"am start -n {P}/.MainActivity"); time.sleep(6); press("대화 기록"); shot("history", 1.5)

# 시간대와 날씨에 따른 방 모습: 지금 실제로 눈과 비가 오는 도시를 찾아서 확인
C = {"Reykjavik": (64.15, -21.94), "Tromso": (69.65, 18.96), "Sapporo": (43.06, 141.35), "Anchorage": (61.22, -149.9), "Oslo": (59.91, 10.75), "Helsinki": (60.17, 24.94), "Seattle": (47.61, -122.33), "Vancouver": (49.28, -123.12), "Bergen": (60.39, 5.32), "London": (51.51, -.13),
     "Singapore": (1.35, 103.82), "Kuala Lumpur": (3.14, 101.69), "Jakarta": (-6.21, 106.85), "Manila": (14.6, 120.98), "Bogota": (4.71, -74.07), "Quito": (-.18, -78.47), "Montreal": (45.5, -73.57), "Moscow": (55.76, 37.62), "Yakutsk": (62.03, 129.7), "Akita": (39.72, 140.1)}
code = {}
for _ in range(4):
    if code: break
    try: now = json.load(urllib.request.urlopen("https://api.open-meteo.com/v1/forecast?latitude=" + ",".join(str(v[0]) for v in C.values()) + "&longitude=" + ",".join(str(v[1]) for v in C.values()) + "&current=weather_code", timeout=30)); code = {n: d["current"]["weather_code"] for n, d in zip(C, now)}
    except Exception as e: print("날씨 조회 실패", e); time.sleep(5)
print(code, flush=True); snow = next((n for n, c in code.items() if 71 <= c <= 77 or c in (85, 86)), None)
sh("settings put global auto_time 0")
for name, clock, city in (("scene_night", "2230", None), ("scene_snow", "1100", snow)):
    if city is None and name == "scene_snow": continue
    kv = dict(floating=False, weather=2 if city else 0, greeted=0)
    if city: kv.update(lat=C[city][0], lon=C[city][1], city=city)
    kv.pop("greeted"); prefs(**kv); sh(f"date 1226{clock}2026.00"); sh(f"am start -n {P}/.MainActivity"); shot(name, 18 if city else 9)

mem = mem1; open(f"{OUT}/meminfo.txt", "w").write(mem); print("\n".join(l for l in mem.splitlines() if re.search(r"TOTAL|Graphics|Native Heap|EGL|GL ", l)), flush=True)
log = adb("logcat", "-d", t=60); open(f"{OUT}/logcat.txt", "w").write(log); crash = adb("logcat", "-d", "-b", "crash"); open(f"{OUT}/crash.txt", "w").write(crash)
mine = [l for l in log.splitlines() if "claudechan" in l and re.search(r" [EWF] ", l)]; print("\n".join(mine[-60:]), flush=True)
if re.search(P + r"|libchara", crash) or re.search(r"ANR in " + P, log): print(crash[-6000:]); sys.exit("앱이 죽었거나 멈췄음")
check(not re.search(r"App " + re.escape(P) + r" has a system alert window.*setting alpha", log), "안드로이드가 창을 흐리게 만들지 않음")
if bad: sys.exit("확인할 것: " + ", ".join(bad))
print("끝: 문제없음")
