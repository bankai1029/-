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
    A_SNAP, A_TOSS, A_CONNECT, A_TWOFINGER, A_SHRUG, A_FLIPHAIR, A_GLARE, A_POINT, A_FALL,    // 제미짱이 주로 쓰는 것. A_FALL 은 Gemini 를 여는 장면(film.cpp)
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

// 지금 몸통에서 풀어낸 팔 하나. 전부 float 이라 모양이 다른 팔끼리도 그대로 섞을 수 있다
struct Limb { V3 p, e; float tw; V3 w; float c[5], spread; };   // 가슴에서 본 손목 자리, 팔꿈치가 나온 쪽, 팔뚝 비틀림, 손목 꺾임(회전 벡터), 손가락 굽힘과 벌림
constexpr int CTL_N = sizeof(Ctl) / 4, LIMB_N = sizeof(Limb) / 4;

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
    // 화면 쪽으로 튀어나오기. 1 뽀뽀(얼굴이 화면 가득), 2 가로막기(몸으로 화면 가림), 0 제자리로 돌아감 (now 면 바로)
    void fly(int kind, bool now = false);
    void aim(float x, float y, float raise) { aimX_ = x; aimY_ = y; raise_ = raise * D2R; }  // 가로막을 때 얼굴이 놓일 화면 자리(0~1, 왼쪽 위 기준)와 팔을 들 각도(도)
    void heat(float h) { heat_ = h; }                // 가로막을 때 표정: 0 질투 ~ 1 화들짝
    bool flying() const { return fly_ || flyK > 0 || film_; }
    void reveal();                                   // 떨어지는 장면(A_FALL)을 번쩍하고 끝내서 뒤에 있는 화면을 보여 줌
    float covered() const;                           // 그 장면이 화면을 덮은 정도
    float nod() const { return len(headA); } // 고개가 돌아간 각도 (검사용)
    void update(float dt);
    void draw(bool clear);
    void clear();                                    // 투명하게 지우기만 함
    bool drawInto();                                 // 화면이 아니라 따로 둔 그림(W x H)에 그려 둠. 못 하면 false
    void paste(int w, int h, float x, float y, float sw, float sh);   // 그려 둔 그림에서 왼쪽 아래 (x, y) 부터 sw x sh 만큼을 지금 화면(w x h)에 옮김. 얇은 창 여러 장에 나눠 보일 때

    int hit(float x, float y, float slack = 0);      // 화면 좌표(왼쪽 위 기준) → Touched. slack 은 빗나가도 봐주는 거리(px)
    void look(float x, float y, float strength);     // 화면 좌표를 쳐다봄. strength 0 이면 놓아 줌
    void pat(bool on, float x);                      // 머리 쓰다듬기
    void grab(bool on);                              // 들어 올려 옮기는 중
    void shove(float vx, float vy) { win_ = {vx, vy, 0}; }   // 창이 움직이는 속도(px/s)
    void play(int act, float speed = 1);
    void nudge(int part, float x);                   // 콕 찔린 몸이 밀렸다가 돌아옴. part: Touched, x: 닿은 화면 자리
    void mood(int m, float strength, float seconds);
    void speak(const std::string& vowels, float unit);
    void hush() { talk_.clear(); }
    void sleep(bool on) { asleep_ = on; }
    void shoes(bool on) { shoes_ = on || who_ == GEM; }   // 제미짱은 신발 안에 발이 없어서 벗을 수 없음
    bool turned() const { return act_ == A_TURN_OUT && actT >= .50f; }   // 옆모습이 될 때까지 돌았음
    void tint(float r, float g, float b) { tint_[0] = r; tint_[1] = g; tint_[2] = b; }
    void energy(float e) { energy_ = e; }            // 0 지침 ~ 1 평소
    void shadow(float a, bool narrow = false) { shadow_ = a; shadowW_ = narrow ? .105f : .27f; }   // narrow: 얇은 창 밖으로 안 나가게 좁은 그림자
    void show(bool on) { hidden_ = !on; }            // 끄면 배경 그림만 그림
    // 포즈: 0 이면 알아서 움직임, 1~ 준비된 포즈, POSE_CUSTOM 이면 직접 만든 포즈
    void pose(int id, bool now);
    void custom(const float* v);                     // 직접 만든 포즈 넣기 (POSE_N 개)
    void getPose(float* v) const { memcpy(v, &to_, sizeof to_); }
    static Pose preset(int id, int who = CLAUDE);
    static int presets();
    int stance() const { return posture; }           // 지금 쉬는 자세 번호 (0~3)
    void stance(int p) { prevPosture = posture = p; postT = 1; postNext = 1e9f; snap_ = true; }                          // 한 자세로만 서 있게 함 (검사용)
    // 몸이 평소에 차지하는 자리 밖으로 나갈 수 있는 중인지. 손짓, 자세 바꾸기, 찔림, 쓰다듬기, 들기
    bool stirring() const { return flying() || act_ != A_NONE || wait_ || keyT_ < .9f || way_[0].t < .9f || way_[1].t < .9f || kickT_ < 1 || pat_ || patW > .02f || grab_ || grabW > .02f || poseT < 1 || (poseK > .001f && poseK < .999f) || std::fabs(spin_) > .1f; }
    int drawn() const { return drawn_; }              // 마지막으로 그린 삼각형 수 (검사용)
    void detail(float k) { detail_ = k; }            // 작게 그릴 때 벗어나도 되는 거리(px). 0 이면 늘 원래 모양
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

    // 떨어지는 장면의 카메라. c 자리, u 오른쪽, v 위, w 앞, f 초점 거리(px), x y 화면에서 앞쪽이 놓이는 자리(왼쪽 아래 기준 px)
    struct Cam { V3 c, u, v, w; float f = 1, x = 0, y = 0; };

private:
    struct Mesh {
        std::string name; int tex = -1, flags = 0; float col[4]; int nv = 0, ni = 0, tail = 0; std::vector<uint8_t> vb; std::vector<uint16_t> ib;
        struct T { std::vector<uint16_t> i; std::vector<V3> d; }; std::vector<T> t; std::vector<V3> delta;
        struct Lod { float err; int at, n; }; std::vector<Lod> lod; std::vector<uint16_t> small;       // 작게 보일 때 쓰는 가벼운 모양들. err: 원래 모양에서 벗어난 거리(m), at: 몇 번째부터
        unsigned vao = 0, vbo = 0, ibo = 0, dbo = 0; bool on = true;
    };
    struct Touch { V3 p; float gap; };               // 머리카락의 한 점(쉬는 자세)과, 가슴 앞면에서 떨어져 있어야 하는 거리
    struct Spring { int b, par, next; V3 d0; float L, k, c, hang, maxA; int kind; bool right; V3 tail, vel; bool init = false; std::vector<Touch> touch{}; };
    void step(float dt);
    void base(Ctl& c, float dt);
    void action(Ctl& c, int act, float t);
    void start(int act, float speed);
    static float quick(int act);
    void face(Ctl& c, float dt);
    void solve(const Ctl& c, float dt = -1);         // dt 가 음수면 넘어가는 결 없이 그대로 풂
    Limb reach(const Arm& a, const Ctl& c, int s);
    void place(const Limb& l, const Ctl& c, int s, V3 lag);
    void shoulder(const Ctl& c, int s, V3 hand);
    void fingers(const float* c, float spread, int s);
    void flow(Ctl& c, int key, float dt);
    void flowArm(Limb& l, int s, float dt);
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

    void freePage();
    struct Img { int w = 0, h = 0; uint8_t* p = nullptr; };
    static Img decode(const std::vector<uint8_t>& d, int maxTex); static Tex toGl(Img im); void unpack(std::vector<Img>& im, int maxTex);
    int who_ = CLAUDE; const Shape* sh_; std::vector<Img> ready_;
    Reader rd; std::vector<Mesh> mesh; std::vector<std::string> texName; std::vector<Tex> tex; int maxTex_ = 4096; bool gl = false;
    int parent[BONE_COUNT]; V3 rest[BONE_COUNT], pos[BONE_COUNT]; Q n[BONE_COUNT], g[BONE_COUNT];
    std::vector<Spring> sp; static constexpr int FN = 41; float front_[FN][FN];
    unsigned prog = 0, quad = 0, bones_ = 0; unsigned page_[5] = {}; int pageW = 0, pageH = 0, pageMs = -1; int uVP, uTex, uCol, uMode, uGrow, uTint, uEye, qRect, qUV, qA, qMode, uBlush, uFace, uDark, uBias, uFade; unsigned qvao = 0; bool stencil_ = false;
    int drawn_ = 0; float detail_ = .85f;
    int W = 1, H = 1; float ox_ = 0, oy_ = 0, ppm_ = 100; bool shoes_ = true, hidden_ = false; float shoe_ = 1; float tint_[3] = {1, 1, 1}, shadow_ = .28f, shadowW_ = .27f;
    float camD_ = CAM_, camY_ = EYE_Y_, yaw_ = 0, spin_ = 0, spinW = 0, spinA = 0, baseD_ = CAM_, baseY_ = EYE_Y_, bx_ = 0, by_ = 0, bp_ = 100;
    int film_ = 0, filmEnd = 0; float filmT = 0, filmZ = 0; Cam cam_; unsigned fprog = 0; int fu[5] = {};                 // 떨어지는 장면: 0 없음, 1 하는 중, 2 번쩍하고 끝내는 중
    Cam shot(float t) const; void filmAct(Ctl& c, float t); void filmStep(float dt); void filmMatrix(float* m) const; V3 filmWind() const; void filmInit(); void filmQuad(int kind, float x, float y, float roll, float z, float a); void filmBack(); void filmFront();
    V3 lens() const { return film_ == 1 || (film_ == 2 && !filmEnd) ? cam_.c : V3{0, camY_, camD_}; }                      // 지금 카메라 자리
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
    int act_ = A_NONE, actN_ = 0, wait_ = A_NONE; float actT = 0, actSpeed = 1, waitT = 0, waitS = 1;
    // 넘어가는 결: 목표가 바뀌면 지금 자세와의 차이(off)만 남겨 두고 용수철로 없앰. 몸통, 팔, 손목, 손가락이 저마다 다른 빠르기라 조금씩 엇갈려 움직임
    struct Way { int key = -1; float t = 9, q = 1, z = .8f, d0 = 0, pull = 0; Limb off{}, offV{}, out{}, outV{}; V3 at{}, v{}, lag{}, lagV{}; } way_[2];
    float off_[CTL_N] = {}, offV_[CTL_N] = {}, out_[CTL_N] = {}, outV_[CTL_N] = {}, kick_[CTL_N] = {}, kickV_[CTL_N] = {}, keyT_ = 9, keyQ_ = 1, kickT_ = 9, armQ_[2] = {1, 1}, step0_[2] = {}, stepD_[2] = {};
    int key_ = -1, armKey_[2] = {}, poseN_ = 0; bool snap_ = true;
    int mood_ = 0; float moodS = 0, moodLeft = 0, mv[MD_COUNT] = {};
    std::string talk_; float talkT = 0, talkU = .1f, mouth[5] = {}, talkW = 0;
    bool pat_ = false; float patW = 0, patX = 0, patTo = 0; bool grab_ = false; float grabW = 0; bool asleep_ = false; float sleepW = 0;
    V3 win_{}, winV{}, swing{}, swingV{};
    Sprite spr[4];
};
