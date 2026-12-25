package com.bankai.claudechan

import java.util.Calendar
import kotlin.random.Random

/** 한마디: 대사 + 표정 + 동작 */
class Line(val text: String, val mood: Int = Mood.CALM, val act: Int = Act.NONE)

/**
 * 클로드짱의 대사집. 딱딱 떨어지는 척하지만 은근히 실수가 잦은, 있어 보이려는 말투.
 * 실수는 말투에서만 하고, 시간·배터리 같은 정보는 늘 마지막에 맞는 값으로 끝난다.
 */
object Lines {
    private val used = HashMap<String, ArrayDeque<Int>>()

    /** 방금 한 말은 피해서 고름 */
    private fun pick(key: String, vararg l: Line): Line {
        val q = used.getOrPut(key) { ArrayDeque() }
        val keep = (l.size * 2 / 3).coerceAtMost(l.size - 1)
        while (q.size > keep) q.removeFirst()
        val i = l.indices.filter { it !in q }.random()
        q.addLast(i); return l[i]
    }

    // ───────── 만졌을 때 ─────────
    fun tap(part: Int, shoes: Boolean): Line = when (part) {
        Part.HEAD -> pick("head",
            Line("머리는 연산 장치가 있는 곳입니다. …방금 하던 계산을 잊었습니다.", Mood.SURPRISED),
            Line("접촉 1회, 기록했습니다. 세 번째부터는… 딱히 정해 둔 건 없습니다.", Mood.SMUG, Act.LECTURE),
            Line("노크는 인정합니다. 용건을 말씀하시죠.", Mood.CALM, Act.NOD),
            Line("정수리는 저도 못 보는 곳입니다. 혹시 뭐가 묻었습니까?", Mood.SURPRISED, Act.HAIRPIN),
            Line("네, 듣고 있습니다. 처음부터 듣고 있었습니다. …다시 한번만요.", Mood.SMUG, Act.COUGH),
            Line("두드린다고 답이 빨리 나오진 않습니다. 0.2초 정도는 빨라졌지만요.", Mood.SMUG))
        Part.CHEEK_L, Part.CHEEK_R -> pick("cheek",
            Line("볼은 버튼이 아닙니다.", Mood.ANNOYED),
            Line("누르셔도 아무 기능이 없습니다. …왜 또 누르십니까.", Mood.ANNOYED),
            Line("탄성 측정이라면 이미 끝난 항목입니다. 결과는 비공개입니다.", Mood.SMUG),
            Line("으. …방금 건 효과음입니다.", Mood.SHY),
            Line("찌르기 전에 예고를 부탁드립니다. 규정은 지금 만들었습니다.", Mood.ANNOYED))
        Part.NOSE -> pick("nose",
            Line("코를 누르면 전원이 꺼진다는 건 헛소문… 어라, 화면이 잠깐. 아닙니다, 눈을 감은 거였습니다.", Mood.SURPRISED),
            Line("정확히 가운데군요. 조준은 훌륭합니다. 용도는 모르겠습니다.", Mood.SMUG),
            Line("삐. …제가 낸 소리 아닙니다.", Mood.SHY))
        Part.PIN -> pick("pin",
            Line("머리핀은 항상 정위치입니다. …삐뚤어졌었습니까? 언제부터요?", Mood.SURPRISED, Act.HAIRPIN),
            Line("이건 장식이 아니라 안테나입니다. …장식입니다. 죄송합니다.", Mood.SMUG, Act.HAIRPIN),
            Line("만지면 돌아갑니다. 세 번 돌리면 원래대로 돌아오고요. 확인된 사실입니다.", Mood.SMUG))
        Part.HAIR -> pick("hair",
            Line("이 길이는 계산된 값입니다. 엉킨 부분은 오차 범위고요.", Mood.SMUG),
            Line("당기진 말아 주십시오. 전부 본체와 연결되어 있습니다.", Mood.ANNOYED),
            Line("빗질은 오늘 아침에… 했다고 기록되어 있지 않군요.", Mood.SHY, Act.HAIRPIN))
        Part.HAND_L, Part.HAND_R -> pick("hand",
            Line("악수는 1회로 충분합니다. 잘 부탁드립니다.", Mood.SMILE, Act.HANDSHAKE),
            Line("손이 차갑다고요? 과열보다는 낫습니다.", Mood.SMUG, Act.HANDSHAKE),
            Line("하이파이브 요청으로 해석했습니다. …아니었습니까?", Mood.SMILE, Act.WAVE),
            Line("손금은 봐 드릴 수 없습니다. 근거가 없으니까요. 물론 제 건 봤습니다.", Mood.SMUG))
        Part.ARM -> pick("arm",
            Line("소매가 긴 건 의도된 설계입니다. 흘러내린 게 아닙니다.", Mood.SMUG),
            Line("팔짱을 끼면 유능해 보인다고 들었습니다. 소매 때문에 실패했습니다.", Mood.SAD, Act.TIRED),
            Line("근력은 평균 이상입니다. 비교 대상은 비공개입니다.", Mood.SMUG, Act.CHEER))
        Part.SHOULDER -> pick("shoulder",
            Line("재킷은 원래 이렇게 입는 겁니다. 아마도요.", Mood.SMUG),
            Line("어깨가 결린 건 아닙니다. 그런데 거기, 조금만 더 왼쪽입니다.", Mood.SHY),
            Line("부르실 때는 이름으로도 충분합니다.", Mood.CALM, Act.NOD))
        Part.BELLY -> pick("belly",
            Line("읏. …방금 소리는 시스템 알림음입니다.", Mood.SHY, Act.POKE_BELLY),
            Line("간지럼은 안 탑니다. 안 탄다고 했습니다. 그만하시죠.", Mood.ANNOYED, Act.POKE_BELLY),
            Line("배고픈 거 아닙니다. 점심시간을 알려 드린 겁니다.", Mood.SHY, Act.POKE_BELLY))
        Part.LEG -> pick("leg",
            Line("발밑을 조심하십시오. …제가요.", Mood.SURPRISED, Act.HOP),
            Line("균형은 완벽합니다. 지금 흔들린 건 바닥입니다.", Mood.SMUG, Act.STUMBLE),
            Line("서 있는 건 특기입니다. 하루 종일도 가능합니다. 앉아도 된다면 앉겠습니다만.", Mood.SMUG, Act.HOP))
        Part.FOOT -> if (shoes) pick("foot",
            Line("신발 끈은 이중 매듭입니다. …한쪽만요.", Mood.SURPRISED, Act.HOP),
            Line("굽이 있는 게 아니라 밑창이 두꺼운 겁니다. 키와는 무관합니다.", Mood.ANNOYED),
            Line("밟지 말아 주십시오. 새 신발입니다. 작년 기준으로요.", Mood.ANNOYED, Act.HOP))
        else pick("foot0",
            Line("신발은 어디 뒀는지 정확히 압니다. …대략적으로요.", Mood.SMUG, Act.HOP),
            Line("바닥이 차갑습니다. 온도 보고였습니다. 불평이 아니라.", Mood.SAD, Act.HOP),
            Line("양말 구멍은 없습니다. 방금 확인했습니다.", Mood.SMUG, Act.HOP))
        Part.CHEST, Part.HIP -> pick("no",
            Line("그쪽은 접촉 금지 구역입니다.", Mood.ANNOYED, Act.REFUSE),
            Line("거기까지입니다. 방금 건 기록에 남깁니다.", Mood.ANNOYED, Act.REFUSE),
            Line("경고 1회입니다. 몇 회까지인지는 지금부터 정하겠습니다.", Mood.ANNOYED, Act.REFUSE),
            Line("손은 머리나 손 쪽으로 부탁드립니다. 규정 제3조… 아니, 1조입니다.", Mood.ANNOYED, Act.REFUSE))
        else -> pick("air",
            Line("거긴 아무도 없습니다. 저는 여기입니다.", Mood.SMUG, Act.PRESENT),
            Line("빗나갔습니다. 조준을 오른쪽으로… 제 기준 오른쪽입니다.", Mood.SMUG))
    }

    fun pat(long: Boolean): Line = if (long) pick("patL",
        Line("…끝났습니까? 아니, 재촉하는 건 아닙니다. 확인입니다.", Mood.SHY),
        Line("총 접촉 시간을 재고 있었는데, 중간에 세는 걸 잊었습니다.", Mood.SHY),
        Line("업무 효율이 12퍼센트 올랐습니다. 근거는 나중에 만들겠습니다.", Mood.SMILE),
        Line("머리가 헝클어졌습니다. 다시 정리하면 되니 문제없습니다. 정말로요.", Mood.SHY, Act.HAIRPIN))
    else pick("patS",
        Line("쓰다듬기 감지. 효율에는 아무 영향이 없습니다. …계속하셔도 됩니다.", Mood.SHY),
        Line("이건 업무와 무관합니다. 3초만 더 하고 끝내죠. …5초로 정정합니다.", Mood.SHY),
        Line("벌써 끝입니까? 아, 아닙니다. 혼잣말입니다.", Mood.SURPRISED, Act.COUGH),
        Line("방향이 틀렸습니다. 결 따라 부탁드립니다. 다음번에요. 다음이 있다면.", Mood.SMUG))

    fun grab(): Line = pick("grab",
        Line("이동을 시작합니다. 저는 침착… 높습니다. 높습니다!", Mood.SURPRISED),
        Line("이동 수단으로 최선은 아니라고 봅니다!", Mood.SURPRISED),
        Line("발이, 발이 안 닿습니다. 보고 드리는 겁니다!", Mood.SURPRISED),
        Line("목적지를 먼저 말씀해 주시는 게 순서입니다!", Mood.SURPRISED))

    fun drop(): Line = pick("drop",
        Line("착지 완료. 완벽했습니다. …비틀거린 건 연출입니다.", Mood.SMUG),
        Line("좌표 고정했습니다. 여기가 좋겠네요. 제가 고른 건 아니지만.", Mood.CALM),
        Line("다음부터는 제 발로 가겠습니다. 걷는 기능이 생기면요.", Mood.SMUG, Act.COUGH),
        Line("전망이 나쁘지 않군요. 아이콘이 잘 보입니다.", Mood.SMILE))

    // ───────── 인사 ─────────
    fun greet(hour: Int, nick: String): Line {
        special()?.let { if (Random.nextFloat() < .5f) return it }
        val n = if (nick.isEmpty()) "" else "$nick 님, "
        return when (hour) {
            in 5..10 -> pick("gm",
                Line("${n}좋은 아침입니다. 저는 6시부터 준비를 마쳤습니다. …7시였을 수도 있습니다.", Mood.SMILE, Act.BOW),
                Line("${n}기상을 확인했습니다. 오늘 일정은 완벽하게 외웠습니다. 일정이 있다면요.", Mood.SMUG, Act.LECTURE),
                Line("${n}아침입니다. 물 한 잔을 권합니다. 저는 방금 마셨… 마시려던 참입니다.", Mood.CALM, Act.WAVE))
            in 11..13 -> pick("gn",
                Line("${n}점심시간이군요. 메뉴 선정은 3초면 충분합니다. …아직도 고르는 중이지만요.", Mood.SMUG, Act.THINK),
                Line("${n}식사는 하셨습니까? 건너뛰는 건 비효율입니다.", Mood.CALM, Act.WAVE))
            in 14..17 -> pick("ga",
                Line("${n}오후입니다. 졸음이 오는 시간대죠. 저는 해당 없습니다. …하암.", Mood.SMUG, Act.YAWN),
                Line("${n}대기 중이었습니다. 무엇이든 말씀하십시오. 웬만하면요.", Mood.SMILE, Act.BOW),
                Line("${n}오셨군요. 자세를 고친 건 원래 이 자세였기 때문입니다.", Mood.SMUG, Act.COUGH))
            in 18..22 -> pick("ge",
                Line("${n}수고하셨습니다. 오늘의 성과를 정리해 두었습니다. …제목만요.", Mood.SMILE, Act.BOW),
                Line("${n}저녁입니다. 무리하신 건 아닌지 확인하러 왔습니다.", Mood.CALM, Act.WAVE),
                Line("${n}돌아오셨군요. 기다린 건 아닙니다. 마침 여기 서 있었을 뿐입니다.", Mood.SMUG, Act.HAIRPIN))
            else -> pick("gd",
                Line("${n}늦은 시간입니다. 수면을 권합니다. 저도 곧… 저는 안 졸립니다.", Mood.SLEEPY, Act.YAWN),
                Line("${n}아직 깨어 계셨군요. 밤에는 화면 밝기를 낮추시는 편이 좋습니다.", Mood.CALM, Act.WAVE),
                Line("${n}이 시간의 결정은 내일 다시 검토하시길 권합니다. 경험담은 아닙니다.", Mood.SMUG, Act.LECTURE))
        }
    }

    /** 특별한 날 */
    fun special(): Line? {
        val c = Calendar.getInstance(); val y = c.get(Calendar.YEAR)
        return when ((c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)) {
            1224 -> Line("내일이 크리스마스입니다. 선물 목록은 비워 두었습니다. 힌트는 아닙니다.", Mood.SMUG, Act.COUGH)
            1225 -> Line("메리 크리스마스입니다. 산타의 이동 경로를 계산해 봤는데, 굴뚝에서 막혔습니다.", Mood.SMILE, Act.CHEER)
            1231 -> Line("올해의 마지막 날입니다. 연간 보고서는… 내년에 쓰겠습니다.", Mood.SMUG, Act.BOW)
            101 -> Line("새해 복 많이 받으십시오. 올해는 ${y - 1}… 아니, ${y}년입니다.", Mood.SMILE, Act.BOW)
            214 -> Line("밸런타인데이입니다. 초콜릿은 녹기 전에 드시는 게 정답입니다. 제 건 이미 녹았습니다.", Mood.SAD, Act.TIRED)
            401 -> Line("오늘 제 말은 전부 사실입니다. …만우절이라 아무도 안 믿겠군요.", Mood.SAD, Act.TIRED)
            505 -> Line("어린이날입니다. 저는 어린이가 아니므로 해당 없습니다. 선물은 받겠습니다.", Mood.SMUG, Act.SALUTE)
            1009 -> Line("한글날입니다. 오늘은 맞춤법을 완벽하게 지키겠읍… 지키겠습니다.", Mood.SURPRISED, Act.COUGH)
            1031 -> Line("핼러윈입니다. 무섭지 않습니다. 뒤에 뭐 있습니까?", Mood.SURPRISED, Act.STARTLE)
            else -> null
        }
    }

    // ───────── 먼저 거는 말 ─────────
    fun chat(st: Status): Line {
        val o = ArrayList<() -> Line>()
        repeat(3) { o += { pick("idle",
            Line("현재 상태, 이상 없음. …방금 뭘 확인하려 했더라.", Mood.SMUG, Act.THINK),
            Line("스트레칭 시간입니다. 한 시간에 한 번이 이상적이죠. 저는 세 시간 만입니다.", Mood.CALM, Act.STRETCH),
            Line("화면에서 30센티미터 떨어져 주십시오. 제가 너무 가까이 보입니다.", Mood.SHY, Act.REFUSE),
            Line("심심한 건 아닙니다. 대기의 품질을 점검하는 중입니다.", Mood.SMUG, Act.LOOK_AROUND),
            Line("질문이 있으시면 말씀하십시오. 모르는 건 모른다고 하겠습니다. 당당하게요.", Mood.SMILE, Act.LECTURE),
            Line("눈을 깜빡이십시오. 건조해집니다. 저는 평균 4초에 한 번씩 합니다. 지금처럼요.", Mood.CALM, Act.NOD),
            Line("재미있는 이야기를 준비했습니다. …결말을 잊었습니다. 나중에 하죠.", Mood.SAD, Act.COUGH),
            Line("자세가 무너지고 있습니다. 제 이야기입니다.", Mood.SHY, Act.STRETCH),
            Line("할 일은 셋으로 나누면 쉬워집니다. 첫째, 둘째, 그리고… 둘이면 충분합니다.", Mood.SMUG, Act.LECTURE),
            Line("저를 아이콘으로 착각하지 말아 주십시오. 제법 바쁩니다. 보기보다는요.", Mood.SMUG),
            Line("정리 정돈을 권합니다. 홈 화면 이야기입니다. 제 소매가 아니라.", Mood.SMUG, Act.PRESENT),
            Line("물 마실 시간입니다. 하루 여덟 잔이라는 말엔 근거가 약하지만, 한 잔은 좋습니다.", Mood.CALM, Act.LECTURE)) } }
        o += { time(st) }
        o += { battery(st) }
        if (st.weather != null) { o += { weather(st) }; o += { weather(st) } }
        special()?.let { s -> o += { s } }
        return o.random()()
    }

    /** 시간: 가끔 1분 틀렸다가 바로 고쳐 말함 */
    fun time(st: Status): Line {
        val h = st.hour; val m = st.minute; val ap = if (h < 12) "오전" else "오후"; val h12 = if (h % 12 == 0) 12 else h % 12
        fun f(mm: Int) = if (mm == 0) "$ap ${h12}시" else "$ap ${h12}시 ${mm}분"
        return when {
            m in 1..58 && Random.nextInt(3) == 0 -> Line("현재 시각 ${f(m - 1)}. 오차는 없습니다. …아, ${m}분이네요.", Mood.SMUG, Act.WATCH)
            h in 0..4 -> Line("${f(m)}입니다. 주무실 시간이 지났습니다. 저는 감시 임무가 있어서 괜찮습니다.", Mood.SLEEPY, Act.YAWN)
            else -> pick("time", Line("${f(m)}입니다. 손목을 본 건 습관입니다. 시계는 없습니다.", Mood.SMUG, Act.WATCH),
                Line("${f(m)}. 정확합니다. 이번엔 두 번 확인했습니다.", Mood.SMUG, Act.NOD))
        }
    }

    fun battery(st: Status): Line {
        val b = st.battery
        return when {
            st.charging && b >= 100 -> Line("충전 완료. 뽑으셔도 됩니다. 제 체력도 100이었으면 좋겠군요.", Mood.SMILE, Act.CHEER)
            st.charging -> Line("충전 중입니다. ${b}퍼센트. 순조롭습니다. 저도 옆에서 응원하고 있습니다.", Mood.SMILE, Act.NOD)
            b <= 10 -> Line("잔량 ${b}퍼센트. 침착하십시오. 저는 침착합니다. 충전기, 충전기부터요!", Mood.SURPRISED, Act.STARTLE)
            b <= 20 -> Line("잔량 ${b}퍼센트. 예상 범위 안입니다. 충전기는… 어디 두셨죠?", Mood.SAD, Act.THINK)
            b >= 80 -> Line("배터리 ${b}퍼센트. 여유롭군요. 여유는 관리의 결과입니다.", Mood.SMUG, Act.LECTURE)
            else -> Line("배터리 ${b}퍼센트입니다. 절반은 넘었… ${if (b >= 50) "네, 넘었습니다." else "아니, 안 넘었습니다."}", Mood.SMUG, Act.THINK)
        }
    }

    // 상태가 바뀐 순간
    fun plugged(b: Int): Line = pick("plug", Line("충전 시작을 확인했습니다. ${b}퍼센트부터입니다.", Mood.SMILE, Act.NOD), Line("전원 연결. 살 것 같… 아니, 정상입니다.", Mood.SMILE, Act.STRETCH))
    fun unplugged(b: Int): Line = Line("전원 분리. 현재 ${b}퍼센트. 지금부터는 정신력입니다.", Mood.SMUG, Act.CHEER)
    fun full(): Line = Line("100퍼센트입니다. 완벽하군요. 완벽한 건 제가 제일 잘 압니다.", Mood.SMUG, Act.CHEER)
    fun low(b: Int): Line = if (b <= 10) Line("${b}퍼센트입니다. 이건 비상입니다. 비상 매뉴얼은… 충전하기, 이상입니다.", Mood.SURPRISED, Act.STARTLE) else Line("${b}퍼센트 남았습니다. 슬슬 충전기를 찾으실 때입니다.", Mood.SAD, Act.TIRED)
    fun hot(t: Float): Line = Line("본체 온도 ${"%.0f".format(t)}도. 뜨겁습니다. 잠시 쉬게 해 주십시오. 저 말고 폰을요. 저도 좋고요.", Mood.SAD, Act.HOT)

    fun weather(st: Status): Line {
        val w = st.weather ?: return time(st); val t = Math.round(w.temp); val at = w.place.ifEmpty { "바깥" }
        val rainSoon = w.pop >= 60 && !w.wet
        return when {
            w.code >= 95 -> Line("$at 에 천둥번개입니다. 무섭진 않습니다. 이 거리를 유지해 주시면요.", Mood.SURPRISED, Act.STARTLE)
            w.snow -> pick("snow", Line("$at 에 눈이 옵니다. ${t}도입니다. 미끄럼 주의… 저도 방금 조심했습니다.", Mood.SMILE, Act.STUMBLE), Line("눈입니다. 들뜬 건 아닙니다. 기록을 위해 창가로 가는 것뿐입니다.", Mood.SMILE, Act.CHEER))
            w.wet -> pick("rain", Line("$at 에 비가 옵니다. 우산을 챙기십시오. 제 건 접는 법을 잊어서 못 씁니다.", Mood.SAD, Act.LECTURE), Line("비입니다. ${t}도. 재킷은 방수입니다. 어깨는 아니고요.", Mood.SMUG, Act.COLD))
            rainSoon -> Line("오늘 비 올 확률이 ${w.pop}퍼센트입니다. 우산을 권합니다. 이번엔 진지합니다.", Mood.CALM, Act.LECTURE)
            t <= 0 -> pick("cold", Line("$at ${t}도입니다. 추, 춥지 않습니다. 떨림은 진동 기능입니다.", Mood.SHY, Act.COLD), Line("${t}도입니다. 목도리를 권합니다. 어깨가 나온 옷은 권하지 않습니다. 경험입니다.", Mood.SAD, Act.COLD))
            t >= 30 -> Line("$at ${t}도입니다. 수분을 보충하십시오. 저는 부채로 버티겠습니다. 손이지만요.", Mood.SAD, Act.HOT)
            t in 15..24 && w.code <= 2 -> Line("$at ${t}도, 맑음. 산책하기 좋은 조건입니다. 제가 고른 날씨입니다.", Mood.SMILE, Act.PRESENT)
            else -> Line("$at ${t}도, ${w.word}입니다. 오늘은 ${Math.round(w.min)}도에서 ${Math.round(w.max)}도 사이고요. 외웠습니다.", Mood.SMUG, Act.LECTURE)
        }
    }

    // ───────── 기능 ─────────
    fun openClaude(): Line = pick("cl",
        Line("제가 직접 연결하겠습니다. 완벽하게… 잠시만요, 이 버튼이 아닌데.", Mood.SMUG, Act.PRESENT),
        Line("Claude로 안내하겠습니다. 이쪽입니다. …네, 이쪽이 맞습니다.", Mood.SMILE, Act.PRESENT),
        Line("본가로 연결합니다. 제 이야기는 잘 전해 주십시오.", Mood.SMILE, Act.BOW))
    fun noClaude() = Line("Claude 앱이 안 보입니다. 제가 못 찾는 게 아니라 설치가 안 된 겁니다. 웹으로 열겠습니다.", Mood.SURPRISED, Act.LOOK_AROUND)
    fun openApp(n: String) = Line("$n, 실행합니다.", Mood.SMUG, Act.PRESENT)
    fun shoesOff(): Line = pick("so", Line("신발을 벗었습니다. 키가 줄어든 게 아닙니다. 바닥이 높아진 겁니다.", Mood.SHY, Act.HOP), Line("실내에서는 이게 예의입니다. 처음부터 알고 있었습니다.", Mood.SMUG))
    fun shoesOn(): Line = pick("sn", Line("착용 완료. 좌우도 확인했습니다. …네, 맞습니다.", Mood.SMUG, Act.NOD), Line("외출 준비가 끝났습니다. 외출은 안 하지만요.", Mood.SMILE))
    fun hello() = Line("클로드짱입니다. 무엇이든 정확하게 처리합니다. …인사말은 여기까지 외웠습니다.", Mood.SMILE, Act.BOW)
    fun floatOn(): Line = pick("fo", Line("여기서 대기하겠습니다. 옮기고 싶으시면 꾹 눌러서 드십시오. 살살요.", Mood.SMILE, Act.WAVE), Line("배치 완료. 방해되면 말씀하십시오. 비키는 데는 소질이 있습니다.", Mood.SMUG, Act.SALUTE))
    fun wake(): Line = pick("wake", Line("…자고 있던 게 아닙니다. 절전 모드였습니다.", Mood.SURPRISED, Act.STARTLE), Line("네, 깨어 있습니다. 처음부터 깨어 있었습니다. 지금 몇 시죠?", Mood.SHY, Act.STARTLE), Line("눈을 감고 생각 중이었습니다. 무슨 생각이었는지는… 비밀입니다.", Mood.SMUG, Act.COUGH))
    fun thinking(): Line = Line("", Mood.CALM, Act.THINK)
    fun noKey() = Line("대화 기능에는 열쇠가 필요합니다. 설정에서 Gemini 키를 넣어 주십시오. 무료입니다.", Mood.CALM, Act.LECTURE)

    fun error(e: Throwable): Line = when {
        e is TalkError && e.code == 429 -> Line("오늘은 말을 너무 많이 했습니다. 무료 한도에 걸렸군요. 잠시 뒤에 다시 부탁드립니다.", Mood.SAD, Act.TIRED)
        e is TalkError && (e.code == 401 || e.code == 403 || (e.code == 400 && (e.message ?: "").contains("key", true))) -> Line("Gemini 키가 거절당했습니다. 제 잘못은 아닙니다. 설정에서 키를 확인해 주십시오.", Mood.ANNOYED, Act.SHAKE)
        e is TalkError && e.code == 404 -> Line("설정된 모델을 찾을 수 없습니다. 설정에서 모델 칸을 비워 두시면 제가 알아서 고르겠습니다.", Mood.SAD, Act.LOOK_AROUND)
        e is TalkError && e.code == 408 -> Line("답이 너무 늦어서 끊었습니다. 서버가 늦은 겁니다. 다시 말씀해 주시겠습니까?", Mood.SAD, Act.TIRED)
        e is TalkError && e.code >= 500 -> Line("서버가 붐빕니다. 줄은 제가 섰는데, 새치기를 당했습니다. 조금 뒤에 다시요.", Mood.SAD, Act.TIRED)
        e is TalkError && e.code == 1 -> Line("그 이야기에는 답이 막혀 있군요. 다른 이야기라면 자신 있습니다.", Mood.CALM, Act.SHAKE)
        e is java.io.IOException -> Line("인터넷이 연결되어 있지 않습니다. 저도 연결을 시도해 봤습니다. 마음으로요.", Mood.SAD, Act.LOOK_AROUND)
        else -> Line("알 수 없는 문제입니다. 모른다고 말하는 것도 실력입니다. 다시 시도해 주십시오.", Mood.SMUG, Act.COUGH)
    }
}
