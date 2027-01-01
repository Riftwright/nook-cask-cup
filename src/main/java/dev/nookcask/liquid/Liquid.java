package dev.nookcask.liquid;

/**
 * The add-on's liquids (the user, 2026-12-08: 「ワイン、ビール、ウイスキー、ウォッカ、紅茶、コーヒー、ココア それぞれ専用の液体と
 * して用意し、タンク、バケツ、瓶に対応。大釜にも入る」). The drinks are poured into glasses and mugs, bottled and kept in
 * cauldrons; the ones made on the way to them (must, wort, wash, new make) go through tanks, pipes and buckets between
 * the machines, as the real winery's, brewery's and distillery's do, at about the depth of Nook Technology's steelworks
 * (the user: 「工業要素と同じくらいの解像度」).
 * <p>
 * {@code color} is the liquid as seen in a glass, opaque RGB: its bottle's colour, its tint in a vessel and its fog.
 */
public enum Liquid {
    // the drinks
    RED_WINE("red_wine", true, 0x81243D, false, 1_100, 1),
    WHITE_WINE("white_wine", true, 0xE7CC7B, false, 1_050, 1),
    BEER("beer", true, 0xDD8B24, false, 1_200, 1),
    WHISKY("whisky", true, 0xB95A18, false, 1_100, 2),
    VODKA("vodka", true, 0xDCEBF3, false, 1_150, 2),
    BLACK_TEA("black_tea", true, 0x9F3D1D, true, 1_000, 0),
    COFFEE("coffee", true, 0x3C2417, true, 1_000, 0),
    HOT_COCOA("hot_cocoa", true, 0x86503A, true, 2_200, 0),
    // made on the way: crushed red grapes with their skins, juice pressed from grapes, wort mashed from malt (and boiled
    // with hops), wash fermented from unhopped wort, the low wines of the still's first run and the new make of its second
    RED_MUST("red_must", false, 0x8F2945, false, 2_400, 0),
    GRAPE_JUICE("grape_juice", false, 0xC7AC59, false, 1_200, 0),
    WORT("wort", false, 0xBC7535, true, 1_400, 0),
    HOPPED_WORT("hopped_wort", false, 0x9D782E, true, 1_400, 0),
    WASH("wash", false, 0xB28C60, false, 1_300, 0),
    LOW_WINES("low_wines", false, 0xD1CFB0, false, 1_100, 0),
    NEW_MAKE("new_make", false, 0xE1E1D7, false, 1_100, 0);

    private final String id;
    private final boolean drink;
    private final int color;
    private final boolean hot;
    private final int viscosity;
    private final int strength;

    Liquid(String id, boolean drink, int color, boolean hot, int viscosity, int strength) {
        this.id = id;
        this.drink = drink;
        this.color = color;
        this.hot = hot;
        this.viscosity = viscosity;
        this.strength = strength;
    }

    public String id() {
        return this.id;
    }

    /** Whether it is a drink: bottled, served in glasses and mugs, kept in a cauldron. The rest are made on the way. */
    public boolean drink() {
        return this.drink;
    }

    /** As seen in a glass, opaque RGB. */
    public int color() {
        return this.color;
    }

    /** Whether a head stands on it in a glass or a cup: beer's foam, coffee's crema, cocoa's froth. */
    public boolean headed() {
        return this.head() != this.color;
    }

    /** The colour of that head, RGB; its own colour for a drink that has none. */
    public int head() {
        return switch (this) {
            case BEER -> 0xFFF3DA;
            case COFFEE -> 0xAE7840;
            case HOT_COCOA -> 0xCFA284;
            default -> this.color;
        };
    }

    /** Served hot: tea, coffee, cocoa, and the wort fresh from the kettle. */
    public boolean hot() {
        return this.hot;
    }

    /** How thick it is, water's 1,000: past 2,000 it creeps when poured out (red must, hot cocoa). */
    public int viscosity() {
        return this.viscosity;
    }

    /** How strong a drink it is: 0 none, 1 wine and beer, 2 spirits. */
    public int strength() {
        return this.strength;
    }
}
