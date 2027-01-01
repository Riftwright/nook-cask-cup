"""The plants' names (dev.nookcask.registry.DrinkCrops), merged into the eight lang files by tools/gen_data.py.

Each key's texts are in gen_data's order: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. The wood follows each
language's own names for vanilla's oak (its log, wood, stripped log, leaves, sapling, potted sapling); the crop block
as each names vanilla's wheat crop. Japanese as a Japanese player says it: コルクガシ is the tree's own name, a vine
"〜のブドウの木", a cutting "挿し木".
"""

VARIETY = {
    # en, ja, zh_cn, zh_tw, ko, es (lower case in a phrase), ru, pt
    "cabernet_sauvignon": ("Cabernet Sauvignon", "カベルネ・ソーヴィニヨン", "赤霞珠", "卡本內蘇維濃", "카베르네 소비뇽", "cabernet sauvignon",
                           "каберне-совиньон", "Cabernet Sauvignon"),
    "merlot": ("Merlot", "メルロー", "梅洛", "梅洛", "메를로", "merlot", "мерло", "Merlot"),
    "chardonnay": ("Chardonnay", "シャルドネ", "霞多丽", "夏多內", "샤르도네", "chardonnay", "шардоне", "Chardonnay"),
}

NAMES = {
    "block.nookcask.barley": ("Barley Crops", "大麦", "大麦植株", "大麥植株", "보리 작물", "Cultivo de cebada", "Ростки ячменя", "Plantação de Cevada"),
    "item.nookcask.barley_seeds": ("Barley Seeds", "大麦の種", "大麦种子", "大麥種子", "보리 씨앗", "Semillas de cebada", "Семена ячменя",
                                    "Sementes de Cevada"),
    "item.nookcask.barley": ("Barley", "大麦", "大麦", "大麥", "보리", "Cebada", "Ячмень", "Cevada"),
    "block.nookcask.hop_bine": ("Hop Bine", "ホップのつる", "啤酒花藤", "啤酒花藤", "홉 덩굴", "Planta de lúpulo", "Хмель", "Pé de Lúpulo"),
    "item.nookcask.hop_rhizome": ("Hop Rhizome", "ホップの根茎", "啤酒花根茎", "啤酒花根莖", "홉 뿌리줄기", "Rizoma de lúpulo",
                                   "Корневище хмеля", "Rizoma de Lúpulo"),
    "item.nookcask.hops": ("Hops", "ホップ", "啤酒花", "啤酒花", "홉", "Lúpulo", "Шишки хмеля", "Lúpulo"),
    # the trellis: what a Japanese vineyard calls it is 垣根; ブドウ棚 is what a player would look for
    "block.nookcask.trellis_post": ("Trellis Post", "ブドウ棚の支柱", "葡萄架立柱", "葡萄架立柱", "포도 지지대 기둥", "Poste de espaldera",
                                     "Шпалерный столб", "Poste de Espaldeira"),
    # strung over a hop yard too (2026-12-21), so no longer named for the vines alone
    "item.nookcask.trellis_wire": ("Trellis Wire", "棚のワイヤー", "棚架铁丝", "棚架鐵絲", "지지대 철사", "Alambre de espaldera",
                                    "Шпалерная проволока", "Arame de Espaldeira"),
    "subtitles.nookcask.block.trellis_wire.tie": ("Trellis Wire strung", "ワイヤーが張られる", "棚架铁丝：拉紧", "拉緊棚架鐵絲", "지지대 철사를 맴",
                                                   "Alambre de espaldera tendido", "Шпалерная проволока натянута", "Arame de Espaldeira esticado"),
    "subtitles.nookcask.block.crop.pick": ("Crop picked", "作物が摘まれる", "作物：摘下", "摘下作物", "작물을 땀", "Cosecha recogida",
                                            "Урожай собран", "Colheita feita"),
    "block.nookcask.hop_pole": ("Hop Pole", "ホップの支柱", "啤酒花支柱", "啤酒花支柱", "홉 지지대", "Poste de lúpulo", "Шест для хмеля",
                                "Poste de Lúpulo"),
    "message.nookcask.hops.needs_pole": ("Plant it at a Hop Pole standing in farmland", "耕地に立てたホップの支柱に植えてください",
                                          "请种在立于耕地上的啤酒花支柱下", "請種在立於耕地上的啤酒花支柱下", "경작지에 세운 홉 지지대에 심으세요",
                                          "Úsalo en un Poste de lúpulo clavado en tierra de cultivo",
                                          "Посадите у шеста для хмеля, стоящего на пашне", "Use num Poste de Lúpulo fincado em terra arada"),
    "message.nookcask.hops.no_pole": ("No Hop Pole next to it", "隣にホップの支柱がありません", "旁边没有啤酒花支柱", "旁邊沒有啤酒花支柱",
                                       "옆에 홉 지지대가 없습니다", "No hay ningún Poste de lúpulo al lado", "Рядом нет шеста для хмеля",
                                       "Não há Poste de Lúpulo ao lado"),
    "message.nookcask.hops.more_wire": ("It takes %s wire to string this row", "この列に張るには、ワイヤーが%s本要ります", "这一排需要%s根铁丝",
                                         "這一排需要%s根鐵絲", "이 줄에 치려면 철사가 %s개 필요합니다", "Hacen falta %s alambres para esta fila",
                                         "Для этого ряда нужно проволоки: %s", "São precisos %s arames para esta fileira"),
    "message.nookcask.trellis.use_on_post": ("Use it on a Trellis Post or a Hop Pole", "ブドウ棚の支柱か、ホップの支柱に使ってください",
                                              "请对葡萄架立柱或啤酒花支柱使用", "請對葡萄架立柱或啤酒花支柱使用", "포도 지지대 기둥이나 홉 지지대에 사용하세요",
                                              "Úsalo en un Poste de espaldera o en un Poste de lúpulo",
                                              "Используйте на шпалерном столбе или шесте для хмеля", "Use num Poste de Espaldeira ou num Poste de Lúpulo"),
    "message.nookcask.trellis.strung": ("Already strung", "もう張ってあります", "已经拉好了", "已經拉好了", "이미 연결되어 있습니다", "Ya está tendido",
                                         "Уже натянута", "Já está esticado"),
    "message.nookcask.trellis.no_post": ("No clear run to another post within %s blocks", "まっすぐ%sマス以内に、ワイヤーを張れる支柱がありません",
                                          "直线%s格内没有另一根立柱，或中间有阻挡", "直線%s格內沒有另一根立柱，或中間有阻擋", "직선으로 %s블록 안에 막힘없이 이어지는 다른 기둥이 없습니다",
                                          "No hay otro poste en línea y sin obstáculos a %s bloques o menos", "Нет свободной прямой до другого столба в пределах %s блоков",
                                          "Não há outro poste em linha reta e livre a até %s blocos"),
    "message.nookcask.trellis.more_wire": ("It takes %s wire to reach the next post", "次の支柱まで、ワイヤーが%s本要ります", "拉到下一根立柱需要%s根铁丝",
                                            "拉到下一根立柱需要%s根鐵絲", "다음 기둥까지 철사가 %s개 필요합니다", "Hacen falta %s alambres hasta el siguiente poste",
                                            "До следующего столба нужно проволоки: %s", "São precisos %s arames até o próximo poste"),
    "message.nookcask.trellis.vine_needs_one": ("Plant it under a trellis's wire", "ブドウ棚のワイヤーの下に植えてください", "请种在葡萄架的铁丝下",
                                                 "請種在葡萄架的鐵絲下", "포도 지지대 철사 아래에 심으세요", "Plántalo bajo el alambre de una espaldera",
                                                 "Посадите под шпалерной проволокой", "Plante sob o arame de uma espaldeira"),
    "message.nookcask.trellis.vine_needs_soil": ("It grows in dirt, grass or farmland", "土・草ブロック・耕地で育ちます", "它生长在泥土、草方块或耕地上",
                                                  "它生長在泥土、草地或耕地上", "흙, 잔디 블록 또는 경작지에서 자랍니다", "Crece en tierra, césped o tierra de cultivo",
                                                  "Растёт на земле, дёрне или пашне", "Cresce em terra, bloco de grama ou terra arada"),
    "block.nookcask.tea_bush": ("Tea Bush", "茶の木", "茶树", "茶樹", "차나무", "Arbusto de té", "Чайный куст", "Arbusto de Chá"),
    "item.nookcask.tea_seeds": ("Tea Seeds", "茶の種", "茶籽", "茶籽", "차나무 씨앗", "Semillas de té", "Семена чая", "Sementes de Chá"),
    "item.nookcask.tea_leaves": ("Tea Leaves", "茶葉", "茶叶", "茶葉", "찻잎", "Hojas de té", "Чайный лист", "Folhas de Chá"),
    "block.nookcask.coffee_shrub": ("Coffee Shrub", "コーヒーノキ", "咖啡树", "咖啡樹", "커피나무", "Cafeto", "Кофейное дерево", "Pé de Café"),
    "item.nookcask.coffee_seedling": ("Coffee Seedling", "コーヒーの苗", "咖啡幼苗", "咖啡幼苗", "커피 묘목", "Plántula de café", "Росток кофе",
                                       "Muda de Café"),
    "item.nookcask.coffee_cherries": ("Coffee Cherries", "コーヒーチェリー", "咖啡樱桃", "咖啡櫻桃", "커피 체리", "Cerezas de café",
                                       "Кофейные ягоды", "Cerejas de Café"),
    "block.nookcask.cork_oak_log": ("Cork Oak Log", "コルクガシの原木", "栓皮栎原木", "栓皮櫟原木", "코르크참나무 원목", "Tronco de alcornoque",
                                     "Бревно пробкового дуба", "Tronco de Sobreiro"),
    "block.nookcask.cork_oak_wood": ("Cork Oak Wood", "コルクガシの木", "栓皮栎木", "栓皮櫟木塊", "코르크참나무", "Leño de alcornoque",
                                      "Древесина пробкового дуба", "Madeira de Sobreiro"),
    "block.nookcask.stripped_cork_oak_log": ("Stripped Cork Oak Log", "樹皮を剥いだコルクガシの原木", "去皮栓皮栎原木", "剝皮栓皮櫟原木",
                                              "껍질 벗긴 코르크참나무 원목", "Tronco de alcornoque sin corteza", "Обтёсанное бревно пробкового дуба",
                                              "Tronco de Sobreiro Descascado"),
    "block.nookcask.stripped_cork_oak_wood": ("Stripped Cork Oak Wood", "樹皮を剥いだコルクガシの木", "去皮栓皮栎木", "剝皮栓皮櫟木塊",
                                               "껍질 벗긴 코르크참나무", "Leño de alcornoque sin corteza", "Обтёсанная древесина пробкового дуба",
                                               "Madeira de Sobreiro Descascada"),
    "block.nookcask.cork_oak_leaves": ("Cork Oak Leaves", "コルクガシの葉", "栓皮栎树叶", "栓皮櫟樹葉", "코르크참나무 잎", "Hojas de alcornoque",
                                        "Листья пробкового дуба", "Folhas de Sobreiro"),
    "block.nookcask.cork_oak_sapling": ("Cork Oak Sapling", "コルクガシの苗木", "栓皮栎树苗", "栓皮櫟樹苗", "코르크참나무 묘목",
                                         "Brote de alcornoque", "Саженец пробкового дуба", "Muda de Sobreiro"),
    "block.nookcask.potted_cork_oak_sapling": ("Potted Cork Oak Sapling", "コルクガシの苗木入り植木鉢", "栓皮栎树苗盆栽", "栓皮櫟樹苗盆栽",
                                                "화분에 심은 코르크참나무 묘목", "Maceta con brote de alcornoque", "Саженец пробкового дуба в горшке",
                                                "Muda de Sobreiro Envasada"),
    "item.nookcask.cork_bark": ("Cork Bark", "コルク樹皮", "软木树皮", "軟木樹皮", "코르크 껍질", "Corteza de corcho", "Пробковая кора",
                                 "Casca de Cortiça"),
    "item.nookcask.peat": ("Peat", "泥炭", "泥炭", "泥炭", "토탄", "Turba", "Торф", "Turfa"),
}

for _id, (en, ja, zc, zt, ko, es, ru, pt) in VARIETY.items():
    NAMES[f"block.nookcask.{_id}_vine"] = (f"{en} Vine", f"{ja}のブドウの木", f"{zc}葡萄藤", f"{zt}葡萄藤", f"{ko} 포도나무",
                                            f"Vid de {es}", f"Лоза {ru}", f"Videira de {pt}")
    NAMES[f"item.nookcask.{_id}_cutting"] = (f"{en} Cutting", f"{ja}の挿し木", f"{zc}插条", f"{zt}插枝", f"{ko} 삽수",
                                              f"Esqueje de {es}", f"Черенок {ru}", f"Estaca de {pt}")
    NAMES[f"item.nookcask.{_id}_grapes"] = (f"{en} Grapes", f"{ja}のブドウ", f"{zc}葡萄", f"{zt}葡萄", f"{ko} 포도",
                                             f"Uvas {es}", f"Виноград {ru}", f"Uvas {pt}")
