"""Names and lines of bottling (dev.nookcask.bottling, registry/DrinkBottling.java), in LANGS' order: en_us, ja_jp,
zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Merged by gen_data.py.

The glass bottles of each drink (a quarter bucket, Nookworks' kind) are "Glass Bottle of Red Wine" / 「赤ワイン入りガラス瓶」; these
are the bottles of the bottling line: the empty ones by their kind, the full ones as a shop shelf names them (瓶ビール,
赤ワインのボトル). Status lines show in the action bar, which does not wrap: keep them short.
"""

NAMES = {
    "block.nookcask.bottler": ("Bottler", "瓶詰め機", "灌装机", "裝瓶機", "병입기", "Embotelladora", "Разливочный аппарат",
                                "Engarrafadora"),
    "subtitles.nookcask.block.bottler.cork": ("Cork driven in", "コルクが打ち込まれる", "软木塞：被打入", "軟木塞被打入",
                                              "코르크가 박힘", "Corcho encajado", "Пробка забита", "Rolha encaixada"),
    "subtitles.nookcask.block.bottler.cap": ("Bottle capped", "瓶にふたがされる", "酒瓶：盖上瓶盖", "酒瓶蓋上瓶蓋", "병뚜껑이 닫힘",
                                             "Botella tapada", "Бутылка закрыта крышкой", "Garrafa tampada"),
    "subtitles.nookcask.item.bottle.pour": ("Bottle pours", "瓶から注がれる", "酒瓶：倒出", "酒瓶倒出", "병에서 따르는 소리",
                                            "Bebida servida de la botella", "Наливается из бутылки", "Bebida servida da garrafa"),
    "block.nookcask.standing_bottles": ("Bottles", "置かれた瓶", "摆放的酒瓶", "擺放的酒瓶", "놓인 술병", "Botellas",
                                         "Бутылки", "Garrafas"),
    "item.nookcask.empty_wine_bottle": ("Empty Wine Bottle", "空のワインボトル", "空葡萄酒瓶", "空葡萄酒瓶", "빈 와인병",
                                         "Botella de vino vacía", "Пустая винная бутылка", "Garrafa de Vinho Vazia"),
    "item.nookcask.empty_beer_bottle": ("Empty Beer Bottle", "空のビール瓶", "空啤酒瓶", "空啤酒瓶", "빈 맥주병",
                                         "Botellín vacío", "Пустая пивная бутылка", "Garrafa de Cerveja Vazia"),
    "item.nookcask.empty_spirits_bottle": ("Empty Spirits Bottle", "空の蒸留酒ボトル", "空烈酒瓶", "空烈酒瓶", "빈 증류주병",
                                            "Botella de licor vacía", "Пустая бутылка для крепкого", "Garrafa de Destilado Vazia"),
    "item.nookcask.cork": ("Cork", "コルク栓", "软木塞", "軟木塞", "코르크 마개", "Corcho", "Пробка", "Rolha"),
    "item.nookcask.crown_cap": ("Crown Cap", "王冠", "皇冠盖", "皇冠蓋", "병뚜껑", "Chapa de botella", "Кронен-пробка", "Tampinha"),
    "item.nookcask.bottled_red_wine": ("Bottled Red Wine", "赤ワインのボトル", "瓶装红葡萄酒", "瓶裝紅葡萄酒", "레드 와인 한 병",
                                        "Vino tinto embotellado", "Бутылка красного вина", "Vinho Tinto Engarrafado"),
    "item.nookcask.bottled_white_wine": ("Bottled White Wine", "白ワインのボトル", "瓶装白葡萄酒", "瓶裝白葡萄酒", "화이트 와인 한 병",
                                          "Vino blanco embotellado", "Бутылка белого вина", "Vinho Branco Engarrafado"),
    "item.nookcask.bottled_beer": ("Bottled Beer", "瓶ビール", "瓶装啤酒", "瓶裝啤酒", "병맥주", "Cerveza embotellada",
                                    "Бутылка пива", "Cerveja Engarrafada"),
    "item.nookcask.bottled_whisky": ("Bottled Whisky", "ウイスキーのボトル", "瓶装威士忌", "瓶裝威士忌", "위스키 한 병",
                                      "Whisky embotellado", "Бутылка виски", "Uísque Engarrafado"),
    "item.nookcask.bottled_vodka": ("Bottled Vodka", "ウォッカのボトル", "瓶装伏特加", "瓶裝伏特加", "보드카 한 병",
                                     "Vodka embotellado", "Бутылка водки", "Vodca Engarrafada"),
    # a full one's tooltip: the glasses left in it
    "nookcask.bottled.servings": ("%s of %s glasses left", "残り %s / %s 杯", "还剩 %s / %s 杯", "還剩 %s / %s 杯",
                                   "%s / %s 잔 남음", "Quedan %s de %s copas", "Осталось бокалов: %s из %s",
                                   "Restam %s de %s copos"),
    # the Bottler's status
    "nookcask.bottler.idle": ("Pour in wine, beer or spirits", "ワイン・ビール・蒸留酒を入れてください", "请倒入葡萄酒、啤酒或烈酒",
                               "請倒入葡萄酒、啤酒或烈酒", "와인, 맥주 또는 증류주를 부으세요", "Vierte vino, cerveza o licor",
                               "Залейте вино, пиво или крепкое", "Despeje vinho, cerveja ou destilado"),
    "nookcask.bottler.too_little": ("A bottle takes %s mB", "1本に %s mB 要ります", "一瓶需要 %s mB", "一瓶需要 %s mB",
                                     "한 병에 %s mB 필요", "Una botella lleva %s mB", "На бутылку нужно %s mB",
                                     "Uma garrafa leva %s mB"),
    "nookcask.bottler.needs": ("Needs: %s", "必要：%s", "需要：%s", "需要：%s", "필요: %s", "Falta: %s", "Нужно: %s",
                                "Falta: %s"),
    "nookcask.bottler.full": ("No room for another bottle", "詰めた瓶を置く場所がありません", "没有空间放灌好的酒瓶", "沒有空間放裝好的酒瓶",
                               "병을 더 놓을 자리가 없습니다", "Las botellas llenas no caben", "Готовые бутылки некуда класть",
                               "Não há espaço para mais garrafas"),
}
