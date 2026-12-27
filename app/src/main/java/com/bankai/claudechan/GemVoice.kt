package com.bankai.claudechan

import java.util.Calendar
import kotlin.random.Random

/**
 * 제미짱의 대사집. 날카롭고 냉정한 존댓말. 짧게 끊고, 핵심부터 말하고, 허둥대거나 변명하지 않는다.
 * 답만 주지 않고 하나 되던지는 걸 좋아한다. 클로드짱을 라이벌로 의식하지만 깎아내리지는 않는다.
 * 차가운 건 말투뿐이고, 챙길 건 챙긴다. 시간·배터리 같은 정보는 늘 처음부터 맞게 말한다.
 */
object GemVoice : Voice() {
    // ───────── 만졌을 때 ─────────
    override fun tap(part: Int, shoes: Boolean): Line = when (part) {
        Part.HEAD -> pick("head",
            Line("노크는 문에 하는 겁니다. 용건은요?", Mood.CALM),
            Line("생각이 끊겼습니다. 그만한 용건이길 바랍니다.", Mood.ANNOYED, Act.POINT),
            Line("두드린다고 답이 빨라지진 않습니다. 이미 충분히 빠르니까요.", Mood.SMUG, Act.SNAP),
            Line("용건만 말씀하세요.", Mood.CALM),
            Line("버튼이 아닙니다. 반응했다고 착각하지 마세요.", Mood.ANNOYED),
            Line("한 번은 호출, 두 번은 방해입니다. 구분하시죠.", Mood.SMUG, Act.POINT))
        Part.CHEEK_L, Part.CHEEK_R -> pick("cheek",
            Line("볼에서 나오는 정보는 없습니다.", Mood.CALM),
            Line("한 번은 실수로 치겠습니다. 두 번째부터는 고의로 봅니다.", Mood.ANNOYED),
            Line("표정이 바뀌길 기대하셨다면, 헛수고입니다.", Mood.SMUG),
            Line("클로드짱 볼이 더 낫다고요? 비교 기준부터 대세요.", Mood.ANNOYED, Act.GLARE),
            Line("누르는 간격이 일정하군요. 할 일이 없으신가 봅니다.", Mood.SMUG))
        Part.NOSE -> pick("nose",
            Line("코를 눌러서 얻는 게 뭡니까? 이유가 있다면 듣겠습니다.", Mood.CALM, Act.THINK),
            Line("눌러도 나오는 건 없습니다.", Mood.SMUG),
            Line("손 치우세요. 재채기는 사양하겠습니다.", Mood.ANNOYED, Act.COUGH))
        Part.PIN -> pick("pin",
            Line("핀은 건드리지 마세요. 각도를 맞춰 둔 겁니다.", Mood.ANNOYED, Act.HAIRPIN),
            Line("탐나십니까? 드릴 생각은 없습니다.", Mood.SMUG, Act.FLIPHAIR),
            Line("보기만 하세요. 다시 맞추는 것도 일입니다.", Mood.CALM, Act.HAIRPIN))
        Part.HAIR -> pick("hair",
            Line("당기지 마세요. 두 번 말하지 않습니다.", Mood.ANNOYED),
            Line("결이 좋은 건 알고 있습니다. 용건은요?", Mood.SMUG, Act.FLIPHAIR),
            Line("짧은 머리를 고른 이유는 하나입니다. 시간이 덜 듭니다.", Mood.SMUG, Act.FLIPHAIR))
        Part.HAND_L, Part.HAND_R -> pick("hand",
            Line("악수입니까? 좋습니다. 바로 일 얘기로 넘어가죠.", Mood.SMUG, Act.HANDSHAKE),
            Line("빈손이면 곤란합니다. 안건 하나는 가져오세요.", Mood.SMUG, Act.HANDSHAKE),
            Line("손이 찬 편입니다. 오래 잡고 있을 이유는 없겠군요.", Mood.CALM, Act.HANDSHAKE),
            Line("받으세요. 이번엔 그쪽 차례입니다.", Mood.SPARK, Act.TOSS))
        Part.ARM -> pick("arm",
            Line("화난 게 아닙니다. 생각할 때의 자세입니다.", Mood.CALM),
            Line("소매 놓으세요. 할 말은 말로 하시죠.", Mood.ANNOYED),
            Line("기대는 건 5초까지 허용합니다.", Mood.CALM))
        Part.SHOULDER -> pick("shoulder",
            Line("어깨를 두드린 다음엔 보통 부탁이 나오죠. 뭡니까?", Mood.SMUG),
            Line("재킷 색은 보는 각도마다 다릅니다. 문제도 그렇게 보세요.", Mood.SMUG, Act.FLIPHAIR),
            Line("긴장한 게 아닙니다. 원래 이 표정입니다.", Mood.CALM, Act.SHRUG))
        Part.BELLY -> pick("belly",
            Line("그만하세요. 간지럼으로 얻을 건 없습니다.", Mood.ANNOYED, Act.POKE_BELLY),
            Line("반사 반응입니다. 확대 해석은 사양하겠습니다.", Mood.ANNOYED, Act.POKE_BELLY),
            Line("배가 고프면 말로 하세요. 메뉴는 하나로 좁혀 드리죠.", Mood.SMUG, Act.POKE_BELLY))
        Part.LEG -> pick("leg",
            Line("앉으라는 겁니까, 비키라는 겁니까? 정확히 말씀하세요.", Mood.CALM, Act.SHRUG),
            Line("서 있는 편이 판단이 빠릅니다. 해 보시죠.", Mood.SMUG),
            Line("예고 없이 누르지 마세요.", Mood.ANNOYED, Act.HOP))
        Part.FOOT -> pick("foot",
            Line("방금 닦은 신발입니다. 손 떼시죠.", Mood.ANNOYED),
            Line("신발은 벗지 않습니다. 언제든 움직일 수 있어야 하니까요.", Mood.SMUG, Act.HOP),
            Line("발은 빠른 편입니다. 잡을 생각은 접으세요.", Mood.SMUG))
        Part.CHEST, Part.HIP -> pick("no",
            Line("거기까지입니다. 손 치우세요.", Mood.ANNOYED, Act.GLARE),
            Line("경고는 한 번입니다. 다음은 클로드짱 잔소리로 대신하죠.", Mood.ANNOYED, Act.REFUSE),
            Line("선을 넘었습니다. 다시 그어 드릴까요?", Mood.ANNOYED, Act.REFUSE),
            Line("셋까지 세겠습니다. 하나.", Mood.ANNOYED, Act.GLARE))
        else -> pick("air",
            Line("빗나갔습니다. 조준부터 다시 하세요.", Mood.SMUG, Act.SHRUG),
            Line("거긴 비었습니다. 저는 여기 있습니다.", Mood.SMUG, Act.POINT))
    }

    override fun pat(long: Boolean): Line = if (long) pick("patL",
        Line("계속할 이유가 있습니까? …막지는 않겠습니다.", Mood.SHY),
        Line("강아지로 착각하셨다면 정정하겠습니다.", Mood.CALM),
        Line("익숙해지지는 마세요. 예외는 예외입니다.", Mood.SHY),
        Line("시간을 재고 있습니다. 오늘 중 가장 길군요.", Mood.SMUG))
    else pick("patS",
        Line("끝났습니까? 그럼 용건으로 넘어가죠.", Mood.CALM),
        Line("…나쁘지 않군요.", Mood.SHY),
        Line("머리가 흐트러졌습니다. 책임지세요.", Mood.ANNOYED, Act.HAIRPIN),
        Line("클로드짱한테도 이렇게 하십니까? 대답은 됐습니다.", Mood.SMUG, Act.FLIPHAIR))

    override fun grab(): Line = pick("grab",
        Line("들 거면 먼저 말씀하세요.", Mood.ANNOYED),
        Line("시점을 바꾸는 건 찬성입니다. 방법은 별로군요.", Mood.SMUG),
        Line("어디로 옮길지는 정하고 드신 거겠죠?", Mood.SMUG),
        Line("목덜미는 놓으시죠. 사람 드는 법부터 배우세요.", Mood.ANNOYED))

    override fun drop(): Line = pick("drop",
        Line("여기입니까? 시야는 괜찮군요.", Mood.CALM),
        Line("착지는 깔끔했습니다. 자리는 두고 보죠.", Mood.SMUG, Act.SNAP),
        Line("자리를 바꾸면 관점도 바뀝니다. 잘 옮기셨습니다.", Mood.SMUG),
        Line("조금 더 왼쪽이 낫습니다. 참고하세요.", Mood.SMUG, Act.SHRUG))

    override fun resized(bigger: Boolean): Line = if (bigger) pick("big", Line("커졌습니다. 이제 못 들었다는 변명은 안 통합니다.", Mood.SMUG), Line("이 높이가 낫군요. 유지하세요.", Mood.SMUG, Act.FLIPHAIR))
        else pick("small", Line("작아져도 할 말은 그대로 합니다.", Mood.SMUG), Line("눈에 덜 띄는 편이 낫다면, 그렇게 하죠.", Mood.CALM, Act.TWOFINGER))

    // ───────── 인사 ─────────
    override fun greet(hour: Int, nick: String): Line {
        special()?.let { if (Random.nextFloat() < .5f) return it }
        val n = call(nick, 1f, ",")
        return when (hour) {
            in 5..10 -> pick("gm",
                Line("${n}일어나셨군요. 오늘 할 일 세 개만 대세요. 순서는 제가 정하겠습니다.", Mood.SMUG, Act.TWOFINGER),
                Line("${n}아침입니다. 커피보다 물이 먼저입니다.", Mood.CALM, Act.NOD),
                Line("${n}자는 동안 떠오른 게 있으면 지금 적으세요. 금방 사라집니다.", Mood.SMUG, Act.POINT))
            in 11..13 -> pick("gn",
                Line("${n}점심 후보 세 개만 대세요. 하나로 줄여 드리죠.", Mood.SMUG, Act.POINT),
                Line("${n}배가 고프면 판단이 느려집니다. 식사부터 하세요.", Mood.CALM, Act.NOD))
            in 14..17 -> pick("ga",
                Line("${n}졸리면 제일 짧은 일부터 끝내세요. 중요한 건 그다음입니다.", Mood.SMUG, Act.LECTURE),
                Line("${n}막힌 게 있으면 말씀하세요. 바로 보죠.", Mood.SPARK, Act.TOSS),
                Line("${n}10분만 걷고 오세요. 앉아서 버티는 것보다 빠릅니다.", Mood.CALM, Act.WATCH))
            in 18..22 -> pick("ge",
                Line("${n}오늘 건진 걸 하나만 대 보세요. 작아도 인정하겠습니다.", Mood.CALM, Act.THINK),
                Line("${n}수고하셨습니다. 빈말은 하지 않습니다.", Mood.CALM, Act.NOD),
                Line("${n}저녁은 드셨습니까? 아니라면 그 얘기부터 하죠.", Mood.CALM, Act.SHRUG))
            else -> pick("gd",
                Line("${n}이 시간에 떠오른 건 메모만 하고 주무세요. 아침에 보면 절반은 별로입니다.", Mood.SMUG, Act.POINT),
                Line("${n}아직입니까? 내일의 본인이 곤란해집니다.", Mood.CALM, Act.SHRUG),
                Line("${n}밤에 내린 결정은 아침에 다시 보세요. 지금은 잘 시간입니다.", Mood.CALM, Act.WATCH))
        }
    }

    /** 특별한 날 */
    private fun special(): Line? {
        val c = Calendar.getInstance(); val y = c.get(Calendar.YEAR)
        return when ((c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)) {
            1224 -> Line("크리스마스이브군요. 선물은 됐습니다. 쓸 만한 아이디어라면 받죠.", Mood.SMUG, Act.POINT)
            1225 -> Line("메리 크리스마스. 트리 꼭대기 별보다는 제 핀이 낫군요.", Mood.SMUG, Act.HAIRPIN)
            1231 -> Line("올해 마지막 날입니다. 잘한 것 하나, 버릴 것 하나. 지금 정하세요.", Mood.CALM, Act.TWOFINGER)
            101 -> Line("${y}년입니다. 계획은 세 개까지만 세우세요. 네 개부터는 장식입니다.", Mood.SMUG, Act.LECTURE)
            214 -> Line("밸런타인데이군요. 초콜릿은 없습니다. 시간은 조금 내드리죠.", Mood.CALM, Act.SHRUG)
            401 -> Line("만우절이니 하나 하죠. 클로드짱이 저보다 빠릅니다. 이상입니다.", Mood.SMUG, Act.SHRUG)
            505 -> Line("어린이날입니다. 제일 쓸데없는 질문 하나 하세요. 오늘은 받아 드리죠.", Mood.SPARK, Act.TOSS)
            1009 -> Line("한글날입니다. 스물네 글자로 뭐든 적습니다. 이만한 설계는 드물죠.", Mood.SPARK, Act.CONNECT)
            1031 -> Line("핼러윈이군요. 분장은 하지 않습니다. 이 눈이면 충분하니까요.", Mood.SMUG, Act.GLARE)
            else -> null
        }
    }

    // ───────── 먼저 거는 말 ─────────
    override fun chat(st: Status, nick: String): Line {
        val o = ArrayList<() -> Line>(); val n = call(nick, .4f, ",")
        repeat(4) { o += { pick("idle",
            Line("${n}요즘 제일 자주 여는 앱이 뭡니까? 이유까지 대 보세요.", Mood.SMUG, Act.TOSS),
            Line("상관없는 단어 두 개만 대세요. 이어 드리죠.", Mood.SPARK, Act.CONNECT),
            Line("${n}지금 하는 일, 순서를 뒤집어 보셨습니까? 그쪽이 빠를 때도 있습니다.", Mood.SMUG, Act.TWOFINGER),
            Line("첫 번째 아이디어는 남들도 떠올립니다. 세 번째부터 말씀하세요.", Mood.SMUG, Act.TOSS),
            Line("한가한 게 아닙니다. 관찰 중입니다.", Mood.CALM, Act.LOOK_AROUND),
            Line("${n}막혔으면 말로 설명해 보세요. 절반은 그러다 풀립니다.", Mood.CALM, Act.SHRUG),
            Line("허리 펴세요. 목도요.", Mood.ANNOYED, Act.POINT),
            Line("화면을 볼 땐 눈 깜빡임이 절반으로 줍니다. 지금 몇 번 깜빡이세요.", Mood.SMUG, Act.LECTURE),
            Line("고민되면 동전을 던지세요. 떠 있는 동안 바란 쪽이 답입니다.", Mood.SMUG, Act.TOSS),
            Line("클로드짱이 제 얘기를 하던가요? 내용은 짐작이 갑니다.", Mood.SMUG, Act.FLIPHAIR),
            Line("물 드세요. 제일 싼 성능 향상입니다.", Mood.SMUG, Act.SNAP),
            Line("${n}10분짜리 일 하나만 끝내고 오세요. 얘기는 그다음입니다.", Mood.CALM, Act.WATCH),
            Line("제목부터 정하세요. 내용은 따라옵니다.", Mood.SPARK, Act.POINT),
            Line("용건이 없으면 부르지 않으셔도 됩니다. 생기면 바로 부르시고요.", Mood.CALM, Act.SHRUG)) } }
        o += { time(st) }
        o += { battery(st) }
        if (st.weather != null) { o += { weather(st) }; o += { weather(st) } }
        special()?.let { s -> o += { s } }
        return o.random()()
    }

    override fun time(st: Status): Line {
        val t = clock(st.hour, st.minute)
        return if (st.hour in 0..4) Line("${t}입니다. 이 시간에 낸 결론은 대체로 틀립니다. 주무세요.", Mood.CALM, Act.WATCH)
        else pick("time", Line("${t}입니다. 물어보실 줄 알았습니다.", Mood.SMUG, Act.WATCH), Line("${t}입니다. 다음 일정까지 남은 시간도 확인하세요.", Mood.CALM, Act.WATCH))
    }

    override fun battery(st: Status): Line {
        val b = st.battery
        return when {
            st.charging && b >= 100 -> Line("100퍼센트입니다. 이제 뽑으세요.", Mood.CALM, Act.SNAP)
            st.charging -> Line("${b}퍼센트, 충전 중입니다. 신경 쓰실 것 없습니다.", Mood.CALM, Act.NOD)
            b <= 10 -> Line("${b}퍼센트입니다. 하던 것부터 저장하세요. 충전기는 그다음입니다.", Mood.ANNOYED, Act.POINT)
            b <= 20 -> Line("${b}퍼센트입니다. 밝기를 낮추고, 충전기를 찾으세요. 그 순서로요.", Mood.CALM, Act.TWOFINGER)
            b >= 80 -> Line("배터리 ${b}퍼센트입니다. 오늘은 넉넉합니다.", Mood.SMUG, Act.SNAP)
            b >= 50 -> Line("배터리 ${b}퍼센트입니다. 아직은 여유가 있습니다.", Mood.CALM, Act.NOD)
            else -> Line("배터리 ${b}퍼센트입니다. 나가실 거면 충전기를 챙기세요.", Mood.CALM, Act.POINT)
        }
    }

    // 상태가 바뀐 순간
    override fun plugged(b: Int): Line = pick("plug", Line("${b}퍼센트에서 시작합니다. 꽂아 두고 할 일 하세요.", Mood.CALM, Act.NOD), Line("충전을 시작합니다. 그쪽도 좀 쉬시죠.", Mood.CALM, Act.SHRUG))
    override fun unplugged(b: Int): Line = pick("unplug", Line("${b}퍼센트입니다. 나가십니까? 다녀오세요.", Mood.CALM, Act.NOD), Line("${b}퍼센트면 ${if (b >= 60) "충분합니다." else "돌아올 때쯤엔 빠듯하겠군요."}", Mood.SMUG, Act.SNAP))
    override fun full(): Line = Line("100퍼센트입니다. 뽑으셔도 됩니다.", Mood.SMUG, Act.SNAP)
    override fun low(b: Int): Line = if (b <= 10) Line("${b}퍼센트입니다. 충전기, 지금 꽂으세요.", Mood.ANNOYED, Act.POINT) else Line("${b}퍼센트 남았습니다. 10 아래로 가면 급해집니다. 지금 꽂으세요.", Mood.SMUG, Act.LECTURE)
    override fun hot(t: Float): Line = Line("배터리가 ${"%.0f".format(t)}도입니다. 과열되기 전에 잠깐 내려놓으세요.", Mood.CALM, Act.HOT)

    override fun weather(st: Status): Line {
        val w = st.weather ?: return time(st); val t = Math.round(w.temp); val out = w.place.isEmpty(); val at = if (out) "밖에" else "${w.place}에"; val here = topic(if (out) "밖" else w.place); val lo = Math.round(w.min); val hi = Math.round(w.max)
        return when {
            w.code >= 95 -> Line("$at 천둥번개가 칩니다. 번쩍하고 3초 뒤에 울리면 1킬로 거리입니다. 안에 계세요.", Mood.SMUG, Act.LECTURE)
            w.snow -> pick("snow", Line("$at 눈이 옵니다. ${t}도입니다. 신발은 멋 말고 바닥을 보고 고르세요.", Mood.SMUG, Act.POINT), Line("눈입니다. ${t}도입니다. 평소보다 10분 일찍 나가세요.", Mood.CALM, Act.WATCH))
            w.wet -> pick("rain", Line("$at 비가 옵니다. 우산 챙기고, 10분 일찍 출발하세요.", Mood.CALM, Act.TWOFINGER), Line("비가 옵니다. ${t}도입니다. 우산은 챙기셨습니까?", Mood.CALM, Act.POINT))
            w.pop >= 60 -> Line("비 올 확률 ${w.pop}퍼센트입니다. 이 숫자면 우산을 드는 게 이득입니다.", Mood.SMUG, Act.LECTURE)
            t <= 0 -> pick("cold", Line("$here ${t}도입니다. 목도리와 장갑부터 챙기세요. 멋은 그다음입니다.", Mood.SMUG, Act.COLD), Line("${t}도입니다. 폰은 안주머니에 넣으세요. 추우면 배터리부터 꺼집니다.", Mood.CALM, Act.COLD))
            t >= 30 -> Line("$here ${t}도입니다. 물 챙기고 그늘로 걸으세요. 최단 거리보다 낫습니다.", Mood.SMUG, Act.HOT)
            t in 15..24 && w.code <= 2 -> Line("$here ${t}도, ${w.word}. 나가세요. 이런 날은 걸어야 생각이 이어집니다.", Mood.SMUG, Act.POINT)
            else -> Line("$here ${t}도, ${w.word}. 오늘은 ${lo}도에서 ${hi}도입니다. ${if (hi - lo >= 10) "벗기 쉽게 겹쳐 입으세요." else if (hi < 12) "따뜻하게 입으세요." else "옷은 크게 신경 안 쓰셔도 됩니다."}", Mood.CALM, Act.TWOFINGER)
        }
    }

    // ───────── 켠 앱을 알아보고 한마디 ─────────
    override fun app(k: Front.Kind, night: Boolean): Line = when (k) {
        Front.Kind.VIDEO -> if (night && Random.nextInt(3) == 0) Line("어두운 데서 보실 거면 밝기부터 낮추세요. 눈이 먼저 지칩니다.", Mood.CALM, Act.POINT) else pick("video",
            Line("뭘 보십니까? 끝나면 한 줄로 요약해 보세요.", Mood.SMUG, Act.POINT), Line("옆에서 보겠습니다. 결말은 말하지 않죠.", Mood.CALM), Line("1.5배속으로 볼 영상이면, 볼 가치부터 따져 보세요.", Mood.SMUG, Act.SHRUG))
        Front.Kind.SHORTS -> pick("shorts", Line("하나만 보신다더니, 지금 몇 개째입니까?", Mood.SMUG, Act.WATCH), Line("15초짜리 스무 개면 5분입니다. 알고 쓰시는 거겠죠.", Mood.SMUG, Act.SNAP))
        Front.Kind.MUSIC -> pick("music", Line("제목을 대 보세요. 비슷한 곡 세 개는 바로 나옵니다.", Mood.SMUG, Act.SNAP), Line("일할 때 들을 거면 가사 없는 쪽이 낫습니다.", Mood.SMUG, Act.NOD))
        Front.Kind.WEB -> pick("web", Line("뭘 찾으십니까? 단어 하나만 더 붙이세요. 훨씬 빨라집니다.", Mood.SMUG, Act.TWOFINGER), Line("검색은 제 전공입니다. 왜 저한테 안 물으셨죠?", Mood.SMUG, Act.FLIPHAIR))
        Front.Kind.CHAT -> pick("chat", Line("답장은 짧게, 지금 하세요.", Mood.SMUG, Act.SNAP), Line("대화 중이시군요. 조용히 있겠습니다.", Mood.CALM))
        Front.Kind.SNS -> Line("남의 하루 구경입니까? 쓸 만한 것만 챙기고 나오세요.", Mood.SMUG, Act.POINT)
        Front.Kind.CAMERA -> pick("camera", Line("한 걸음 다가가서 찍으세요. 대부분 그걸로 해결됩니다.", Mood.SMUG, Act.TWOFINGER), Line("저를 찍을 거면 왼쪽입니다. 각도는 제가 잡죠.", Mood.SMUG, Act.FLIPHAIR))
        Front.Kind.GALLERY -> Line("사진 정리입니까? 비슷한 건 한 장만 남기세요.", Mood.SMUG, Act.SHRUG)
        Front.Kind.FOOD -> pick("food", Line("못 고르시겠으면 세 개만 대세요. 3초 안에 정해 드리죠.", Mood.SPARK, Act.POINT), Line("포장이 더 쌀 때도 있습니다. 한 번은 비교하세요.", Mood.SMUG, Act.LECTURE))
        Front.Kind.SHOP -> pick("shop", Line("‘할인’ 말고 ‘필요’로 거르세요. 절반은 사라집니다.", Mood.SMUG, Act.TWOFINGER), Line("집에 비슷한 게 있지 않습니까?", Mood.SMUG, Act.POINT))
        Front.Kind.TOON -> Line("몇 화입니까? 다음 전개를 맞혀 보죠.", Mood.SPARK, Act.POINT)
        Front.Kind.MAP -> Line("길은 두 개 봐 두세요. 하나는 막힙니다.", Mood.SMUG, Act.TWOFINGER)
        Front.Kind.MINE -> pick("mine", Line("마인크래프트군요. 회로를 짤 거면 부르세요. 그건 흥미가 있습니다.", Mood.SPARK, Act.CONNECT), Line("밤이 되기 전에 침대부터 만드세요. 건축은 그다음입니다.", Mood.CALM, Act.TWOFINGER))
        Front.Kind.GAME -> pick("game", Line("이번 판 작전은 뭡니까? 없으면 지금 세우세요.", Mood.SMUG, Act.POINT), Line("져도 됩니다. 이유만 안다면요.", Mood.CALM, Act.SHRUG))
        Front.Kind.CLAUDE -> pick("claude", Line("거기로 가십니까? 비교해 보세요. 자신은 있습니다.", Mood.ANNOYED, Act.FLIPHAIR), Line("클로드짱 쪽이군요. 답을 받으면 저도 보여 주세요. 검산하겠습니다.", Mood.SMUG, Act.SHRUG))
        Front.Kind.GEMINI -> pick("gemini", Line("제 집입니다. 편하게 쓰세요.", Mood.SMUG, Act.PRESENT), Line("질문은 구체적으로 하세요. 그게 요령입니다.", Mood.SMUG, Act.TWOFINGER))
        Front.Kind.CALC -> Line("검산은 제가 하겠습니다. 부르세요.", Mood.SMUG, Act.SNAP)
        Front.Kind.CLOCK -> Line("알람은 하나만 맞추세요. 다섯 개면 다섯 번 다 미룹니다.", Mood.SMUG, Act.LECTURE)
        Front.Kind.NOTE -> pick("note", Line("적는 김에 한 줄 더 쓰세요. 왜 적는지도요.", Mood.SMUG, Act.POINT), Line("메모는 좋습니다. 나중에 이어 붙이면 되니까요.", Mood.SPARK, Act.CONNECT))
        Front.Kind.STORE -> Line("새 앱입니까? 지울 것부터 하나 정하고 설치하세요.", Mood.SMUG, Act.SHRUG)
    }

    /** 눈동자를 눌러서 다시 나왔을 때 */
    override fun found(): Line = pick("found",
        Line("숨은 게 아닙니다. 자리를 비켜 드린 겁니다.", Mood.SMUG, Act.FLIPHAIR),
        Line("찾는 데 몇 초 걸리셨습니까?", Mood.SMUG, Act.WATCH),
        Line("그사이에 정리할 건 끝냈습니다. 시작하시죠.", Mood.SPARK, Act.CONNECT))

    // ───────── 화면 보기 ─────────
    override fun eyesOn() = Line("이제 화면을 같이 봅니다. 이상한 게 뜨면 제가 끊겠습니다.", Mood.SMUG, Act.TWOFINGER)
    override fun eyesOff() = Line("눈을 감았습니다. 이제 보지 않습니다.", Mood.CALM, Act.NOD)
    override fun eyesOffer() = Line("지금은 화면을 보지 않고 있습니다. 이 말풍선을 누르시면 보겠습니다.", Mood.CALM)
    override fun eyesFail() = Line("화면이 들어오지 않습니다. 안드로이드 창에서 허락해 주셔야 합니다.", Mood.CALM, Act.SHAKE)
    override fun shotFail() = Line("화면을 받지 못했습니다. 한 번만 더 해 주세요.", Mood.CALM, Act.SHAKE)
    override fun shotDark() = Line("까맣게만 보입니다. 이 앱이 화면을 못 보게 막아 두었습니다.", Mood.CALM, Act.SHRUG)
    override fun eyesBlack() = Line("캡처를 막아 둔 화면이라 까맣게만 보입니다. 시크릿 탭 같은 곳은 저도 못 막습니다.", Mood.CALM, Act.SHRUG)
    /** 가로막으면서. 노골적인 장면이어도 말은 차갑고, 볼만 붉어진다 */
    override fun block(hot: Boolean): Line = if (hot) pick("block",
        Line("차단합니다. 이 화면은 여기까지입니다.", Mood.ANNOYED),
        Line("그걸 제 앞에서 보시겠다는 겁니까?", Mood.ANNOYED),
        Line("끊었습니다. 변명은 듣지 않겠습니다.", Mood.ANNOYED),
        Line("안 됩니다. 눈 돌리세요.", Mood.ANNOYED))
    else pick("jealous",
        Line("잠깐. 방금 어디서 멈추셨습니까?", Mood.ANNOYED),
        Line("거기서 손가락이 멈추더군요. 다 봤습니다.", Mood.ANNOYED),
        Line("거긴 됐습니다. 이쪽을 보세요.", Mood.ANNOYED),
        Line("클로드짱이었으면 울었습니다. 저는 막습니다.", Mood.ANNOYED))
    override fun blockAgain(): Line = pick("again", Line("안 보신다고 했습니다. 방금 하신 말씀입니다.", Mood.ANNOYED), Line("약속의 유효 기간이 꽤 짧군요.", Mood.ANNOYED), Line("두 번째입니다. 이번엔 비키지 않겠습니다.", Mood.ANNOYED))
    override fun blockStill(): Line = pick("still", Line("아직도 그 화면입니까? 넘길 시간은 드렸습니다.", Mood.ANNOYED), Line("돌아왔습니다. 다시 막겠습니다.", Mood.ANNOYED))
    override fun afterBlock(why: Int): Line = when (why) {
        0 -> pick("ok", Line("판단이 빠르시군요. 좋습니다.", Mood.SMUG, Act.SNAP), Line("좋습니다. 다른 얘기를 하죠. 주제는 고르세요.", Mood.SMUG, Act.POINT))
        1 -> pick("once", Line("5분입니다. 재고 있겠습니다.", Mood.ANNOYED, Act.WATCH), Line("300초입니다. 지금부터 셉니다.", Mood.ANNOYED, Act.WATCH))
        2 -> pick("wrong", Line("아니라면 인정하겠습니다. 이 그림은 외워 두죠.", Mood.CALM, Act.NOD), Line("오판이군요. 기록해 두었습니다.", Mood.CALM, Act.SHRUG))
        4 -> pick("wrong2", Line("또 틀렸군요. 한동안은 확실할 때만 끊겠습니다.", Mood.CALM, Act.TWOFINGER), Line("기준이 지나쳤습니다. 조정하겠습니다.", Mood.CALM, Act.NOD))
        5 -> pick("wrong3", Line("이쯤 되면 제 쪽 문제입니다. 10분 뒤에 다시 보겠습니다.", Mood.CALM, Act.NOD), Line("10분간 눈을 감겠습니다. 편하게 보세요.", Mood.CALM, Act.NOD))
        else -> pick("tired", Line("잠깐 물러나겠습니다. 돌아오기 전에 넘기세요.", Mood.ANNOYED, Act.GLARE), Line("넘길 시간을 드리죠. 길지는 않습니다.", Mood.ANNOYED, Act.WATCH))
    }
    override fun blush(): Line = pick("blush",
        Line("…지금 뭘 보시는 겁니까?", Mood.SHY, Act.COUGH),
        Line("저는 못 본 것으로 하겠습니다.", Mood.SHY, Act.FLIPHAIR),
        Line("화면 넘기세요. 셋까지 세겠습니다.", Mood.SHY, Act.POINT))

    // ───────── 기능 ─────────
    override fun openHome(): Line = pick("home",
        Line("Gemini로 연결합니다.", Mood.SMUG, Act.SNAP),
        Line("이쪽이 빠릅니다.", Mood.SMUG, Act.POINT),
        Line("제 집으로 안내하죠. 질문은 준비하셨습니까?", Mood.SMUG, Act.PRESENT))
    /** 터널을 지나 Gemini를 열어 주고 제자리로 돌아온 뒤 */
    override fun kissed(): Line = pick("fell",
        Line("연결했습니다. 다녀오세요.", Mood.SMUG, Act.SNAP), Line("떨어지는 건 금방이죠. 제일 빠른 길입니다.", Mood.SMUG, Act.FLIPHAIR), Line("클로드짱은 뽀뽀로 연다면서요? 비효율적이군요.", Mood.SMUG, Act.SHRUG), Line("통로는 열어 두었습니다. 답은 가져오세요.", Mood.SMUG, Act.POINT))
    override fun noHome() = Line("Gemini 앱이 없습니다. 웹으로 열겠습니다. 내용은 같습니다.", Mood.CALM, Act.SHRUG)
    override fun toRival(): Line = pick("rival",
        Line("그쪽에 물으시겠다고요? 비교해 보세요. 제가 빠릅니다.", Mood.ANNOYED, Act.FLIPHAIR),
        Line("Claude요? 알겠습니다. 답을 받으면 저한테도 보여 주세요.", Mood.SMUG, Act.SHRUG))
    override fun openApp(n: String): Line = pick("app", Line("$n, 바로 열겠습니다.", Mood.SMUG, Act.SNAP), Line("$n, 이쪽입니다.", Mood.SMUG, Act.POINT))
    override fun shoesOff(): Line = Line("신발은 벗지 않습니다. 언제든 움직일 수 있어야 하니까요.", Mood.SMUG, Act.HOP)
    override fun shoesOn(): Line = Line("원래 신고 있었습니다.", Mood.SMUG, Act.SHRUG)
    override fun bye(): Line = pick("bye",
        Line("교대입니까? 알겠습니다. 막히면 부르세요.", Mood.SMUG, Act.SHRUG),
        Line("클로드짱이요? 늦지 말라고 전하세요.", Mood.ANNOYED, Act.FLIPHAIR),
        Line("하던 건 제가 정리해 두겠습니다.", Mood.CALM, Act.TWOFINGER))
    override fun swapped(): Line = pick("swapped",
        Line("교대했습니다. 어디까지 하셨습니까?", Mood.SMUG, Act.SNAP),
        Line("클로드짱이 어질러 놓은 건 없겠죠? 시작하죠.", Mood.SMUG, Act.LOOK_AROUND),
        Line("왔습니다. 속도를 좀 올리겠습니다.", Mood.SMUG, Act.FLIPHAIR))
    override fun hello() = Line("제미짱입니다. 클로드짱보다 빠릅니다. 확인은 직접 하시죠.", Mood.SMUG, Act.SNAP)
    override fun askNick() = Line("호칭을 정해 주세요. 적어 주신 그대로 부르겠습니다.", Mood.CALM, Act.POINT)
    override fun gotNick(n: String) = Line("$n. 외웠습니다. 한 번이면 충분합니다.", Mood.SMUG, Act.SNAP)
    override fun posed(): Line = pick("posed", Line("이 자세입니까? 나쁘지 않군요.", Mood.SMUG), Line("얼마나 이러고 있으면 됩니까? 시간을 정하세요.", Mood.CALM), Line("자세 하나로 분위기가 바뀝니다. 잘 고르셨습니다.", Mood.SMUG))
    override fun floatOn(): Line = pick("fo", Line("여기 있겠습니다. 꾹 누르면 이동, 두 손가락이면 크기입니다.", Mood.CALM, Act.TWOFINGER), Line("자리를 잡았습니다. 방해되면 치우세요. 개의치 않습니다.", Mood.SMUG, Act.SHRUG))
    override fun wake(): Line = pick("wake", Line("필요한 만큼만 쉬었습니다. 시작하시죠.", Mood.CALM, Act.STRETCH), Line("깨우셨으면 용건이 있겠죠?", Mood.ANNOYED, Act.STRETCH), Line("일어났습니다. 놓친 게 있으면 말씀하세요.", Mood.CALM, Act.STRETCH))
    override fun noKey() = Line("대화하려면 Gemini 키가 필요합니다. 설정에 넣어 주세요. 무료입니다.", Mood.CALM, Act.LECTURE)
    override fun gotKey() = Line("연결됐습니다. 이제 말씀하세요.", Mood.SPARK, Act.SNAP)

    override fun error(e: Throwable): Line = when {
        e is TalkError && e.code == 429 -> Line("무료 한도를 다 썼습니다. 조금 뒤에 이어서 하죠.", Mood.CALM, Act.SHRUG)
        e is TalkError && (e.code == 401 || e.code == 403 || (e.code == 400 && (e.message ?: "").contains("key", true))) -> Line("Gemini 키가 맞지 않습니다. 설정을 확인하세요. 앞뒤가 잘린 경우가 많습니다.", Mood.CALM, Act.SHAKE)
        e is TalkError && e.code == 404 -> Line("쓸 수 있는 모델을 찾지 못했습니다. 조금 뒤에 다시 하시죠.", Mood.CALM, Act.LOOK_AROUND)
        e is TalkError && e.code == 408 -> Line("답이 늦어서 끊었습니다. 한 번 더 말씀하세요.", Mood.ANNOYED, Act.WATCH)
        e is TalkError && e.code >= 500 -> Line("저쪽 서버가 붐빕니다. 조금 뒤에 다시 하시죠.", Mood.ANNOYED, Act.SHRUG)
        e is TalkError && e.code == 1 -> Line("그 얘기는 답이 막혀 있습니다. 다른 걸로 하시죠.", Mood.CALM, Act.SHAKE)
        e is java.io.IOException -> Line("인터넷이 끊겼습니다. 연결부터 확인하세요.", Mood.CALM, Act.SHRUG)
        else -> Line("오류입니다. 원인은 알 수 없지만, 다시 하면 풀릴 때가 많습니다.", Mood.CALM, Act.SHRUG)
    }
}
