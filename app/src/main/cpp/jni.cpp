#include <android/asset_manager_jni.h>
#include <android/bitmap.h>
#include <jni.h>
#include "engine.h"
#include "eye.h"

#define FN(ret, name) extern "C" JNIEXPORT ret JNICALL Java_com_bankai_claudechan_Native_##name
#define E ((Engine*)h)

struct Box { Engine e; jobject am = nullptr; };

FN(jlong, create)(JNIEnv* env, jobject, jobject am) {
    auto* b = new Box; b->am = env->NewGlobalRef(am); AAssetManager* a = AAssetManager_fromJava(env, b->am);
    bool ok = b->e.load([a](const std::string& f, std::vector<uint8_t>& o) {
        AAsset* s = AAssetManager_open(a, ("chara/" + f).c_str(), AASSET_MODE_BUFFER); if (!s) return false;
        o.resize(AAsset_getLength(s)); int n = AAsset_read(s, o.data(), o.size()); AAsset_close(s); return n == (int)o.size(); });
    if (!ok) { env->DeleteGlobalRef(b->am); delete b; return 0; }
    b->e.seed((unsigned)time(nullptr)); return (jlong)b;
}
FN(void, destroy)(JNIEnv* env, jobject, jlong h) { if (!h) return; auto* b = (Box*)h; env->DeleteGlobalRef(b->am); delete b; }
FN(jboolean, glInit)(JNIEnv*, jobject, jlong h, jint maxTex) { return E->glInit(maxTex); }
FN(void, glFree)(JNIEnv*, jobject, jlong h) { E->glFree(); }
FN(void, frame)(JNIEnv*, jobject, jlong h, jint w, jint hh, jfloat ox, jfloat oy, jfloat ppm, jfloat dt) {
    E->resize(w, hh); E->place(ox, oy, ppm); E->update(dt); E->draw(true);
}
// 움직임은 그대로 두고 다른 곳에 한 번 더 그림
FN(void, redraw)(JNIEnv*, jobject, jlong h, jint w, jint hh, jfloat ox, jfloat oy, jfloat ppm) { E->resize(w, hh); E->place(ox, oy, ppm); E->draw(true); }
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
    case 11: e->shadow(a); break;
    case 12: e->hush(); break;
    case 13: e->show(a > 0); break;
    case 14: e->camera(a, b); break;
    case 15: e->pose((int)a, b > 0); break;
    case 16: e->edit(a > 0, b); break;
    case 17: e->fly((int)a, b > 0); break;
    }
}
FN(void, speak)(JNIEnv* env, jobject, jlong h, jstring s, jfloat unit) { const char* c = env->GetStringUTFChars(s, nullptr); E->speak(c, unit); env->ReleaseStringUTFChars(s, c); }
FN(jint, hit)(JNIEnv*, jobject, jlong h, jfloat x, jfloat y, jfloat slack) { return E->hit(x, y, slack); }
FN(jint, action)(JNIEnv*, jobject, jlong h) { return E->action(); }
FN(jfloat, actionTime)(JNIEnv*, jobject, jlong h) { return E->actionTime(); }
FN(jboolean, flying)(JNIEnv*, jobject, jlong h) { return E->flying(); }
FN(jboolean, calm)(JNIEnv*, jobject, jlong h) { return E->calm(); }
FN(void, head)(JNIEnv* env, jobject, jlong h, jfloatArray o) { float v[3]; E->head(v[0], v[1], v[2]); env->SetFloatArrayRegion(o, 0, 3, v); }
FN(jint, poseSize)(JNIEnv*, jobject) { return POSE_N; }
FN(jint, poseCount)(JNIEnv*, jobject) { return Engine::presets(); }
FN(void, getPose)(JNIEnv* env, jobject, jlong h, jfloatArray o) { float v[POSE_N]; E->getPose(v); env->SetFloatArrayRegion(o, 0, POSE_N, v); }
FN(void, setPose)(JNIEnv* env, jobject, jlong h, jfloatArray i) { float v[POSE_N]; if (env->GetArrayLength(i) != POSE_N) return; env->GetFloatArrayRegion(i, 0, POSE_N, v); E->custom(v); }
FN(void, preset)(JNIEnv* env, jobject, jint id, jfloatArray o) { Pose p = Engine::preset(id); env->SetFloatArrayRegion(o, 0, POSE_N, (const float*)&p); }
FN(void, poseBounds)(JNIEnv* env, jobject, jlong h, jfloatArray o) { float v[6]; E->poseBounds(v); env->SetFloatArrayRegion(o, 0, 6, v); }
FN(void, handles)(JNIEnv* env, jobject, jlong h, jfloatArray o) { float v[HANDLES * 2]; E->handles(v); env->SetFloatArrayRegion(o, 0, HANDLES * 2, v); }
FN(void, drag)(JNIEnv*, jobject, jlong h, jint i, jfloat x, jfloat y, jboolean first) { E->drag(i, x, y, first); }

// ───────── 화면 판별 ─────────
FN(jlong, eyeOpen)(JNIEnv* env, jobject, jobject am) {
    AAsset* s = AAssetManager_open(AAssetManager_fromJava(env, am), "eye.dat", AASSET_MODE_BUFFER); if (!s) return 0; std::vector<uint8_t> d(AAsset_getLength(s)); int n = AAsset_read(s, d.data(), d.size()); AAsset_close(s);
    auto* e = new Eye; if (n != (int)d.size() || !e->load(d)) { delete e; return 0; } return (jlong)e;
}
FN(void, eyeClose)(JNIEnv*, jobject, jlong h) { delete (Eye*)h; }
// 그림에서 (x,y,w,h) 부분을 판별. 살색이 거의 없으면 신경망을 돌리지 않고 out[5] 에 살색 비율만 적는다
FN(void, eyeLook)(JNIEnv* env, jobject, jlong h, jobject bmp, jint x, jint y, jint w, jint hh, jfloat need, jfloatArray o) {
    float v[6] = {0, 0, 1, 0, 0, 0}; AndroidBitmapInfo i; void* p; if (AndroidBitmap_getInfo(env, bmp, &i) || i.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || AndroidBitmap_lockPixels(env, bmp, &p)) return;
    x = std::max(0, x); y = std::max(0, y); w = std::min(w, (int)i.width - x); hh = std::min(hh, (int)i.height - y);
    if (w > 16 && hh > 16) { v[5] = Eye::skin((uint8_t*)p, i.stride, x, y, w, hh); if (v[5] >= need) ((Eye*)h)->look((uint8_t*)p, i.stride, x, y, w, hh, v); } AndroidBitmap_unlockPixels(env, bmp); env->SetFloatArrayRegion(o, 0, 6, v);
}
// 살색이 몰려 있는 네모를 찾음 (화면 한쪽에 작게 나오는 영상이나 사진용)
FN(jboolean, eyeFocus)(JNIEnv* env, jobject, jobject bmp, jint w, jint hh, jintArray o) {
    AndroidBitmapInfo i; void* p; if (AndroidBitmap_getInfo(env, bmp, &i) || i.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || AndroidBitmap_lockPixels(env, bmp, &p)) return false;
    int b[4]; bool ok = Eye::focus((uint8_t*)p, i.stride, std::min(w, (int)i.width), std::min(hh, (int)i.height), b); AndroidBitmap_unlockPixels(env, bmp); if (ok) env->SetIntArrayRegion(o, 0, 4, b); return ok;
}
FN(void, eyeHide)(JNIEnv* env, jobject, jobject bmp, jint x0, jint y0, jint x1, jint y1) { AndroidBitmapInfo i; void* p; if (AndroidBitmap_getInfo(env, bmp, &i) || i.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || AndroidBitmap_lockPixels(env, bmp, &p)) return; Eye::hide((uint8_t*)p, i.stride, i.width, i.height, x0, y0, x1, y1); AndroidBitmap_unlockPixels(env, bmp); }

FN(void, sprite)(JNIEnv* env, jobject, jlong h, jint slot, jobject bmp) {
    if (!bmp) { E->setSprite(slot, 0, 0, nullptr); return; }
    AndroidBitmapInfo i; void* p; if (AndroidBitmap_getInfo(env, bmp, &i) || i.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || i.stride != i.width * 4 || AndroidBitmap_lockPixels(env, bmp, &p)) return;
    E->setSprite(slot, i.width, i.height, (const uint8_t*)p); AndroidBitmap_unlockPixels(env, bmp);
}
FN(void, spriteRect)(JNIEnv*, jobject, jlong h, jint slot, jfloat x, jfloat y, jfloat w, jfloat hh, jfloat a, jfloat u0, jfloat v0, jfloat u1, jfloat v1) { E->rectSprite(slot, x, y, w, hh, a, u0, v0, u1, v1); }
