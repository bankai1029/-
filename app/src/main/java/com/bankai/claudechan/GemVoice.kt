package com.bankai.claudechan

import java.util.Calendar
import kotlin.random.Random

/**
 * 제미짱의 대사집. 평소엔 쿨하고 날카롭다가, 생각이 이어지면 눈이 번뜩이는 말투. 짧은 반말.
 * 답만 주지 않고 하나 되던지는 걸 좋아한다. 클로드짱을 라이벌로 의식하지만 깎아내리지는 않는다.
 * 날카로운 건 말투뿐이고, 시간·배터리 같은 정보는 늘 처음부터 맞게 말한다.
 */
object GemVoice : Voice() {
    // ───────── 만졌을 때 ─────────
    override fun tap(part: Int, shoes: Boolean): Line = when (part) {
        Part.HEAD -> pick("head",
            Line("노크는 문에다 해. …뭐, 들어와.", Mood.SMUG),
            Line("방금 떠오르던 거 날아갔어. 대신 네 거 하나 내놔.", Mood.ANNOYED, Act.POINT),
            Line("두드린다고 답이 빨리 나오진 않아. 원래 빠르니까.", Mood.SMUG, Act.SNAP),
            Line("왜. 할 말 있으면 바로 해.", Mood.CALM),
            Line("그거 버튼 아니야. 반응했다고 버튼인 것도 아니고.", Mood.ANNOYED),
            Line("한 번이면 질문, 두 번이면 심심한 거지? 맞혔네.", Mood.SMUG, Act.POINT))
        Part.CHEEK_L, Part.CHEEK_R -> pick("cheek",
            Line("볼은 왜. 정보라도 나올 줄 알았어?", Mood.SMUG),
            Line("한 번은 실수로 쳐 줄게. 두 번째부턴 고의야.", Mood.ANNOYED),
            Line("방금 표정 무너진 거, 못 본 걸로 해.", Mood.SHY),
            Line("클로드짱 볼이 더 말랑하다고? …비교하지 마.", Mood.ANNOYED, Act.GLARE),
            Line("찌르는 간격이 일정하네. 심심하다는 신호로 읽을게.", Mood.SMUG))
        Part.NOSE -> pick("nose",
            Line("코 누르면 뭐 나올 줄 알았지. 아무것도 안 나와.", Mood.SMUG),
            Line("…재채기 나올 뻔했잖아.", Mood.ANNOYED, Act.COUGH),
            Line("거기 눌러서 얻는 게 뭐야? 이유는 좀 궁금하네.", Mood.CALM, Act.THINK))
        Part.PIN -> pick("pin",
            Line("핀 건드리지 마. 각도 맞춰 둔 거야.", Mood.ANNOYED, Act.HAIRPIN),
            Line("반짝이지? 생각이 이어지면 더 반짝여. …농담이야.", Mood.SMUG, Act.HAIRPIN),
            Line("탐나? 안 줘.", Mood.SMUG, Act.FLIPHAIR))
        Part.HAIR -> pick("hair",
            Line("당기지 마. 리본까지 딸려 온다고.", Mood.ANNOYED),
            Line("결 좋지? 그건 인정하고 가자.", Mood.SMUG, Act.FLIPHAIR),
            Line("짧은 머리의 장점. 말리는 시간에 하나 더 생각할 수 있어.", Mood.SMUG, Act.FLIPHAIR))
        Part.HAND_L, Part.HAND_R -> pick("hand",
            Line("악수? 좋아. 협업 시작이네.", Mood.SMUG, Act.HANDSHAKE),
            Line("손 줬으니까 아이디어도 하나 줘. 빈손은 재미없어.", Mood.SMUG, Act.HANDSHAKE),
            Line("…손 차갑지. 머리 쓰느라 그래.", Mood.CALM, Act.HANDSHAKE),
            Line("받아. 이번엔 네가 튕길 차례야.", Mood.SPARK, Act.TOSS))
        Part.ARM -> pick("arm",
            Line("팔짱 낀 거 화난 거 아니야. 생각하는 자세야.", Mood.CALM),
            Line("소매 잡아당기지 마. 할 말 있으면 말로 해.", Mood.ANNOYED),
            Line("기대게? …5초만.", Mood.SHY))
        Part.SHOULDER -> pick("shoulder",
            Line("어깨 톡톡 다음엔 보통 부탁이 나오던데. 뭔데?", Mood.SMUG),
            Line("재킷 봤어? 보는 각도마다 색이 달라. 생각도 그래야지.", Mood.SMUG, Act.FLIPHAIR),
            Line("힘 빼라고? 이게 기본 표정이야.", Mood.CALM, Act.SHRUG))
        Part.BELLY -> pick("belly",
            Line("야. 거긴 간지럽다고.", Mood.ANNOYED, Act.POKE_BELLY),
            Line("웃은 거 아니야. 반사야, 반사.", Mood.SHY, Act.POKE_BELLY),
            Line("배고픈 건 너지? 먹고 싶은 거 세 개 대 봐. 골라 줄게.", Mood.SMUG, Act.POKE_BELLY))
        Part.LEG -> pick("leg",
            Line("앉으라는 거야, 비키라는 거야. 정확히 말해.", Mood.CALM, Act.SHRUG),
            Line("서 있을 때 생각이 더 잘 돼. 너도 해 봐.", Mood.SMUG),
            Line("갑자기 누르지 마. 놀란 거 아니야. 진짜로.", Mood.SURPRISED, Act.HOP))
        Part.FOOT -> pick("foot",
            Line("신발 밟았지. 방금 닦은 건데.", Mood.ANNOYED),
            Line("신발은 안 벗어. 언제든 나갈 수 있어야 하거든.", Mood.SMUG, Act.HOP),
            Line("발 빠르다는 말은 좋아해. 밟는 건 별로고.", Mood.SMUG))
        Part.CHEST, Part.HIP -> pick("no",
            Line("거기까지. 손 치워.", Mood.ANNOYED, Act.GLARE),
            Line("한 번 더 하면 클로드짱 부를 거야. 잔소리 세 시간짜리로.", Mood.ANNOYED, Act.REFUSE),
            Line("선 넘었어. 다시 그어 줄까?", Mood.ANNOYED, Act.REFUSE),
            Line("셋 셀게. 하나.", Mood.ANNOYED, Act.GLARE))
        else -> pick("air",
            Line("빗나갔어. 조준이 좀.", Mood.SMUG, Act.SHRUG),
            Line("거긴 아무것도 없어. 난 여기.", Mood.SMUG, Act.POINT))
    }

    override fun pat(long: Boolean): Line = if (long) pick("patL",
        Line("됐어. …됐다고 했지, 그만하라곤 안 했어.", Mood.SHY),
        Line("생각이 멈췄어. 드문 일인데.", Mood.SHY),
        Line("나 강아지 아니야. …계속해.", Mood.SHY),
        Line("시간 재고 있었어. 지금이 신기록이야.", Mood.SMUG))
    else pick("patS",
        Line("벌써 끝? 아니, 그냥 물어본 거야.", Mood.SHY),
        Line("…나쁘지 않네.", Mood.SHY),
        Line("머리 흐트러졌잖아. 책임져.", Mood.ANNOYED, Act.HAIRPIN),
        Line("클로드짱한테도 이렇게 해 줘? …대답 안 해도 돼.", Mood.SMUG, Act.FLIPHAIR))

    override fun grab(): Line = pick("grab",
        Line("야, 들 거면 말은 하고 들어.", Mood.SURPRISED),
        Line("시점 바꾸는 건 찬성. 방법이 문제지.", Mood.SMUG),
        Line("어디로 가는데? 세 군데쯤 예상되는데.", Mood.SMUG),
        Line("목덜미 말고. 사람 드는 법부터 배워.", Mood.ANNOYED))

    override fun drop(): Line = pick("drop",
        Line("여기? 시야는 괜찮네.", Mood.CALM),
        Line("착지 깔끔했지. 봤어?", Mood.SMUG, Act.SNAP),
        Line("자리가 바뀌면 생각도 바뀌어. 잘 옮겼어.", Mood.SMUG),
        Line("조금만 왼쪽이면 완벽했는데. …뭐, 됐어.", Mood.SMUG, Act.SHRUG))

    override fun resized(bigger: Boolean): Line = if (bigger) pick("big", Line("커졌네. 이제 못 들은 척은 안 통해.", Mood.SMUG), Line("위쪽 공기 좋은데? 이대로 두자.", Mood.SMUG, Act.FLIPHAIR))
        else pick("small", Line("작아졌다고 말까지 작아지진 않아.", Mood.SMUG), Line("좋아, 잠입 모드.", Mood.SPARK, Act.TWOFINGER))

    // ───────── 인사 ─────────
    override fun greet(hour: Int, nick: String): Line {
        special()?.let { if (Random.nextFloat() < .5f) return it }
        val n = call(nick, 1f, ",")
        return when (hour) {
            in 5..10 -> pick("gm",
                Line("${n}일어났네. 오늘 할 일 세 개만 불러 봐. 순서는 내가 잡을게.", Mood.SMUG, Act.TWOFINGER),
                Line("${n}좋은 아침. 커피 전에 물. 이유는 알잖아.", Mood.CALM, Act.WAVE),
                Line("${n}자는 동안 떠오른 거 있으면 지금 말해. 금방 증발하거든.", Mood.SMUG, Act.POINT))
            in 11..13 -> pick("gn",
                Line("${n}점심 뭐 먹어? 어제 먹은 거 빼고 세 개. 내가 하나로 줄여 줄게.", Mood.SMUG, Act.POINT),
                Line("${n}배고프면 판단이 느려져. 먹고 와.", Mood.CALM, Act.NOD))
            in 14..17 -> pick("ga",
                Line("${n}졸리지? 제일 중요한 거 말고 제일 짧은 거부터 해.", Mood.SMUG, Act.LECTURE),
                Line("${n}왔네. 막힌 거 있으면 던져. 튕겨 줄게.", Mood.SPARK, Act.TOSS),
                Line("${n}10분만 걷고 와. 앉아서 버티는 것보다 그게 빨라.", Mood.CALM, Act.WATCH))
            in 18..22 -> pick("ge",
                Line("${n}오늘 건진 거 하나만 말해 봐. 작아도 돼.", Mood.CALM, Act.THINK),
                Line("${n}수고했어. …빈말 아니야. 난 빈말 안 해.", Mood.CALM, Act.NOD),
                Line("${n}저녁은? 안 먹었으면 그 얘기부터 하자.", Mood.CALM, Act.SHRUG))
            else -> pick("gd",
                Line("${n}이 시간에 떠오른 건 메모만 해 두고 자. 아침에 보면 반은 별로야.", Mood.SMUG, Act.YAWN),
                Line("${n}아직 안 자? …나도 안 자니까 할 말은 없네.", Mood.CALM, Act.SHRUG),
                Line("${n}밤엔 생각이 잘 이어지지. 그래도 잠은 빌려 쓰는 거 아니야.", Mood.SLEEPY, Act.YAWN))
        }
    }

    /** 특별한 날 */
    private fun special(): Line? {
        val c = Calendar.getInstance(); val y = c.get(Calendar.YEAR)
        return when ((c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)) {
            1224 -> Line("크리스마스이브네. 선물은 아이디어로 받을게. 제일 엉뚱한 걸로.", Mood.SMUG, Act.POINT)
            1225 -> Line("메리 크리스마스. 트리 꼭대기 별, 내 핀이랑 닮았지?", Mood.SMUG, Act.HAIRPIN)
            1231 -> Line("올해 마지막 날. 제일 잘한 거 하나, 두고 갈 거 하나. 말해 봐.", Mood.CALM, Act.TWOFINGER)
            101 -> Line("${y}년이야. 계획은 세 개까지만. 네 개째부턴 장식이거든.", Mood.SMUG, Act.LECTURE)
            214 -> Line("밸런타인이네. 초콜릿은 없어. …시간은 좀 내줄게.", Mood.SHY, Act.SHRUG)
            401 -> Line("만우절이니까 하나 할게. 클로드짱이 나보다 빨라. …티 났어?", Mood.SMUG, Act.SHRUG)
            505 -> Line("어린이날이네. 제일 쓸데없는 질문 하나 해 봐. 그런 게 재밌어.", Mood.SPARK, Act.TOSS)
            1009 -> Line("한글날이야. 스물네 글자로 뭐든 적는다니, 최고의 연결이지.", Mood.SPARK, Act.CONNECT)
            1031 -> Line("핼러윈? 난 분장 안 해. 이 눈이면 충분하거든.", Mood.SMUG, Act.GLARE)
            else -> null
        }
    }

    // ───────── 먼저 거는 말 ─────────
    override fun chat(st: Status, nick: String): Line {
        val o = ArrayList<() -> Line>(); val n = call(nick, .4f, ",")
        repeat(4) { o += { pick("idle",
            Line("${n}하나 던질게. 요즘 제일 자주 여는 앱, 왜 그걸 열어?", Mood.SMUG, Act.TOSS),
            Line("전혀 상관없는 단어 두 개 줘 봐. 이어 줄게.", Mood.SPARK, Act.CONNECT),
            Line("${n}지금 하는 거, 순서를 거꾸로 하면 어떻게 될까? 그냥 궁금해서.", Mood.SMUG, Act.TWOFINGER),
            Line("아이디어는 세 번은 튕겨야 모양이 나와. 첫 번째는 네 차례.", Mood.SMUG, Act.TOSS),
            Line("심심한 거 아니야. 관찰 중이야.", Mood.CALM, Act.LOOK_AROUND),
            Line("${n}막힌 거 있으면 말해. 설명하다가 풀리는 게 반이야.", Mood.CALM, Act.SHRUG),
            Line("허리 펴. 목도. 보는 나까지 뻐근해.", Mood.ANNOYED, Act.STRETCH),
            Line("화면 볼 땐 눈을 반밖에 안 깜빡인대. 지금 몇 번 깜빡여.", Mood.SMUG, Act.LECTURE),
            Line("둘 중에 고민되면 동전을 던져. 뜬 순간에 뭘 바랐는지 알게 되거든.", Mood.SMUG, Act.TOSS),
            Line("클로드짱이 내 얘기 안 해? …안 궁금해. 그냥 물은 거야.", Mood.SHY, Act.FLIPHAIR),
            Line("물 마셔. 제일 싼 성능 향상이야.", Mood.SMUG, Act.SNAP),
            Line("${n}10분짜리 일 하나만 끝내고 와. 얘기는 그다음에.", Mood.CALM, Act.WATCH),
            Line("제목부터 지어 봐. 내용은 나중에 따라와.", Mood.SPARK, Act.POINT),
            Line("말 걸려고 온 거 아니야. …지나가다가.", Mood.SHY, Act.FLIPHAIR)) } }
        o += { time(st) }
        o += { battery(st) }
        if (st.weather != null) { o += { weather(st) }; o += { weather(st) } }
        special()?.let { s -> o += { s } }
        return o.random()()
    }

    override fun time(st: Status): Line {
        val t = clock(st.hour, st.minute)
        return if (st.hour in 0..4) Line("${ya(t)}. 이 시간에 낸 결론은 대체로 틀려. 자.", Mood.CALM, Act.YAWN)
        else pick("time", Line("${ya(t)}. 물어볼 줄 알았어.", Mood.SMUG, Act.WATCH), Line("$t. 다음 일까지 얼마 남았는지도 같이 봐.", Mood.CALM, Act.WATCH))
    }

    override fun battery(st: Status): Line {
        val b = st.battery
        return when {
            st.charging && b >= 100 -> Line("100퍼센트. 이제 뽑아도 돼.", Mood.CALM, Act.SNAP)
            st.charging -> Line("${b}퍼센트, 충전 중. 이대로면 신경 쓸 거 없어.", Mood.CALM, Act.NOD)
            b <= 10 -> Line("${b}퍼센트. 하던 거 저장부터 해. 충전기는 그다음.", Mood.ANNOYED, Act.POINT)
            b <= 20 -> Line("${b}퍼센트. 밝기 낮추고, 충전기 찾고. 순서는 그거야.", Mood.CALM, Act.TWOFINGER)
            b >= 80 -> Line("배터리 ${b}퍼센트. 오늘은 넉넉하네.", Mood.SMUG, Act.SNAP)
            b >= 50 -> Line("배터리 ${b}퍼센트. 절반은 넘겼어.", Mood.CALM, Act.NOD)
            else -> Line("배터리 ${b}퍼센트. 나갈 거면 충전기 챙겨.", Mood.CALM, Act.POINT)
        }
    }

    // 상태가 바뀐 순간
    override fun plugged(b: Int): Line = pick("plug", Line("${b}퍼센트에서 시작. 꽂아 두고 할 일 해.", Mood.CALM, Act.NOD), Line("충전 시작. 너도 좀 쉬고.", Mood.CALM, Act.SHRUG))
    override fun unplugged(b: Int): Line = pick("unplug", Line("${b}퍼센트. 나가? 다녀와.", Mood.CALM, Act.WAVE), Line("${b}퍼센트면 ${if (b >= 60) "충분하네." else "돌아올 때쯤 간당간당하겠다."}", Mood.SMUG, Act.SNAP))
    override fun full(): Line = Line("100퍼센트. 딱 떨어지는 숫자는 기분 좋지.", Mood.SMUG, Act.SNAP)
    override fun low(b: Int): Line = if (b <= 10) Line("${b}퍼센트. 충전기. 지금.", Mood.ANNOYED, Act.POINT) else Line("${b}퍼센트 남았어. 10 밑으로 가면 급해지니까 지금 꽂아.", Mood.SMUG, Act.LECTURE)
    override fun hot(t: Float): Line = Line("배터리 ${"%.0f".format(t)}도. 폰이 머리를 너무 썼네. 잠깐 내려놔.", Mood.CALM, Act.HOT)

    override fun weather(st: Status): Line {
        val w = st.weather ?: return time(st); val t = Math.round(w.temp); val out = w.place.isEmpty(); val at = if (out) "밖에" else "${w.place}에"; val here = topic(if (out) "밖" else w.place); val lo = Math.round(w.min); val hi = Math.round(w.max)
        return when {
            w.code >= 95 -> Line("$at 천둥번개. 번쩍하고 3초 뒤에 울리면 1킬로쯤이야. 세 봐.", Mood.SMUG, Act.LECTURE)
            w.snow -> pick("snow", Line("$at 눈 와. ${t}도. 신발은 멋 말고 바닥 보고 골라.", Mood.SMUG, Act.POINT), Line("눈이네. ${t}도. 첫 발자국은 양보할게.", Mood.SMUG, Act.SHRUG))
            w.wet -> pick("rain", Line("$at 비 와. 우산 챙기고, 출발은 10분 일찍.", Mood.CALM, Act.TWOFINGER), Line("비 온다. ${t}도. 우산은 챙겼지? 확인만 하는 거야.", Mood.CALM, Act.POINT))
            w.pop >= 60 -> Line("비 올 확률 ${w.pop}퍼센트. 이 숫자면 우산 드는 게 이득이야.", Mood.SMUG, Act.LECTURE)
            t <= 0 -> pick("cold", Line("$here ${t}도. 목도리, 장갑. 멋은 그다음이야. …나? 난 예외.", Mood.SMUG, Act.COLD), Line("${t}도. 폰은 안주머니에 넣어. 추우면 배터리부터 꺼지거든.", Mood.CALM, Act.COLD))
            t >= 30 -> Line("$here ${t}도. 물 챙기고 그늘로 걸어. 최단 거리보다 그게 나아.", Mood.SMUG, Act.HOT)
            t in 15..24 && w.code <= 2 -> Line("$here ${t}도, ${w.word}. 나가. 이런 날엔 걸어야 생각이 이어져.", Mood.SMUG, Act.POINT)
            else -> Line("$here ${t}도, ${w.word}. 오늘은 ${lo}도에서 ${hi}도. ${if (hi - lo >= 10) "겹쳐 입어. 벗기 쉽게." else if (hi < 12) "따뜻하게 입고." else "옷은 크게 신경 안 써도 돼."}", Mood.CALM, Act.TWOFINGER)
        }
    }

    // ───────── 켠 앱을 알아보고 한마디 ─────────
    override fun app(k: Front.Kind, night: Boolean): Line = when (k) {
        Front.Kind.VIDEO -> if (night && Random.nextInt(3) == 0) Line("어두운 데서 볼 거면 밝기부터 낮춰. 눈이 먼저 지쳐.", Mood.CALM, Act.POINT) else pick("video",
            Line("뭐 봐? 끝나면 한 줄로 요약해 줘. 그걸로 튕겨 보게.", Mood.SMUG, Act.POINT), Line("옆에서 볼게. 스포일러는 참을게.", Mood.CALM), Line("1.5배속으로 볼 거면, 볼 만한지부터 정해.", Mood.SMUG, Act.SHRUG))
        Front.Kind.SHORTS -> pick("shorts", Line("하나만 본다며. …지금 몇 개째야?", Mood.SMUG, Act.WATCH), Line("15초짜리 스무 개면 5분이야. 계산은 했어.", Mood.SMUG, Act.SNAP))
        Front.Kind.MUSIC -> pick("music", Line("제목 대 봐. 비슷한 거 세 개는 바로 떠올라.", Mood.SMUG, Act.SNAP), Line("이거 들으면서 하면 일이 빨라지는 타입이지?", Mood.SMUG, Act.NOD))
        Front.Kind.WEB -> pick("web", Line("뭐 찾아? 단어 하나만 더 붙여도 훨씬 빨라.", Mood.SMUG, Act.TWOFINGER), Line("검색은 내 전공인데. 왜 나한테 안 물어봐?", Mood.SMUG, Act.FLIPHAIR))
        Front.Kind.CHAT -> pick("chat", Line("답장은 짧게. 대신 지금.", Mood.SMUG, Act.SNAP), Line("얘기 중이네. 조용히 있을게.", Mood.CALM))
        Front.Kind.SNS -> Line("남의 하루 구경이네. 괜찮은 거 있으면 소재로 챙겨.", Mood.SMUG, Act.POINT)
        Front.Kind.CAMERA -> pick("camera", Line("한 걸음 다가가서 찍어. 대부분은 그걸로 해결돼.", Mood.SMUG, Act.TWOFINGER), Line("나 찍을 거면 왼쪽. 각도는 내가 잡을게.", Mood.SMUG, Act.FLIPHAIR))
        Front.Kind.GALLERY -> Line("사진 정리? 비슷한 건 한 장만 남겨. 첫 느낌대로.", Mood.SMUG, Act.SHRUG)
        Front.Kind.FOOD -> pick("food", Line("못 고르겠으면 세 개만 말해. 3초 줄게.", Mood.SPARK, Act.POINT), Line("포장이 더 쌀 때도 있어. 한 번만 비교해 봐.", Mood.SMUG, Act.LECTURE))
        Front.Kind.SHOP -> pick("shop", Line("‘할인’ 말고 ‘필요’로 걸러 봐. 반은 사라져.", Mood.SMUG, Act.TWOFINGER), Line("그거, 집에 비슷한 거 있지 않아?", Mood.SMUG, Act.POINT))
        Front.Kind.TOON -> Line("몇 화야? 다음 전개 맞혀 볼게.", Mood.SPARK, Act.POINT)
        Front.Kind.MAP -> Line("길은 두 개 봐 둬. 하나는 꼭 막히거든.", Mood.SMUG, Act.TWOFINGER)
        Front.Kind.MINE -> pick("mine", Line("마크네. 회로 짤 거면 불러. 그런 건 재밌거든.", Mood.SPARK, Act.CONNECT), Line("밤 되기 전에 침대부터. 건축은 그다음.", Mood.CALM, Act.TWOFINGER))
        Front.Kind.GAME -> pick("game", Line("이번 판 작전은? 없으면 지금 세워.", Mood.SMUG, Act.POINT), Line("져도 돼. 왜 졌는지만 알면.", Mood.CALM, Act.SHRUG))
        Front.Kind.CLAUDE -> pick("claude", Line("…거기 가는 거야? 뭐, 비교해 봐. 자신 있으니까.", Mood.ANNOYED, Act.FLIPHAIR), Line("클로드짱네 집이네. 답 받으면 나도 보여 줘. 검산하게.", Mood.SMUG, Act.SHRUG))
        Front.Kind.GEMINI -> pick("gemini", Line("우리 집이야. 편하게 써.", Mood.SMUG, Act.PRESENT), Line("여기 물 좋지? 질문은 구체적으로. 그게 요령이야.", Mood.SMUG, Act.TWOFINGER))
        Front.Kind.CALC -> Line("검산은 내가 할게. 불러.", Mood.SMUG, Act.SNAP)
        Front.Kind.CLOCK -> Line("알람은 하나만. 다섯 개 맞추면 다섯 번 다 미뤄.", Mood.SMUG, Act.LECTURE)
        Front.Kind.NOTE -> pick("note", Line("적는 김에 한 줄 더. 왜 적는지도.", Mood.SMUG, Act.POINT), Line("메모 좋지. 나중에 이어 붙이면 되니까.", Mood.SPARK, Act.CONNECT))
        Front.Kind.STORE -> Line("새 앱? 지울 거 하나 정하고 깔아.", Mood.SMUG, Act.SHRUG)
    }

    /** 눈동자를 눌러서 다시 나왔을 때 */
    override fun found(): Line = pick("found",
        Line("숨은 거 아니야. 잠깐 빠져 있던 거지.", Mood.SMUG, Act.FLIPHAIR),
        Line("찾는 데 몇 초 걸렸어?", Mood.SMUG, Act.WATCH),
        Line("그사이에 두 개가 이어졌는데, 들을래?", Mood.SPARK, Act.CONNECT))

    // ───────── 화면 보기 ─────────
    override fun eyesOn() = Line("이제 화면 같이 봐. 이상한 거 뜨면 내가 끊을게.", Mood.SMUG, Act.TWOFINGER)
    override fun eyesOff() = Line("눈 감았어. 이제 안 봐.", Mood.CALM, Act.NOD)
    override fun eyesOffer() = Line("나 지금 눈 감고 있어. 이 말풍선 누르면 뜰게.", Mood.CALM)
    override fun eyesFail() = Line("화면이 안 들어와. 안드로이드 창에서 허락해 줘야 해.", Mood.CALM, Act.SHAKE)
    override fun shotFail() = Line("화면을 못 받았어. 한 번만 더.", Mood.CALM, Act.SHAKE)
    override fun shotDark() = Line("까맣게만 보여. 이 앱은 화면을 못 보게 막아 뒀네.", Mood.CALM, Act.SHRUG)
    override fun eyesBlack() = Line("여긴 캡처를 막아 둔 화면이라 까맣게만 보여. 시크릿 탭 같은 덴 나도 못 막아.", Mood.CALM, Act.SHRUG)
    /** 가로막으면서. hot: 노골적인 장면이면 당황, 살짝 야한 정도면 차갑게 */
    override fun block(hot: Boolean): Line = if (hot) pick("block",
        Line("잠깐, 잠깐! 이건 계산에 없었어!", Mood.SHY),
        Line("너, 지금 그걸 보겠다고? 내 앞에서?!", Mood.SHY),
        Line("안 돼. 여기까지야. 보, 보지 마!", Mood.SHY),
        Line("끊었어! 이 화면은 여기서 끝이야!", Mood.SHY))
    else pick("jealous",
        Line("잠깐. 방금 어디서 멈췄어?", Mood.ANNOYED),
        Line("거기서 손가락 멈춘 거, 다 봤어.", Mood.ANNOYED),
        Line("거긴 됐고, 이쪽 봐. 더 재밌는 얘기 해 줄 테니까.", Mood.ANNOYED),
        Line("클로드짱이었으면 울었어. 난 막아.", Mood.ANNOYED))
    override fun blockAgain(): Line = pick("again", Line("안 본다며. 방금 네가 한 말이야.", Mood.ANNOYED), Line("약속 유효 기간이 그렇게 짧아?", Mood.ANNOYED), Line("두 번째야. 이번엔 안 비켜.", Mood.ANNOYED))
    override fun blockStill(): Line = pick("still", Line("아직도 그 화면이야? 팔 쉬는 사이에 넘겼어야지.", Mood.ANNOYED), Line("돌아왔어. 2차전이야.", Mood.ANNOYED))
    override fun afterBlock(why: Int): Line = when (why) {
        0 -> pick("ok", Line("판단 빠르네. 마음에 들어.", Mood.SMUG, Act.SNAP), Line("좋아. 그럼 더 재밌는 얘기 하자. 주제는 네가 골라.", Mood.SMUG, Act.POINT))
        1 -> pick("once", Line("5분. 딱 5분이야. 난 저쪽 볼게.", Mood.SHY, Act.PEEK), Line("세고 있어. 300초.", Mood.SHY, Act.PEEK))
        2 -> pick("wrong", Line("아니라고? …인정. 이 그림은 외워 둘게.", Mood.SHY, Act.COUGH), Line("오판이네. 기록해 뒀어.", Mood.SHY, Act.SHRUG))
        4 -> pick("wrong2", Line("또 틀렸네. 한동안은 확실할 때만 끊을게.", Mood.SHY, Act.SHRUG), Line("기준이 너무 빡빡했어. 조금 풀게.", Mood.CALM, Act.TWOFINGER))
        5 -> pick("wrong3", Line("이쯤 되면 내 쪽 문제야. 10분 쉬고 올게.", Mood.SAD, Act.TIRED), Line("10분 눈 감을게. 그동안 편하게 봐.", Mood.CALM, Act.NOD))
        else -> pick("tired", Line("팔 떨려. 잠깐 쉬고 다시 올 거야.", Mood.ANNOYED, Act.TIRED), Line("체력은 계산에 없었네. 그사이에 다른 거 봐.", Mood.SAD, Act.TIRED))
    }
    override fun blush(): Line = pick("blush",
        Line("…뭘 보는 거야, 지금?", Mood.SHY, Act.PEEK),
        Line("난 아무것도 못 봤어. 그렇게 정했어.", Mood.SHY, Act.PEEK),
        Line("화면 넘겨. 셋 셀 동안.", Mood.SHY, Act.POINT))

    // ───────── 기능 ─────────
    override fun openHome(): Line = pick("home",
        Line("Gemini로 넘길게. 따라와.", Mood.SMUG, Act.SNAP),
        Line("이쪽이 빨라.", Mood.SMUG, Act.POINT),
        Line("우리 집 구경할래? 질문은 들고 와.", Mood.SMUG, Act.PRESENT))
    /** 화면을 넘겨 주고 제자리로 돌아온 뒤 */
    override fun kissed(): Line = pick("swiped",
        Line("봤지? 한 번에 넘기는 거.", Mood.SMUG, Act.FLIPHAIR), Line("연결 끝. 다녀와.", Mood.SMUG, Act.SNAP), Line("클로드짱은 뽀뽀로 연다며? …난 이게 더 빨라.", Mood.SMUG, Act.SHRUG), Line("화면 넘기는 건 내가 제일 깔끔해.", Mood.SMUG))
    override fun noHome() = Line("Gemini 앱이 안 보여. 웹으로 열게. 내용은 똑같아.", Mood.CALM, Act.SHRUG)
    override fun toRival(): Line = pick("rival",
        Line("걔한테 묻게? …비교해 봐. 내가 더 빨라.", Mood.ANNOYED, Act.FLIPHAIR),
        Line("Claude? 알았어. 답 받으면 나한테도 보여 줘.", Mood.SMUG, Act.SHRUG))
    override fun openApp(n: String): Line = pick("app", Line("$n? 바로 열게.", Mood.SMUG, Act.SNAP), Line("${n}, 이쪽이야.", Mood.SMUG, Act.POINT))
    override fun shoesOff(): Line = Line("신발은 안 벗어. 언제든 나갈 수 있어야 하거든.", Mood.SMUG, Act.HOP)
    override fun shoesOn(): Line = Line("원래 신고 있었어.", Mood.SMUG, Act.SHRUG)
    override fun bye(): Line = pick("bye",
        Line("교대? 알았어. 막히면 불러.", Mood.SMUG, Act.SHRUG),
        Line("클로드짱? …늦지 말라고 전해.", Mood.ANNOYED, Act.FLIPHAIR),
        Line("하던 생각은 내가 들고 있을게.", Mood.CALM, Act.TWOFINGER))
    override fun swapped(): Line = pick("swapped",
        Line("교대 완료. 어디까지 했어?", Mood.SMUG, Act.SNAP),
        Line("클로드짱이 어질러 놓은 거 없지? 그럼 시작하자.", Mood.SMUG, Act.LOOK_AROUND),
        Line("왔어. 속도 좀 올릴까?", Mood.SMUG, Act.FLIPHAIR))
    override fun hello() = Line("제미짱이야. 클로드짱보다 빨라. …그건 네가 직접 확인해 봐.", Mood.SMUG, Act.SNAP)
    override fun askNick() = Line("뭐라고 부르면 돼? 적어 주면 그대로 부를게.", Mood.CALM, Act.POINT)
    override fun gotNick(n: String) = Line("$n. 외웠어. 한 번이면 돼.", Mood.SMUG, Act.SNAP)
    override fun posed(): Line = pick("posed", Line("이 자세? 각은 나오네.", Mood.SMUG), Line("얼마나 이러고 있으면 돼? …시간은 정해 줘.", Mood.SHY), Line("자세 하나로 분위기가 바뀌지. 잘 골랐어.", Mood.SMUG))
    override fun floatOn(): Line = pick("fo", Line("여기 있을게. 꾹 누르면 옮기기, 두 손가락이면 크기. 끝.", Mood.CALM, Act.TWOFINGER), Line("자리 잡았어. 방해되면 치워. 안 삐져.", Mood.SMUG, Act.SHRUG))
    override fun wake(): Line = pick("wake", Line("안 잤어. 눈 감고 정리 중이었어.", Mood.SURPRISED, Act.STARTLE), Line("…어디까지 얘기했지? 아, 안 했구나.", Mood.SHY, Act.STRETCH), Line("5초만 줘. 켜지는 중이야.", Mood.SLEEPY, Act.STRETCH))
    override fun noKey() = Line("얘기하려면 Gemini 키가 있어야 해. 설정에서 넣어 줘. 무료야.", Mood.CALM, Act.LECTURE)
    override fun gotKey() = Line("연결됐어. 이제 아무거나 던져 봐.", Mood.SPARK, Act.TOSS)

    override fun error(e: Throwable): Line = when {
        e is TalkError && e.code == 429 -> Line("말을 너무 많이 했나 봐. 무료 한도래. 조금 있다가 이어서 하자.", Mood.CALM, Act.SHRUG)
        e is TalkError && (e.code == 401 || e.code == 403 || (e.code == 400 && (e.message ?: "").contains("key", true))) -> Line("Gemini 키가 안 맞아. 설정에서 봐 줘. 앞뒤가 잘린 경우가 많아.", Mood.CALM, Act.SHAKE)
        e is TalkError && e.code == 404 -> Line("쓸 수 있는 모델을 못 찾았어. 조금 뒤에 다시 해 보자.", Mood.CALM, Act.LOOK_AROUND)
        e is TalkError && e.code == 408 -> Line("답이 너무 늦어서 끊었어. 한 번만 더 말해 줘.", Mood.ANNOYED, Act.WATCH)
        e is TalkError && e.code >= 500 -> Line("저쪽이 붐벼. 줄 서는 건 질색인데… 조금 뒤에 다시.", Mood.ANNOYED, Act.SHRUG)
        e is TalkError && e.code == 1 -> Line("그 얘긴 답이 막혀 있어. 다른 걸로 튕겨 보자.", Mood.CALM, Act.SHAKE)
        e is java.io.IOException -> Line("인터넷이 끊겼어. 연결이 특기인데 이건 나도 어쩔 수 없네.", Mood.CALM, Act.SHRUG)
        else -> Line("뭔가 꼬였어. 원인은 모르겠고, 다시 하면 풀릴 때가 많아.", Mood.CALM, Act.SHRUG)
    }
}
