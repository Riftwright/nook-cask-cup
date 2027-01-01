package dev.nookcask.drink;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.bar.TeapotBlockEntity;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkParticles;
import dev.nookworks.cooking.PlacedBowlsBlock;
import dev.nookworks.cooking.PlacedBowlsBlockEntity;
import dev.nookworks.cooking.PlateBlockEntity;
import dev.nookworks.cooking.Plating;
import dev.nookworks.cooking.Serving;
import dev.nookworks.cooking.TrayBlockEntity;
import dev.nookworks.decor.SmallThings;
import dev.nookworks.decor.SmallThingsBlockEntity;
import dev.nookworks.decor.TablewareBlock;
import dev.nookworks.decor.TablewareBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;

/**
 * What steams where it stands on a table: a hot drink in a glass, a cup or a Teapot, and - Nookworks' own too, wherever this add-on is -
 * a dish served hot (the user, 2026-12-24: 「その湯気みたいなの、めっちゃいいね。…NWのご飯とか野菜スープのブロックにも湯気が出るように
 * できないかな」): in a bowl set down, on a Plate, on a Wooden Tray, in a set of small things. The client lets the steam go
 * ({@code client/DrinkAir}); this says where from.
 */
public final class Steaming {
    /** The dishes served hot, {@code #nookcask:steaming}: a data pack adds another mod's, or takes one out. */
    public static final TagKey<Item> DISHES = TagKey.create(Registries.ITEM, NookCask.id("steaming"));

    /** How far round a Teapot's spout and the middle of a cup, a bowl and a plate its steam rises, in pixels. */
    private static final double SPOUT = 0.3;
    private static final double CUP = 0.8;
    private static final double BOWL = 1.6;
    private static final double PLATE = 2.6;
    /** The top of a Plate and of a Wooden Tray's board, in pixels: what is on them stands there. */
    private static final double TOP = 1;
    /** How tall a dish is taken to be that says nothing of it ({@link Serving#height}), in pixels: as a bowl. */
    private static final double TALL = 3.9;
    /**
     * How large things are drawn on a tray (its TableLots), against how large each is where it stands by itself: a dish in a bowl
     * alone on it and one of several, a plate alone and one of several.
     */
    private static final double[] BOWL_ON_TRAY = {1.18, 0.8};
    private static final double[] PLATE_ON_TRAY = {1, 0.5};

    /** The middle of a place steam rises from, in the world, and how far round there, in blocks. */
    public record Place(Vec3 at, double round) {}

    private Steaming() {}

    /** Whether {@code drink} steams in a cup. */
    public static boolean hot(@Nullable Fluid drink) {
        Liquid liquid = DrinkLiquids.liquidOf(drink);
        return liquid != null && liquid.hot();
    }

    /** Whether {@code dish} steams on a table. */
    public static boolean hot(ItemStack dish) {
        return dish.is(DISHES);
    }

    /** Every place steam rises from in what {@code set} has standing on its block; none in anything but a table's things. */
    public static List<Place> on(Level level, BlockEntity set) {
        return switch (set) {
            case TablewareBlockEntity cups -> cups(level, cups.getBlockPos());
            case TeapotBlockEntity pot -> hot(pot.contents().getFluid()) ? List.of(new Place(pot.spout(), SPOUT / 16)) : List.of();
            case SmallThingsBlockEntity things -> mixed(level, things);
            case PlacedBowlsBlockEntity bowls -> bowls(bowls);
            case PlateBlockEntity plate -> plate(plate);
            case TrayBlockEntity tray -> tray(tray);
            default -> List.of();
        };
    }

    private static List<Place> cups(Level level, BlockPos pos) {
        List<Place> places = new ArrayList<>();
        for (int place = 0; place < SmallThings.MOST; place++) {
            cup(level, pos, place, places);
        }
        return places;
    }

    private static void cup(Level level, BlockPos pos, int place, List<Place> places) {
        Vec3 mouth = hot(TablewareBlock.liquid(level, pos, place)) ? DrinkParticles.mouth(level, pos, place) : null;
        if (mouth != null) {
            places.add(new Place(mouth, CUP / 16));
        }
    }

    private static List<Place> mixed(Level level, SmallThingsBlockEntity set) {
        List<Place> places = new ArrayList<>();
        double[][] spots = set.spots();
        for (int place = 0; place < spots.length; place++) {
            if (hot(set.thing(place))) {
                Vec3 at = Vec3.atLowerCornerOf(set.getBlockPos()).add(spots[place][0] / 16, tall(set.thing(place)) / 16, spots[place][1] / 16);
                places.add(new Place(at, BOWL / 16));
            } else {
                cup(level, set.getBlockPos(), place, places);
            }
        }
        return places;
    }

    /** One bowl in the middle, or two side by side as whoever set the first one down sees them. */
    private static List<Place> bowls(PlacedBowlsBlockEntity set) {
        List<Place> places = new ArrayList<>();
        int count = set.count();
        for (int i = 0; i < count; i++) {
            if (hot(set.bowl(i))) {
                double x = count == 1 ? 8 : 8 + (i == 0 ? -1 : 1) * PlacedBowlsBlock.APART;
                places.add(new Place(point(set, x, tall(set.bowl(i)), 8), BOWL / 16));
            }
        }
        return places;
    }

    private static List<Place> plate(PlateBlockEntity plate) {
        ItemStack food = plate.food();
        return hot(food) ? List.of(new Place(point(plate, 8, TOP + tall(food), 8), PLATE / 16)) : List.of();
    }

    /** What stands on the tray itself, what lies on a plate on it, and the cups. */
    private static List<Place> tray(TrayBlockEntity tray) {
        List<Place> places = new ArrayList<>();
        List<ItemStack> lots = tray.items();
        float[][] at = Serving.trayPlaces(lots);
        int shared = lots.stream().filter(lot -> !lot.isEmpty()).count() > 1 ? 1 : 0;
        for (int slot = 0; slot < lots.size(); slot++) {
            ItemStack lot = lots.get(slot);
            if (lot.isEmpty() || at[slot] == null) {
                continue;
            }
            boolean onPlate = Plating.isPlate(lot) || Plating.plated(lot);
            ItemStack dish = Plating.isPlate(lot) ? Plating.onPlate(lot) : lot;
            double high;
            double round;
            if (hot(dish)) {
                double size = (onPlate ? PLATE_ON_TRAY : BOWL_ON_TRAY)[shared];
                high = (onPlate ? TOP + tall(dish) : tall(dish)) * size;
                round = (onPlate ? PLATE : BOWL) * size;
            } else if (lot.getItem() instanceof BlockItem cup && cup.getBlock() instanceof TablewareBlock && hot(HandDrinks.in(lot))) {
                high = TablewareBlock.rim(cup.getBlock().defaultBlockState());
                round = CUP;
            } else {
                continue;
            }
            places.add(new Place(point(tray, at[slot][0], TOP + high, at[slot][1]), round / 16));
        }
        return places;
    }

    /** How tall {@code dish} stands, all of it there is, in pixels. */
    private static double tall(ItemStack dish) {
        double height = Serving.of(dish).heightOnPlate(dish.getCount());
        return height > 0 ? height : TALL;
    }

    /** The point {@code x}, {@code y}, {@code z}, in pixels, of a block whose front is to the south, turned as {@code set}'s block is. */
    private static Vec3 point(BlockEntity set, double x, double y, double z) {
        Direction front = set.getBlockState().getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(Direction.SOUTH);
        Direction across = front.getCounterClockWise();
        return Vec3.atLowerCornerOf(set.getBlockPos()).add(0.5 + (across.getStepX() * (x - 8) + front.getStepX() * (z - 8)) / 16, y / 16,
                0.5 + (across.getStepZ() * (x - 8) + front.getStepZ() * (z - 8)) / 16);
    }
}
