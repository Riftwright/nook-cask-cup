"""The bar's names in eight languages (en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br), merged into the lang
files by tools/gen_data.py. A piece's name in each wood is put together as Nookworks names its own furniture in that
wood (its Stools, Desks and Wall Shelves): "Oak Stool", 「オークのスツール」, 「橡木凳子」, "Taburete de roble",
"Дубовый табурет" / "Табурет из тёмного дуба", "Banquinho de Carvalho". Japanese as a Japanese player says it: バーカウンター,
バースツール, バックバー (the shelves behind a bar), ワインラック, and the stemware rack as bars call it, グラスハンガー.
"""

WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "poplar", "crimson", "warped",
         "bamboo", "dawnwood"]

# each wood as Nookworks names its furniture in it: en, ja (with its の), zh_cn, zh_tw, ko; es and pt: what comes after the
# piece, or the masculine and feminine of an adjective; ru: masculine, feminine adjectives before it, or "из ..." after it
WOOD = {
    "oak": ("Oak", "オークの", "橡木", "橡木", "참나무", "de roble", "de Carvalho", ("Дубовый", "Дубовая")),
    "spruce": ("Spruce", "トウヒの", "云杉木", "杉木", "가문비나무", "de abeto", "de Abeto", ("Еловый", "Еловая")),
    "birch": ("Birch", "シラカバの", "白桦木", "樺木", "자작나무", "de abedul", "de Bétula", ("Берёзовый", "Берёзовая")),
    "jungle": ("Jungle", "ジャングルの", "丛林木", "叢林木", "정글나무", "de jungla", "da Selva", "из джунглевого дерева"),
    "acacia": ("Acacia", "アカシアの", "金合欢木", "相思木", "아카시아나무", "de acacia", "de Acácia", ("Акациевый", "Акациевая")),
    "dark_oak": ("Dark Oak", "ダークオークの", "深色橡木", "黑橡木", "짙은 참나무", "de roble oscuro", "de Carvalho Escuro", "из тёмного дуба"),
    "mangrove": ("Mangrove", "マングローブの", "红树木", "紅樹林木", "맹그로브나무", "de mangle", "de Mangue", ("Мангровый", "Мангровая")),
    "cherry": ("Cherry", "サクラの", "樱花木", "櫻花木", "벚나무", "de cerezo", "de Cerejeira", ("Вишнёвый", "Вишнёвая")),
    "pale_oak": ("Pale Oak", "ペールオークの", "苍白橡木", "蒼白橡木", "창백한 참나무", "de roble pálido", "de Carvalho Pálido", "из бледного дуба"),
    "poplar": ("Poplar", "ポプラの", "杨木", "楊木", "포플러나무", "de álamo", "de Álamo", "из тополя"),
    "crimson": ("Crimson", "真紅の", "绯红木", "緋紅蕈木", "진홍빛", "carmesí", "Carmesim", ("Багровый", "Багровая")),
    "warped": ("Warped", "歪んだ", "诡异木", "扭曲蕈木", "뒤틀린", ("distorsionado", "distorsionada"), ("Distorcido", "Distorcida"),
               ("Искажённый", "Искажённая")),
    "bamboo": ("Bamboo", "竹の", "竹", "竹", "대나무", "de bambú", "de Bambu", ("Бамбуковый", "Бамбуковая")),
    "dawnwood": ("Dawnwood", "アケボノの", "水杉木", "水杉木", "새벽나무", "de metasecuoya", "de Metassequoia", "из метасеквойи"),
}

# each piece: en, ja, zh_cn, zh_tw, ko; es, ru (its noun, lower case after an adjective) and pt, each with its gender
PIECES = {
    "bar_counter": ("Bar Counter", "バーカウンター", "吧台", "吧檯", "바 카운터", ("Barra de bar", "f"), ("барная стойка", "f"), ("Balcão de Bar", "m")),
    "bar_stool": ("Bar Stool", "バースツール", "吧台凳", "吧檯凳", "바 스툴", ("Taburete de bar", "m"), ("барный стул", "m"),
                  ("Banqueta de Bar", "f")),
    "stemware_rack": ("Stemware Rack", "グラスハンガー", "吊杯架", "吊杯架", "와인잔 걸이", ("Colgador de copas", "m"),
                      ("подвес для бокалов", "m"), ("Suporte de Taças", "m")),
    "back_bar_shelf": ("Back Bar Shelf", "バックバー", "酒吧背柜", "酒吧背櫃", "백바 선반", ("Contrabarra", "f"), ("барная полка", "f"),
                       ("Prateleira de Bar", "f")),
    "wine_rack": ("Wine Rack", "ワインラック", "酒架", "酒架", "와인 랙", ("Botellero", "m"), ("винный стеллаж", "m"),
                  ("Porta-Vinhos", "m")),
}


def of(wood, gender):
    """What a language says of the wood beside a noun of {@code gender}."""
    return wood if isinstance(wood, str) else wood[0] if gender == "m" else wood[1]


def name(piece, wood):
    en, ja, zc, zt, ko, (es, es_gender), (ru, ru_gender), (pt, pt_gender) = PIECES[piece]
    w_en, w_ja, w_zc, w_zt, w_ko, w_es, w_pt, w_ru = WOOD[wood]
    # "Барная стойка из тёмного дуба", the noun's first letter raised; "Дубовая барная стойка"
    ru = f"{ru[0].upper()}{ru[1:]} {w_ru}" if isinstance(w_ru, str) else f"{of(w_ru, ru_gender)} {ru}"
    return (f"{w_en} {en}", f"{w_ja}{ja}", f"{w_zc}{zc}", f"{w_zt}{zt}", f"{w_ko} {ko}", f"{es} {of(w_es, es_gender)}", ru,
            f"{pt} {of(w_pt, pt_gender)}")


NAMES = {}
for _piece in PIECES:
    for _wood in WOODS:
        NAMES[f"block.nookcask.{_wood}_{_piece}"] = name(_piece, _wood)

# the Keg and the Beer Tap (a keg reads out in Nookworks' own words for a tank: nookworks.copper_tank.holds / .empty)
NAMES.update({
    "block.nookcask.keg": ("Keg", "酒樽", "酒桶", "酒桶", "술통", "Tonel", "Бочонок", "Barrilete"),
    "block.nookcask.beer_tap": ("Beer Tap", "ビールサーバー", "啤酒龙头", "啤酒龍頭", "맥주 탭", "Grifo de cerveza", "Пивной кран",
                                 "Chopeira"),
    "subtitles.nookcask.block.beer_tap.pour": ("Beer pours", "ビールが注がれる", "啤酒：倒出", "啤酒倒出", "맥주를 따르는 소리",
                                                 "Cerveza servida", "Наливается пиво", "Cerveja servida"),
    "subtitles.nookcask.block.wine_rack.slide": ("Bottle slides in rack", "ラックで瓶が滑る", "酒瓶：在酒架上滑动", "酒瓶在酒架上滑動",
                                                   "병이 랙에서 미끄러짐", "Botella se desliza en el botellero", "Бутылка скользит в стеллаже",
                                                   "Garrafa desliza no Porta-Vinhos"),
    "message.nookcask.keg.will_not_take": ("The keg won't take that", "それは酒樽に入れられません", "这个不能装进酒桶",
                                            "這個不能裝進酒桶", "그것은 술통에 넣을 수 없습니다", "Eso no se puede echar en el tonel",
                                            "Это нельзя залить в бочонок", "Isso não pode ir no barrilete"),
    "message.nookcask.keg.too_little": ("Not enough left in the keg", "酒樽の中身が足りません", "酒桶里剩的不够", "酒桶裡剩的不夠",
                                         "술통에 남은 양이 부족합니다", "No queda bastante en el tonel", "В бочонке осталось слишком мало",
                                         "Não sobrou o bastante no barrilete"),
    "message.nookcask.beer_tap.no_glass": ("Set an empty glass under the spout", "注ぎ口の下に空のグラスを置いてください",
                                            "请在龙头下放一个空杯", "請在龍頭下放一個空杯", "꼭지 아래에 빈 잔을 놓으세요",
                                            "Pon un vaso vacío bajo el caño", "Поставьте пустой бокал под кран",
                                            "Coloque um copo vazio sob o bico"),
    "message.nookcask.beer_tap.all_full": ("The glass under the spout is full", "注ぎ口の下のグラスは満杯です",
                                            "龙头下的杯子已满", "龍頭下的杯子已滿", "꼭지 아래 잔이 가득 찼습니다",
                                            "El vaso bajo el caño ya está lleno", "Бокал под краном уже полон",
                                            "O copo sob o bico já está cheio"),
    "message.nookcask.beer_tap.no_keg": ("No keg within three blocks straight below", "真下3マス以内に酒樽がありません", "正下方三格内没有酒桶", "正下方三格內沒有酒桶",
                                          "바로 아래 세 블록 안에 술통이 없습니다", "No hay ningún tonel en los tres bloques de debajo",
                                          "Прямо под краном, в трёх блоках, нет бочонка", "Não há barrilete nos três blocos logo abaixo"),
    # the tap used on the Keg itself
    "message.nookcask.beer_tap.on_a_counter": ("It goes on a counter, with the keg up to three blocks under it", "カウンターの上に置きます。酒樽はその下3マス以内です",
                                                "请放在吧台上，酒桶放在其下方三格以内", "請放在吧檯上，酒桶放在其下方三格以內", "카운터 위에 놓고, 술통은 그 아래 세 블록 안에 두세요",
                                                "Va sobre una barra, con el tonel hasta tres bloques por debajo",
                                                "Он ставится на стойку, а бочонок — под ней, не глубже трёх блоков",
                                                "Ela vai sobre um balcão, com o barrilete até três blocos abaixo"),
    "message.nookcask.beer_tap.dry": ("Nothing left to pour", "注ぐものが残っていません", "已经没有可倒的了", "已經沒有可倒的了",
                                       "따를 것이 남아 있지 않습니다", "No queda nada que servir", "Наливать больше нечего",
                                       "Não sobrou nada para servir"),
    "message.nookcask.beer_tap.cannot_serve": ("%s can't be served in a glass", "%sはグラスに注げません", "%s不能倒进杯子",
                                                "%s不能倒進杯子", "%s은(는) 잔에 따를 수 없습니다", "%s no se puede servir en vaso",
                                                "Нельзя налить в бокал: %s", "Não dá para servir %s num copo"),
})

# the Teapot (it reads out in Nookworks' words for a tank too)
NAMES.update({
    "block.nookcask.teapot": ("Teapot", "ティーポット", "茶壶", "茶壺", "찻주전자", "Tetera", "Заварочный чайник", "Bule"),
    "message.nookcask.teapot.empty": ("Not a cup's worth left in the teapot", "ティーポットには1杯分も残っていません",
                                       "茶壶里不够一杯了", "茶壺裡不夠一杯了", "찻주전자에 한 잔 분량도 남지 않았습니다",
                                       "No queda ni una taza en la tetera", "В чайнике не осталось и чашки",
                                       "Não sobrou nem uma xícara no bule"),
    "message.nookcask.teapot.all_full": ("The cups here are full", "ここのカップはどれも満杯です", "这里的杯子都满了", "這裡的杯子都滿了",
                                          "여기 잔은 모두 차 있습니다", "Las tazas ya están llenas", "Все чашки уже полны",
                                          "As xícaras já estão cheias"),
    # a full glass or a bottle clicked on a table; an empty glass, cup or bottle at a shelf or rack that has no place for it
    "message.nookcask.set_down": ("Sneak and use it to set it down", "スニークして使うと置けます", "潜行使用即可摆放", "潛行使用即可擺放",
                                   "웅크리고 사용하면 놓입니다", "Agáchate y úsalo para dejarlo", "Чтобы поставить, используйте крадучись",
                                   "Agache-se e use para pôr no lugar"),
    # a glass held out to someone who is not ready to clink yet: what it waits for; "offered" is told to them
    "message.nookcask.cheers.closer": ("Step closer to clink glasses with %s", "もう少し近づくと%sと乾杯できます", "再靠近%s一点就能碰杯",
                                        "再靠近%s一點就能碰杯", "%s에게 조금 더 다가가면 건배할 수 있습니다", "Acércate más a %s para brindar",
                                        "Подойдите поближе, чтобы чокнуться: %s", "Chegue mais perto de %s para brindar"),
    "message.nookcask.cheers.away": ("Waiting for %s to look your way", "%sがこちらを向くと乾杯します", "等%s转向你时碰杯", "等%s轉向你時碰杯",
                                      "%s 님이 이쪽을 보면 건배합니다", "Esperando a que %s te mire", "Ждём, когда %s посмотрит на вас",
                                      "Esperando %s olhar para você"),
    "message.nookcask.cheers.busy": ("Waiting for %s to have a hand free", "%sの手が空くと乾杯します", "等%s空出手来就碰杯", "等%s空出手來就碰杯",
                                      "%s 님의 손이 비면 건배합니다", "Esperando a que %s tenga la mano libre", "Ждём, когда %s освободит руку",
                                      "Esperando %s ficar com a mão livre"),
    # a drink for a villager who has a customer
    "message.nookcask.cheers.trading": ("%s is busy with a customer", "%sは取引中です", "%s正在交易", "%s正在交易", "%s 님은 거래 중입니다",
                                         "%s está atendiendo a un cliente", "%s сейчас торгует", "%s está atendendo um cliente"),
    "message.nookcask.cheers.offered": ("%s raises a glass to you", "%sが乾杯を待っています", "%s向你举杯", "%s向你舉杯",
                                         "%s 님이 건배를 청합니다", "%s quiere brindar contigo", "%s хочет с вами чокнуться",
                                         "%s quer brindar com você"),
    "subtitles.nookcask.item.glass.clink": ("Glasses clink", "グラスが触れ合う", "玻璃杯：碰杯", "玻璃杯相碰", "유리잔이 부딪침",
                                             "Copas que chocan", "Бокалы звенят", "Copos tilintam"),
    "subtitles.nookcask.item.cup.clink": ("Cups clink", "カップが触れ合う", "茶杯：碰杯", "茶杯相碰", "찻잔이 부딪침", "Tazas que chocan",
                                           "Чашки звенят", "Xícaras tilintam"),
    "message.nookcask.rack.bottles_only": ("Only bottles go here", "ここに置けるのは瓶だけです", "这里只能放瓶子", "這裡只能放瓶子",
                                            "여기에는 병만 놓을 수 있습니다", "Aquí solo van botellas", "Здесь место только бутылкам",
                                            "Aqui só vão garrafas"),
    "message.nookcask.rack.wine_glasses_only": ("Only wine glasses hang here", "ここに掛けられるのはワイングラスだけです", "这里只能挂葡萄酒杯",
                                                 "這裡只能掛葡萄酒杯", "여기에는 와인잔만 걸 수 있습니다", "Aquí solo se cuelgan copas de vino",
                                                 "Сюда вешают только бокалы", "Aqui só se penduram taças de vinho"),
    # used on a table with nothing to pour into (Nookworks' words for a dish in a bowl)
    "message.nookcask.teapot.set_down": ("The teapot is set down by sneaking and using it", "ティーポットは、スニークして使うと置けます",
                                          "茶壶潜行使用即可摆放", "茶壺潛行使用即可擺放", "찻주전자는 웅크리고 사용하면 놓입니다",
                                          "La tetera se deja agachándote y usándola", "Чайник ставится, если использовать его крадучись",
                                          "O bule se põe no lugar agachando e usando-o"),
    # on Nookworks' Grill astride a campfire, its grate too low for a pot in the block above to stand on; right over the fire it stands on a stand of its own
    "message.nookcask.teapot.not_on_a_grill": ("It can't stand on a Grill; right on the campfire it can",
                                               "焼き網の上には置けません。焚き火の上に直接なら置けます",
                                               "烤网上放不稳，可以直接放在营火上", "烤網上放不穩，可以直接放在營火上",
                                               "석쇠 위에는 놓을 수 없습니다. 모닥불 위에 바로 놓을 수는 있습니다",
                                               "Sobre una parrilla no se sostiene; directamente sobre la hoguera, sí",
                                               "На гриль не поставить, а прямо на костёр — можно",
                                               "Sobre uma grelha não dá; direto sobre a fogueira, sim"),
})
