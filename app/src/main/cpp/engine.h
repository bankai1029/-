// 캐릭터 엔진(클로드짱, 제미짱). Android(JNI)와 데스크톱 테스트(host/)가 같은 코드를 쓴다.
#pragma once
#include <cstdint>
#include <cstring>
#include <functional>
#include <string>
#include <vector>
#include "bones.h"
#include "vec.h"

using Reader = std::function<bool(const std::string&, std::vector<uint8_t>&)>;
enum Who { CLAUDE, GEM };

// 만진 곳
enum Touched { R_NONE, R_HEAD, R_CHEEK_L, R_CHEEK_R, R_NOSE, R_HAIR, R_HAND_L, R_HAND_R, R_ARM, R_SHOULDER, R_CHEST, R_BELLY, R_HIP, R_LEG, R_FOOT, R_PIN };

// 동작
enum Act {
    A_NONE, A_WAVE, A_NOD, A_SHAKE, A_BOW, A_LECTURE, A_THINK, A_COUGH, A_STARTLE, A_SHY, A_ANNOYED, A_YAWN, A_STRETCH, A_WATCH, A_HAIRPIN,
    A_PRESENT, A_CHEER, A_POKE_L, A_POKE_R, A_POKE_BELLY, A_REFUSE, A_HOP, A_COLD, A_HOT, A_TIRED, A_LAND, A_LOOK_AROUND, A_HANDSHAKE, A_SALUTE, A_STUMBLE,
    A_KISS, A_BLOCK, A_PEEK, A_BLOWKISS, A_CHEEKS, A_POUT, A_HEART, A_HUG,
    A_SNAP, A_TOSS, A_CONNECT, A_TWOFINGER, A_SHRUG, A_FLIPHAIR, A_GLARE, A_POINT, A_SWIPE,   // 제미짱이 주로 쓰는 것
    A_TURN_OUT, A_TURN_IN,       // 빙글 돌면서 교대: 옆모습이 될 때 다른 사람으로 바뀜
    A_COUNT
};
enum Mood { MD_CALM, MD_SMILE, MD_ANNOYED, MD_SURPRISED, MD_SHY, MD_SLEEPY, MD_SMUG, MD_SAD, MD_SPARK, MD_COUNT };

// 자세를 이루는 모든 조절값. 전부 float 이라 그대로 섞을 수 있다.
struct Arm { float w, x, y, z, fHead, fHips, px, py, pz, twist, flex, dev, up, out, el, c[5], spread, ow, fx, fy, fz, nx, ny, nz; }; // ow: 손 방향(f 손가락, n 손바닥)을 직접 정하는 정도
struct Foot { float x, y, z, yaw, pitch, knee; };           // knee: 무릎이 향하는 쪽을 돌리는 각도
struct Ctl {
    float hipX, hipY, hipZ, hipP, hipYaw, hipR, spP, spYaw, spR, chP, chYaw, chR, nkP, nkYaw, nkR, hdP, hdYaw, hdR, shL, shR, breath;
    Arm a[2];
    Foot f[2];
    float m[MORPH_COUNT];
    float lid, gx, gy, gazeW, headFollow, ahoge, blush, dark, flick;   // blush: 얼굴 붉어짐 0~1, dark: 얼굴에 그늘이 지고 눈만 빛남, flick: 오른쪽 머리카락을 뒤로 쳐 넘기는 힘
};
// 붙잡아 두는 포즈. 전부 float 이라 그대로 저장하고 불러온다
struct Pose {
    Arm a[2]; Foot f[2];
    float hipX, hipY, hipZ, hipP, hipYaw, hipR, spP, spYaw, spR, chP, chYaw, chR, nkP, nkYaw, nkR, hdP, hdYaw, hdR, shL, shR;
    float turn, smile, shy, wink, lid, seat;                    // turn: 몸 방향(도), seat: 의자
};
constexpr int POSE_N = sizeof(Pose) / 4, POSE_CUSTOM = 100, HANDLES = 11;
enum Handle { H_HEAD, H_CHEST, H_HIPS, H_HAND_L, H_HAND_R, H_ELBOW_L, H_ELBOW_R, H_FOOT_L, H_FOOT_R, H_KNEE_L, H_KNEE_R };

// 캐릭터마다 다른 자리들 (쉬는 자세, m)
struct Shape {
    V3 eye, face, braced;                            // 눈, 얼굴 가운데, 가로막고 선 자세에서의 얼굴
    V3 pin, crown, cheek, nose, brain; float pinR, crownR, brainR;   // 손이 닿는 곳: 머리핀, 정수리, 볼, 코, 머리 가운데
    V3 chest, headTo;                                // 클로드짱 몸에 맞춰 적은 손 목표를 이 캐릭터에 맞게 옮기는 거리 (가슴 기준, 머리 기준)
    float blush[4];                                  // 볼 x, 볼 y, 콧등 y, 얼굴 아래 끝
};
constexpr float CAM_ = 5.5f, EYE_Y_ = 1.12f;   // 평소 카메라 거리와 높이(m)
struct Tex { unsigned id = 0; int w = 0, h = 0; };
struct Sprite { Tex t; float x = 0, y = 0, w = 0, h = 0, a = 0, u0 = 0, v0 = 0, u1 = 1, v1 = 1; };

class Engine {
public:
    bool load(const Reader& r, int who = CLAUDE);
    int who() const { return who_; }
    void prep(int maxTex);                           // 그림 파일을 미리 풀어 둠. 그리기 스레드가 아니어도 됨
    ~Engine();
    bool glInit(int maxTex);                         // 그릴 준비. 셰이더를 못 쓰는 기기면 false
    void glFree();
    void resize(int w, int h) { W = w; H = h; }
    // 발이 놓일 화면 위치(왼쪽 아래 기준 px)와 1m 당 px
    void place(float ox, float oy, float ppm) { bx_ = ox; by_ = oy; bp_ = ppm; settle(); }
    void camera(float dist, float eyeY) { baseD_ = dist; baseY_ = eyeY; settle(); }   // 가까울수록 원근이 세짐
    // 화면 쪽으로 튀어나오기. 1 뽀뽀(얼굴이 화면 가득), 2 가로막기(몸으로 화면 가림), 3 화면을 손으로 넘기기, 0 제자리로 돌아감
    void fly(int kind, bool now = false);
    void aim(float x, float y, float raise) { aimX_ = x; aimY_ = y; raise_ = raise * D2R; }  // 가로막을 때 얼굴이 놓일 화면 자리(0~1, 왼쪽 위 기준)와 팔을 들 각도(도)
    void heat(float h) { heat_ = h; }                // 가로막을 때 표정: 0 질투 ~ 1 화들짝
    bool flying() const { return fly_ || flyK > 0; }
    void reveal() { if (sheet_ == 1) { sheet_ = 2; sheetT = 0; } }   // 넘긴 장을 마저 밀어내서 뒤에 있는 화면을 보여 줌
    float covered() const { return sheet_ == 0 ? 0 : sheet_ == 1 ? sat(sheetK) : 1 - sat(sheetT / .46f); }   // 넘긴 장이 화면을 덮은 정도
    float nod() const { return len(headA); } // 고개가 돌아간 각도 (검사용)
    void update(float dt);
    void draw(bool clear);
    void clear();                                    // 투명하게 지우기만 함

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
    void shoes(bool on) { shoes_ = on || who_ == GEM; }   // 제미짱은 신발 안에 발이 없어서 벗을 수 없음
    bool turned() const { return act_ == A_TURN_OUT && actT >= .50f; }   // 옆모습이 될 때까지 돌았음
    void tint(float r, float g, float b) { tint_[0] = r; tint_[1] = g; tint_[2] = b; }
    void energy(float e) { energy_ = e; }            // 0 지침 ~ 1 평소
    void shadow(float a) { shadow_ = a; }
    void show(bool on) { hidden_ = !on; }            // 끄면 배경 그림만 그림
    // 포즈: 0 이면 알아서 움직임, 1~ 준비된 포즈, POSE_CUSTOM 이면 직접 만든 포즈
    void pose(int id, bool now);
    void custom(const float* v);                     // 직접 만든 포즈 넣기 (POSE_N 개)
    void getPose(float* v) const { memcpy(v, &to_, sizeof to_); }
    static Pose preset(int id, int who = CLAUDE);
    static int presets();
    void edit(bool on, float yaw) { edit_ = on; editYaw_ = yaw; }          // 포즈 만드는 중: 가만히 있고 돌려 볼 수 있음
    void handles(float* xy);                         // 손잡이들의 화면 위치 (HANDLES * 2)
    void drag(int h, float x, float y, bool first);  // 손잡이를 화면의 점으로 끌기
    void bounds(const Pose& p, float* o);            // 포즈가 차지하는 폭과 높이(m): 왼쪽, 오른쪽, 위, 아래, 그리고 머리 자리 x, y
    void poseBounds(float* o) { bounds(to_, o); }

    bool busy() const { return act_ != A_NONE; }
    int action() const { return act_; }
    float actionTime() const { return actT; }        // 지금 동작을 시작한 지 몇 초
    bool calm() const;                               // 거의 안 움직이는 중(프레임을 낮춰도 됨)
    void head(float& x, float& y, float& r);         // 머리 화면 위치(왼쪽 위 기준)와 반지름
    void setSprite(int slot, int w, int h, const uint8_t* rgba);
    void rectSprite(int slot, float x, float y, float w, float h, float a, float u0, float v0, float u1, float v1);
    void seed(unsigned s) { rng.s = s; }
    static float duration(int act);
    float dbg[MORPH_COUNT] = {};                     // 테스트용 표정 강제값

private:
    struct Mesh {
        std::string name; int tex = -1, flags = 0; float col[4]; int nv = 0, ni = 0, tail = 0; std::vector<uint8_t> vb; std::vector<uint16_t> ib;
        struct T { std::vector<uint16_t> i; std::vector<V3> d; }; std::vector<T> t; std::vector<V3> delta;
        unsigned vao = 0, vbo = 0, ibo = 0, dbo = 0; bool on = true;
    };
    struct Touch { V3 p; float gap; };               // 머리카락의 한 점(쉬는 자세)과, 가슴 앞면에서 떨어져 있어야 하는 거리
    struct Spring { int b, par, next; V3 d0; float L, k, c, hang, maxA; int kind; bool right; V3 tail, vel; bool init = false; std::vector<Touch> touch{}; };
    void step(float dt);
    void base(Ctl& c, float dt);
    void action(Ctl& c, int act, float t, float w);
    void face(Ctl& c, float dt);
    void solve(const Ctl& c);
    void solveArm(const Ctl& c, int s);
    void solveLeg(const Ctl& c, int s);
    void springs(float dt, V3 acc);
    void bodyFront();
    float front(float x, float y) const;             // 쉬는 자세에서 윗옷 앞면의 z
    bool has(int b) const { return b == B_Root || parent[b] >= 0; }   // 이 캐릭터에게 있는 뼈인지
    void cool(Ctl& c);                               // 제미짱의 얼굴: 작은 웃음은 한쪽 입꼬리로, 부끄러움은 눈을 피하는 얼굴로
    void throwProp();
    void uploadMorph(const Ctl& c);
    void matrices(float* vp);
    V3 skin(int b, V3 p) const { return pos[b] + rot(g[b], p - rest[b]); }
    V3 view(V3 p) const { float c = std::cos((yaw_ + spin_) * D2R), s = std::sin((yaw_ + spin_) * D2R); return {c * p.x + s * p.z, p.y, c * p.z - s * p.x}; }   // 몸을 돌린 뒤의 자리
    V3 unview(V3 p) const { float c = std::cos((yaw_ + spin_) * D2R), s = std::sin((yaw_ + spin_) * D2R); return {c * p.x - s * p.z, p.y, c * p.z + s * p.x}; }
    void screen(V3 p, float& x, float& y) const;
    void settle();
    void ray(float x, float y, V3& o, V3& d);

    struct Img { int w = 0, h = 0; uint8_t* p = nullptr; };
    static Img decode(const std::vector<uint8_t>& d, int maxTex); static Tex toGl(Img im); void unpack(std::vector<Img>& im, int maxTex);
    int who_ = CLAUDE; const Shape* sh_; std::vector<Img> ready_;
    Reader rd; std::vector<Mesh> mesh; std::vector<std::string> texName; std::vector<Tex> tex; int maxTex_ = 4096; bool gl = false;
    int parent[BONE_COUNT]; V3 rest[BONE_COUNT], pos[BONE_COUNT]; Q n[BONE_COUNT], g[BONE_COUNT];
    std::vector<Spring> sp; static constexpr int FN = 41; float front_[FN][FN];
    unsigned prog = 0, quad = 0, btex = 0; int uVP, uTex, uCol, uMode, uGrow, uTint, uEye, qRect, qUV, qA, qMode, uBlush, uFace, uDark, uBias, uFade, qT, qAsp; unsigned qvao = 0; bool stencil_ = false;
    int W = 1, H = 1; float ox_ = 0, oy_ = 0, ppm_ = 100; bool shoes_ = true, hidden_ = false; float shoe_ = 1; float tint_[3] = {1, 1, 1}, shadow_ = .28f;
    float camD_ = CAM_, camY_ = EYE_Y_, yaw_ = 0, spin_ = 0, spinW = 0, spinA = 0, baseD_ = CAM_, baseY_ = EYE_Y_, bx_ = 0, by_ = 0, bp_ = 100;
    int sheet_ = 0; bool sheetDone_ = false; float sheetK = 0, sheetT = 0, sheetX = 1;        // 손으로 넘기는 장: 0 없음, 1 덮는 중이거나 덮음, 2 치우는 중
    float propK = 0, propU = -1, propH = 0, propSpin = 0; V3 propFrom{}; // 튕기는 조각: 보이는 크기, 날아간 정도(-1 이면 손 위), 높이
    int fly_ = 0, flown_ = 1; float flyT = 0, flyK = 0, flyFrom = 0;  float aimX_ = .5f, aimY_ = .32f, raise_ = 0, heat_ = 1;   // fly_: 지금 가려는 곳, flown_: 마지막으로 튀어나온 종류, flyK: 얼마나 나왔는지
    int pose_ = 0; Pose from_{}, to_{}; float poseT = 1, poseK = 0, seatK = 0, blush_ = 0; bool edit_ = false; float editYaw_ = 0, dragX = 0, dragY = 0;
    float time = 0, energy_ = 1, en_ = 1; Rng rng;
    Ctl cur{}; float mw_[MORPH_COUNT] = {}; bool morphDirty = true;
    // 기본 움직임
    int posture = 0, prevPosture = 0; float postT = 1, postNext = 12, swayP = 0, shift = 0, shiftTo = 1, shiftNext = 6;
    float blinkT = 2, blink = 0; int blinkN = 0;
    V3 look_{0, 1.6f, 4}, eye{}, headA{}, headV{}; float lookW = 0, lookTo = 0; V3 wander{}; float wanderT = 0;
    // 상태
    int act_ = A_NONE, last_ = A_NONE; float actT = 0, actSpeed = 1, lastT = 0, lastW = 0;
    int mood_ = 0; float moodS = 0, moodLeft = 0, mv[MD_COUNT] = {};
    std::string talk_; float talkT = 0, talkU = .1f, mouth[5] = {}, talkW = 0;
    bool pat_ = false; float patW = 0, patX = 0, patTo = 0; bool grab_ = false; float grabW = 0; bool asleep_ = false; float sleepW = 0;
    V3 win_{}, winV{}, swing{}, swingV{};
    Sprite spr[4];
};
