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

print(adb("install", "-r", APK, t=240), flush=True)
sh(f"appops set {P} SYSTEM_ALERT_WINDOW allow"); sh("logcat -c")
if api >= 33: sh(f"pm grant {P} android.permission.POST_NOTIFICATIONS")

# 배경으로 쓸 사진 하나 만들어 넣기
im = Image.new("RGB", (W, H)); d = ImageDraw.Draw(im)
for y in range(H): d.line((0, y, W, y), fill=(int(120 + 110 * y / H), int(170 + 40 * y / H), int(215 - 30 * y / H)))
d.ellipse((470, 220, 610, 360), fill=(255, 246, 220)); d.polygon([(0, H), (0, 1050), (260, 900), (520, 1080), (W, 960), (W, H)], fill=(96, 138, 118)); d.polygon([(0, H), (0, 1250), (380, 1130), (W, 1290), (W, H)], fill=(70, 104, 92))
im.save("/tmp/bg.png"); sh("mkdir -p /sdcard/Pictures"); adb("push", "/tmp/bg.png", "/sdcard/Pictures/bg.png"); sh("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/bg.png")

def strip(name):
    """옆으로 넘기며 포즈를 찾아 누름"""
    for d in (0, 1, 1, 1, 1, 1, 1, -1, -1, -1, -1, -1, -1, -1):
        if d: sh(f"input swipe {600 if d > 0 else 150} 1330 {150 if d > 0 else 600} 1330 700"); time.sleep(.8)
        b = next((x[3] for x in nodes() if x[1] == name), None)
        if b and b[0] >= 0 and b[2] <= W and b[2] - b[0] > 140: tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(1); return True
    print("못 찾음", name, flush=True); bad.append("포즈 " + name); return False

sh(f"am start -W -n {P}/.MainActivity"); time.sleep(12); prefs(askedNick=True, posed=True, met=True)
def ext(): return (.49, .53) if who() else (.50, .56)
def feet():
    """발의 화면 위치. 얇은 창이면 다리 조각에서"""
    b = window("클로드짱"); 
    if b and b[0] > -5000: return b[0] + ext()[0] * m, b[3] - .07 * m
    c = window("클로드짱 조각0"); return (c[0] + .22 * m, c[3] - .065 * m) if c else (W / 2, H * .9)
def slim(): return [window(f"클로드짱 조각{i}") for i in range(3)]
def show(): w = windows(); print({k: v for k, v in w.items() if "클로드짱" in k}, flush=True); return w
for g in (1, 0):
    prefs(boot=True, floating=True, who=g, chatty=0, size=250, fx=.6, fy=.93); boot(); shot(f"on{g}", 9); show(); time.sleep(6); show(); shot(f"slim{g}")
    w = windows(); s3 = slim(); check(all(s3) and w.get("클로드짱", [0])[0] < -5000, f"얇은 창 세 장으로 바뀜 {g} {s3}")
    if all(s3):
        area = sum((b[2] - b[0]) * (b[3] - b[1]) for b in s3) / m / m; print("막는 넓이", round(area, 2), "m2", flush=True); hd = s3[2]
        sh("am start -a android.intent.action.VIEW -d https://example.com -p com.android.chrome"); time.sleep(8); shot(f"slim_web{g}", 1); show()
    x, y = feet(); tap(x, y - 1.25 * m); shot(f"tap{g}", .35); shot(f"tapb{g}", .3); time.sleep(1.2); show(); shot(f"menu{g}"); check(window("클로드짱 메뉴") is not None, "톡 누르면 메뉴")
    time.sleep(9); show(); s3 = slim(); check(all(s3), f"손짓이 끝나면 다시 얇은 창 {g}")
    # 머리 옆 빈 곳을 누르면 뒤쪽 앱이 받는지: 뒤에 우리 앱이 아닌 화면을 두고, 창 목록으로 겹치는지 확인
    x, y = feet(); px, py = x - .35 * m, y - 1.65 * m; over = [k for k, b in windows().items() if "클로드짱" in k and b[0] <= px < b[2] and b[1] <= py < b[3]]; check(not over, f"머리 옆은 비어 있음 {over}"); py = y - 1.87 * m; over = [k for k, b in windows().items() if "클로드짱" in k and b[0] <= x < b[2] and b[1] <= py < b[3]]; check(not over, f"머리 위는 비어 있음 {over}")
    # 들어서 옮기기
    x, y = feet(); film(f"carry{g}", 5, lambda: hold(x, y - 1.2 * m, x - 190, y - 1.2 * m - 330), rows=3); shot(f"carried{g}", .5); show(); q = feet(); check(abs(q[0] - (x - 190)) < 14 and abs(q[1] - (y - 330)) < 14, f"옮긴 자리 {q} 바란 곳 {(x - 190, y - 330)}")
    time.sleep(5); shot(f"carried_slim{g}"); show(); check(all(slim()), "옮긴 뒤에도 얇은 창")
    # 자기 앱 열기
    x, y = feet(); tap(x, y - 1.25 * m); time.sleep(2); film(f"open{g}", 7, lambda: menu(("Claude", "Gemini")[g]), cols=12, rows=4); shot(f"opened{g}", .5); print("앞에 있는 앱", front(), flush=True); check(front() != P, "앱이 열림"); check(window("클로드짱 무대") is None, "무대가 치워짐"); time.sleep(4); show(); sh("input keyevent 3"); time.sleep(3)
# 앱 화면에서 터널
prefs(who=1, floating=False, boot=False); sh(f"am start -W -n {P}/.MainActivity"); time.sleep(12); shot("room"); film("open_home", 7, lambda: press("Gemini 열기", wait=0), cols=12, rows=4); shot("open_home_after", 1); check(front() != P, "앱 화면에서도 열림 " + front()); sh("input keyevent 4"); time.sleep(1); sh(f"am start -W -n {P}/.MainActivity"); shot("room_back", 6)
# 포즈를 잡은 채로
prefs(who=1, floating=True, boot=True, pose=3); boot(); time.sleep(14); shot("pose_slim"); show(); check(all(slim()), "포즈에서도 얇은 창")
prefs(who=1, floating=True, boot=True, pose=0)
mem = sh(f"dumpsys meminfo {P}"); print("\n".join(l for l in mem.splitlines() if re.search(r"TOTAL|Graphics|Native Heap|EGL|GL ", l)), flush=True)
log = adb("logcat", "-d", t=60); open(f"{OUT}/logcat.txt", "w").write(log); crash = adb("logcat", "-d", "-b", "crash"); open(f"{OUT}/crash.txt", "w").write(crash)
mine = [l for l in log.splitlines() if "claudechan" in l and re.search(r" [EWF] ", l)]; print("\n".join(mine[-60:]), flush=True)
if re.search(P + r"|libchara", crash) or re.search(r"ANR in " + P, log): print(crash[-6000:]); sys.exit("앱이 죽었거나 멈췄음")
check(not re.search(r"App " + re.escape(P) + r" has a system alert window.*setting alpha", log), "안드로이드가 창을 흐리게 만들지 않음")
if bad: sys.exit("확인할 것: " + ", ".join(bad))
print("끝: 문제없음")
