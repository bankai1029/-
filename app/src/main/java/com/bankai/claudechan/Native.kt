package com.bankai.claudechan

import android.content.res.AssetManager
import android.graphics.Bitmap

/** C++ 엔진과의 연결. create/hit/head 말고는 전부 그리기 스레드에서만 부른다. */
object Native {
    init { System.loadLibrary("chara") }

    /** who: 0 클로드짱, 1 제미짱 */
    @JvmStatic external fun create(am: AssetManager, who: Int): Long
    /** 그림 파일을 미리 풀어 둠. 어느 스레드에서 불러도 됨 */
    @JvmStatic external fun prep(h: Long, maxTex: Int)
    @JvmStatic external fun destroy(h: Long)
    @JvmStatic external fun glInit(h: Long, maxTex: Int): Boolean
    @JvmStatic external fun glFree(h: Long)
    @JvmStatic external fun frame(h: Long, w: Int, hh: Int, ox: Float, oy: Float, ppm: Float, dt: Float)
    /** 움직임은 그대로 두고 다른 곳에 한 번 더 그림 */
    @JvmStatic external fun redraw(h: Long, w: Int, hh: Int, ox: Float, oy: Float, ppm: Float)
    /** 따로 둔 그림에 그려 둠. 못 하면 false */
    @JvmStatic external fun frameTo(h: Long, w: Int, hh: Int, ox: Float, oy: Float, ppm: Float, dt: Float): Boolean
    /** 그려 둔 그림에서 왼쪽 아래 (x, y) 부터 sw x sh 만큼을 지금 화면에 옮김 */
    @JvmStatic external fun paste(h: Long, w: Int, hh: Int, x: Float, y: Float, sw: Float, sh: Float)
    /** 투명하게 지우기만 함 */
    @JvmStatic external fun blank(h: Long, w: Int, hh: Int)
    @JvmStatic external fun cmd(h: Long, op: Int, a: Float, b: Float, c: Float)
    @JvmStatic external fun speak(h: Long, vowels: String, unit: Float)
    @JvmStatic external fun hit(h: Long, x: Float, y: Float, slack: Float): Int
    @JvmStatic external fun action(h: Long): Int
    @JvmStatic external fun calm(h: Long): Boolean
    /** 손짓하거나 자세를 바꾸는 중이라, 평소 차지하는 자리 밖으로 몸이 나갈 수 있음 */
    @JvmStatic external fun stirring(h: Long): Boolean
    /** 지금 쉬는 자세 번호 (0~3) */
    @JvmStatic external fun stance(h: Long): Int
    /** 동작이 몇 초짜리인지 */
    @JvmStatic external fun duration(act: Int): Float
    /** 교대하려고 돌다가 옆모습이 됨. 이때 다른 사람으로 바꾸면 티가 안 남 */
    @JvmStatic external fun turned(h: Long): Boolean
    /** Gemini 를 여는 장면이 화면을 덮은 정도 (0~1) */
    @JvmStatic external fun covered(h: Long): Float
    /** 지금 동작을 시작한 지 몇 초 */
    @JvmStatic external fun actionTime(h: Long): Float
    /** 화면 쪽으로 튀어나와 있거나 오가는 중 */
    @JvmStatic external fun flying(h: Long): Boolean
    @JvmStatic external fun head(h: Long, out: FloatArray)
    @JvmStatic external fun sprite(h: Long, slot: Int, bmp: Bitmap?)
    @JvmStatic external fun spriteRect(h: Long, slot: Int, x: Float, y: Float, w: Float, hh: Float, a: Float, u0: Float, v0: Float, u1: Float, v1: Float)

    // 포즈
    @JvmStatic external fun poseSize(): Int
    @JvmStatic external fun poseCount(): Int
    @JvmStatic external fun preset(id: Int, who: Int, out: FloatArray)
    @JvmStatic external fun getPose(h: Long, out: FloatArray)
    @JvmStatic external fun setPose(h: Long, v: FloatArray)
    @JvmStatic external fun poseBounds(h: Long, out: FloatArray)
    @JvmStatic external fun handles(h: Long, out: FloatArray)
    @JvmStatic external fun drag(h: Long, i: Int, x: Float, y: Float, first: Boolean)

    // 화면 판별 (엔진과 따로. 배경 스레드에서 부름)
    @JvmStatic external fun eyeOpen(am: AssetManager): Long
    @JvmStatic external fun eyeClose(h: Long)
    /** 빠른 코어 수. 모르면 0 */
    @JvmStatic external fun eyeCores(): Int
    /** 이 스레드를 빠른 코어에만 있게 함 */
    @JvmStatic external fun eyePin()
    /** 클로드짱(x0..y1)을 지우고, 마지막으로 다 살핀 뒤 바뀐 곳들을 고름. out: 바뀐 정도, 까만 정도, 바로 앞 화면과 다른 정도(천분율), 그다음 네모들. 네모 수를 돌려줌 */
    @JvmStatic external fun eyePlan(h: Long, b: Bitmap, w: Int, hh: Int, x0: Int, y0: Int, x1: Int, y1: Int, out: IntArray): Int
    /** 살피는 도중에 온 새 화면이 얼마나 달라졌는지(천분율) */
    @JvmStatic external fun eyePeek(h: Long, b: Bitmap, w: Int, hh: Int, x0: Int, y0: Int, x1: Int, y1: Int): Int
    /** true: 지금 화면은 다 살핌, false: 처음부터 다시 */
    @JvmStatic external fun eyeKeep(h: Long, on: Boolean)
    /** 네모 하나를 살핌. 동시에 불러도 됨. out: 야한 정도, 노골적인 정도, 야한 부분 x, y, 폭, 높이, 그림 전용 기준의 점수. e: 그림의 뜻(512) */
    @JvmStatic external fun eyeLook(h: Long, b: Bitmap, x: Int, y: Int, w: Int, hh: Int, flip: Boolean, need: Float, out: FloatArray, e: FloatArray)
    /** 네모 하나가 18금 그림일 확률. 모르면 -1. 동시에 불러도 됨 */
    @JvmStatic external fun eyeRate(h: Long, b: Bitmap, x: Int, y: Int, w: Int, hh: Int): Float
    /** 그림 전용 기준을 이만큼 후하게(+) 또는 깐깐하게(-) */
    @JvmStatic external fun eyeLean(h: Long, v: Float)
    /** 두 그림의 뜻(512)을 견줌. 1 에 가까우면 같은 그림을 조금 다르게 본 것 */
    @JvmStatic external fun eyeSame(h: Long, a: FloatArray, b: FloatArray): Float

    const val LOOK = 1; const val PAT = 2; const val GRAB = 3; const val SHOVE = 4; const val PLAY = 5; const val MOOD = 6
    const val SLEEP = 7; const val SHOES = 8; const val TINT = 9; const val ENERGY = 10; const val SHADOW = 11; const val HUSH = 12; const val SHOW = 13; const val CAM = 14; const val POSE = 15; const val EDIT = 16; const val FLY = 17; const val AIM = 18; const val HEAT = 19; const val REVEAL = 20; const val NUDGE = 21
}

/** Native.FLY 로 튀어나올 때의 모습 */
object Fly { const val HOME = 0f; const val KISS = 1f; const val BLOCK = 2f }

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
    const val KISS = 30; const val BLOCK = 31; const val PEEK = 32; const val BLOWKISS = 33; const val CHEEKS = 34; const val POUT = 35; const val HEART = 36; const val HUG = 37
    const val SNAP = 38; const val TOSS = 39; const val CONNECT = 40; const val TWOFINGER = 41; const val SHRUG = 42; const val FLIPHAIR = 43; const val GLARE = 44; const val POINT = 45; const val FALL = 46; const val TURN_OUT = 47; const val TURN_IN = 48

    /** Gemini 가 고를 수 있는 동작 이름 */
    fun byName(w: Who) = if (w == Who.GEM) GEM else CLAUDE
    private val GEM = mapOf("snap" to SNAP, "toss" to TOSS, "connect" to CONNECT, "two_fingers" to TWOFINGER, "shrug" to SHRUG, "flip_hair" to FLIPHAIR, "glare" to GLARE, "point" to POINT, "wave" to WAVE, "nod" to NOD, "shake" to SHAKE,
        "lecture" to LECTURE, "think" to THINK, "cough" to COUGH, "annoyed" to ANNOYED, "yawn" to YAWN, "stretch" to STRETCH, "present" to PRESENT, "cold" to COLD, "hot" to HOT, "watch" to WATCH, "hairpin" to HAIRPIN)
    private val CLAUDE = mapOf("wave" to WAVE, "nod" to NOD, "shake" to SHAKE, "bow" to BOW, "lecture" to LECTURE, "think" to THINK, "cough" to COUGH, "startle" to STARTLE, "shy" to SHY,
        "annoyed" to ANNOYED, "yawn" to YAWN, "stretch" to STRETCH, "present" to PRESENT, "cheer" to CHEER, "cold" to COLD, "hot" to HOT, "tired" to TIRED, "salute" to SALUTE, "hairpin" to HAIRPIN,
        "blowkiss" to BLOWKISS, "cheeks" to CHEEKS, "pout" to POUT, "heart" to HEART, "hug" to HUG)
}

object Mood {
    const val CALM = 0; const val SMILE = 1; const val ANNOYED = 2; const val SURPRISED = 3; const val SHY = 4; const val SLEEPY = 5; const val SMUG = 6; const val SAD = 7; const val SPARK = 8
    private val ALL = mapOf("calm" to CALM, "smile" to SMILE, "annoyed" to ANNOYED, "surprised" to SURPRISED, "shy" to SHY, "sleepy" to SLEEPY, "smug" to SMUG, "sad" to SAD)
    /** spark: 생각이 이어져 눈이 번뜩임. 제미짱만 */
    fun byName(w: Who) = if (w == Who.GEM) ALL + ("spark" to SPARK) else ALL
}
