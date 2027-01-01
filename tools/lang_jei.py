"""The lines of the JEI pages (dev.nookcask.compat.jei), in LANGS' order: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es,
ru_ru, pt_br. Merged by gen_data.py.

The pages are titled by their machines' names; these are the few words under the slots, in Nookworks' own pages' words
and tone (its jei.nookworks.seconds, .minutes, .millibuckets, .chance, .turns, as it puts them in each language), so the
two mods' pages read alike. A line is drawn on one line of a page 150 px wide: keep each short.
"""

NAMES = {
    # how long, how much, how many turns - as Nookworks' pages say them
    "jei.nookcask.seconds": ("%s s", "%s秒", "%s秒", "%s秒", "%s초", "%s s", "%s с", "%s s"),
    "jei.nookcask.minutes": ("%s min", "%s分", "%s分钟", "%s分鐘", "%s분", "%s min", "%s мин", "%s min"),
    "jei.nookcask.millibuckets": ("%s mB", "%s mB", "%s mB", "%s mB", "%s mB", "%s mB", "%s mB", "%s mB"),
    "jei.nookcask.chance": ("%s chance", "確率 %s", "概率%s", "機率%s", "확률 %s", "%s de probabilidad", "Шанс: %s",
                             "%s de chance"),
    "jei.nookcask.turns": ("%s turns of the handle", "ハンドル%s回転", "摇动把手%s圈", "搖動把手%s圈", "손잡이 %s바퀴",
                            "%s vueltas de la manivela", "Оборотов ручки: %s", "%s voltas da manivela"),
    # a byproduct's rate, and what hops and charcoal do for (in the slot's tooltip)
    "jei.nookcask.per": ("One for every %s mB", "%s mBごとに1つ", "每%s mB 1个", "每%s mB 1個", "%s mB마다 1개",
                          "Uno por cada %s mB", "1 шт. на каждые %s mB", "Um a cada %s mB"),
    # the flame under the arrow of a machine that needs heat under it (its tooltip)
    "jei.nookcask.heat": ("Needs heat under it", "下に熱源が要ります", "下方需要热源", "下方需要熱源", "아래에 열원이 필요합니다",
                           "Necesita calor debajo", "Снизу нужен источник тепла", "Precisa de calor embaixo"),
    "jei.nookcask.heat.sources": ("Whatever heats an Iron Pot, or a lit campfire", "鉄鍋を温められるもの、または火のついた焚き火",
                                   "能加热铁锅的热源，或点燃的营火", "能加熱鐵鍋的熱源，或點燃的營火",
                                   "무쇠솥을 데우는 것, 또는 불붙은 모닥불",
                                   "Lo que calienta una Olla de hierro, o una hoguera encendida",
                                   "То же, что греет железный котелок, или горящий костёр",
                                   "O que aquece uma Panela de Ferro, ou uma fogueira acesa"),
    # and that it comes up through a hopper, which takes what is done out from under the machine
    "jei.nookcask.heat.hopper": ("A hopper between lets the heat through", "間にホッパーを挟んでも熱は届きます", "中间隔着漏斗也能传热", "中間隔著漏斗也能傳熱",
                                  "사이에 호퍼가 있어도 열이 전달됩니다", "Una tolva en medio deja pasar el calor",
                                  "Воронка между ними пропускает тепло", "Um funil no meio deixa passar o calor"),
    # what a cup takes of the Espresso Machine's power
    "jei.nookcask.power": ("%s FE a cup", "1杯 %s FE", "每杯%s FE", "每杯%s FE", "한 잔에 %s FE", "%s FE por taza", "%s FE на чашку",
                            "%s FE por xícara"),
    # the Fermentation Tank works its whole charge at once, a full tank in up to %s times a batch's time
    "jei.nookcask.fermenting.whole": ("Full tank: ×%s the time", "満タンなら%s倍の時間", "满罐时需%s倍时间", "滿槽時需%s倍時間",
                                       "가득 차면 시간 %s배", "Tanque lleno: tiempo ×%s", "Полный чан: время ×%s",
                                       "Tanque cheio: tempo ×%s"),
    # all the leaves on a Tea Tray turn together
    "jei.nookcask.oxidizing.whole": ("Up to %s at once", "一度に%s個まで", "一次最多%s份", "一次最多%s份", "한 번에 최대 %s개",
                                      "Hasta %s a la vez", "До %s за раз", "Até %s de uma vez"),
    # the Oak Cask matures what is in it as a whole, not a batch at a time
    "jei.nookcask.aging.whole": ("Any amount, all at once", "量を問わず、中身まるごと熟成", "不论多少，整桶一起陈酿",
                                  "不論多少，整桶一起熟成", "양에 상관없이 통째로 숙성", "Cuanto haya, todo a la vez",
                                  "Любой объём, весь сразу", "Quanto houver, tudo junto"),
    # whisky is had by the cup (%s mB): what is over is the angels' too
    "jei.nookcask.aging.cups": ("A rest under %s mB is lost", "%s mB未満の端数は消えます", "不足%s mB的零头不保留", "不足%s mB的零頭不保留",
                                 "%s mB 미만의 나머지는 사라짐", "Sin restos bajo %s mB", "Менее %s mB — пропадает",
                                 "Resto sob %s mB se perde"),
    # the Brew Kettle's plain wort, beside the page of the hopped
    "jei.nookcask.mashing.no_hops": ("With no hops in it: not boiled", "ホップを入れないとき：煮沸しない", "不放啤酒花时：不煮沸",
                                      "不放啤酒花時：不煮沸", "홉을 넣지 않을 때: 끓이지 않음", "Sin lúpulo: no se hierve",
                                      "Без хмеля: не кипятится", "Sem lúpulo: não é fervido"),
    # its hopped page: the boil with the hops comes after the mash
    "jei.nookcask.mashing.boiled": ("Mashed, then boiled with the hops", "糖化のあと、ホップと煮沸", "糖化后加啤酒花煮沸",
                                     "糖化後加啤酒花煮沸", "당화 후 홉과 함께 끓임", "Macerado y luego hervido con el lúpulo",
                                     "Затирание, затем кипячение с хмелем", "Mosturado e depois fervido com o lúpulo"),
}
