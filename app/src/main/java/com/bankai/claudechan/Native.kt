package com.bankai.claudechan

import android.content.res.AssetManager
import android.graphics.Bitmap

/** C++ 엔진과의 연결. create/hit/head 말고는 전부 그리기 스레드에서만 부른다. */
object Native {
    init { System.loadLibrary("chara") }

    @JvmStatic external fun create(am: AssetManager): Long
    @JvmStatic external fun destroy(h: Long)
    @JvmStatic external fun glInit(h: Long, maxTex: Int): Boolean
    @JvmStatic external fun glFree(h: Long)
    @JvmStatic external fun frame(h: Long, w: Int, hh: Int, ox: Float, oy: Float, ppm: Float, dt: Float)
    @JvmStatic external fun cmd(h: Long, op: Int, a: Float, b: Float, c: Float)
    @JvmStatic external fun speak(h: Long, vowels: String, unit: Float)
    @JvmStatic external fun hit(h: Long, x: Float, y: Float, slack: Float): Int
    @JvmStatic external fun action(h: Long): Int
    @JvmStatic external fun calm(h: Long): Boolean
    @JvmStatic external fun head(h: Long, out: FloatArray)
    @JvmStatic external fun sprite(h: Long, slot: Int, bmp: Bitmap?)
    @JvmStatic external fun spriteRect(h: Long, slot: Int, x: Float, y: Float, w: Float, hh: Float, a: Float, u0: Float, v0: Float, u1: Float, v1: Float)

    const val LOOK = 1; const val PAT = 2; const val GRAB = 3; const val SHOVE = 4; const val PLAY = 5; const val MOOD = 6
    const val SLEEP = 7; const val SHOES = 8; const val TINT = 9; const val ENERGY = 10; const val SHADOW = 11; const val HUSH = 12; const val SHOW = 13
}

/** engine.h 의 Touched 와 같은 순서 */
object Part {
    const val NONE = 0; const val HEAD = 1; const val CHEEK_L = 2; const val CHEEK_R = 3; const val NOSE = 4; const val HAIR = 5; const val HAND_L = 6; const val HAND_R = 7
    const val ARM = 8; const val SHOULDER = 9; const val CHEST = 10; const val BELLY = 11; const val HIP = 12; const val LEG = 13; const val FOOT = 14; const val PIN = 15
}

/** engine.h 의 Act 와 같은 순서 */
object Act {
    const val NONE = 0; const val WAVE = 1; const val NOD = 2; const val SHAKE = 3; const val BOW = 4; const val LECTURE = 5; const val THINK = 6; const val COUGH = 7; const val STARTLE = 8
    const val SHY = 9; const val ANNOYED = 10; const val YAWN = 11; const val STRETCH = 12; const val WATCH = 13; const val HAIRPIN = 14; const val PRESENT = 15; const val CHEER = 16
    const val POKE_L = 17; const val POKE_R = 18; const val POKE_BELLY = 19; const val REFUSE = 20; const val HOP = 21; const val COLD = 22; const val HOT = 23; const val TIRED = 24
    const val LAND = 25; const val LOOK_AROUND = 26; const val HANDSHAKE = 27; const val SALUTE = 28; const val STUMBLE = 29

    /** Gemini 가 고를 수 있는 동작 이름 */
    val byName = mapOf("wave" to WAVE, "nod" to NOD, "shake" to SHAKE, "bow" to BOW, "lecture" to LECTURE, "think" to THINK, "cough" to COUGH, "startle" to STARTLE, "shy" to SHY,
        "annoyed" to ANNOYED, "yawn" to YAWN, "stretch" to STRETCH, "present" to PRESENT, "cheer" to CHEER, "cold" to COLD, "hot" to HOT, "tired" to TIRED, "salute" to SALUTE, "hairpin" to HAIRPIN)
}

object Mood {
    const val CALM = 0; const val SMILE = 1; const val ANNOYED = 2; const val SURPRISED = 3; const val SHY = 4; const val SLEEPY = 5; const val SMUG = 6; const val SAD = 7
    val byName = mapOf("calm" to CALM, "smile" to SMILE, "annoyed" to ANNOYED, "surprised" to SURPRISED, "shy" to SHY, "sleepy" to SLEEPY, "smug" to SMUG, "sad" to SAD)
}
