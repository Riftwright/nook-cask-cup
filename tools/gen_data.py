"""The add-on's JSON: each liquid's block, bucket, bottle and cauldron (blockstates, models, item definitions, loot),
the tags that make them known (common fluid and bucket tags, vanilla's cauldrons), Nookworks' set-down bottle entries
(nookworks:placed_bottle: their colour, and a cut flower in one spoils), and the names in eight languages - the
liquids' and vessels' here, every other part's from its own tools/lang_<part>.py (NAMES: key to eight texts) -, and the advancements' tab (tools/lang_advancements.py).

The names follow Nookworks' own for its liquids (its methanol: "Methanol Bucket", "Bottle of Methanol", "Methanol
Cauldron", and as its other languages put them). Run from the mod root:  python tools/gen_data.py
"""
import json
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
RES = MOD / "src/main/resources"
ASSETS = RES / "assets/nookcask"
DATA = RES / "data"

# id: (drink?, colour) - as dev.nookcask.liquid.Liquid
LIQUIDS = {
    "red_wine": (True, 0x81243D), "white_wine": (True, 0xE7CC7B), "beer": (True, 0xDD8B24), "whisky": (True, 0xB95A18),
    "vodka": (True, 0xDCEBF3), "black_tea": (True, 0x9F3D1D), "coffee": (True, 0x3C2417), "hot_cocoa": (True, 0x86503A),
    "red_must": (False, 0x8F2945), "grape_juice": (False, 0xC7AC59), "wort": (False, 0xBC7535),
    "hopped_wort": (False, 0x9D782E), "wash": (False, 0xB28C60), "low_wines": (False, 0xD1CFB0),
    "new_make": (False, 0xE1E1D7),
}
LANGS = ("en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br")

# the liquid's name: en, ja, zh_cn, zh_tw, ko, es (as a name), ru, pt; then es in a phrase, ru genitive, ru instrumental
NAMES = {
    "red_wine": ("Red Wine", "赤ワイン", "红葡萄酒", "紅葡萄酒", "레드 와인", "Vino tinto", "Красное вино", "Vinho Tinto",
                 "vino tinto", "красного вина", "красным вином"),
    "white_wine": ("White Wine", "白ワイン", "白葡萄酒", "白葡萄酒", "화이트 와인", "Vino blanco", "Белое вино", "Vinho Branco",
                   "vino blanco", "белого вина", "белым вином"),
    "beer": ("Beer", "ビール", "啤酒", "啤酒", "맥주", "Cerveza", "Пиво", "Cerveja", "cerveza", "пива", "пивом"),
    "whisky": ("Whisky", "ウイスキー", "威士忌", "威士忌", "위스키", "Whisky", "Виски", "Uísque", "whisky", "виски", "виски"),
    "vodka": ("Vodka", "ウォッカ", "伏特加", "伏特加", "보드카", "Vodka", "Водка", "Vodca", "vodka", "водки", "водкой"),
    "black_tea": ("Black Tea", "紅茶", "红茶", "紅茶", "홍차", "Té negro", "Чёрный чай", "Chá Preto", "té negro", "чёрного чая",
                  "чёрным чаем"),
    "coffee": ("Coffee", "コーヒー", "咖啡", "咖啡", "커피", "Café", "Кофе", "Café", "café", "кофе", "кофе"),
    "hot_cocoa": ("Hot Cocoa", "ココア", "热可可", "熱可可", "핫초코", "Chocolate caliente", "Горячее какао", "Chocolate Quente",
                  "chocolate caliente", "горячего какао", "горячим какао"),
    "red_must": ("Red Must", "赤ブドウのもろみ", "红葡萄醪", "紅葡萄醪", "적포도 머스트", "Mosto tinto", "Красное сусло", "Mosto Tinto",
                 "mosto tinto", "красного сусла", "красным суслом"),
    "grape_juice": ("Grape Juice", "ブドウ果汁", "葡萄汁", "葡萄汁", "포도즙", "Zumo de uva", "Виноградный сок", "Suco de Uva",
                    "zumo de uva", "виноградного сока", "виноградным соком"),
    "wort": ("Wort", "麦汁", "麦汁", "麥汁", "맥즙", "Mosto de cerveza", "Сусло", "Mosto de Malte", "mosto de cerveza", "сусла", "суслом"),
    "hopped_wort": ("Hopped Wort", "ホップ麦汁", "加酒花麦汁", "加啤酒花麥汁", "홉 맥즙", "Mosto lupulado", "Охмелённое сусло",
                    "Mosto Lupulado", "mosto lupulado", "охмелённого сусла", "охмелённым суслом"),
    "wash": ("Wash", "麦のもろみ", "发酵醪", "發酵醪", "워시", "Mosto fermentado", "Брага", "Mosto Fermentado", "mosto fermentado",
             "браги", "брагой"),
    # the still's first run, as distillers call it in each language (a weak, cloudy spirit run again for the new make)
    "low_wines": ("Low Wines", "ローワイン", "低度酒", "低度酒", "로우 와인", "Primer destilado", "Спирт-сырец", "Primeiro Destilado",
                  "primer destilado", "спирта-сырца", "спиртом-сырцом"),
    "new_make": ("New Make Spirit", "ニューメイク", "新酿烈酒", "新釀烈酒", "뉴메이크", "Destilado joven", "Молодой спирт",
                 "Destilado Novo", "destilado joven", "молодого спирта", "молодым спиртом"),
}

# NeoForge's milk (DrinkMilk): no liquid of ours, so only a bottle and a cauldron of it, named as the drinks' are; in Japanese
# and Traditional Chinese as vanilla's bucket has it (ミルク入りバケツ, 鮮奶桶; the user, 2026-12-22)
MILK = ("Milk", "ミルク", "牛奶", "鮮奶", "우유", "Leche", "Молоко", "Leite", "leche", "молока", "молоком")
MILK_COLOUR = 0xF3EFE4

# the kinds of drink, each a tag of its own under c:drinks as NeoForge asks (c:drinks/tea is other mods' too): our glass bottles of it
# and the Bottler's. Named as the liquid is, or here where a kind is wider than one of ours
KINDS = {"wine": ("red_wine", "white_wine"), "beer": ("beer",), "whisky": ("whisky",), "vodka": ("vodka",),
         "tea": ("black_tea",), "coffee": ("coffee",), "hot_cocoa": ("hot_cocoa",)}
KIND_NAMES = {
    "wine": ("Wine", "ワイン", "葡萄酒", "葡萄酒", "와인", "Vino", "Вино", "Vinho"),
    "tea": ("Tea", "お茶", "茶", "茶", "차", "Té", "Чай", "Chá"),
}
BOTTLED = ("red_wine", "white_wine", "beer", "whisky", "vodka")  # by the Bottler (gen_bottling_data.py)

VESSELS = {
    "beer_mug": ("Beer Mug", "ジョッキ", "啤酒杯", "啤酒杯", "맥주잔", "Jarra de cerveza", "Пивная кружка", "Caneca de Chope"),
    "tea_cup": ("Tea Cup and Saucer", "ティーカップ＆ソーサー", "带碟茶杯", "附碟茶杯", "찻잔과 받침", "Taza de té con platillo",
                "Чайная чашка с блюдцем", "Xícara de Chá com Pires"),
    "coffee_cup": ("Coffee Cup and Saucer", "コーヒーカップ＆ソーサー", "带碟咖啡杯", "附碟咖啡杯", "커피잔과 받침", "Taza de café con platillo",
                   "Кофейная чашка с блюдцем", "Xícara de Café com Pires"),
    "saucerless_tea_cup": ("Tea Cup", "ティーカップ", "茶杯", "茶杯", "찻잔", "Taza de té", "Чайная чашка", "Xícara de Chá"),
    "saucerless_coffee_cup": ("Coffee Cup", "コーヒーカップ", "咖啡杯", "咖啡杯", "커피잔", "Taza de café", "Кофейная чашка", "Xícara de Café"),
    "saucer": ("Saucer", "ソーサー", "茶碟", "茶碟", "잔 받침", "Platillo", "Блюдце", "Pires"),
    "whisky_glass": ("Whisky Glass", "ロックグラス", "威士忌杯", "威士忌杯", "위스키잔", "Vaso de whisky", "Стакан для виски",
                     "Copo de Uísque"),
    "shot_glass": ("Shot Glass", "ショットグラス", "烈酒杯", "烈酒杯", "샷잔", "Vaso de chupito", "Рюмка", "Copo de Shot"),
}

EXTRA = {
    "itemGroup.nookcask": ("Nook Cask & Cup",) * 8,
    "effect.nookcask.tipsy": ("Tipsy", "ほろ酔い", "微醺", "微醺", "취기", "Achispado", "Навеселе", "Alegrinho"),
    "effect.nookcask.lined_stomach": ("Lined Stomach", "おつまみ", "垫了肚子", "墊了肚子", "든든한 속", "Estómago lleno", "Сытый желудок", "Estômago Forrado"),
    "effect.nookcask.warmth": ("Warmth", "ぬくもり", "暖意", "暖意", "온기", "Calidez", "Тепло", "Calor"),
    # the player's own setting (client/DrinkClientConfig, drink/Tolerance): Mods > Nook Cask & Cup > Config
    "nookcask.configuration.alcoholTolerance": ("Alcohol Tolerance", "お酒の強さ", "酒量", "酒量", "주량",
                                                 "Aguante con el alcohol", "Стойкость к алкоголю", "Tolerância ao álcool"),
    # a line each, as the settings screen's tooltip wraps without minding Japanese punctuation; what the setting is, its
    # name over them says
    "nookcask.configuration.alcoholTolerance.tooltip": (
        "Weak: a glass counts as two\nStrong: two glasses count as one\nNever Drunk: never tipsy",
        "弱い：1杯が2杯分\n強い：2杯で1杯分\nザル：酔わない",
        "差：一杯算两杯\n好：两杯算一杯\n千杯不醉：不会醉",
        "差：一杯算兩杯\n好：兩杯算一杯\n千杯不醉：不會醉",
        "약함: 한 잔을 두 잔으로 셈\n강함: 두 잔을 한 잔으로 셈\n술고래: 취하지 않음",
        "Poco: una copa cuenta como dos\nMucho: dos copas cuentan como una\nNunca se emborracha: nunca te achispas",
        "Низкая: бокал за два\nВысокая: два бокала за один\nНе пьянеет: никогда",
        "Baixa: um copo vale dois\nAlta: dois copos valem um\nNunca fica bêbado: nunca fica alegrinho"),
    # drink/Caffeine: the words it says are the user's (2026-12-21)
    "nookcask.caffeine.awake": ("Too much caffeine to sleep!", "カフェインを取りすぎて寝れない！", "咖啡因摄入过多，睡不着！", "攝取太多咖啡因，睡不著！",
                                "카페인을 너무 많이 섭취해서 잠이 오지 않습니다!", "¡Demasiada cafeína para dormir!", "Слишком много кофеина, не уснуть!",
                                "Cafeína demais para dormir!"),
    "nookcask.configuration.caffeineKeepsAwake": ("Caffeine Keeps You Awake", "カフェインで眠れなくなる", "咖啡因使人失眠", "咖啡因使人失眠",
                                                   "카페인으로 잠 못 이룸", "La cafeína quita el sueño", "Кофеин мешает спать",
                                                   "Cafeína tira o sono"),
    "nookcask.configuration.caffeineKeepsAwake.tooltip": (
        "3 coffees or 5 black teas in a short time:\nno sleeping until it wears off",
        "短い間にコーヒー3杯か紅茶5杯で、\n抜けるまでベッドで眠れない",
        "短时间内喝3杯咖啡或5杯红茶后，\n在效果消退前无法入睡",
        "短時間內喝3杯咖啡或5杯紅茶後，\n在效力消退前無法入睡",
        "짧은 시간에 커피 3잔이나 홍차 5잔을 마시면\n카페인이 가실 때까지 잠들 수 없음",
        "3 cafés o 5 tés negros en poco tiempo:\nno podrás dormir hasta que se pase",
        "3 чашки кофе или 5 чашек чая подряд:\nне уснуть, пока не выветрится",
        "3 cafés ou 5 chás pretos em pouco tempo:\nsem dormir até passar"),
    "nookcask.configuration.title": ("Nook Cask & Cup Settings", "Nook Cask & Cup 設定", "Nook Cask & Cup 设置", "Nook Cask & Cup 設定",
                                      "Nook Cask & Cup 설정", "Ajustes de Nook Cask & Cup", "Настройки Nook Cask & Cup",
                                      "Configurações do Nook Cask & Cup"),
    # NeoForge's settings screen for the client file (nookcask-client.toml): its title, and the button to it (shown when
    # there is more than one file)
    "nookcask.configuration.section.nookcask.client.toml": ("Your Settings", "自分の設定", "个人设置", "個人設定", "내 설정",
                                                              "Tus ajustes", "Ваши настройки", "Suas configurações"),
    "nookcask.configuration.section.nookcask.client.toml.title": ("%s: Your Settings", "%s：自分の設定", "%s：个人设置",
                                                                    "%s：個人設定", "%s: 내 설정", "%s: tus ajustes",
                                                                    "%s: ваши настройки", "%s: suas configurações"),
    "nookcask.tolerance.weak": ("Weak", "弱い", "差", "差", "약함", "Poco", "Низкая", "Baixa"),
    "nookcask.tolerance.average": ("Average", "ふつう", "一般", "一般", "보통", "Normal", "Средняя", "Média"),
    "nookcask.tolerance.strong": ("Strong", "強い", "好", "好", "강함", "Mucho", "Высокая", "Alta"),
    "nookcask.tolerance.never": ("Never Drunk", "ザル", "千杯不醉", "千杯不醉", "술고래", "Nunca se emborracha", "Не пьянеет",
                                  "Nunca fica bêbado"),
}


def bucket(n):
    en, ja, zc, zt, ko, es, ru, pt, es_low, ru_gen, ru_ins = n
    return (f"{en} Bucket", f"{ja}入りバケツ", f"{zc}桶", f"{zt}桶", f"{ko} 양동이", f"Cubo con {es_low}", f"Ведро {ru_gen}",
            f"Balde de {pt}")


def buckets(n):
    """The name of the common tag its bucket is in, as Nookworks names lava's and mercury's (the series' TAGS.md)."""
    en, ja, zc, zt, ko, es, ru, pt, es_low, ru_gen, ru_ins = n
    return (f"{en} Buckets", f"{ja}入りバケツ", f"{zc}桶", f"{zt}桶", f"{ko} 양동이", f"Cubos con {es_low}", f"Вёдра {ru_gen}",
            f"Baldes de {pt}")


def bottle(n):
    """
    A quarter bucket in vanilla's Glass Bottle, named for that bottle in each language (ガラス瓶, 玻璃瓶, 유리병, бутылочка),
    so it is told from the Bottler's corked or capped bottle of the same drink (the Nookworks session's review, A-3:
    "Bottle of Beer" beside "Bottled Beer", and in Korean the very same name).
    """
    en, ja, zc, zt, ko, es, ru, pt, es_low, ru_gen, ru_ins = n
    return (f"Glass Bottle of {en}", f"{ja}入りガラス瓶", f"{zc}（玻璃瓶）", f"{zt}（玻璃瓶）", f"{ko} 유리병", f"Frasco con {es_low}",
            f"Бутылочка {ru_gen}", f"Frasco de {pt}")


def cauldron(n):
    en, ja, zc, zt, ko, es, ru, pt, es_low, ru_gen, ru_ins = n
    return (f"{en} Cauldron", f"{ja}入りの大釜", f"装有{zc}的炼药锅", f"裝{zt}的鍋釜", f"{ko} 가마솥", f"Caldero con {es_low}",
            f"Котёл {'со' if ru_ins[0] == 'с' and ru_ins[1] not in 'аеёиоуыэюя' else 'с'} {ru_ins}", f"Caldeirão de {pt}")


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes((json.dumps(data, indent=2, ensure_ascii=False) + "\n").encode("utf-8"))


def merge_tag(path, values):
    """Writes a tag file holding {@code values} and whatever it already held: several parts' generators add to one tag
    (the pickaxe's, the axe's), and none takes another's out. An entry gone for good is taken out by hand."""
    old = []
    if path.exists():
        old = json.loads(path.read_text(encoding="utf-8")).get("values", [])
    merged = list(dict.fromkeys(old + list(values)))
    write(path, {"values": merged})


def item_model(name, layers):
    write(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated",
                                                 "textures": {f"layer{i}": t for i, t in enumerate(layers)}})
    write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"nookcask:item/{name}"}})


# the lang file written -> the file it is a copy of (as Nookworks' gen_lang_copies.py)
LANG_COPIES = {"zh_hk": "zh_tw", **{code: "es_es" for code in ("es_mx", "es_ar", "es_cl", "es_ec", "es_uy", "es_ve")},
               "pt_pt": "pt_br"}


def same_names(lang):
    """
    Stops when two different things are given one name in a language (Korean had four pairs; the Nookworks session's
    review, A-3). A block and its own item share a name, as vanilla's do.
    """
    clashes = []
    for code, texts in lang.items():
        seen = {}
        for key, text in texts.items():
            kind, _, rest = key.partition(".")
            if kind not in ("item", "block"):
                continue
            thing = rest.partition(".")[2]
            if text in seen and seen[text][1] != thing:
                clashes.append(f"{code}: {seen[text][0]} and {key} have the same name")  # keys only: a console's code page
            seen.setdefault(text, (key, thing))
    if clashes:
        raise SystemExit("one name for two things:\n  " + "\n  ".join(clashes))


def main():
    lang = {code: {} for code in LANGS}

    def name(key, texts):
        for code, text in zip(LANGS, texts):
            lang[code][key] = text

    cauldrons, placed = [], {}

    def cauldron_of(liquid, n, content):
        """Its cauldron: vanilla's cauldron templates with the liquid in it, as Nookworks' own liquids' cauldrons."""
        cauldron_id = f"{liquid}_cauldron"
        cauldrons.append(f"nookcask:{cauldron_id}")
        name(f"block.nookcask.{cauldron_id}", cauldron(n))
        textures = {"bottom": "minecraft:block/cauldron_bottom", "content": content,
                    "inside": "minecraft:block/cauldron_inner", "particle": "minecraft:block/cauldron_side",
                    "side": "minecraft:block/cauldron_side", "top": "minecraft:block/cauldron_top"}
        for level, parent in (("level1", "template_cauldron_level1"), ("level2", "template_cauldron_level2"),
                              ("full", "template_cauldron_full")):
            write(ASSETS / f"models/block/{cauldron_id}_{level}.json", {"parent": f"minecraft:block/{parent}",
                                                                        "render_type": "minecraft:translucent", "textures": textures})
        write(ASSETS / f"blockstates/{cauldron_id}.json", {"variants": {
            "level=1": {"model": f"nookcask:block/{cauldron_id}_level1"},
            "level=2": {"model": f"nookcask:block/{cauldron_id}_level2"},
            "level=3": {"model": f"nookcask:block/{cauldron_id}_full"}}})
        write(DATA / f"nookcask/loot_table/blocks/{cauldron_id}.json", {
            "type": "minecraft:block", "random_sequence": f"nookcask:blocks/{cauldron_id}",
            "pools": [{"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": "minecraft:cauldron"}],
                       "condition": {"type": "minecraft:survives_explosion"}}]})

    for liquid, (drink, colour) in LIQUIDS.items():
        n = NAMES[liquid]
        name(f"block.nookcask.{liquid}", n[:8])
        write(ASSETS / f"blockstates/{liquid}.json", {"variants": {"": {"model": f"nookcask:block/{liquid}"}}})
        write(ASSETS / f"models/block/{liquid}.json", {"textures": {"particle": f"nookcask:block/{liquid}_still"}})
        item_model(f"{liquid}_bucket", ["minecraft:item/bucket", f"nookcask:item/{liquid}_bucket_fill"])
        name(f"item.nookcask.{liquid}_bucket", bucket(n))
        # since 26.4 a liquid is one fluid, its flowing states included
        write(DATA / f"c/tags/fluid/{liquid}.json", {"values": [f"nookcask:{liquid}"]})
        name(f"tag.fluid.c.{liquid}", n[:8])
        write(DATA / f"c/tags/item/buckets/{liquid}.json", {"values": [f"nookcask:{liquid}_bucket"]})
        name(f"tag.item.c.buckets.{liquid}", buckets(n))
        if drink:
            item_model(f"{liquid}_bottle", [f"nookcask:item/{liquid}_bottle_fill", "minecraft:item/glass_bottle"])
            name(f"item.nookcask.{liquid}_bottle", bottle(n))
            placed[f"nookcask:{liquid}_bottle"] = {"color": f"#{colour:06x}", "vase": "spoils"}
        # every liquid's, the ones made on the way too
        cauldron_of(liquid, n, f"nookcask:block/{liquid}_still")
    for vessel, texts in VESSELS.items():
        name(f"block.nookcask.{vessel}", texts)
    for key, texts in EXTRA.items():
        name(key, texts)
    # its name as a liquid: NeoForge's texts still have it under the key of before 26.4 (fluid_type.minecraft.milk)
    name("fluid.minecraft.milk", MILK)
    item_model("milk_bottle", ["nookcask:item/milk_bottle_fill", "minecraft:item/glass_bottle"])
    name("item.nookcask.milk_bottle", bottle(MILK))
    placed["nookcask:milk_bottle"] = {"color": f"#{MILK_COLOUR:06x}", "vase": "spoils"}
    cauldron_of("milk", MILK, "neoforge:block/milk_still")
    write(DATA / "c/tags/item/drinks/milk.json", {"values": ["nookcask:milk_bottle"]})
    # its bucket in a dispenser: into what holds liquid in front, else thrown out (DrinkMilk.Pour)
    write(DATA / "nookcask/dispense_behavior/milk_bucket.json", [{"type": "nookcask:milk_bucket"}, {"type": "minecraft:drop_item"}])
    merge_tag(DATA / "minecraft/tags/block/cauldrons.json", cauldrons)
    # swum in and floated up through, as water (NeoForge's fluid type said canSwim up to 26.3; vanilla's tags since 26.4)
    liquids = [f"nookcask:{liquid}" for liquid in LIQUIDS]
    write(DATA / "minecraft/tags/fluid/swimmable.json", {"values": liquids})
    write(DATA / "minecraft/tags/fluid/entity_floatable.json", {"values": liquids})
    # the thick ones (Liquid.viscosity() over 2,000) pour from Nookworks' Kitchen Tap a little lower, as lava and
    # mercury do: up to 26.3 its tap read NeoForge's viscosity, since 26.4 this tag
    write(DATA / "nookworks/tags/fluid/thick.json", {"values": ["nookcask:red_must", "nookcask:hot_cocoa"]})
    # the hot ones (Liquid.hot()) near boiling, as NeoForge's fluid type said up to 26.3; since 26.4 its data map, which
    # takes a liquid not in it for water's 300 K
    hot = ["black_tea", "coffee", "hot_cocoa", "wort", "hopped_wort"]
    write(DATA / "neoforge/data_maps/fluid/fluid_temperatures.json",
          {"values": {f"nookcask:{liquid}": {"temperature": 350} for liquid in hot}})
    merge_tag(DATA / "minecraft/tags/block/mineable/pickaxe.json", cauldrons)
    for kind, of_it in KINDS.items():
        write(DATA / f"c/tags/item/drinks/{kind}.json", {"values": [
            *(f"nookcask:{liquid}_bottle" for liquid in of_it), *(f"nookcask:bottled_{liquid}" for liquid in of_it if liquid in BOTTLED)]})
        name(f"tag.item.c.drinks.{kind}", KIND_NAMES[kind] if kind in KIND_NAMES else NAMES[kind][:8])
    write(DATA / "c/tags/item/drinks.json", {"values": [f"#c:drinks/{kind}" for kind in (*KINDS, "milk")]})
    write(DATA / "c/tags/item/drink_containing/bottle.json", {"values": sorted(placed) + [f"nookcask:bottled_{liquid}" for liquid in BOTTLED]})
    write(DATA / "c/tags/item/buckets.json", {"values": [f"#c:buckets/{liquid}" for liquid in LIQUIDS]})
    # merged with Nookworks' own entries (NeoForge data maps from several packs add up)
    write(DATA / "nookworks/data_maps/item/placed_bottle.json", {"values": placed})
    # the other parts' names: each tools/lang_<part>.py has NAMES, a dict of key to its eight texts in LANGS' order
    import importlib.util
    for module_path in sorted((MOD / "tools").glob("lang_*.py")):
        spec = importlib.util.spec_from_file_location(module_path.stem, module_path)
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        for key, texts in module.NAMES.items():
            if len(texts) != len(LANGS):
                raise SystemExit(f"{module_path.name}: {key} has {len(texts)} texts, not {len(LANGS)}")
            if key in lang["en_us"]:
                raise SystemExit(f"{module_path.name}: {key} is named twice")
            name(key, texts)
        for advancement, data in getattr(module, "files", dict)() or ():
            write(DATA / f"nookcask/advancement/{advancement}.json", data)
    same_names(lang)
    for code in LANGS:
        write(ASSETS / f"lang/{code}.json", dict(sorted(lang[code].items())))
    # Minecraft falls back from a regional language to English, never to its sibling: the copies Nookworks ships too
    # (its tools/gen_lang_copies.py; the Nookworks session's review, A-4)
    for copy, source in LANG_COPIES.items():
        (ASSETS / f"lang/{copy}.json").write_bytes((ASSETS / f"lang/{source}.json").read_bytes())
    print(f"wrote {len(LIQUIDS)} liquids' data, {len(cauldrons)} cauldrons, {len(VESSELS)} vessels' names, {len(LANGS)} languages")


if __name__ == "__main__":
    main()
