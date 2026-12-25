#include <android/asset_manager_jni.h>
#include <android/bitmap.h>
#include <jni.h>
#include "engine.h"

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
    }
}
FN(void, speak)(JNIEnv* env, jobject, jlong h, jstring s, jfloat unit) { const char* c = env->GetStringUTFChars(s, nullptr); E->speak(c, unit); env->ReleaseStringUTFChars(s, c); }
FN(jint, hit)(JNIEnv*, jobject, jlong h, jfloat x, jfloat y, jfloat slack) { return E->hit(x, y, slack); }
FN(jint, action)(JNIEnv*, jobject, jlong h) { return E->action(); }
FN(jboolean, calm)(JNIEnv*, jobject, jlong h) { return E->calm(); }
FN(void, head)(JNIEnv* env, jobject, jlong h, jfloatArray o) { float v[3]; E->head(v[0], v[1], v[2]); env->SetFloatArrayRegion(o, 0, 3, v); }
FN(void, sprite)(JNIEnv* env, jobject, jlong h, jint slot, jobject bmp) {
    if (!bmp) { E->setSprite(slot, 0, 0, nullptr); return; }
    AndroidBitmapInfo i; void* p; if (AndroidBitmap_getInfo(env, bmp, &i) || i.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || i.stride != i.width * 4 || AndroidBitmap_lockPixels(env, bmp, &p)) return;
    E->setSprite(slot, i.width, i.height, (const uint8_t*)p); AndroidBitmap_unlockPixels(env, bmp);
}
FN(void, spriteRect)(JNIEnv*, jobject, jlong h, jint slot, jfloat x, jfloat y, jfloat w, jfloat hh, jfloat a, jfloat u0, jfloat v0, jfloat u1, jfloat v1) { E->rectSprite(slot, x, y, w, hh, a, u0, v0, u1, v1); }
