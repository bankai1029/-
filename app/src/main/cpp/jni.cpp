#include <android/asset_manager_jni.h>
#include <android/bitmap.h>
#include <android/log.h>
#include <jni.h>
#include <sched.h>
#include <algorithm>
#include <cstdio>
#include "engine.h"
#include "eye.h"

#define FN(ret, name) extern "C" JNIEXPORT ret JNICALL Java_com_bankai_claudechan_Native_##name
#define E ((Engine*)h)

struct Box { Engine e; jobject am = nullptr; };

FN(jlong, create)(JNIEnv* env, jobject, jobject am, jint who) {
    auto* b = new Box; b->am = env->NewGlobalRef(am); AAssetManager* a = AAssetManager_fromJava(env, b->am); who = who == GEM ? GEM : CLAUDE;
    bool ok = b->e.load([a, who](const std::string& f, std::vector<uint8_t>& o) {
        AAsset* s = AAssetManager_open(a, ((who == GEM ? "gem/" : "chara/") + f).c_str(), AASSET_MODE_BUFFER); if (!s) return false;
        o.resize(AAsset_getLength(s)); int n = AAsset_read(s, o.data(), o.size()); AAsset_close(s); return n == (int)o.size(); }, who);
    if (!ok) { env->DeleteGlobalRef(b->am); delete b; return 0; }
    b->e.seed((unsigned)time(nullptr)); return (jlong)b;
}
FN(void, destroy)(JNIEnv* env, jobject, jlong h) { if (!h) return; auto* b = (Box*)h; env->DeleteGlobalRef(b->am); delete b; }
// 그림 파일을 미리 풀어 둠. 그리기 스레드가 아니어도 됨
FN(void, prep)(JNIEnv*, jobject, jlong h, jint maxTex) { E->prep(maxTex); }
FN(jfloat, covered)(JNIEnv*, jobject, jlong h) { return E->covered(); }
FN(jboolean, glInit)(JNIEnv*, jobject, jlong h, jint maxTex) { return E->glInit(maxTex); }
FN(void, glFree)(JNIEnv*, jobject, jlong h) { E->glFree(); }
FN(void, frame)(JNIEnv*, jobject, jlong h, jint w, jint hh, jfloat ox, jfloat oy, jfloat ppm, jfloat dt) {
    E->resize(w, hh); E->place(ox, oy, ppm); E->update(dt); E->draw(true);
}
// 움직임은 그대로 두고 다른 곳에 한 번 더 그림
FN(void, redraw)(JNIEnv*, jobject, jlong h, jint w, jint hh, jfloat ox, jfloat oy, jfloat ppm) { E->resize(w, hh); E->place(ox, oy, ppm); E->draw(true); }
// 따로 둔 그림에 그려 두었다가(frameTo) 얇은 창들에 나눠 붙임(paste)
FN(jboolean, frameTo)(JNIEnv*, jobject, jlong h, jint w, jint hh, jfloat ox, jfloat oy, jfloat ppm, jfloat dt) { E->resize(w, hh); E->place(ox, oy, ppm); E->update(dt); return E->drawInto(); }
FN(void, paste)(JNIEnv*, jobject, jlong h, jint w, jint hh, jfloat x, jfloat y, jfloat sw, jfloat sh) { E->paste(w, hh, x, y, sw, sh); }
// 투명하게 지우기만 함
FN(void, blank)(JNIEnv*, jobject, jlong h, jint w, jint hh) { E->resize(w, hh); E->clear(); }
FN(void, cmd)(JNIEnv*, jobject, jlong h, jint op, jfloat a, jfloat b, jfloat c) {
    Engine* e = E;
    switch (op) {
    case 1: e->look(a, b, c); break;
    case 2: e->pat(a > 0, b); break;
    case 3: e->grab(a > 0); break;
    case 4: e->shove(a, b); break;
    case 5: e->play((int)a, b); break;
    case 6: e->mood((int)a, b, c); break;
    case 7: e->sleep(a > 0); break;
    case 8: e->shoes(a > 0); break;
    case 9: e->tint(a, b, c); break;
    case 10: e->energy(a); break;
    case 11: e->shadow(a, b > 0); break;
    case 12: e->hush(); break;
    case 13: e->show(a > 0); break;
    case 14: e->camera(a, b); break;
    case 15: e->pose((int)a, b > 0); break;
    case 16: e->edit(a > 0, b); break;
    case 17: e->fly((int)a, b > 0); break;
    case 18: e->aim(a, b, c); break;
    case 19: e->heat(a); break;
    case 20: e->reveal(); break;
    case 21: e->nudge((int)a, b); break;
    }
}
FN(void, speak)(JNIEnv* env, jobject, jlong h, jstring s, jfloat unit) { const char* c = env->GetStringUTFChars(s, nullptr); E->speak(c, unit); env->ReleaseStringUTFChars(s, c); }
FN(jint, hit)(JNIEnv*, jobject, jlong h, jfloat x, jfloat y, jfloat slack) { return E->hit(x, y, slack); }
FN(jint, action)(JNIEnv*, jobject, jlong h) { return E->action(); }
FN(jfloat, actionTime)(JNIEnv*, jobject, jlong h) { return E->actionTime(); }
FN(jboolean, flying)(JNIEnv*, jobject, jlong h) { return E->flying(); }
// 교대하려고 도는 중에 옆모습이 됨
FN(jboolean, turned)(JNIEnv*, jobject, jlong h) { return E->turned(); }
FN(jboolean, calm)(JNIEnv*, jobject, jlong h) { return E->calm(); }
// 평소 차지하는 자리 밖으로 몸이 나갈 수 있는 중인지, 지금 쉬는 자세가 몇 번인지
FN(jboolean, stirring)(JNIEnv*, jobject, jlong h) { return E->stirring(); }
FN(jfloat, duration)(JNIEnv*, jobject, jint act) { return Engine::duration(act); }
FN(jint, stance)(JNIEnv*, jobject, jlong h) { return E->stance(); }
FN(void, head)(JNIEnv* env, jobject, jlong h, jfloatArray o) { float v[3]; E->head(v[0], v[1], v[2]); env->SetFloatArrayRegion(o, 0, 3, v); }
FN(jint, poseSize)(JNIEnv*, jobject) { return POSE_N; }
FN(jint, poseCount)(JNIEnv*, jobject) { return Engine::presets(); }
FN(void, getPose)(JNIEnv* env, jobject, jlong h, jfloatArray o) { float v[POSE_N]; E->getPose(v); env->SetFloatArrayRegion(o, 0, POSE_N, v); }
FN(void, setPose)(JNIEnv* env, jobject, jlong h, jfloatArray i) { float v[POSE_N]; if (env->GetArrayLength(i) != POSE_N) return; env->GetFloatArrayRegion(i, 0, POSE_N, v); E->custom(v); }
FN(void, preset)(JNIEnv* env, jobject, jint id, jint who, jfloatArray o) { Pose p = Engine::preset(id, who); env->SetFloatArrayRegion(o, 0, POSE_N, (const float*)&p); }
FN(void, poseBounds)(JNIEnv* env, jobject, jlong h, jfloatArray o) { float v[6]; E->poseBounds(v); env->SetFloatArrayRegion(o, 0, 6, v); }
FN(void, handles)(JNIEnv* env, jobject, jlong h, jfloatArray o) { float v[HANDLES * 2]; E->handles(v); env->SetFloatArrayRegion(o, 0, HANDLES * 2, v); }
FN(void, drag)(JNIEnv*, jobject, jlong h, jint i, jfloat x, jfloat y, jboolean first) { E->drag(i, x, y, first); }

// ───────── 화면 판별 ─────────
struct Eyes { Eye eye; Scene scene; };
#define Y ((Eyes*)h)
struct Pix { // 그림을 잠갔다가, 벗어나면 저절로 풂
    JNIEnv* env; jobject b; AndroidBitmapInfo i{}; uint8_t* p = nullptr;
    Pix(JNIEnv* e, jobject o) : env(e), b(o) { void* q = nullptr; if (!AndroidBitmap_getInfo(e, o, &i) && i.format == ANDROID_BITMAP_FORMAT_RGBA_8888 && !AndroidBitmap_lockPixels(e, o, &q)) p = (uint8_t*)q; }
    ~Pix() { if (p) AndroidBitmap_unlockPixels(env, b); }
};
FN(jlong, eyeOpen)(JNIEnv* env, jobject, jobject am) {
    auto read = [&](const char* f) { std::vector<uint8_t> d; AAsset* s = AAssetManager_open(AAssetManager_fromJava(env, am), f, AASSET_MODE_BUFFER); if (!s) return d; d.resize(AAsset_getLength(s)); if (AAsset_read(s, d.data(), d.size()) != (int)d.size()) d.clear(); AAsset_close(s); return d; };
    auto* e = new Eyes; if (!e->eye.load(read("eye.dat"))) { delete e; return 0; } if (!e->eye.loadRate(read("rate.dat"))) __android_log_print(ANDROID_LOG_WARN, "claudechan", "등급 신경망을 읽지 못함"); return (jlong)e;
}
FN(void, eyeClose)(JNIEnv*, jobject, jlong h) { delete Y; }

// 배터리용 느린 코어를 뺀 빠른 코어들. 새로 일을 맡은 스레드는 느린 코어에서 시작하기 쉬워서, 판별하는 스레드는 빠른 코어에만 있게 함
static int fastCores(cpu_set_t& set) {
    int v[16], m = 0, top = 0, n = 0; bool cap = true; CPU_ZERO(&set);
    for (; m < 16; m++) { char f[96]; snprintf(f, sizeof f, "/sys/devices/system/cpu/cpu%d/cpu_capacity", m); FILE* q = cap ? fopen(f, "r") : nullptr; if (!q && (m == 0 || !cap)) { cap = false; snprintf(f, sizeof f, "/sys/devices/system/cpu/cpu%d/cpufreq/cpuinfo_max_freq", m); q = fopen(f, "r"); } if (!q) break; v[m] = 0; if (fscanf(q, "%d", &v[m]) != 1) v[m] = 0; fclose(q); top = std::max(top, v[m]); }
    for (int k = 0; k < m; k++) if (v[k] >= top * (cap ? .5f : .8f)) { CPU_SET(k, &set); n++; } return n;
}
FN(jint, eyeCores)(JNIEnv*, jobject) { cpu_set_t s; return fastCores(s); }
FN(void, eyePin)(JNIEnv*, jobject) { cpu_set_t s; if (fastCores(s) > 1) sched_setaffinity(0, sizeof s, &s); }

// 클로드짱을 지우고, 마지막으로 다 살핀 뒤에 바뀐 곳들만 골라 줌. o: 바뀐 정도, 까만 정도, 바로 앞 화면과 다른 정도(천분율), 그다음부터 네모들(x, y, 폭, 높이). 네모 수를 돌려줌
FN(jint, eyePlan)(JNIEnv* env, jobject, jlong h, jobject bmp, jint w, jint hh, jint x0, jint y0, jint x1, jint y1, jintArray o) {
    Pix q(env, bmp); if (!q.p) return 0; int W = std::min(w, (int)q.i.width), H = std::min(hh, (int)q.i.height), v[3 + 96] = {}, n = 0; if (x1 > x0 && y1 > y0) Eye::hide(q.p, q.i.stride, W, H, x0, y0, x1, y1);
    float m = Y->scene.see(q.p, q.i.stride, W, H); v[0] = m * 1000; v[1] = Y->scene.dark() * 1000; v[2] = Y->scene.jump * 1000;
    if (m > .004f) { int b[96], k = Eye::plan(q.p, q.i.stride, W, H, b, 24); float c[24]; for (int i = 0; i < k; i++) c[i] = Y->scene.moved(b[i * 4], b[i * 4 + 1], b[i * 4 + 2], b[i * 4 + 3]);
        for (float t : {.5f, .15f, .02f}) for (int i = 0; i < k; i++) if (c[i] > t) { c[i] = 0; memcpy(v + 3 + n++ * 4, b + i * 4, 16); } } // 많이 바뀐 곳부터
    env->SetIntArrayRegion(o, 0, 3 + n * 4, v); return n;
}
// 살피는 도중에 새 화면이 왔을 때, 얼마나 달라졌는지(천분율)
FN(jint, eyePeek)(JNIEnv* env, jobject, jlong h, jobject bmp, jint w, jint hh, jint x0, jint y0, jint x1, jint y1) {
    Pix q(env, bmp); if (!q.p) return 0; int W = std::min(w, (int)q.i.width), H = std::min(hh, (int)q.i.height); if (x1 > x0 && y1 > y0) Eye::hide(q.p, q.i.stride, W, H, x0, y0, x1, y1); return Y->scene.peek(q.p, q.i.stride, W, H) * 1000;
}
// 지금 화면은 다 살폈다고 적어 둠(true) / 처음부터 다시 보게 함(false)
FN(void, eyeKeep)(JNIEnv*, jobject, jlong h, jboolean on) { on ? Y->scene.keep() : Y->scene.forget(); }
// 네모 하나를 살핌. 여러 스레드에서 동시에 불러도 됨. o: 야한 정도, 노골적인 정도, 야한 부분의 x, y, 폭, 높이, 그림 전용 기준의 점수. e: 그림의 뜻(숫자 512개)
FN(void, eyeLook)(JNIEnv* env, jobject, jlong h, jobject bmp, jint x, jint y, jint w, jint hh, jboolean flip, jfloat need, jfloatArray o, jfloatArray e) {
    Pix q(env, bmp); if (!q.p) return; x = std::max(0, x); y = std::max(0, y); w = std::min(w, (int)q.i.width - x); hh = std::min(hh, (int)q.i.height - y); if (w < 16 || hh < 16) return;
    Eye::Look l; Y->eye.look(q.p, q.i.stride, x, y, w, hh, flip, need, l); float v[7] = {l.score, l.hot, (float)l.box[0], (float)l.box[1], (float)l.box[2], (float)l.box[3], l.art}; env->SetFloatArrayRegion(o, 0, 7, v); env->SetFloatArrayRegion(e, 0, Eye::DIM, l.e);
}
// 네모 하나가 18금 그림일 확률. 여러 스레드에서 동시에 불러도 됨
FN(jfloat, eyeRate)(JNIEnv* env, jobject, jlong h, jobject bmp, jint x, jint y, jint w, jint hh) { Pix q(env, bmp); if (!q.p) return -1; x = std::max(0, x); y = std::max(0, y); w = std::min(w, (int)q.i.width - x); hh = std::min(hh, (int)q.i.height - y); return w < 16 || hh < 16 ? -1 : Y->eye.rate(q.p, q.i.stride, x, y, w, hh); }
// 그림 전용 기준을 잠시 후하게(+) 또는 깐깐하게(-)
FN(void, eyeLean)(JNIEnv*, jobject, jlong h, jfloat v) { Y->eye.lean(v); }
// 두 그림의 뜻을 견주어 같은 그림인지
FN(jfloat, eyeSame)(JNIEnv* env, jobject, jlong h, jfloatArray a, jfloatArray b) { float x[Eye::DIM], y[Eye::DIM]; env->GetFloatArrayRegion(a, 0, Eye::DIM, x); env->GetFloatArrayRegion(b, 0, Eye::DIM, y); return Y->eye.same(x, y); }

FN(void, sprite)(JNIEnv* env, jobject, jlong h, jint slot, jobject bmp) {
    if (!bmp) { E->setSprite(slot, 0, 0, nullptr); return; }
    AndroidBitmapInfo i; void* p; if (AndroidBitmap_getInfo(env, bmp, &i) || i.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || i.stride != i.width * 4 || AndroidBitmap_lockPixels(env, bmp, &p)) return;
    E->setSprite(slot, i.width, i.height, (const uint8_t*)p); AndroidBitmap_unlockPixels(env, bmp);
}
FN(void, spriteRect)(JNIEnv*, jobject, jlong h, jint slot, jfloat x, jfloat y, jfloat w, jfloat hh, jfloat a, jfloat u0, jfloat v0, jfloat u1, jfloat v1) { E->rectSprite(slot, x, y, w, hh, a, u0, v0, u1, v1); }
