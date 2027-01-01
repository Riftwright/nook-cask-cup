package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottlerBlock;
import dev.nookcask.registry.DrinkBottling;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/**
 * Every block and item of ours is drawn: a blockstate for each block, an item model for each item, and every model
 * they name - ours or Nookworks' - in the jar with every texture it names (as Nookworks' AssetAudit, so a missing
 * texture fails here, not as a magenta block in the game), and every face of those models names a texture its model
 * gives (a face's "#x" with no x in its model or the models it builds on draws the missing texture as well: the vessels'
 * drinks did, 2026-12-08), and each effect of ours has its icon. Every one has its name in English and Japanese.
 */
final class AssetTests {
    private AssetTests() {}

    /** The languages of ours (the others are copies of these). */
    static final List<String> LANGS = List.of("en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br");

    static void register() {
        test("assets_every_block_and_item_is_drawn", AssetTests::drawn);
        test("assets_every_name_is_translated", AssetTests::named);
        test("assets_vine_and_tea_leaves_are_see_through", AssetTests::leavesSeeThrough);
        test("assets_every_bottle_stands_on_the_bottlers_rest", AssetTests::rest);
    }

    /** The vines' and the tea's leaves are see-through between them, as a leaf block's are (the user, 2026-12-20), and still leaves. */
    private static void leavesSeeThrough(GameTestHelper helper) {
        for (String name : new String[] {"grapevine_leaves_lower", "grapevine_leaves_upper", "tea_bush_side", "tea_bush_top"}) {
            String path = "/assets/nookcask/textures/block/" + name + ".png";
            int clear = 0;
            int all = 0;
            try (InputStream in = owner(path).getResourceAsStream(path)) {
                check(helper, in != null, "no " + path);
                var image = javax.imageio.ImageIO.read(in);
                all = image.getHeight() * image.getWidth();
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        clear += (image.getRGB(x, y) >>> 24) == 0 ? 1 : 0;
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            check(helper, clear * 20 >= all && clear * 4 <= all * 3, name + ": see-through pixels: " + clear + " of " + all);
        }
        helper.succeed();
    }

    /**
     * A bottle under the Bottler's valve stands on something (the user, 2026-12-25): on a rest between the posts, drawn whichever way it faces
     * and not over a belt, its top where the bottle's foot is and larger than any bottle's foot.
     */
    private static void rest(GameTestHelper helper) {
        Map<String, List<String>> drawn = new HashMap<>();
        for (var part : JsonParser.parseString(read("/assets/nookcask/blockstates/bottler.json")).getAsJsonObject().getAsJsonArray("multipart")) {
            JsonObject when = part.getAsJsonObject().getAsJsonObject("when");
            if (when.has("on_belt")) {
                drawn.computeIfAbsent(part.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString() + " " + when.get("on_belt").getAsString(),
                        key -> new ArrayList<>()).add(when.get("facing").getAsString());
            }
        }
        check(helper, drawn.keySet().equals(Set.of("nookcask:block/bottler_rest false", "nookcask:block/bottler_tube true"))
                && drawn.values().stream().allMatch(facings -> Set.copyOf(facings).size() == 4), "off a belt the rest, over one the tube, for the four facings: " + drawn);
        List<AABB> rest = boxes("/assets/nookcask/models/block/bottler_rest.json");
        double top = rest.stream().mapToDouble(box -> box.maxY).max().orElse(-1);
        check(helper, top == BottlerBlock.FLOOR, "its top is where the bottle's foot is: " + top);
        AABB plate = rest.stream().filter(box -> box.maxY == top).findFirst().orElseThrow();
        List<String> over = new ArrayList<>();
        Stream.concat(DrinkBottling.empties().stream(), DrinkBottling.bottled().stream()).map(item -> item.getId().getPath()).forEach(bottle -> {
            for (AABB foot : boxes("/assets/nookcask/models/item/" + bottle + "_standing.json")) {
                if (foot.minY == 0 && !(foot.minX > plate.minX && foot.maxX < plate.maxX && foot.minZ > plate.minZ && foot.maxZ < plate.maxZ)) {
                    over.add(bottle + " " + foot);
                }
            }
        });
        check(helper, over.isEmpty(), "reaching over the edge of it: " + over);
        helper.succeed();
    }

    /** The boxes of the model at {@code path}, in pixels. */
    private static List<AABB> boxes(String path) {
        List<AABB> boxes = new ArrayList<>();
        for (var element : JsonParser.parseString(read(path)).getAsJsonObject().getAsJsonArray("elements")) {
            JsonArray from = element.getAsJsonObject().getAsJsonArray("from"), to = element.getAsJsonObject().getAsJsonArray("to");
            boxes.add(new AABB(from.get(0).getAsDouble(), from.get(1).getAsDouble(), from.get(2).getAsDouble(),
                    to.get(0).getAsDouble(), to.get(1).getAsDouble(), to.get(2).getAsDouble()));
        }
        return boxes;
    }

    /** Each mod's jar is a module of its own: Nookworks' files are read through one of its classes. */
    private static Class<?> owner(String path) {
        return path.startsWith("/assets/nookworks/") ? dev.nookworks.Nookworks.class : AssetTests.class;
    }

    static String read(String path) {
        try (InputStream in = owner(path).getResourceAsStream(path)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static boolean exists(String path) {
        return owner(path).getResource(path) != null;
    }

    private static void drawn(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        Deque<String> models = new ArrayDeque<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(NookCask.MODID)) {
                continue;
            }
            String state = read("/assets/nookcask/blockstates/" + id.getPath() + ".json");
            if (state == null) {
                missing.add("blockstate " + id);
                continue;
            }
            collect(state, models);
        }
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(NookCask.MODID)) {
                continue;
            }
            String def = read("/assets/nookcask/items/" + id.getPath() + ".json");
            if (def == null) {
                missing.add("item model definition " + id);
                continue;
            }
            collect(def, models);
            layers(JsonParser.parseString(def), id.getPath(), missing);
        }
        models.add("nookcask:block/fire_stand"); // drawn by renderers alone, and all in Nookworks' textures
        List<String> named = new ArrayList<>(models);
        Set<String> seen = new HashSet<>();
        while (!models.isEmpty()) {
            String name = models.pop();
            if (!seen.add(name)) {
                continue;
            }
            String ns = name.substring(0, name.indexOf(':'));
            String path = name.substring(name.indexOf(':') + 1);
            if (ns.equals("minecraft")) {
                continue; // vanilla's own, which the game has
            }
            if (path.startsWith("block/") || path.startsWith("item/")) {
                String model = read("/assets/" + ns + "/models/" + path + ".json");
                if (model != null) {
                    JsonObject json = JsonParser.parseString(model).getAsJsonObject();
                    if (json.has("textures")) {
                        for (var entry : json.getAsJsonObject("textures").entrySet()) {
                            String texture = entry.getValue().getAsString();
                            if (texture.startsWith("#")) {
                                continue;
                            }
                            String tns = texture.contains(":") ? texture.substring(0, texture.indexOf(':')) : "minecraft";
                            String tpath = texture.substring(texture.indexOf(':') + 1);
                            if (tns.equals("neoforge")) { // NeoForge's own (its milk), from its jar
                                if (net.neoforged.neoforge.common.NeoForgeMod.class.getResource("/assets/neoforge/textures/" + tpath + ".png") == null) {
                                    missing.add("texture " + texture + " of " + name);
                                }
                                continue;
                            }
                            if (!tns.equals("minecraft") && !exists("/assets/" + tns + "/textures/" + tpath + ".png")) {
                                missing.add("texture " + texture + " of " + name);
                            }
                        }
                    }
                    if (json.has("parent")) {
                        String parent = json.get("parent").getAsString();
                        models.push(parent.contains(":") ? parent : "minecraft:" + parent);
                    }
                } else if (!exists("/assets/" + ns + "/textures/" + path + ".png")) {
                    missing.add("model or texture " + name);
                }
            }
        }
        for (String name : new HashSet<>(named)) {
            faces(name, missing);
        }
        // each effect's icon, which the inventory and the HUD draw (none: the missing texture, as Tipsy's was)
        for (MobEffect effect : BuiltInRegistries.MOB_EFFECT) {
            Identifier id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
            if (id.getNamespace().equals(NookCask.MODID) && !exists("/assets/nookcask/textures/mob_effect/" + id.getPath() + ".png")) {
                missing.add("effect icon " + id);
            }
        }
        check(helper, missing.isEmpty(), "missing: " + missing);
        helper.succeed();
    }

    /**
     * Every model of a composite item is drawn with its first's transforms: the game draws each with its own, so a
     * vessel's drink without them sat in the stem, in block/block's view, under an empty bowl (the Nookworks session's
     * review, N-1; the vessels' items were specks for want of them: the icon session's).
     */
    private static void layers(com.google.gson.JsonElement node, String item, List<String> missing) {
        if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(child -> layers(child, item, missing));
            return;
        }
        if (!node.isJsonObject()) {
            return;
        }
        JsonObject object = node.getAsJsonObject();
        if (object.has("type") && object.get("type").getAsString().endsWith("composite") && object.has("models")) {
            List<String> refs = new ArrayList<>();
            for (var model : object.getAsJsonArray("models")) {
                if (model.isJsonObject() && model.getAsJsonObject().has("model")) {
                    refs.add(model.getAsJsonObject().get("model").getAsString());
                }
            }
            for (int i = 1; i < refs.size(); i++) {
                if (!java.util.Objects.equals(displayOf(refs.get(0)), displayOf(refs.get(i)))) {
                    missing.add("item " + item + ": " + refs.get(i) + " drawn with other transforms than " + refs.get(0));
                }
            }
        }
        object.entrySet().forEach(entry -> layers(entry.getValue(), item, missing));
    }

    /** A model's display transforms: its own or its nearest parent's of ours; "vanilla" past them. */
    private static String displayOf(String model) {
        String at = model;
        while (at != null && (at.startsWith(NookCask.MODID + ":") || at.startsWith("nookworks:"))) {
            String text = read("/assets/" + at.substring(0, at.indexOf(':')) + "/models/" + at.substring(at.indexOf(':') + 1) + ".json");
            if (text == null) {
                return "missing " + at;
            }
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("display")) {
                return json.get("display").toString();
            }
            at = json.has("parent") ? json.get("parent").getAsString() : null;
        }
        return "vanilla " + at;
    }

    /** What a box of a model may say of itself (CuboidModelElement, and NeoForge's own). */
    private static final Set<String> BOX_WORDS = Set.of("from", "to", "faces", "rotation", "shade_direction_override", "light_emission", "neoforge_data");

    /**
     * Each face of the model {@code name} (one a blockstate or an item names) names a texture the model, or one it builds
     * on, gives. A model built on vanilla's shapes (a cube, a cross) has its faces there, which this does not read. And
     * each box says only what the game reads: it passes over a word it no longer knows ("shade", gone from 26.3) in silence.
     */
    private static void faces(String name, List<String> missing) {
        Map<String, String> textures = new HashMap<>();
        JsonArray elements = null;
        String at = name;
        while (at != null && (at.startsWith(NookCask.MODID + ":") || at.startsWith("nookworks:"))) {
            String text = read("/assets/" + at.substring(0, at.indexOf(':')) + "/models/" + at.substring(at.indexOf(':') + 1) + ".json");
            if (text == null) {
                return; // missing models are told above
            }
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("textures")) {
                for (var entry : json.getAsJsonObject("textures").entrySet()) {
                    textures.putIfAbsent(entry.getKey(), entry.getValue().getAsString());
                }
            }
            if (elements == null && json.has("elements")) {
                elements = json.getAsJsonArray("elements");
            }
            String parent = json.has("parent") ? json.get("parent").getAsString() : null;
            at = parent == null ? null : parent.contains(":") ? parent : "minecraft:" + parent;
        }
        if (elements == null) {
            return;
        }
        for (var element : elements) {
            for (String word : element.getAsJsonObject().keySet()) {
                if (!BOX_WORDS.contains(word)) {
                    missing.add("\"" + word + "\" in " + name + ", which the game does not read");
                    return;
                }
            }
            JsonObject faces = element.getAsJsonObject().getAsJsonObject("faces");
            for (var face : faces.entrySet()) {
                String ref = face.getValue().getAsJsonObject().get("texture").getAsString();
                String texture = ref;
                for (int hop = 0; texture != null && texture.startsWith("#") && hop < 8; hop++) {
                    texture = textures.get(texture.substring(1));
                }
                if (texture == null) {
                    missing.add("face texture " + ref + " of " + name);
                    return;
                }
            }
        }
    }

    /** Every model a blockstate or an item definition names. */
    private static void collect(String json, Deque<String> models) {
        Matcher m = Pattern.compile("\"model\"\\s*:\\s*\"([a-z0-9_:/]+)\"").matcher(json);
        while (m.find()) {
            String model = m.group(1);
            models.push(model.contains(":") ? model : "minecraft:" + model);
        }
    }

    private static void named(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        for (String lang : LANGS) {
            String text = read("/assets/nookcask/lang/" + lang + ".json");
            if (text == null) {
                missing.add(lang);
                continue;
            }
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            for (Item item : BuiltInRegistries.ITEM) {
                Identifier id = BuiltInRegistries.ITEM.getKey(item);
                if (id.getNamespace().equals(NookCask.MODID) && !json.has(item.getDescriptionId())) {
                    missing.add(lang + " " + item.getDescriptionId());
                }
            }
            for (Block block : BuiltInRegistries.BLOCK) {
                Identifier id = BuiltInRegistries.BLOCK.getKey(block);
                if (id.getNamespace().equals(NookCask.MODID) && !json.has(block.getDescriptionId())) {
                    missing.add(lang + " " + block.getDescriptionId());
                }
            }
            // every liquid a tank or a tooltip names; milk too, which this mod turns on and NeoForge has no such text for
            for (net.minecraft.world.level.material.Fluid fluid : BuiltInRegistries.FLUID) {
                if ((BuiltInRegistries.FLUID.getKey(fluid).getNamespace().equals(NookCask.MODID) || fluid == net.neoforged.neoforge.common.NeoForgeMod.MILK.get())
                        && !(fluid.getDescription().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents name && json.has(name.getKey()))) {
                    missing.add(lang + " " + fluid.getDescription());
                }
            }
            for (String key : new String[] {"itemGroup.nookcask", "effect.nookcask.tipsy", "effect.nookcask.lined_stomach", "effect.nookcask.warmth"}) {
                if (!json.has(key)) {
                    missing.add(lang + " " + key);
                }
            }
        }
        check(helper, missing.isEmpty(), "untranslated: " + missing.subList(0, Math.min(20, missing.size())) + " (" + missing.size() + ")");
        helper.succeed();
    }
}
