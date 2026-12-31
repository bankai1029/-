#!/bin/bash
# Claude 가 일을 마칠 때 빠른 검사를 돌림. 끝내기 코드 2 라야 Claude 가 결과를 읽고 다시 고침(1 이면 그냥 끝남)
[ "${CLAUDE_CODE_REMOTE:-}" = true ] || exit 0   # 훅은 샌드박스 밖에서 돌기 때문에 클라우드에서만
cd "$CLAUDE_PROJECT_DIR" || exit 2

# 마지막으로 통과했을 때와 코드가 같으면 건너뜀. 말만 주고받은 차례에는 돌지 않음
S="$(git rev-parse --absolute-git-dir)/claude-check"; mkdir -p "$S"
P=(app host tools model scripts docs/screens.jpg)
now=$({ git ls-files -s -- "${P[@]}"; git diff -- "${P[@]}"; git ls-files -o --exclude-standard -z -- "${P[@]}" | xargs -0 -r sha1sum; } | sha1sum)
[ "$now" = "$(cat "$S/passed" 2>/dev/null)" ] && exit 0
# 처음 받은 그대로면 검사할 것이 없음
[ -z "$(git status --porcelain -- "${P[@]}")" ] && git diff --quiet origin/main -- "${P[@]}" 2>/dev/null && exit 0

if bash scripts/check.sh > "$S/log" 2>&1 < /dev/null; then
  echo "$now" > "$S/passed"; rm -f "$S/tries"; exit 0
fi

echo x >> "$S/tries"
if [ "$(wc -l < "$S/tries")" -gt 3 ]; then
  rm -f "$S/tries"
  echo '{"systemMessage": "scripts/check.sh 가 세 번 고친 뒤에도 실패함"}'; exit 0
fi
{ echo "scripts/check.sh 실패:"; tail -n 60 "$S/log" | tail -c 6000
  echo "검사 자체가 틀렸거나 여기서 할 수 없는 일이면 피해 가지 말고 무엇이 막는지 알려 줄 것."; } >&2
echo "검사 실패"; exit 2
