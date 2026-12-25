# 클로드짱

폰 화면에 사는 3D 캐릭터 앱 (안드로이드 8.0 이상). 완벽한 아내인 척하지만 자꾸 들키는 클로드짱이 화면에 서 있습니다.

![앱 화면, 화면에 띄우기와 메뉴, 두 손가락으로 크게, 뽀뽀, 화면 가로막기, 포즈 고르기, 포즈 만들기, 움직이는 배경화면, 켠 앱에 한마디, 가로 화면](docs/screens.jpg)

**비공식 팬 앱입니다.** Anthropic이 만들거나 승인한 앱이 아니고, 대화는 구글 Gemini가 만듭니다.

## 설치

[최신 APK 받기](https://github.com/bankai1029/-/releases/latest/download/claudechan.apk) → 열어서 설치. 이미 깔려 있으면 덮어쓰기로 업데이트됩니다.

서명 키(`app/app.keystore`)가 이 공개 저장소에 들어 있어서 누구나 같은 서명으로 APK를 만들 수 있습니다. **이 저장소의 릴리스에서 받은 APK만 설치하세요.**

## 하는 일

| | |
|---|---|
| 앱 화면 | 창밖이 시간과 날씨를 따라가는 방. 누른 곳을 쳐다보고, 만진 곳마다 반응이 다름 |
| 화면에 띄우기 | 다른 앱 위에 서 있음. 가로 전체 화면에서도 보임. 꾹 눌러 옮기고, 두 손가락으로 크기를 바꾸고, 톡 누르면 메뉴 |
| 포즈 | 13가지 중에 고르거나, 손·발·고개를 직접 끌어서 만듦 |
| Claude 열기 | 화면까지 튀어나와 뽀뽀하고 열어 줌 (끌 수 있음) |
| 화면 묻기 | 누르면 지금 화면 한 장을 Gemini에 보여 주고 물어봄 |
| 야한 장면 막기 | 얼굴이 빨개지거나, 커튼을 치고 몸으로 가로막음 (처음엔 꺼져 있음) |
| 켠 앱에 한마디 | 어떤 앱을 켰는지 이름만 보고 한마디 함 (처음엔 꺼져 있음) |
| 움직이는 배경화면 | 고른 사진 위에 서 있음. 자리와 크기를 끌어서 정함 |
| 대화 | 머리 옆 말풍선. Gemini 무료 키를 설정에 넣으면 됨 ([키 받기](https://aistudio.google.com/apikey)) |
| 반응 | 시간, 충전, 배터리 부족, 과열, 날씨 |
| 바로가기 | 앱 아이콘 길게 누르기, 빠른 설정 버튼 |

### 무엇이 폰 밖으로 나가나

- 대화할 때 쓴 글, 그리고 '화면 묻기'를 눌러 물어볼 때의 화면 한 장: 구글 Gemini
- 날씨를 켰을 때의 약 1km 단위 위치나 도시 이름: Open-Meteo

키, 대화 기록, 배경 사진은 폰 안에만 저장합니다. 야한 장면 판별은 폰 안에서만 하고 화면 그림은 저장하거나 보내지 않습니다. 켠 앱 이름도 밖으로 나가지 않습니다.

## 구조

```
app/src/main/cpp/     3D 엔진 (C++ / OpenGL ES 3): 뼈대, 표정, 동작, 머리카락 흔들림
app/src/main/java/    앱 (Kotlin): 화면, 띄우기, 배경화면, 대사, 대화
model/claudechan.glb  캐릭터 모델 원본(앱용으로 가볍게 한 것)
tools/convert_model.py  모델 → 앱이 읽는 형식 (assets/chara)
tools/convert_eye.py  야한 장면 판별 모델 → 앱이 읽는 형식 (assets/eye.dat)
tools/emu_test.py     가상 폰에서 앱을 눌러 보고 화면을 찍는 검사
host/                 리눅스에서 엔진만 돌려 그림으로 확인하는 도구
```

- 대사: `Lines.kt` · 성격과 대화 규칙: `Talk.kt` · 동작: `act.cpp` · 포즈: `pose.cpp` · 화면 보기: `Watch.kt`, `eye.cpp`
- 모델을 바꾸면 `python3 tools/convert_model.py` 실행
- `main`에 올리면 GitHub Actions가 빌드하고, 가상 폰(안드로이드 11, 14, 16, 17)에서 눌러 본 뒤 릴리스에 올립니다.

## 도움받은 것

아이콘 [Phosphor Icons](https://phosphoricons.com) (MIT) · 날씨 [Open-Meteo](https://open-meteo.com) (CC BY 4.0) · 발 모양 참고 [MakeHuman](https://static.makehumancommunity.org) (CC0) · 야한 장면 판별 [NSFWJS](https://github.com/infinitered/nsfwjs) (MIT) · 그림 읽기 [stb_image](https://github.com/nothings/stb) (퍼블릭 도메인)
