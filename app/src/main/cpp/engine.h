// 클로드짱 엔진. Android(JNI)와 데스크톱 테스트(host/)가 같은 코드를 쓴다.
#pragma once
#include <cstdint>
#include <functional>
#include <string>
#include <vector>
#include "bones.h"
#include "vec.h"

using Reader = std::function<bool(const std::string&, std::vector<uint8_t>&)>;

// 만진 곳
enum Touched { R_NONE, R_HEAD, R_CHEEK_L, R_CHEEK_R, R_NOSE, R_HAIR, R_HAND_L, R_HAND_R, R_ARM, R_SHOULDER, R_CHEST, R_BELLY, R_HIP, R_LEG, R_FOOT, R_PIN };

// 동작
enum Act {
    A_NONE, A_WAVE, A_NOD, A_SHAKE, A_BOW, A_LECTURE, A_THINK, A_COUGH, A_STARTLE, A_SHY, A_ANNOYED, A_YAWN, A_STRETCH, A_WATCH, A_HAIRPIN,
    A_PRESENT, A_CHEER, A_POKE_L, A_POKE_R, A_POKE_BELLY, A_REFUSE, A_HOP, A_COLD, A_HOT, A_TIRED, A_LAND, A_LOOK_AROUND, A_HANDSHAKE, A_SALUTE, A_STUMBLE,
    A_COUNT
};
enum Mood { MD_CALM, MD_SMILE, MD_ANNOYED, MD_SURPRISED, MD_SHY, MD_SLEEPY, MD_SMUG, MD_SAD };

// 자세를 이루는 모든 조절값. 전부 float 이라 그대로 섞을 수 있다.
struct Arm { float w, x, y, z, fHead, fHips, px, py, pz, twist, flex, dev, up, out, el, c[5], spread, ow, fx, fy, fz, nx, ny, nz; }; // ow: 손 방향(f 손가락, n 손바닥)을 직접 정하는 정도
struct Foot { float x, y, z, yaw, pitch; };
struct Ctl {
    float hipX, hipY, hipZ, hipP, hipYaw, hipR, spP, spYaw, spR, chP, chYaw, chR, nkP, nkYaw, nkR, hdP, hdYaw, hdR, shL, shR, breath;
    Arm a[2];
    Foot f[2];
    float m[MORPH_COUNT];
    float lid, gx, gy, gazeW, headFollow, ahoge;
};

constexpr float CAM_ = 5.5f, EYE_Y_ = 1.12f;   // 카메라 거리와 높이(m)
struct Tex { unsigned id = 0; int w = 0, h = 0; };
struct Sprite { Tex t; float x = 0, y = 0, w = 0, h = 0, a = 0, u0 = 0, v0 = 0, u1 = 1, v1 = 1; };

class Engine {
public:
    bool load(const Reader& r);
    bool glInit(int maxTex);                         // 그릴 준비. 셰이더를 못 쓰는 기기면 false
    void glFree();
    void resize(int w, int h) { W = w; H = h; }
    // 발이 놓일 화면 위치(왼쪽 아래 기준 px)와 1m 당 px
    void place(float ox, float oy, float ppm) { ox_ = ox; oy_ = oy; ppm_ = ppm; }
    void update(float dt);
    void draw(bool clear);

    int hit(float x, float y, float slack = 0);      // 화면 좌표(왼쪽 위 기준) → Touched. slack 은 빗나가도 봐주는 거리(px)
    void look(float x, float y, float strength);     // 화면 좌표를 쳐다봄. strength 0 이면 놓아 줌
    void pat(bool on, float x);                      // 머리 쓰다듬기
    void grab(bool on);                              // 들어 올려 옮기는 중
    void shove(float vx, float vy) { win_ = {vx, vy, 0}; }   // 창이 움직이는 속도(px/s)
    void play(int act, float speed = 1);
    void mood(int m, float strength, float seconds);
    void speak(const std::string& vowels, float unit);
    void hush() { talk_.clear(); }
    void sleep(bool on) { asleep_ = on; }
    void shoes(bool on) { shoes_ = on; }
    void tint(float r, float g, float b) { tint_[0] = r; tint_[1] = g; tint_[2] = b; }
    void energy(float e) { energy_ = e; }            // 0 지침 ~ 1 평소
    void shadow(float a) { shadow_ = a; }
    void show(bool on) { hidden_ = !on; }            // 끄면 배경 그림만 그림
    bool busy() const { return act_ != A_NONE; }
    int action() const { return act_; }
    bool calm() const;                               // 거의 안 움직이는 중(프레임을 낮춰도 됨)
    void head(float& x, float& y, float& r);         // 머리 화면 위치(왼쪽 위 기준)와 반지름
    void setSprite(int slot, int w, int h, const uint8_t* rgba);
    void rectSprite(int slot, float x, float y, float w, float h, float a, float u0, float v0, float u1, float v1);
    void seed(unsigned s) { rng.s = s; }
    static float duration(int act);
    float dbg[MORPH_COUNT] = {};                     // 테스트용 표정 강제값

private:
    struct Mesh {
        std::string name; int tex = -1, flags = 0; float col[4]; int nv = 0, ni = 0; std::vector<uint8_t> vb; std::vector<uint16_t> ib;
        struct T { std::vector<uint16_t> i; std::vector<V3> d; }; std::vector<T> t; std::vector<V3> delta;
        unsigned vao = 0, vbo = 0, ibo = 0, dbo = 0; bool on = true;
    };
    struct Spring { int b, par, next; V3 d0; float L, k, c, hang, maxA; int kind; V3 tail, vel; bool init = false; };
    void base(Ctl& c, float dt);
    void action(Ctl& c, int act, float t, float w);
    void face(Ctl& c, float dt);
    void solve(const Ctl& c);
    void solveArm(const Ctl& c, int s);
    void solveLeg(const Ctl& c, int s);
    void springs(float dt, V3 acc);
    void uploadMorph(const Ctl& c);
    void matrices(float* vp);
    V3 skin(int b, V3 p) const { return pos[b] + rot(g[b], p - rest[b]); }
    void ray(float x, float y, V3& o, V3& d);

    Reader rd; std::vector<Mesh> mesh; std::vector<std::string> texName; std::vector<Tex> tex; int maxTex_ = 4096; bool gl = false;
    int parent[BONE_COUNT]; V3 rest[BONE_COUNT], pos[BONE_COUNT]; Q n[BONE_COUNT], g[BONE_COUNT];
    std::vector<Spring> sp;
    unsigned prog = 0, quad = 0, btex = 0; int uVP, uTex, uCol, uMode, uGrow, uTint, uEye, qRect, qUV, qA, qMode; unsigned qvao = 0;
    int W = 1, H = 1; float ox_ = 0, oy_ = 0, ppm_ = 100; bool shoes_ = true, hidden_ = false; float shoe_ = 1; float tint_[3] = {1, 1, 1}, shadow_ = .28f;
    float time = 0, energy_ = 1, en_ = 1; Rng rng;
    Ctl cur{}; float mw_[MORPH_COUNT] = {}; bool morphDirty = true;
    // 기본 움직임
    int posture = 0, prevPosture = 0; float postT = 1, postNext = 12, swayP = 0, shift = 0, shiftTo = 1, shiftNext = 6;
    float blinkT = 2, blink = 0; int blinkN = 0;
    V3 look_{0, 1.6f, 4}, eye{}, headA{}, headV{}; float lookW = 0, lookTo = 0; V3 wander{}; float wanderT = 0;
    // 상태
    int act_ = A_NONE, last_ = A_NONE; float actT = 0, actSpeed = 1, lastT = 0, lastW = 0;
    int mood_ = 0; float moodS = 0, moodLeft = 0, mv[8] = {};
    std::string talk_; float talkT = 0, talkU = .1f, mouth[5] = {}, talkW = 0;
    bool pat_ = false; float patW = 0, patX = 0, patTo = 0; bool grab_ = false; float grabW = 0; bool asleep_ = false; float sleepW = 0;
    V3 win_{}, winV{}, swing{}, swingV{};
    Sprite spr[4];
};
