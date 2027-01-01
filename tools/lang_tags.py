"""The names of our item tags, merged into the eight lang files by tools/gen_data.py (which itself names the liquids' - their buckets',
their own and the kinds of drink). They are read in three places: over an ingredient in a recipe viewer that may be any of several (without
one it shows the tag's id), at the head of its pages about a tag, and in the list of Nookworks' Precision Sorter, where a common tag needs one
and one of our own is offered only if it has one. So a tag a player would sort by has a name, and one that only tells a machine or a
block what to do (steaming, stemware) has none.

Each in gen_data's order: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br; the things are called as they are elsewhere
(lang_crops.py, lang_kitchen.py), a crop, a seed or a bucket in the forms the whole series has (../../nook_pack/series/TAGS.md, held by its
tools/series_tags.py).
"""

NAMES = {
    # our own
    "tag.item.nookcask.grapes": ("Grapes", "ブドウ", "葡萄", "葡萄", "포도", "Uvas", "Виноград", "Uvas"),
    "tag.item.nookcask.red_grapes": ("Red Grapes", "赤ブドウ", "红葡萄", "紅葡萄", "적포도", "Uvas tintas", "Красный виноград", "Uvas Tintas"),
    "tag.item.nookcask.white_grapes": ("White Grapes", "白ブドウ", "白葡萄", "白葡萄", "청포도", "Uvas blancas", "Белый виноград", "Uvas Brancas"),
    "tag.item.nookcask.grape_cuttings": ("Grape Cuttings", "ブドウの挿し木", "葡萄插条", "葡萄插枝", "포도 삽수", "Esquejes de vid", "Черенки винограда",
                                         "Estacas de Videira"),
    "tag.item.nookcask.cork_oak_logs": ("Cork Oak Logs", "コルクガシの原木", "栓皮栎原木", "栓皮櫟原木", "코르크참나무 원목", "Troncos de alcornoque",
                                        "Брёвна пробкового дуба", "Troncos de Sobreiro"),
    "tag.item.nookcask.cork_bark": ("Cork Bark", "コルク樹皮", "软木树皮", "軟木樹皮", "코르크 껍질", "Corteza de corcho", "Пробковая кора", "Casca de Cortiça"),
    "tag.item.nookcask.coffee_cherries": ("Coffee Cherries", "コーヒーチェリー", "咖啡樱桃", "咖啡櫻桃", "커피 체리", "Cerezas de café", "Кофейные ягоды",
                                          "Cerejas de Café"),
    "tag.item.nookcask.tea_leaves": ("Tea Leaves", "茶葉", "茶叶", "茶葉", "찻잎", "Hojas de té", "Чайный лист", "Folhas de Chá"),
    "tag.item.nookcask.peat": ("Peat", "泥炭", "泥炭", "泥炭", "토탄", "Turba", "Торф", "Turfa"),
    "tag.item.nookcask.filter_charcoal": ("Filter Charcoal", "ろ過用の木炭", "过滤用木炭", "過濾用木炭", "여과용 숯", "Carbón vegetal para filtrar",
                                          "Древесный уголь для фильтра", "Carvão Vegetal para Filtrar"),
    # the bar's pieces in all their woods, called as one of them is without its wood
    "tag.item.nookcask.bar_counters": ("Bar Counters", "バーカウンター", "吧台", "吧檯", "바 카운터", "Barras de bar", "Барные стойки", "Balcões de Bar"),
    "tag.item.nookcask.back_bar_shelves": ("Back Bar Shelves", "バックバー", "酒吧背柜", "酒吧背櫃", "백바 선반", "Contrabarras", "Барные полки",
                                           "Prateleiras de Bar"),
    "tag.item.nookcask.bar_stools": ("Bar Stools", "バースツール", "吧台凳", "吧檯凳", "바 스툴", "Taburetes de bar", "Барные стулья", "Banquetas de Bar"),
    "tag.item.nookcask.stemware_racks": ("Stemware Racks", "グラスハンガー", "吊杯架", "吊杯架", "와인잔 걸이", "Colgadores de copas", "Подвесы для бокалов",
                                         "Suportes de Taças"),
    "tag.item.nookcask.wine_racks": ("Wine Racks", "ワインラック", "酒架", "酒架", "와인 랙", "Botelleros", "Винные стеллажи", "Porta-Vinhos"),
    # the Bottler's bottles; "drinks" would read as the common tag of everything drunk from a glass bottle ("Drink Containing Bottles")
    "tag.item.nookcask.bottled_drinks": ("Bottled Alcohol", "瓶詰めの酒", "瓶装酒", "瓶裝酒", "병술", "Bebidas embotelladas", "Алкоголь в бутылках",
                                         "Bebidas Engarrafadas"),
    "tag.item.nookcask.empty_bottles": ("Empty Bottles", "空き瓶", "空瓶", "空瓶", "빈 병", "Botellas vacías", "Пустые бутылки", "Garrafas Vazias"),
    # ours in the shared namespace, which neither NeoForge nor Nookworks names
    "tag.item.c.crops.barley": ("Barley Crops", "作物：大麦", "作物：大麦", "作物：大麥", "보리 작물", "Cultivos de cebada", "Урожай ячменя", "Cultivos de Cevada"),
    "tag.item.c.crops.grape": ("Grape Crops", "作物：ブドウ", "作物：葡萄", "作物：葡萄", "포도 작물", "Cultivos de uva", "Урожай винограда", "Cultivos de Uva"),
    "tag.item.c.crops.hops": ("Hop Crops", "作物：ホップ", "作物：啤酒花", "作物：啤酒花", "홉 작물", "Cultivos de lúpulo", "Урожай хмеля", "Cultivos de Lúpulo"),
    "tag.item.c.crops.tea_leaves": ("Tea Leaf Crops", "作物：茶葉", "作物：茶叶", "作物：茶葉", "찻잎 작물", "Cultivos de té", "Урожай чайного листа",
                                    "Cultivos de Chá"),
    "tag.item.c.crops.coffee_cherries": ("Coffee Cherry Crops", "作物：コーヒーチェリー", "作物：咖啡樱桃", "作物：咖啡櫻桃", "커피 체리 작물",
                                         "Cultivos de café", "Урожай кофейных ягод", "Cultivos de Café"),
    "tag.item.c.seeds.barley": ("Barley Seeds", "大麦の種", "大麦种子", "大麥種子", "보리 씨앗", "Semillas de cebada", "Семена ячменя", "Sementes de Cevada"),
    "tag.item.c.seeds.tea_leaves": ("Tea Seeds", "茶の種", "茶籽", "茶籽", "차나무 씨앗", "Semillas de té", "Семена чая", "Sementes de Chá"),
    "tag.item.c.malts": ("Malts", "麦芽", "麦芽", "麥芽", "맥아", "Maltas", "Солод", "Maltes"),
    "tag.item.c.foods.cheese": ("Cheeses", "チーズ", "奶酪", "乳酪", "치즈", "Quesos", "Сыры", "Queijos"),
}
