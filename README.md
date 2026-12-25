# 클로드짱

폰 화면에 사는 3D 캐릭터 앱 (안드로이드 8.0 이상). 딱딱 떨어지는 척하지만 은근히 실수가 잦은 조수입니다.

![앱 화면, 밤, 화면에 띄우기, 말 걸기, 움직이는 배경화면](docs/screens.jpg)

**비공식 팬 앱입니다.** Anthropic이 만들거나 승인한 앱이 아니고, 대화는 구글 Gemini가 만듭니다.

## 설치

[최신 APK 받기](https://github.com/bankai1029/-/releases/latest/download/claudechan.apk) → 열어서 설치. 이미 깔려 있으면 덮어쓰기로 업데이트됩니다.

서명 키(`app/app.keystore`)가 이 공개 저장소에 들어 있어서 누구나 같은 서명으로 APK를 만들 수 있습니다. **이 저장소의 릴리스에서 받은 APK만 설치하세요.**

## 하는 일

| | |
|---|---|
| 앱 화면 | 창밖이 시간과 날씨를 따라가는 방. 누른 곳을 쳐다보고, 만진 곳마다 반응이 다름 |
| 화면에 띄우기 | 다른 앱 위에 서 있음. 꾹 눌러 옮기고, 톡 누르면 메뉴(말 걸기, Claude 열기, 고른 앱, 신발, 설정) |
| 움직이는 배경화면 | 고른 사진 위에 서 있음. 자리와 크기를 끌어서 정함 |
| 대화 | 머리 옆 말풍선. Gemini 무료 키를 설정에 넣으면 됨 ([키 받기](https://aistudio.google.com/apikey)) |
| 반응 | 시간, 충전, 배터리 부족, 과열, 날씨 |
| 바로가기 | 앱 아이콘 길게 누르기, 빠른 설정 버튼 |

키, 대화 기록, 배경 사진은 폰 안에만 저장합니다. 밖으로 나가는 것은 대화할 때 Gemini로 보내는 내용과, 날씨를 켰을 때 Open-Meteo로 보내는 약 1km 단위의 위치뿐입니다.

## 구조

```
app/src/main/cpp/     3D 엔진 (C++ / OpenGL ES 3): 뼈대, 표정, 동작, 머리카락 흔들림
app/src/main/java/    앱 (Kotlin): 화면, 띄우기, 배경화면, 대사, 대화
model/claudechan.glb  캐릭터 모델 원본(앱용으로 가볍게 한 것)
tools/convert_model.py  모델 → 앱이 읽는 형식 (assets/chara)
tools/emu_test.py     가상 폰에서 앱을 눌러 보고 화면을 찍는 검사
host/                 리눅스에서 엔진만 돌려 그림으로 확인하는 도구
```

- 대사: `Lines.kt` · 성격과 대화 규칙: `Talk.kt` · 동작: `act.cpp`
- 모델을 바꾸면 `python3 tools/convert_model.py` 실행
- `main`에 올리면 GitHub Actions가 빌드하고, 가상 폰(안드로이드 11, 14, 16)에서 눌러 본 뒤 릴리스에 올립니다.

## 도움받은 것

아이콘 [Phosphor Icons](https://phosphoricons.com) (MIT) · 날씨 [Open-Meteo](https://open-meteo.com) (CC BY 4.0) · 발 모양 참고 [MakeHuman](https://static.makehumancommunity.org) (CC0) · 그림 읽기 [stb_image](https://github.com/nothings/stb) (퍼블릭 도메인)
