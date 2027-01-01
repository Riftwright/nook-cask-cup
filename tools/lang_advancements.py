"""The advancements' tab: its texts in LANGS' order (en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br), merged by
gen_data.py, and what each asks (ADVANCEMENTS), written by it. Five of them, one after another: what a newcomer does first,
who found nothing in the game to begin with (the user, 2026-12-22), up to a glass clinked with somebody (2026-12-25: 「乾杯！」
is for that, and no longer for the first drink). The tab is there from the first crafting table on.
"""

SEEDLINGS = ("merlot_cutting", "cabernet_sauvignon_cutting", "chardonnay_cutting", "barley_seeds", "hop_rhizome", "tea_seeds",
             "coffee_seedling", "cork_oak_sapling")
CROPS = ("merlot_grapes", "cabernet_sauvignon_grapes", "chardonnay_grapes", "barley", "hops", "tea_leaves", "coffee_cherries")

# name: (its parent, its icon, what in the inventory gives it - one of them - or None where the game itself does)
ADVANCEMENTS = {
    "root": (None, "red_wine_bottle", ("minecraft:crafting_table", "nookworks:sifter") + tuple(f"nookcask:{s}" for s in SEEDLINGS)),
    "seedling": ("root", "merlot_cutting", tuple(f"nookcask:{s}" for s in SEEDLINGS)),
    "harvest": ("seedling", "cabernet_sauvignon_grapes", tuple(f"nookcask:{c}" for c in CROPS)),
    "first_drink": ("harvest", "bottled_red_wine", None),  # drink/Drinks
    "cheers": ("first_drink", "beer_mug", None),  # drink/Cheers
}

NAMES = {
    "advancements.nookcask.root.title": ("Nook Cask & Cup",) * 8,
    "advancements.nookcask.root.description": (
        "Grow it, brew it, pour it",
        "育てて、造って、注ぐ",
        "种下、酿造、斟上",
        "種下、釀造、斟上",
        "기르고, 빚고, 따르기",
        "Cultívalo, elabóralo, sírvelo.",
        "Вырастить, приготовить, налить",
        "Cultive, prepare, sirva"),
    "advancements.nookcask.seedling.title": (
        "It Starts in the Sifter",
        "はじまりはふるい機から",
        "从筛土开始",
        "從篩土開始",
        "시작은 체질부터",
        "Todo empieza en el tamiz",
        "Всё начинается с сита",
        "Tudo começa na peneira"),
    "advancements.nookcask.seedling.description": (
        "Sift dirt or coarse dirt in a Sifter to find something to plant",
        "ふるい機で土や粗い土をふるって、植える苗や種を見つける",
        "用筛分机筛泥土或砂土，找到可以种的东西",
        "用篩分機篩泥土或粗泥，找到可以種的東西",
        "체질기로 흙이나 거친 흙을 걸러 심을 것을 찾으세요",
        "Tamiza tierra o tierra estéril en un Tamiz y encuentra algo que plantar.",
        "Просейте землю или каменистую землю через сито и найдите, что посадить",
        "Peneire terra ou terra infértil numa Peneira e encontre algo para plantar"),
    "advancements.nookcask.harvest.title": (
        "First Harvest",
        "実りの季節",
        "第一次收获",
        "第一次收穫",
        "첫 수확",
        "Primera cosecha",
        "Первый урожай",
        "Primeira colheita"),
    "advancements.nookcask.harvest.description": (
        "Pick grapes, barley, hops, tea leaves or coffee cherries",
        "ブドウ・大麦・ホップ・茶葉・コーヒーチェリーのどれかを収穫する",
        "收获葡萄、大麦、啤酒花、茶叶或咖啡樱桃中的任意一种",
        "收穫葡萄、大麥、啤酒花、茶葉或咖啡櫻桃中的任意一種",
        "포도, 보리, 홉, 찻잎, 커피 체리 중 하나를 거두세요",
        "Recoge uvas, cebada, lúpulo, hojas de té o cerezas de café.",
        "Соберите виноград, ячмень, хмель, чайный лист или кофейные ягоды",
        "Colha uvas, cevada, lúpulo, folhas de chá ou cerejas de café"),
    "advancements.nookcask.first_drink.title": (
        "The First Glass", "最初の一杯", "第一杯", "第一杯", "첫 잔", "La primera copa", "Первый бокал", "O primeiro copo"),
    "advancements.nookcask.first_drink.description": (
        "Drink wine, beer, a spirit, black tea, coffee or hot cocoa",
        "ワイン・ビール・蒸留酒・紅茶・コーヒー・ココアのどれかを飲む",
        "喝下葡萄酒、啤酒、烈酒、红茶、咖啡或热可可中的任意一种",
        "喝下葡萄酒、啤酒、烈酒、紅茶、咖啡或熱可可中的任意一種",
        "와인, 맥주, 증류주, 홍차, 커피, 핫초코 중 하나를 마시세요",
        "Bebe vino, cerveza, un licor, té negro, café o chocolate caliente.",
        "Выпейте вино, пиво, крепкий напиток, чёрный чай, кофе или горячее какао",
        "Beba vinho, cerveja, um destilado, chá preto, café ou chocolate quente"),
    "advancements.nookcask.cheers.title": (
        "Cheers!", "乾杯！", "干杯！", "乾杯！", "건배!", "¡Salud!", "Ваше здоровье!", "Saúde!"),
    "advancements.nookcask.cheers.description": (
        "Clink glasses with another player, or with a villager you have treated to a drink",
        "ほかのプレイヤーか、一杯おごった村人とグラスを合わせる",
        "与其他玩家碰杯，或请村民喝一杯再与其碰杯",
        "與其他玩家碰杯，或請村民喝一杯再與其碰杯",
        "다른 플레이어나, 한 잔 대접한 주민과 건배하세요",
        "Brinda con otro jugador o con un aldeano al que hayas invitado a una copa.",
        "Чокнитесь с другим игроком или с крестьянином, которого вы угостили",
        "Brinde com outro jogador ou com um aldeão a quem você ofereceu uma bebida"),
}


def files():
    """name: the advancement's JSON."""
    for name, (parent, icon, items) in ADVANCEMENTS.items():
        shown = {"icon": {"id": f"nookcask:{icon}"}, "title": {"translate": f"advancements.nookcask.{name}.title"},
                 "description": {"translate": f"advancements.nookcask.{name}.description"}}
        if parent is None:
            shown |= {"background": "minecraft:gui/advancements/backgrounds/husbandry", "show_toast": False, "announce_to_chat": False}
        done = ({"trigger": "minecraft:impossible"} if items is None
                else {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": list(items)}]}})
        yield name, {**({"parent": f"nookcask:{parent}"} if parent else {}), "criteria": {"done": done}, "display": shown,
                     "requirements": [["done"]], "sends_telemetry_event": False}
