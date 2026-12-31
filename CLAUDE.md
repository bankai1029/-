# 클로드짱

앱 설명과 파일별 역할은 README.md 에 있음. 여기에는 코드만 봐서는 알기 어려운 것만 적음.

## 배포

- `main` 에 올리면 검사를 거쳐 곧바로 공개 릴리스로 나가고, 이전 릴리스는 지워짐. 그래서 작업은 다른 브랜치에서 하고, 사용자가 배포를 원할 때 `main` 에 합침.
- 브랜치에 올리면 빌드와 단위 테스트만 돌고 배포는 안 됨. 가상 폰 검사는 40분쯤 걸려서 `main` 이나 수동 실행 때만 돎.
- `app/app.keystore` 와 서명 설정은 바꾸지 않음. 서명이 달라지면 이미 깐 사람이 덮어쓰기로 업데이트할 수 없음.

## 만들어진 파일

직접 고치면 다음 변환 때 사라지므로 원본을 고치고 다시 변환함.

- `assets/chara`, `assets/gem`, `cpp/bones.h`: `model/*.glb` 나 `tools/convert_model.py` 를 고친 뒤 `python3 tools/convert_model.py`
- `assets/eye.dat`: `tools/eye_prompts.py` 등을 고친 뒤 `tools/convert_eye.py` (torch 와 모델 내려받기 필요)
- `assets/rate.dat`: `tools/convert_rate.py` (원본 onnx 필요)

## 검사

- 빠른 검사는 `bash scripts/check.sh`. 화면이나 동작을 바꿨으면 `verify` 스킬로 그림까지 확인함.
- 바꾼 부분의 검사를 한 번, 끝날 때 전체를 한 번 돌리면 충분함. 통과한 검사를 되풀이하거나 속도를 재는 일은 부탁받았을 때만. 재현이 어려운 버그나 판별기처럼 위험한 변경은 필요한 만큼 확인함.
- Gradle 래퍼가 없음. CI 는 Gradle 8.7, 자바 17 을 씀.

## 글

- 주석, 커밋 메시지, 앱 문구는 한국어. 주석에는 무엇보다 왜 그렇게 했는지를 적음.
- 두 캐릭터는 말투가 서로 다르고 `LinesTest.kt` 가 이를 검사함. 대사를 더할 때는 `ClaudeVoice.kt` 와 `GemVoice.kt` 의 기존 말투를 따름.
- 부탁받은 것만 고침. 다른 문제를 발견하면 고치지 말고 끝에 알려 줌.
