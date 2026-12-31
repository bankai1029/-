---
name: verify
description: 클로드짱 앱의 변경이 실제로 맞게 도는지 확인. 3D 엔진, 동작, 포즈, 표정, 모델, 판별기, 대사, 화면을 바꾼 뒤나 사용자가 확인해 달라고 할 때 씀.
---

# 바꾼 것 확인하기

목표: 바뀐 부분을 실제로 돌려 보고, 결과(그림이나 출력)를 사용자에게 보여 주기. 새로 받은 클라우드 세션 기준이고, 명령은 저장소 맨 위에서 실행함.

## 빠른 검사

```bash
bash scripts/check.sh
```

`libgles-dev` 가 없으면 클라우드에서는 알아서 설치함. 30초쯤 걸림.

## 엔진을 그림으로 보기 (cpp, 모델)

```bash
apt-get install -y -qq libgles-dev libegl-dev libegl1 libgl1-mesa-dri
sh host/build.sh /tmp/chara
/tmp/chara app/src/main/assets/chara /tmp/out.png step 1 shot act 1 step .4 shot step .4 shot
/tmp/chara app/src/main/assets/gem /tmp/out_gem.png step 1 shot act 1 step .4 shot step .4 shot
```

나온 PNG 를 열어 봄. 동작 번호는 `engine.h` 에, 나머지 명령은 `host/main.cpp` 맨 위에 있음. 두 캐릭터가 엔진을 같이 쓰므로 둘 다 확인함.

모델이나 `convert_model.py` 를 바꿨으면 먼저 `python3 tools/convert_model.py` 를 돌림(numpy 필요). 바꾼 것이 없는데 `git status` 에 차이가 나오면 변환이 잘못된 것임.

## 앱 (Kotlin, 대사, 화면)

클라우드 세션에는 보통 안드로이드 도구가 없으므로 CI 로 확인함.

- 단위 테스트와 빌드: 브랜치에 올리면 자동으로 돎. `gh run list --branch <브랜치>` 로 보고, 실패하면 `gh run view <번호> --log-failed`
- 화면: `gh workflow run build.yml --ref <브랜치>` 로 가상 폰 검사를 돌리고 `shots-*` 를 받아 봄. 40분쯤 걸리니 화면이나 띄우기를 바꿨을 때만. `main` 이 아니면 배포되지 않음

## 확인할 때

- 틀려야 맞는 경우도 하나 해 봄. 예: 판별기라면 평범한 그림을 막지 않는지, 대사라면 다른 캐릭터 말투를 넣었을 때 검사가 잡는지. 해 본 뒤 되돌림.
- 여기서 확인하지 못한 것은 못 했다고 말함.
