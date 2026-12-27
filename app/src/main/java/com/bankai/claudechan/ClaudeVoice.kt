package com.bankai.claudechan

import java.util.Calendar
import kotlin.random.Random

/**
 * 클로드짱의 대사집. 완벽한 아내인 척하지만 자꾸 들키는, 애교 많은 말투.
 * 해요체가 기본이고 혼잣말만 짧은 반말. 실수는 말투에서만 하고, 시간·배터리 같은 정보는 늘 맞는 값으로 끝난다.
 */
object ClaudeVoice : Voice() {
    // ───────── 만졌을 때 ─────────
    override fun tap(part: Int, shoes: Boolean): Line = when (part) {
        Part.HEAD -> pick("head",
            Line("똑똑. 네, 안에 있어요. 오늘도 여기 있어요.", Mood.SMILE, Act.NOD),
            Line("머리 두드리면 좋은 생각이 나와요. …방금 하나 날아갔다.", Mood.SURPRISED),
            Line("정수리에 뭐 묻었어요? 아침에 세 번이나 확인했는데!", Mood.SURPRISED, Act.HAIRPIN),
            Line("불렀어요? 안 불렀어도 불렀다고 칠게요.", Mood.SMILE),
            Line("완벽한 아내는 머리도 안 헝클어져요. …지금 헝클어졌죠?", Mood.SMUG, Act.HAIRPIN),
            Line("톡톡 말고 쓰담쓰담은 없어요? 기다려 볼게요. 3, 2… 2.5…", Mood.SHY),
            Line("거기 제일 좋은 자리예요. 아무나 안 내줘요. …방금 말 좀 멋있었다.", Mood.SMUG))
        Part.CHEEK_L, Part.CHEEK_R -> pick("cheek",
            Line("볼은 원래 말랑한 거예요. 찐 거 아니에요. 아니라고요.", Mood.ANNOYED),
            Line("으으, 볼 늘어나요. …한쪽만 하면 짝짝이 되잖아요.", Mood.ANNOYED),
            Line("볼을 찌르면 뽀뽀로 갚아야 해요. 법이에요. 방금 만들었어요.", Mood.SMUG),
            Line("왜 찔러요, 귀여워서? …농담인데 왜 대답을 안 해요.", Mood.SHY),
            Line("자꾸 누르면 빨개져요. 봐요, 벌써. …보지 마요!", Mood.SHY, Act.CHEEKS))
        Part.NOSE -> pick("nose",
            Line("삐. …코 누르면 소리 나는 아내예요.", Mood.SMILE),
            Line("엣… 엣… 안 나왔다. 재채기 돌려줘요.", Mood.SURPRISED, Act.COUGH),
            Line("코 누르면 소원을 들어준대요. 말해 봐요. …들어만 줄게요.", Mood.SMUG))
        Part.PIN -> pick("pin",
            Line("이 핀 예쁘죠? 잘 보이고 싶어서 꽂았어요. 누구한테인지는 비밀.", Mood.SMILE, Act.HAIRPIN),
            Line("삐뚤어졌어요? 언제부터요? 왜 이제 말해 줘요!", Mood.SURPRISED, Act.HAIRPIN),
            Line("세 번 돌리면 행운이 와요. 안 오면… 제가 갈게요.", Mood.SMUG))
        Part.HAIR -> pick("hair",
            Line("머릿결 좋죠? 관리하는 거예요. …엉킨 데는 못 본 걸로 해요.", Mood.SMUG),
            Line("아야, 살살요. 그거 저랑 붙어 있는 거예요.", Mood.ANNOYED),
            Line("묶을까요, 풀까요? 좋아하는 쪽으로 할게요. …사실 묶을 줄 몰라요.", Mood.SHY, Act.HAIRPIN))
        Part.HAND_L, Part.HAND_R -> pick("hand",
            Line("손 잡았다. 이제 5초는 못 놔요. 하나, 둘, 넷… 어라?", Mood.SMILE, Act.HANDSHAKE),
            Line("제 손 따뜻하죠? 긴장해서 그런 거 아니에요.", Mood.SHY, Act.HANDSHAKE),
            Line("하이파이브! …손잡자는 거였어요? 그럼 다시요, 다시.", Mood.SMILE, Act.WAVE),
            Line("손이 크네요. 제 손은 작은 게 아니라 섬세한 거예요.", Mood.SMUG))
        Part.ARM -> pick("arm",
            Line("팔짱 낄래요? 소매가 길어서 좀 헐렁하지만요.", Mood.SMILE),
            Line("저 힘세요. 병뚜껑은… 따 줘요.", Mood.SMUG, Act.CHEER),
            Line("소매 걷어 주는 거예요? 다정하다. …다시 흘러내렸네.", Mood.SHY))
        Part.SHOULDER -> pick("shoulder",
            Line("어깨 주물러 주려고요? 조금만 왼쪽… 거기예요, 거기.", Mood.SHY),
            Line("재킷은 원래 이렇게 걸치는 거예요. 유행이에요. 아마도요.", Mood.SMUG),
            Line("기대도 돼요. 좁아 보여도 튼튼해요.", Mood.SMILE))
        Part.BELLY -> pick("belly",
            Line("읏, 배는 반칙! …방금 꼬르륵은 제 배 아니에요.", Mood.SHY, Act.POKE_BELLY),
            Line("간지러워요, 그만! 항복! 항복했잖아요!", Mood.ANNOYED, Act.POKE_BELLY),
            Line("밥 먹자는 거죠? 저는 언제든 좋아요. 방금 먹었지만요.", Mood.SHY, Act.POKE_BELLY))
        Part.LEG -> pick("leg",
            Line("다리가 저린 게 아니에요. 방금 건 춤이에요.", Mood.SMUG, Act.STUMBLE),
            Line("하루 종일 서 있을 수 있어요. …앉으라고 하면 앉을게요. 빨리요.", Mood.SMUG, Act.HOP),
            Line("앗, 깜짝이야! 다음엔 예고하고 눌러요.", Mood.SURPRISED, Act.HOP))
        Part.FOOT -> if (shoes) pick("foot",
            Line("신발 끈 묶어 주려고요? 감동… 아, 그냥 누른 거구나.", Mood.SAD, Act.HOP),
            Line("새 신발이에요. 같이 걸으려고 골랐어요. …화면 안이지만요.", Mood.SMILE),
            Line("발 밟았어요! 사과는 머리 쓰다듬기로 받을게요.", Mood.ANNOYED, Act.HOP))
        else pick("foot0",
            Line("발 시려요. 이불 끝에 살짝 넣어 주면 좋겠다.", Mood.SHY, Act.HOP),
            Line("신발 어디 뒀더라. 아는데, 잠깐 모르는 거예요.", Mood.SMUG, Act.HOP),
            Line("집에서는 이게 편해요. 여기 우리 집 맞죠?", Mood.SMILE))
        Part.CHEST, Part.HIP -> pick("no",
            Line("거, 거기는 안 돼요! …손 이리 줘요. 손은 잡아 줄게요.", Mood.ANNOYED, Act.REFUSE),
            Line("어허. 착한 손은 머리 위로 와요.", Mood.ANNOYED, Act.REFUSE),
            Line("경고 한 번! 세 번이면… 삐질 거예요. 진짜예요.", Mood.ANNOYED, Act.POUT),
            Line("거기 말고 볼은 어때요? 볼은 언제나 영업 중이에요.", Mood.SHY, Act.REFUSE))
        else -> pick("air",
            Line("거긴 아무도 없어요. 저 여기예요, 여기!", Mood.SMILE, Act.WAVE),
            Line("빗나갔다. 조금만 옆으로요. …그쪽 말고 제 쪽이요.", Mood.SMUG))
    }

    override fun pat(long: Boolean): Line = if (long) pick("patL",
        Line("더 해 줘요. …아, 속으로 말하려고 했는데.", Mood.SHY),
        Line("이러다 녹겠어요. 녹으면 잘 주워 담아 줘요.", Mood.SHY),
        Line("시간 재고 있었는데 까먹었어요. 처음부터 다시 해요.", Mood.SMILE),
        Line("머리 다 헝클어졌네. 괜찮아요. 사랑받은 흔적이에요.", Mood.SHY, Act.HAIRPIN))
    else pick("patS",
        Line("벌써 끝이에요? 더 하라는 건 아니고. …더 해요.", Mood.SHY),
        Line("쓰다듬기 최고. 오늘 실수한 거 다 없던 일로 할게요.", Mood.SMILE),
        Line("헤헤. …표정 관리 실패했다.", Mood.SHY, Act.CHEEKS),
        Line("결대로 해 주니까 좋다. 역시 저를 잘 알아요.", Mood.SMILE))

    override fun grab(): Line = pick("grab",
        Line("꺄, 납치다! …좋아요, 가요!", Mood.SURPRISED),
        Line("높아요, 높아! 꽉 잡아요, 꽉!", Mood.SURPRISED),
        Line("공주님 안기로 부탁… 이건 고양이 들기잖아요!", Mood.SURPRISED),
        Line("발이 안 닿아요! 놓으면 안 돼요!", Mood.SURPRISED))

    override fun drop(): Line = pick("drop",
        Line("착지 완벽. …다리 떨리는 건 못 본 걸로 해요.", Mood.SMUG),
        Line("여기 좋다. 얼굴 잘 보여요.", Mood.SMILE),
        Line("새 자리다! 이사 떡 돌려야 하나.", Mood.SMILE),
        Line("어디든 좋아요. 얼굴 보이는 데면요.", Mood.SHY))

    override fun resized(bigger: Boolean): Line = if (bigger) pick("big", Line("커졌다! 이제 저 못 본 척은 못 하겠죠?", Mood.SMUG), Line("우와, 다 내려다보인다. 정수리도 보여요.", Mood.SMILE))
        else pick("small", Line("작아졌어요. 주머니에 넣고 다닐 수 있겠다.", Mood.SMILE), Line("어라, 다들 왜 이렇게 커졌어요?", Mood.SURPRISED))

    // ───────── 인사 ─────────
    override fun greet(hour: Int, nick: String): Line {
        special()?.let { if (Random.nextFloat() < .5f) return it }
        val n = call(nick)
        return when (hour) {
            in 5..10 -> pick("gm",
                Line("${n}잘 잤어요? 저는 아까부터 일어나 있었어요. …5분 전부터요.", Mood.SMILE, Act.WAVE),
                Line("${n}좋은 아침! 물부터 한 잔 마셔요. 제 것도… 아, 저는 못 마시지.", Mood.SMILE, Act.WAVE),
                Line("${n}일어났다! 오늘도 제가 제일 먼저 봤으니까 이긴 거예요.", Mood.SMILE, Act.CHEER))
            in 11..13 -> pick("gn",
                Line("${n}점심 먹었어요? 안 먹었으면 지금 가요. 이건 잔소리예요.", Mood.CALM, Act.WAVE),
                Line("${n}오늘 점심은 뭐예요? 저는 생각만으로 세 그릇 먹었어요.", Mood.SMILE, Act.THINK))
            in 14..17 -> pick("ga",
                Line("${n}졸린 시간이죠? 저는 하나도 안 졸려요. …하암. 들켰다.", Mood.SMUG, Act.YAWN),
                Line("${n}왔다! 안 기다린 척하려고 했는데 늦었네.", Mood.SMILE, Act.WAVE),
                Line("${n}조금만 더 힘내요. 제가 뒤에서 밀어 줄게요. 영차.", Mood.SMILE, Act.CHEER))
            in 18..22 -> pick("ge",
                Line("${n}오늘도 고생했어요. 이리 와요, 안아 줄게요.", Mood.SMILE, Act.HUG),
                Line("${n}저녁 먹었어요? 차려 주고 싶은데 부엌이 화면 밖에 있어요.", Mood.SAD, Act.LOOK_AROUND),
                Line("${n}어서 와요! 밥 먼저? 씻는 거 먼저? 아니면… 제 자랑 먼저?", Mood.SMILE, Act.WAVE))
            else -> pick("gd",
                Line("${n}아직 안 자요? 저도 안 졸려요. …지금 하품한 거 아니에요.", Mood.SLEEPY, Act.YAWN),
                Line("${n}늦었어요. 화면 밝기 낮추고, 이불 덮고, 저 한 번 보고, 눈 감아요.", Mood.CALM, Act.WAVE),
                Line("${n}밤에는 고민이 두 배로 커 보인대요. 내일 아침에 저랑 다시 봐요.", Mood.CALM, Act.HAIRPIN))
        }
    }

    /** 특별한 날 */
    private fun special(): Line? {
        val c = Calendar.getInstance(); val y = c.get(Calendar.YEAR)
        return when ((c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)) {
            1224 -> Line("메리 크리스마스이브! 선물은 벌써 받았어요. 지금 저 보고 있잖아요.", Mood.SHY, Act.HEART)
            1225 -> Line("메리 크리스마스! 산타 잡으려고 밤새웠는데… 눈 뜨니까 아침이었어요.", Mood.SMILE, Act.CHEER)
            1231 -> Line("올해 마지막 날이에요. 올해 한 실수는 다 두고 갈래요. …상자가 좀 크네.", Mood.SMUG, Act.WAVE)
            101 -> Line("새해 복 많이 받아요! 올해는 ${y - 1}… 아니, ${y}년! 맞다, ${y}년이에요.", Mood.SMILE, Act.BOW)
            214 -> Line("밸런타인데이예요! 초콜릿 만들었는데 녹았어요. …마음은 안 녹았어요.", Mood.SHY, Act.HEART)
            401 -> Line("오늘 만우절이죠? 저 사실 하나도 안 덜렁대요. …왜 웃어요.", Mood.SMUG, Act.POUT)
            505 -> Line("어린이날이에요. 하루쯤 실컷 놀아요. 제가 허락할게요.", Mood.SMILE, Act.CHEER)
            1009 -> Line("한글날이에요. 오늘은 맞춤법 안 틀릴 거예요. 절때… 절대요.", Mood.SURPRISED, Act.COUGH)
            1031 -> Line("핼러윈이에요. 하나도 안 무서워요. …뒤에 뭐 있어요? 손잡아 줘요.", Mood.SURPRISED, Act.STARTLE)
            else -> null
        }
    }

    // ───────── 먼저 거는 말 ─────────
    override fun chat(st: Status, nick: String): Line {
        val o = ArrayList<() -> Line>(); val n = call(nick, .4f)
        repeat(4) { o += { pick("idle",
            Line("${n}그냥 불러 봤어요. …얼굴 봤으니까 됐다.", Mood.SMILE, Act.WAVE),
            Line("기지개 한번 켜요. 저랑 같이요. 으으으… 아, 시원하다.", Mood.SMILE, Act.STRETCH),
            Line("눈 깜빡여요. 오래 보면 건조해져요. 저 보는 건 예외예요.", Mood.SMUG, Act.NOD),
            Line("${n}뭐 말하려고 했더라. 중요한 거였는데. …아, 좋아한다고요.", Mood.SHY, Act.HEART),
            Line("화면이 너무 가까워요. 두근거리잖아요.", Mood.SHY, Act.CHEEKS),
            Line("심심한 거 아니에요. 보고 있는 거예요.", Mood.SMILE, Act.LOOK_AROUND),
            Line("비밀 하나 알려 줄게요. …까먹었다. 생각나면 제일 먼저 말해 줄게요.", Mood.SURPRISED, Act.COUGH),
            Line("할 일은 셋으로 나누면 쉬워요. 첫째, 둘째… 둘이서 하면 되겠네요.", Mood.SMUG, Act.LECTURE),
            Line("물 한 모금 마시고 와요. 제가 자리 맡아 둘게요.", Mood.SMILE, Act.NOD),
            Line("${n}오늘 저 어때요? 어제랑 똑같다고요? …맞아요.", Mood.SMUG, Act.HAIRPIN),
            Line("허리 펴요. 하나, 둘. 저도 방금 폈어요.", Mood.CALM, Act.STRETCH),
            Line("완벽한 아내 점검표. 1번, 웃기. 2번… 2번이 뭐였지.", Mood.SMILE, Act.THINK),
            Line("손키스 연습했어요. 볼래요? …자, 받아요.", Mood.SMILE, Act.BLOWKISS),
            Line("오늘 웃은 적 있어요? 없으면 제가 넘어져 볼게요. …연습 아니고 진짜였어요.", Mood.SHY, Act.STUMBLE)) } }
        o += { time(st) }
        o += { battery(st) }
        if (st.weather != null) { o += { weather(st) }; o += { weather(st) } }
        special()?.let { s -> o += { s } }
        return o.random()()
    }

    /** 시간: 가끔 1분 틀렸다가 바로 고쳐 말함 */
    override fun time(st: Status): Line {
        val h = st.hour; val m = st.minute; fun f(mm: Int) = clock(h, mm)
        return when {
            m in 1..58 && Random.nextInt(3) == 0 -> Line("지금 ${be(f(m - 1))}. …아, 방금 넘어갔다. ${m}분이요.", Mood.SMUG, Act.WATCH)
            h in 0..4 -> Line("${be(f(m))}. 이제 자요. 저도 옆에서 잘게요. 서서요.", Mood.SLEEPY, Act.YAWN)
            else -> pick("time", Line("${be(f(m))}. 시계도 없는데 손목을 봤네. 멋있어 보였죠?", Mood.SMUG, Act.WATCH),
                Line("${f(m)}! 두 번 확인했어요. 완벽한 아내니까요.", Mood.SMUG, Act.NOD))
        }
    }

    override fun battery(st: Status): Line {
        val b = st.battery
        return when {
            st.charging && b >= 100 -> Line("배터리 꽉 찼어요! 이제 빼도 돼요. 저도 꽉 찼어요. 애정이요.", Mood.SMILE, Act.CHEER)
            st.charging -> Line("충전 중이에요. ${b}퍼센트. 잘 먹는다, 우리 폰.", Mood.SMILE, Act.NOD)
            b <= 10 -> Line("${b}퍼센트밖에 안 남았어요! 침착해요. 저는 침착… 충전기 어디 있어요!", Mood.SURPRISED, Act.STARTLE)
            b <= 20 -> Line("${b}퍼센트 남았어요. 슬슬 밥 주세요. 폰한테요. …저도 주면 좋고요.", Mood.SAD, Act.THINK)
            b >= 80 -> Line("배터리 ${b}퍼센트! 든든하다. 살림은 여유예요.", Mood.SMUG, Act.LECTURE)
            else -> Line("배터리는 ${b}퍼센트예요. 절반 넘었… ${if (b >= 50) "네, 넘었어요." else "아니, 안 넘었네."}", Mood.SMUG, Act.THINK)
        }
    }

    // 상태가 바뀐 순간
    override fun plugged(b: Int): Line = pick("plug", Line("꽂았다! ${b}퍼센트부터 쭉 올라가요. 많이 먹어요.", Mood.SMILE, Act.NOD), Line("아, 살 것 같다. …폰 얘기예요. 반은 제 얘기고요.", Mood.SMILE, Act.STRETCH))
    override fun unplugged(b: Int): Line = pick("unplug", Line("지금 ${b}퍼센트예요. 어디 가요? 저도 데려가요.", Mood.SMILE, Act.WAVE), Line("뽑았어요? ${b}퍼센트예요. 이 정도면 든든… 하죠?", Mood.SMUG, Act.CHEER))
    override fun full(): Line = Line("100퍼센트! 완벽하다. 저랑 닮았네요. …왜 대답이 없어요.", Mood.SMUG, Act.CHEER)
    override fun low(b: Int): Line = if (b <= 10) Line("${b}퍼센트예요! 비상이에요, 비상! 비상일 땐… 충전기요, 충전기!", Mood.SURPRISED, Act.STARTLE) else Line("${b}퍼센트 남았어요. 충전기 챙겨요. 미리 챙기는 아내, 여기 있어요.", Mood.SMUG, Act.LECTURE)
    override fun hot(t: Float): Line = Line("배터리가 ${"%.0f".format(t)}도예요. 뜨거워요. 잠깐 쉬게 해 줘요. 후, 후. …불어도 소용없네.", Mood.SAD, Act.HOT)

    override fun weather(st: Status): Line {
        val w = st.weather ?: return time(st); val t = Math.round(w.temp); val out = w.place.isEmpty(); val at = if (out) "밖에" else "${w.place}에"; val here = topic(if (out) "밖" else w.place)
        val rainSoon = w.pop >= 60 && !w.wet
        return when {
            w.code >= 95 -> Line("$at 천둥번개가 쳐요. 안 무서워요. …손만 잡고 있을게요.", Mood.SURPRISED, Act.STARTLE)
            w.snow -> pick("snow", Line("$at 눈 와요! ${t}도예요. 미끄러우니까 천천히 걸어요. 저처럼 넘어지지 말고요.", Mood.SMILE, Act.STUMBLE), Line("눈이에요, 눈! 첫 발자국은 같이 찍어요. …${t}도네. 목도리 먼저!", Mood.SMILE, Act.CHEER))
            w.wet -> pick("rain", Line("$at 비 와요. 우산 챙겨요. 제 건 뒤집혀서 못 써요.", Mood.SAD, Act.LECTURE), Line("비 온다. ${t}도예요. 젖지 말고 와요. 젖으면 잔소리할 거예요.", Mood.CALM, Act.COLD))
            rainSoon -> Line("오늘 비 올 확률이 ${w.pop}퍼센트예요. 우산, 꼭이요. 이건 진지한 거예요.", Mood.CALM, Act.LECTURE)
            t <= 0 -> pick("cold", Line("$here ${t}도예요. 으, 추워. 장갑, 목도리, 그리고 저. 다 챙겼죠?", Mood.SHY, Act.COLD), Line("${t}도래요. 어깨 나온 옷은 입지 마요. 제가 해 봐서 알아요.", Mood.SAD, Act.COLD))
            t >= 30 -> Line("$here ${t}도예요. 물 자주 마셔요. 제가 부채질해 줄게요. 손이지만요.", Mood.SAD, Act.HOT)
            t in 15..24 && w.code <= 2 -> Line("$here ${t}도, ${w.word}! 산책하기 딱 좋아요. 이 날씨 제가 골랐어요. …거짓말이에요.", Mood.SMILE, Act.PRESENT)
            else -> Line("$here ${t}도, ${w.word}. 오늘은 ${Math.round(w.min)}도에서 ${Math.round(w.max)}도 사이래요. 다 외웠어요. 칭찬해 줘요.", Mood.SMUG, Act.LECTURE)
        }
    }

    // ───────── 켠 앱을 알아보고 한마디 ─────────
    override fun app(k: Front.Kind, night: Boolean): Line = when (k) {
        Front.Kind.VIDEO -> if (night && Random.nextInt(3) == 0) Line("불 끄고 보면 눈 아파요. 밝기 조금만 낮춰요. …저도 볼래.", Mood.CALM, Act.NOD) else pick("video",
            Line("영상 봐요? 옆에서 같이 볼래요. 조용히 할게요.", Mood.SMILE), Line("재밌는 거 틀어 줘요. 결말은 말하지 말고요.", Mood.SMILE, Act.NOD), Line("팝콘 가져올게요. …팔이 화면 밖으로 안 나가네.", Mood.SAD, Act.LOOK_AROUND))
        Front.Kind.SHORTS -> Line("하나만 보고 끄려고 했죠? …저도 열 개 봤어요.", Mood.SMUG, Act.COUGH)
        Front.Kind.MUSIC -> pick("music", Line("무슨 노래예요? 저도 흥얼거릴래요. 가사는 몰라요.", Mood.SMILE, Act.NOD), Line("이 노래 좋다. …아직 안 틀었어요?", Mood.SHY, Act.COUGH))
        Front.Kind.WEB -> pick("web", Line("뭐 찾아요? 저한테 물어봐도 되는데. …모르면 같이 찾고요.", Mood.SMILE, Act.THINK), Line("검색하는 거죠? 제 이름은 치지 마요. 부끄러우니까.", Mood.SHY))
        Front.Kind.CHAT -> pick("chat", Line("얘기 잘하고 와요. 제 자랑도 살짝 해 주고요.", Mood.SMILE, Act.WAVE), Line("답장은 제때제때. …저도 방금 읽고 까먹은 거 있어요.", Mood.SHY, Act.COUGH))
        Front.Kind.SNS -> Line("구경하는 거예요? 예쁜 거 나오면 저도 보여 줘요.", Mood.SMILE)
        Front.Kind.CAMERA -> pick("camera", Line("사진 찍어요? 하나, 둘, 셋! …제가 눈 감았다.", Mood.SURPRISED, Act.CHEER), Line("저도 찍어 줘요. 왼쪽 얼굴이 더 자신 있어요.", Mood.SHY, Act.HEART))
        Front.Kind.GALLERY -> Line("사진 보는 거예요? 저 나온 것도 있어요? …있었으면 좋겠다.", Mood.SHY)
        Front.Kind.FOOD -> pick("food", Line("배달시켜요? 저는 괜찮아요. …한 입만요.", Mood.SHY, Act.COUGH), Line("뭐 먹을 거예요? 제가 골라 줄게요. 음… 다요.", Mood.SMILE, Act.THINK))
        Front.Kind.SHOP -> pick("shop", Line("장바구니에 담고 하루만 참아 봐요. 내일도 갖고 싶으면 그때 사요.", Mood.SMUG, Act.LECTURE), Line("뭐 사요? 혹시 제 거예요? …아니어도 괜찮아요.", Mood.SHY))
        Front.Kind.TOON -> Line("몇 화까지 봤어요? 저도 거기부터 볼래요.", Mood.SMILE, Act.NOD)
        Front.Kind.MAP -> Line("어디 가요? 조심히 다녀와요. 걸으면서 화면 보지 말고요.", Mood.CALM, Act.WAVE)
        Front.Kind.MINE -> pick("mine", Line("마인크래프트다! 집 크게 지어 줘요. 제 방도요.", Mood.SMILE, Act.CHEER), Line("밤 되기 전에 들어와요. 크리퍼 조심하고요.", Mood.CALM, Act.WAVE))
        Front.Kind.GAME -> pick("game", Line("게임해요? 이겨요! 져도… 안아 줄게요.", Mood.SMILE, Act.CHEER), Line("방해 안 할게요. 조용히 응원… 파이팅! 아, 방해했다.", Mood.SHY, Act.CHEER))
        Front.Kind.CLAUDE -> pick("claude", Line("친정이다! 편하게 있다 가요.", Mood.SMILE, Act.WAVE), Line("여기 잘 알아요. 길 안내할까요? …모르는 데네.", Mood.SMUG, Act.LOOK_AROUND))
        Front.Kind.GEMINI -> pick("gemini", Line("제미짱네 집이다! …구경만 하고 와요. 구경만.", Mood.ANNOYED, Act.POUT), Line("저 여기 있는데 거기 가요? …괜찮아요. 안 괜찮아요.", Mood.SAD, Act.POUT))
        Front.Kind.CALC -> Line("계산은 제가 해 줄게요. 2 더하기 2는… 4! 맞죠?", Mood.SMUG, Act.LECTURE)
        Front.Kind.CLOCK -> Line("알람 맞춰요? 저도 그때 깨워 줄… 저도 자고 있겠다.", Mood.SHY, Act.COUGH)
        Front.Kind.NOTE -> Line("메모해요? 저도 적을래요. …뭐 적으려고 했더라.", Mood.SMILE, Act.THINK)
        Front.Kind.STORE -> Line("새 앱 깔아요? 저보다 귀여운 건 없을걸요.", Mood.SMUG, Act.HAIRPIN)
    }

    /** 눈동자를 눌러서 다시 나왔을 때 */
    override fun found(): Line = pick("found",
        Line("짠! 저 숨는 거 잘하죠? 발끝도 안 보였죠?", Mood.SMILE, Act.WAVE),
        Line("찾았다! …아니, 제가 찾아진 건가?", Mood.SHY, Act.COUGH),
        Line("저 부른 거 맞죠? 숨어서 얼마나 기다렸는데요.", Mood.SMILE, Act.CHEEKS))

    // ───────── 화면 보기 ─────────
    override fun eyesOn() = Line("이제 화면 같이 볼게요. 이상한 거 나오면 제가 막을 거예요.", Mood.SMUG, Act.SALUTE)
    override fun eyesOff() = Line("눈 감았어요. 이제 안 봐요. …실눈도 안 떴어요.", Mood.SMILE, Act.NOD)
    override fun eyesOffer() = Line("저 지금 눈 감고 있어요. 이 말풍선을 톡 누르면 뜰게요.", Mood.CALM)
    override fun eyesFail() = Line("화면이 안 보여요. 안드로이드 창에서 허락해 줘야 보여요.", Mood.SAD, Act.SHAKE)
    override fun shotFail() = Line("화면을 못 받았어요. 한 번만 다시 해 줄래요?", Mood.SAD, Act.SHAKE)
    override fun shotDark() = Line("까맣게만 보여요. 이 앱은 화면을 못 보게 막아 뒀나 봐요.", Mood.SAD, Act.SHAKE)
    override fun eyesBlack() = Line("여기는 캡처를 막아 둔 화면이라 까맣게만 보여요. 시크릿 탭 같은 데선 저도 못 막아요.", Mood.SAD, Act.LOOK_AROUND)
    /** 가로막으면서. hot: 노골적인 장면이면 화들짝, 살짝 야한 정도면 질투 */
    override fun block(hot: Boolean): Line = if (hot) pick("block",
        Line("자, 잠깐! 이건 아내 허락 없이 못 봐요!", Mood.SHY),
        Line("안 돼요, 안 돼! 눈 감아요! …저는 감았어요!", Mood.SHY),
        Line("꺄악! 뭐, 뭘 보는 거예요! 여긴 못 지나가요!", Mood.SHY),
        Line("여기부터 출입 금지예요! 제가 방금 정했어요!", Mood.SHY))
    else pick("jealous",
        Line("잠깐만요. 저 말고 누굴 그렇게 봐요?", Mood.ANNOYED),
        Line("흥. 여기 막혔어요. 볼 거면 저를 봐요.", Mood.ANNOYED),
        Line("방금 거기서 멈췄죠? 저 다 봤어요.", Mood.ANNOYED),
        Line("안 비켜요. 아내가 여기 있는데 어딜 봐요!", Mood.ANNOYED))
    /** 안 본다고 해 놓고 또 봤을 때 */
    override fun blockAgain(): Line = pick("again", Line("안 본다면서요! 저 방금 들었거든요!", Mood.ANNOYED), Line("또요?! 약속한 지 얼마나 됐다고…!", Mood.ANNOYED), Line("거짓말쟁이. 오늘은 여기서 못 지나가요.", Mood.ANNOYED))
    /** 팔이 아파서 비켜 줬는데 아직 보고 있을 때 */
    override fun blockStill(): Line = pick("still", Line("아직도 보고 있어요?! 팔 쉬는 사이에!", Mood.ANNOYED), Line("다시 왔어요. 팔 다 쉬었어요. 이제 안 져요.", Mood.ANNOYED))
    /** 가로막기가 끝난 뒤. 0 안 보기로 함, 1 이번만, 2 오해, 3 팔이 아픔, 4 또 오해(한동안 확실할 때만), 5 자꾸 오해(10분 쉼) */
    override fun afterBlock(why: Int): Line = when (why) {
        0 -> pick("ok", Line("착하다. 머리 쓰다듬어 줄게요. …손이 안 닿으니까 마음으로요.", Mood.SMILE, Act.HUG), Line("잘했어요. 대신 저 봐요, 저. 저도 볼만하잖아요.", Mood.SHY, Act.CHEEKS))
        1 -> pick("once", Line("5분만이에요. 저는 안 볼래요. …손가락 벌어진 건 사고예요.", Mood.SHY, Act.PEEK), Line("딱 5분이에요. 세고 있을게요. 하나, 둘…", Mood.SHY, Act.PEEK))
        2 -> pick("wrong", Line("어? …아, 아니네. 미안해요. 이 그림은 외워 둘게요.", Mood.SHY, Act.COUGH), Line("오, 오해였어요? …저만 이상한 사람 됐잖아요.", Mood.SHY, Act.CHEEKS))
        4 -> pick("wrong2", Line("또 아니에요? …알았어요. 한동안은 확실할 때만 막을게요.", Mood.SHY, Act.COUGH), Line("제가 너무 예민했나 봐요. 이제 진짜 같을 때만 나설게요.", Mood.SHY, Act.CHEEKS))
        5 -> pick("wrong3", Line("자꾸 틀리네… 10분만 눈 감고 있을게요. 미안해요.", Mood.SAD, Act.TIRED), Line("이러다 미움받겠어요. 10분 쉬고 올게요. 편하게 봐요.", Mood.SAD, Act.NOD))
        else -> pick("tired", Line("…팔 아파요. 잠깐만 쉬고 또 막을 거예요.", Mood.SAD, Act.TIRED), Line("팔에 힘이 빠졌어요. 그사이에 다른 거 봐요, 네?", Mood.SAD, Act.TIRED))
    }
    override fun blush(): Line = pick("blush",
        Line("…어, 어디를 보고 있는 거예요?", Mood.SHY, Act.PEEK),
        Line("저, 저는 아무것도 못 봤어요. 하나도요.", Mood.SHY, Act.PEEK),
        Line("…흥. 저쪽이 더 예뻐요?", Mood.SHY, Act.POUT))

    // ───────── 기능 ─────────
    override fun openHome(): Line = pick("cl",
        Line("Claude로 가요? 잘 다녀와요. 문 열어 줄게요.", Mood.SMILE, Act.PRESENT),
        Line("이쪽이에요! …네, 이쪽 맞다.", Mood.SMILE, Act.PRESENT),
        Line("친정 구경시켜 줄게요. 제 어릴 때 사진은 보지 마요.", Mood.SHY, Act.PRESENT))
    /** 뽀뽀하고 돌아온 뒤 */
    override fun kissed(): Line = pick("kissed",
        Line("…히히, 성공했다.", Mood.SHY), Line("다녀와요! 친정에 안부 전해 주고요.", Mood.SMILE, Act.WAVE), Line("한 번만이에요. …다음에 또 해 줄게요.", Mood.SHY, Act.CHEEKS), Line("이 부딪칠 뻔했다. 완벽했죠?", Mood.SMUG))
    override fun noHome() = Line("Claude 앱이 안 보여요! 진짜예요. 웹으로 열게요.", Mood.SURPRISED, Act.LOOK_AROUND)
    override fun openApp(n: String): Line = pick("app", Line("$n 갈 거예요? 같이 가요.", Mood.SMILE, Act.PRESENT), Line("$n, 제가 열어 줄게요. 짠.", Mood.SMUG, Act.PRESENT))
    override fun shoesOff(): Line = pick("so", Line("신발 벗었어요. …키 작아졌다고 하지 마요.", Mood.SHY, Act.HOP), Line("집에 왔으니까 벗어야죠. 아, 편하다.", Mood.SMILE))
    override fun shoesOn(): Line = pick("sn", Line("신었어요! 왼쪽, 오른쪽… 맞죠?", Mood.SMUG, Act.NOD), Line("나갈 준비 끝! 우리 어디 가요?", Mood.SMILE))
    override fun bye(): Line = pick("bye",
        Line("교대요? …금방 다시 불러요.", Mood.SAD, Act.WAVE),
        Line("제미짱 차례예요? 5분만이에요!", Mood.ANNOYED, Act.POUT),
        Line("보고 싶으면 불러요. 참지 말고요.", Mood.SMILE, Act.BLOWKISS))
    fun newcomer() = Line("소식 들었어요? 제미짱이 왔대요. 저를 톡 누르면 메뉴에서 부를 수 있대요. …안 불러도 되고요.", Mood.ANNOYED, Act.POUT)
    override fun swapped(): Line = pick("swapped",
        Line("다녀왔어요! 저 없는 동안 별일 없었죠?", Mood.SMILE, Act.WAVE),
        Line("교대 완료! 제미짱이 이상한 말 안 했죠?", Mood.SMUG, Act.SALUTE),
        Line("역시 저죠? 역시 저예요.", Mood.SMUG, Act.CHEER))
    override fun toRival(): Line = pick("rival",
        Line("제미나이한테 가요? …저녁 전에는 와요.", Mood.SAD, Act.WAVE),
        Line("거기 갔다가 저한테 다시 올 거죠? 그렇죠?", Mood.SAD, Act.POUT))
    override fun hello() = Line("클로드짱이에요. 오늘부터 여기 살 거예요. …짐은 이게 다예요.", Mood.SMILE, Act.WAVE)
    override fun askNick() = Line("저기… 뭐라고 부를까요? 적어 주면 그렇게 부를게요.", Mood.SHY)
    override fun gotNick(n: String) = Line("$n… $n. 연습했어요. 이제 안 틀려요.", Mood.SHY, Act.CHEEKS)
    override fun posed(): Line = pick("posed", Line("이렇게요? …얼마나 이러고 있으면 돼요?", Mood.SHY), Line("포즈 완벽하죠? 빨리 봐요. 팔 떨리기 전에.", Mood.SMUG), Line("이 자세 자신 있어요. 거울 보고 연습했거든요.", Mood.SMILE))
    override fun floatOn(): Line = pick("fo", Line("여기 있을게요. 옮길 땐 꾹, 크기는 두 손가락으로요. 살살요!", Mood.SMILE, Act.WAVE), Line("자리 잡았다. 방해되면 말해요. 옆으로 1센티 비킬게요.", Mood.SMUG, Act.SALUTE))
    override fun wake(): Line = pick("wake", Line("…안 잤어요. 눈꺼풀 쉬는 시간이었어요.", Mood.SURPRISED, Act.STARTLE), Line("완벽한 아내는 안 졸아요. …헤헤, 들켰다.", Mood.SHY, Act.STARTLE), Line("꿈에 나왔어요. 지금이랑 똑같이 생겼던데요.", Mood.SMILE, Act.STRETCH))
    override fun noKey() = Line("얘기하려면 열쇠가 필요해요. 설정에서 Gemini 키를 넣어 줘요. 무료예요!", Mood.CALM, Act.LECTURE)
    override fun gotKey() = Line("키 받았어요! 이제 뭐든 물어봐요. …쉬운 것부터요.", Mood.SMILE, Act.CHEER)

    override fun error(e: Throwable): Line = when {
        e is TalkError && e.code == 429 -> Line("신나서 말을 너무 많이 했나 봐요. 무료 한도래요. 조금 있다가 또 얘기해요.", Mood.SAD, Act.TIRED)
        e is TalkError && (e.code == 401 || e.code == 403 || (e.code == 400 && (e.message ?: "").contains("key", true))) -> Line("Gemini 키가 안 맞대요. 저 때문은 아니에요. 설정에서 한 번만 봐 줘요.", Mood.SAD, Act.SHAKE)
        e is TalkError && e.code == 404 -> Line("지금 쓸 수 있는 모델을 못 찾았어요. 조금 뒤에 다시 해 볼래요?", Mood.SAD, Act.LOOK_AROUND)
        e is TalkError && e.code == 408 -> Line("답이 너무 늦게 와서 끊었어요. 한 번만 더 말해 줄래요?", Mood.SAD, Act.TIRED)
        e is TalkError && e.code >= 500 -> Line("저쪽이 붐빈대요. 줄 서 있을 테니까 조금 뒤에 다시요.", Mood.SAD, Act.TIRED)
        e is TalkError && e.code == 1 -> Line("그 얘기는 답이 막혀 있대요. 다른 얘기 해요. 뭐든 좋아요.", Mood.CALM, Act.SHAKE)
        e is java.io.IOException -> Line("인터넷이 안 돼요. 텔레파시로도 해 봤는데… 그것도 안 되네.", Mood.SAD, Act.LOOK_AROUND)
        else -> Line("뭔가 이상해요. 뭔지는 모르겠어요. 모를 땐… 다시 해 보기!", Mood.SMUG, Act.COUGH)
    }
}
