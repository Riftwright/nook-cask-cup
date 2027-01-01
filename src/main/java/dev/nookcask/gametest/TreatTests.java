package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.survivalPlayer;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.drink.Cheers;
import dev.nookcask.drink.CheersPose;
import dev.nookcask.drink.HandDrinks;
import dev.nookcask.drink.Treats;
import dev.nookcask.drink.Treats.Owed;
import dev.nookcask.drink.Treats.Treat;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkEffects;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMilk;
import dev.nookcask.registry.DrinkVessels;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.UseItemGoal;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A villager treated to a drink ({@link Treats}; the user, 2026-12-25: 「ふたつともいいよ」): they take it, clink, drink and give the vessel back. */
final class TreatTests {
    /** From the first gulp until the vessel is back. */
    private static final int DONE = HandDrinks.TICKS + 16;

    private TreatTests() {}

    static void register() {
        test("treat_a_villager_takes_a_drink_clinks_and_gives_the_vessel_back", 160, TreatTests::evening);
        test("treat_a_wandering_trader_too_who_stays_for_it", 160, TreatTests::trader);
        test("treat_a_trader_at_their_own_potion_clinks_after_it", 160, TreatTests::potion);
        test("treat_with_nobody_to_clink_with_they_drink_up_alone", 160, TreatTests::alone);
        test("treat_they_come_up_for_a_glass_held_out", 200, TreatTests::comesUp);
        test("treat_milk_takes_every_effect_from_them_too", 100, TreatTests::milk);
        test("treat_in_a_round_nobody_is_left_out", TreatTests::round);
        test("treat_a_vessel_is_never_lost", 100, TreatTests::neverLost);
        test("treat_a_vessel_waits_for_whoever_gave_it_and_can_be_filled_anew", 160, TreatTests::keepsIt);
        test("treat_nobody_who_sells_sleeps_or_is_a_child", TreatTests::notThem);
        test("treat_a_click_with_a_drink_opens_no_trade", TreatTests::noTrade);
        test("treat_what_has_become_dearer_costs_what_it_did", TreatTests::prices);
        test("treat_is_saved_and_told_as_it_is", TreatTests::saved);
    }

    private static ItemStack beer() {
        return HandDrinks.filled(new ItemStack(DrinkVessels.BEER_MUG.get()), DrinkLiquids.fluid(Liquid.BEER));
    }

    private static <T extends LivingEntity> T stand(GameTestHelper helper, T who, double x, double z, float turned) {
        Vec3 at = helper.absoluteVec(new Vec3(x, 2, z));
        who.snapTo(at.x, at.y, at.z, turned, 0);
        who.setYHeadRot(turned);
        who.setYBodyRot(turned);
        who.setOnGround(true);
        return who;
    }

    /** One who holds {@code held}, in survival. */
    private static ServerPlayer player(GameTestHelper helper, List<Component> said, double x, double z, float turned, ItemStack held) {
        ServerPlayer player = stand(helper, survivalPlayer(helper, said), x, z, turned);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player;
    }

    /** A farmer with something to sell, or a wandering trader. */
    private static <T extends AbstractVillager> T guest(GameTestHelper helper, EntityType<T> type, double x, double z, float turned) {
        T guest = stand(helper, type.create(helper.getLevel(), EntitySpawnReason.COMMAND), x, z, turned);
        if (guest instanceof Villager villager) {
            villager.setVillagerData(villager.getVillagerData().withProfession(helper.getLevel().registryAccess(), VillagerProfession.FARMER));
            villager.setVillagerXp(10); // so that it stays one without a composter
        } else if (guest instanceof WanderingTrader trader) {
            trader.setDespawnDelay(10_000);
        }
        helper.getLevel().addFreshEntity(guest);
        DrinkGameTests.afterTest(helper, guest::discard);
        return guest;
    }

    /** A floor with a wall round it, over which nobody walks. */
    private static void room(GameTestHelper helper) {
        for (int i = 0; i < 49; i++) {
            helper.setBlock(i % 7, 1, i / 7, Blocks.STONE);
            if (i % 7 == 0 || i % 7 == 6 || i / 7 == 0 || i / 7 == 6) {
                helper.setBlock(i % 7, 2, i / 7, Blocks.GLASS);
                helper.setBlock(i % 7, 3, i / 7, Blocks.GLASS);
            }
        }
    }

    private static @Nullable Treat treat(AbstractVillager villager) {
        return villager.getExistingDataOrNull(DrinkEffects.TREAT);
    }

    private static @Nullable List<Owed> owed(AbstractVillager villager) {
        return villager.getExistingDataOrNull(DrinkEffects.OWED);
    }

    /** What lies about in the room, and is taken away. */
    private static List<ItemStack> swept(GameTestHelper helper) {
        List<ItemStack> all = new ArrayList<>();
        Vec3 middle = helper.absoluteVec(new Vec3(3.5, 3, 3.5));
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, AABB.ofSize(middle, 10, 8, 10))) {
            all.add(item.getItem().copy());
            item.discard();
        }
        return all;
    }

    private static boolean is(List<ItemStack> all, ItemStack... what) {
        if (all.size() != what.length) {
            return false;
        }
        for (int i = 0; i < what.length; i++) {
            if (!ItemStack.matches(all.get(i), what[i])) {
                return false;
            }
        }
        return true;
    }

    private static String last(List<Component> said) {
        return !said.isEmpty() && said.getLast().getContents() instanceof TranslatableContents line ? line.getKey().replace("message.nookcask.cheers.", "") : "";
    }

    private static boolean cheered(GameTestHelper helper, ServerPlayer player) {
        var advancement = helper.getLevel().getServer().getAdvancements().get(NookCask.id("cheers"));
        check(helper, advancement != null, "no advancement for it");
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void evening(GameTestHelper helper) {
        together(helper, guest(helper, EntityTypes.VILLAGER, 3.5, 4.5, 90), new ItemStack(DrinkBottling.BOTTLED_BEER.get(), 3),
                new ItemStack(DrinkBottling.EMPTY_BEER_BOTTLE.get()), drunk -> check(helper, drunk.hasEffect(MobEffects.ABSORPTION), "it does to them what it does to anyone"));
    }

    private static void trader(GameTestHelper helper) {
        WanderingTrader trader = guest(helper, EntityTypes.WANDERING_TRADER, 3.5, 4.5, 90);
        trader.setWanderTarget(helper.absolutePos(new net.minecraft.core.BlockPos(5, 2, 5)));
        ItemStack left = new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get());
        left.set(DrinkBottling.SERVINGS.get(), 2);
        together(helper, trader, new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get(), 3), left,
                drunk -> check(helper, drunk.hasEffect(MobEffects.REGENERATION), "it does to them what it does to anyone"));
    }

    /** As it gets dark a trader drinks a potion and is seen no more, and milk as it gets light: a glass held out to them waits for that. */
    private static void potion(GameTestHelper helper) {
        room(helper);
        WanderingTrader trader = guest(helper, EntityTypes.WANDERING_TRADER, 3.5, 4.5, 180);
        ServerPlayer player = player(helper, new ArrayList<>(), 3.5, 2.5, 0, beer());
        trader.setData(DrinkEffects.TREAT, new Treat(beer(), Optional.of(player.getUUID()), helper.getLevel().getGameTime() + Treats.WAITS, false));
        trader.goalSelector.getAvailableGoals().stream().filter(goal -> goal.getGoal() instanceof UseItemGoal<?>).findFirst().orElseThrow().start();
        check(helper, trader.getUseItem().is(Items.POTION), "they are at their potion: " + trader.getUseItem());
        Cheers.raise(player, trader, InteractionHand.MAIN_HAND);
        check(helper, Cheers.offers(player) == trader && !Cheers.clinks(player), "the glass is held out to them, and does not ring yet");
        helper.onEachTick(() -> {
            if (!Cheers.clinks(trader)) {
                boolean drinks = trader.isUsingItem();
                Cheers.tick(player);
                check(helper, !drinks || !Cheers.clinks(trader), "nor while they drink: " + trader.getUseItem());
            }
        });
        helper.succeedWhen(() -> check(helper, Cheers.clinks(player) && Cheers.clinks(trader), "it rings when they have drunk: " + trader.getUseItem()));
    }

    /** {@code guest} is treated to one of {@code drinks}, clinks with the next, drinks up and throws {@code left} back. */
    private static void together(GameTestHelper helper, AbstractVillager guest, ItemStack drinks, ItemStack left, Consumer<AbstractVillager> drunk) {
        room(helper);
        List<Component> said = new ArrayList<>();
        ServerPlayer player = player(helper, said, 3.5, 2.5, 0, drinks);
        ItemStack one = drinks.copyWithCount(1);
        Cheers.raise(player, guest, InteractionHand.MAIN_HAND);
        check(helper, player.getMainHandItem().getCount() == 2 && ItemStack.matches(Treats.glass(guest), one), "they take one: " + Treats.glass(guest));
        check(helper, treat(guest).giver().equals(Optional.of(player.getUUID())) && treat(guest).drinks() == helper.getLevel().getGameTime() + Treats.WAITS,
                "and wait with it, for a minute: " + treat(guest));
        check(helper, !Cheers.clinks(player) && Cheers.offers(player) == null && !cheered(helper, player) && said.isEmpty(), "that is no toast yet, and nothing is said: " + said);
        check(helper, guest.getMainHandItem().isEmpty(), "their own hands stay as they are: a trade shows its goods there");
        Vec3 stood = guest.position();
        helper.runAfterDelay(20, () -> {
            check(helper, guest.position().distanceTo(stood) < 0.6, "they stay where they are: " + guest.position().distanceTo(stood));
            check(helper, Math.abs(net.minecraft.util.Mth.wrapDegrees(guest.getYHeadRot() - 180)) < 30, "and look to whoever gave it: " + guest.getYHeadRot());
            Cheers.raise(player, guest, InteractionHand.MAIN_HAND);
            check(helper, Cheers.clinks(player) && Cheers.clinks(guest) && player.getMainHandItem().getCount() == 2, "the next is clinked with theirs: " + guest.getUseItem());
            check(helper, cheered(helper, player), "which is the advancement");
        });
        helper.runAfterDelay(20 + CheersPose.STAY + HandDrinks.TICKS / 2, () -> check(helper, Treats.drinks(guest) && Treats.glass(guest).isEmpty()
                && !guest.hasEffect(MobEffects.ABSORPTION), "then they drink: " + treat(guest)));
        helper.runAfterDelay(20 + CheersPose.STAY + DONE, () -> {
            drunk.accept(guest);
            check(helper, treat(guest) == null, "and hold nothing any more: " + treat(guest));
            List<ItemStack> thrown = swept(helper);
            check(helper, is(thrown, left), "the vessel is thrown back: " + thrown);
            helper.succeed();
        });
    }

    private static void alone(GameTestHelper helper) {
        room(helper);
        Villager villager = guest(helper, EntityTypes.VILLAGER, 3.5, 4.5, 180);
        ServerPlayer player = player(helper, new ArrayList<>(), 3.5, 2.5, 0, beer());
        Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
        check(helper, player.getMainHandItem().isEmpty(), "it is theirs");
        villager.setData(DrinkEffects.TREAT, new Treat(treat(villager).glass(), treat(villager).giver(), helper.getLevel().getGameTime() + 5, false)); // the minute nearly over
        helper.runAfterDelay(5 + DONE, () -> {
            check(helper, villager.hasEffect(MobEffects.ABSORPTION) && treat(villager) == null, "they drink up alone");
            List<ItemStack> thrown = swept(helper);
            check(helper, is(thrown, HandDrinks.emptied(beer())), "and give the mug back: " + thrown);
            helper.succeed();
        });
    }

    /** A mug of milk does to them what it does to anyone: it takes every effect, good or bad (a review, 2026-12-26: it did nothing). */
    private static void milk(GameTestHelper helper) {
        room(helper);
        ItemStack milk = HandDrinks.filled(new ItemStack(DrinkVessels.BEER_MUG.get()), DrinkMilk.fluid());
        ServerPlayer player = player(helper, new ArrayList<>(), 3.5, 2.5, 0, milk.copyWithCount(2));
        for (AbstractVillager guest : List.of(guest(helper, EntityTypes.VILLAGER, 2.5, 3.5, 180), guest(helper, EntityTypes.WANDERING_TRADER, 4.5, 3.5, 180))) {
            guest.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 10_000));
            guest.addEffect(new MobEffectInstance(MobEffects.GLOWING, 10_000));
            Cheers.raise(player, guest, InteractionHand.MAIN_HAND);
            check(helper, ItemStack.matches(Treats.glass(guest), milk), "they take it: " + Treats.glass(guest));
            guest.setData(DrinkEffects.TREAT, new Treat(milk, Optional.of(player.getUUID()), helper.getLevel().getGameTime() + 5, false));
            helper.runAfterDelay(5 + HandDrinks.TICKS / 2, () -> check(helper, guest.getActiveEffects().size() == 2, "not before they have drunk"));
            helper.runAfterDelay(5 + DONE, () -> check(helper, guest.getActiveEffects().isEmpty(), "every effect is gone: " + guest.getActiveEffects()));
        }
        helper.runAfterDelay(6 + DONE, () -> {
            List<ItemStack> thrown = swept(helper);
            check(helper, is(thrown, HandDrinks.emptied(milk), HandDrinks.emptied(milk)) || is(thrown, HandDrinks.emptied(milk).copyWithCount(2)), "and the mugs are thrown back: " + thrown);
            helper.succeed();
        });
    }

    /** Four round a player who treated them, whom each looks to, whichever of them is clinked with first. */
    private static void round(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, new ArrayList<>(), 3.5, 4.4, 0, beer());
        for (int first = 0; first < 4; first++) {
            List<Villager> round = new ArrayList<>();
            for (int i = 1; i < 5; i++) {
                double x = 3.5 + 0.9 * Math.sin(Math.TAU * i / 5), z = 3.5 + 0.9 * Math.cos(Math.TAU * i / 5);
                Villager villager = guest(helper, EntityTypes.VILLAGER, x, z, CheersPose.turnedTo(helper.absoluteVec(new Vec3(x, 2, z)), player.position()));
                villager.setData(DrinkEffects.TREAT, new Treat(beer(), Optional.of(player.getUUID()), helper.getLevel().getGameTime() + 100, false));
                round.add(villager);
            }
            stand(helper, player, 3.5, 4.4, CheersPose.turnedTo(player.position(), round.get(first).position()));
            Cheers.raise(player, round.get(first), InteractionHand.MAIN_HAND);
            check(helper, Cheers.clinks(player), "no clink with number " + first);
            for (Villager villager : round) {
                check(helper, Cheers.clinks(villager), "number " + round.indexOf(villager) + " is left out as number " + first + " is clinked with");
                villager.discard();
            }
            player.removeData(DrinkEffects.CHEERS);
        }
        helper.succeed();
    }

    private static void comesUp(GameTestHelper helper) {
        room(helper);
        Villager villager = guest(helper, EntityTypes.VILLAGER, 3.5, 5.3, 180);
        List<Component> said = new ArrayList<>();
        ServerPlayer player = player(helper, said, 3.5, 1.7, 0, beer());
        villager.setData(DrinkEffects.TREAT, new Treat(beer(), Optional.of(player.getUUID()), helper.getLevel().getGameTime() + Treats.WAITS, false));
        Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
        check(helper, Cheers.offers(player) == villager && !Cheers.clinks(player), "too far off to clink");
        check(helper, said.isEmpty(), "but it is not for the player to come closer: " + said);
        helper.onEachTick(() -> Cheers.tick(player));
        helper.succeedWhen(() -> check(helper, Cheers.clinks(player) && Cheers.clinks(villager) && villager.distanceTo(player) < 2.6, "they come up for it: "
                + villager.distanceTo(player)));
    }

    private static void neverLost(GameTestHelper helper) {
        room(helper);
        ServerLevel level = helper.getLevel();
        Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        List<Consumer<Villager>> ends = List.of(villager -> villager.hurtServer(level, level.damageSources().magic(), 1000), villager -> villager.kill(level),
                villager -> check(helper, zombie.convertVillagerToZombieVillager(level, villager), "it is a zombie now"));
        for (int i = 0; i < ends.size(); i++) {
            for (boolean drunk : new boolean[] {false, true}) {
                Villager villager = guest(helper, EntityTypes.VILLAGER, 3.5, 3.5, 0);
                ItemStack held = drunk ? HandDrinks.emptied(beer()) : beer();
                villager.setData(DrinkEffects.TREAT, new Treat(held, Optional.empty(), level.getGameTime() + 100, drunk));
                villager.setData(DrinkEffects.OWED, List.of(new Owed(whisky(), UUID.randomUUID())));
                ends.get(i).accept(villager);
                List<ItemStack> dropped = swept(helper);
                check(helper, is(dropped, held, whisky()), "whatever becomes of them, the mug is left, and what they kept for another: " + i + ", " + dropped);
            }
        }
        level.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.ZombieVillager.class, AABB.ofSize(helper.absoluteVec(new Vec3(3.5, 3, 3.5)), 8, 6, 8))
                .forEach(net.minecraft.world.entity.Entity::discard);
        WanderingTrader trader = guest(helper, EntityTypes.WANDERING_TRADER, 3.5, 3.5, 0);
        trader.setData(DrinkEffects.TREAT, new Treat(beer(), Optional.empty(), level.getGameTime() + 100, false));
        trader.setData(DrinkEffects.OWED, List.of(new Owed(whisky(), UUID.randomUUID())));
        trader.setDespawnDelay(5);
        WanderingTrader other = guest(helper, EntityTypes.WANDERING_TRADER, 2.5, 3.5, 0);
        other.setData(DrinkEffects.OWED, List.of(new Owed(HandDrinks.emptied(beer()), UUID.randomUUID())));
        other.setDespawnDelay(5);
        helper.runAfterDelay(10, () -> {
            List<ItemStack> dropped = swept(helper);
            check(helper, trader.isRemoved() && other.isRemoved() && dropped.size() == 3 && dropped.stream().anyMatch(one -> ItemStack.matches(one, beer()))
                    && dropped.stream().anyMatch(one -> ItemStack.matches(one, whisky())) && dropped.stream().anyMatch(one -> ItemStack.matches(one, HandDrinks.emptied(beer()))),
                    "a trader who goes leaves it all: " + dropped);
            helper.succeed();
        });
    }

    private static ItemStack whisky() {
        return new ItemStack(DrinkBottling.BOTTLED_WHISKY.get());
    }

    private static void keepsIt(GameTestHelper helper) {
        room(helper);
        Villager villager = guest(helper, EntityTypes.VILLAGER, 3.5, 3.5, 180);
        long now = helper.getLevel().getGameTime();
        ServerPlayer owner = player(helper, new ArrayList<>(), 3.5, -20, 0, ItemStack.EMPTY);
        ItemStack left = new ItemStack(DrinkBottling.BOTTLED_RED_WINE.get());
        left.set(DrinkBottling.SERVINGS.get(), 2);
        villager.setData(DrinkEffects.TREAT, new Treat(left, Optional.of(owner.getUUID()), now - 200, true));
        helper.runAfterDelay(10, () -> {
            check(helper, treat(villager) != null && swept(helper).isEmpty(), "whoever gave it is away: they keep the bottle");
            check(helper, Cheers.hand(villager) == null, "there is nothing in it to clink with");
            ServerPlayer player = player(helper, new ArrayList<>(), 3.5, 2.2, 0, whisky());
            Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
            check(helper, Treats.glass(villager).is(DrinkBottling.BOTTLED_WHISKY.get()), "somebody else can treat them");
            check(helper, swept(helper).isEmpty() && owed(villager).size() == 1, "and is not given the wine, which is not theirs: " + owed(villager));
            villager.setData(DrinkEffects.TREAT, new Treat(HandDrinks.emptied(beer()), Optional.of(player.getUUID()), now - 200, true));
            player.setItemInHand(InteractionHand.MAIN_HAND, whisky());
            Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
            List<ItemStack> thrown = swept(helper);
            check(helper, is(thrown, HandDrinks.emptied(beer())) && owed(villager).size() == 1, "but a mug of their own, for the next: " + thrown);
            stand(helper, owner, 2.5, 2.2, 0);
            helper.runAfterDelay(2, () -> {
                List<ItemStack> wine = swept(helper);
                check(helper, is(wine, left) && owed(villager) == null && Treats.glass(villager).is(DrinkBottling.BOTTLED_WHISKY.get()),
                        "back again, its owner is thrown the wine, with what is left in it, while they wait with the whisky: " + wine);
                stand(helper, owner, 3.5, -20, 0);
                // too many of those who never came back: the oldest goes to whoever treats them now
                List<Owed> many = new ArrayList<>();
                for (int i = 0; i < 8; i++) {
                    many.add(new Owed(i == 0 ? left : HandDrinks.emptied(beer()), UUID.randomUUID()));
                }
                villager.setData(DrinkEffects.OWED, many);
                villager.setData(DrinkEffects.TREAT, new Treat(HandDrinks.emptied(beer()), Optional.of(owner.getUUID()), now - 200, true));
                player.setItemInHand(InteractionHand.MAIN_HAND, whisky());
                Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
                List<ItemStack> oldest = swept(helper);
                check(helper, is(oldest, left) && owed(villager).size() == 8 && owed(villager).getLast().whose().equals(owner.getUUID()), "eight they keep: " + oldest);
                villager.removeData(DrinkEffects.OWED);
            });
        });
        helper.runAfterDelay(15, () -> {
            ServerPlayer player = player(helper, new ArrayList<>(), 3.5, 2.2, 0, ItemStack.EMPTY);
            // by a clock that went back - another world's - they would wait for ever
            villager.setData(DrinkEffects.TREAT, new Treat(beer(), Optional.of(player.getUUID()), helper.getLevel().getGameTime() + 1_000_000, false));
            helper.runAfterDelay(3, () -> {
                check(helper, treat(villager).drinks() <= helper.getLevel().getGameTime() + Treats.WAITS, "nobody waits longer than a minute: " + treat(villager));
                villager.setData(DrinkEffects.TREAT, new Treat(HandDrinks.emptied(beer()), Optional.of(player.getUUID()), helper.getLevel().getGameTime() - 200, true));
                stand(helper, player, 3.5, -1.5, 0); // near, on the other side of the wall
            });
            helper.runAfterDelay(20, () -> {
                check(helper, treat(villager) != null && swept(helper).isEmpty(), "it is not thrown at a wall");
                stand(helper, player, 3.5, 2.2, 0);
            });
            helper.runAfterDelay(25, () -> {
                List<ItemStack> back = swept(helper);
                check(helper, treat(villager) == null && is(back, HandDrinks.emptied(beer())), "but as soon as they see who gave it: " + back);
                helper.succeed();
            });
        });
    }

    private static void notThem(GameTestHelper helper) {
        room(helper);
        List<Component> said = new ArrayList<>();
        ServerPlayer player = player(helper, said, 3.5, 2.5, 0, ItemStack.EMPTY);
        ItemStack whisky = new ItemStack(DrinkBottling.BOTTLED_WHISKY.get());
        List<Consumer<Villager>> wrong = List.of(villager -> villager.setBaby(true), villager -> villager.setSleepingPos(villager.blockPosition()),
                villager -> villager.getOffers().add(new MerchantOffer(new ItemCost(DrinkBottling.BOTTLED_WHISKY.get()), new ItemStack(Items.EMERALD), 9, 1, 0.05F)),
                villager -> villager.setTradingPlayer(survivalPlayer(helper, new ArrayList<>())));
        for (int i = 0; i < wrong.size(); i++) {
            Villager villager = guest(helper, EntityTypes.VILLAGER, 3.5, 4.5, 180);
            wrong.get(i).accept(villager);
            player.setItemInHand(InteractionHand.MAIN_HAND, whisky.copy());
            Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
            check(helper, ItemStack.matches(player.getMainHandItem(), whisky) && treat(villager) == null, "a child, one asleep, one who buys whisky, one with a customer: " + i);
            villager.setTradingPlayer(null);
            villager.discard();
        }
        check(helper, said.size() == 1 && last(said).equals("trading"), "only of the last is anything said: " + said);
        Villager villager = guest(helper, EntityTypes.VILLAGER, 3.5, 4.5, 180);
        for (ItemStack nothing : List.of(HandDrinks.emptied(beer()), new ItemStack(DrinkBottling.EMPTY_SPIRITS_BOTTLE.get()), new ItemStack(Items.BREAD))) {
            player.setItemInHand(InteractionHand.MAIN_HAND, nothing);
            Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
            check(helper, treat(villager) == null, "nor with " + nothing);
        }
        Villager buys = guest(helper, EntityTypes.VILLAGER, 3.5, 4.5, 180);
        buys.getOffers().add(new MerchantOffer(new ItemCost(DrinkBottling.BOTTLED_WHISKY.get()), new ItemStack(Items.EMERALD), 9, 1, 0.05F));
        buys.setData(DrinkEffects.TREAT, new Treat(beer(), Optional.empty(), helper.getLevel().getGameTime() + 100, false));
        player.setItemInHand(InteractionHand.MAIN_HAND, whisky.copy());
        Cheers.raise(player, buys, InteractionHand.MAIN_HAND);
        check(helper, !Cheers.clinks(player) && Cheers.offers(player) == null, "one who buys whisky is not clinked with either, whisky in hand");
        buys.discard();
        player.setItemInHand(InteractionHand.MAIN_HAND, beer());
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
        check(helper, Cheers.hand(villager) == InteractionHand.MAIN_HAND && ItemStack.matches(player.getMainHandItem(), beer()), "in creative one keeps one's own");
        helper.succeed();
    }

    /** Every hand and whatever is in it, by the way a click takes on the server. */
    private static void noTrade(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, new ArrayList<>(), 3.5, 2.5, 0, ItemStack.EMPTY);
        Villager villager = guest(helper, EntityTypes.VILLAGER, 3.5, 4.5, 180);
        ItemStack bread = new ItemStack(Items.BREAD);
        record Click(ItemStack main, ItemStack off, boolean theirs, boolean sneaking, boolean buys, boolean trades) {}
        List<Click> clicks = List.of(new Click(ItemStack.EMPTY, ItemStack.EMPTY, false, false, false, true), new Click(bread, ItemStack.EMPTY, true, false, false, true),
                new Click(HandDrinks.emptied(beer()), ItemStack.EMPTY, false, false, false, true), new Click(beer(), ItemStack.EMPTY, false, false, false, false),
                new Click(beer(), ItemStack.EMPTY, true, false, false, false), new Click(beer(), ItemStack.EMPTY, false, false, true, true),
                new Click(bread, beer(), false, false, false, true), new Click(bread, beer(), true, false, false, false),
                new Click(beer(), ItemStack.EMPTY, true, true, false, false), new Click(ItemStack.EMPTY, ItemStack.EMPTY, true, true, false, false));
        for (int i = 0; i < clicks.size(); i++) {
            Click click = clicks.get(i);
            player.setItemInHand(InteractionHand.MAIN_HAND, click.main);
            player.setItemInHand(InteractionHand.OFF_HAND, click.off);
            player.setShiftKeyDown(click.sneaking);
            villager.setOffers(new MerchantOffers());
            villager.getOffers().add(new MerchantOffer(new ItemCost(click.buys ? DrinkVessels.BEER_MUG.get() : Items.WHEAT), new ItemStack(Items.EMERALD), 9, 1, 0.05F));
            villager.removeData(DrinkEffects.TREAT);
            if (click.theirs) {
                villager.setData(DrinkEffects.TREAT, new Treat(beer(), Optional.empty(), helper.getLevel().getGameTime() + 100, false));
            }
            player.interactOn(villager, InteractionHand.MAIN_HAND, villager.position());
            check(helper, villager.isTrading() == click.trades, "click " + i + ": a trade is " + (click.trades ? "" : "not ") + "opened");
            check(helper, ItemStack.matches(player.getMainHandItem(), click.main), "and nothing given away by it");
            player.closeContainer();
            villager.setTradingPlayer(null);
        }
        // the button held on after the glasses rang: they drink, whichever hand one's own drink is in
        player.setShiftKeyDown(false);
        villager.setData(DrinkEffects.TREAT, new Treat(beer(), Optional.empty(), helper.getLevel().getGameTime() - 2, false));
        for (List<ItemStack> hands : List.of(List.of(beer(), ItemStack.EMPTY), List.of(ItemStack.EMPTY, beer()), List.of(bread, beer()))) {
            player.setItemInHand(InteractionHand.MAIN_HAND, hands.getFirst());
            player.setItemInHand(InteractionHand.OFF_HAND, hands.getLast());
            player.interactOn(villager, InteractionHand.MAIN_HAND, villager.position());
            check(helper, !villager.isTrading(), "no trade is opened while they drink, by one with " + hands);
        }
        helper.succeed();
    }

    /** Much sold, and a grudge: a drink makes up for both, and for nothing else (the user, 2026-12-26: 「安くするよりも、「高くなったものを戻す」方が嬉しいな」). */
    private static void prices(GameTestHelper helper) {
        room(helper);
        ServerPlayer player = player(helper, new ArrayList<>(), 3.5, 2.5, 0, ItemStack.EMPTY);
        ServerPlayer other = player(helper, new ArrayList<>(), 2.5, 2.5, 0, ItemStack.EMPTY);
        Villager villager = guest(helper, EntityTypes.VILLAGER, 3.5, 4.5, 180);
        villager.setOffers(new MerchantOffers());
        for (int demand : new int[] {24, 0, -24}) {
            villager.getOffers().add(new MerchantOffer(new ItemCost(Items.WHEAT, 20), Optional.empty(), new ItemStack(Items.EMERALD), 5, 16, 1, 0.05F, demand));
        }
        for (ServerPlayer hit : List.of(player, other)) { // both have hit them, and one was killed, as they heard; and there is a good word for both
            villager.getGossips().add(hit.getUUID(), GossipType.MINOR_NEGATIVE, 100);
            villager.getGossips().add(hit.getUUID(), GossipType.MAJOR_NEGATIVE, 20);
            villager.getGossips().add(hit.getUUID(), GossipType.MINOR_POSITIVE, 25);
        }
        check(helper, asks(helper, player, villager).equals(List.of(53, 29, 29)), "dear, for both reasons: " + asks(helper, player, villager));
        ItemStack water = HandDrinks.filled(new ItemStack(DrinkVessels.BEER_MUG.get()), net.minecraft.world.level.material.Fluids.WATER);
        player.setItemInHand(InteractionHand.MAIN_HAND, water.copy());
        Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
        check(helper, ItemStack.matches(Treats.glass(villager), water) && player.getMainHandItem().isEmpty() && Cheers.hand(villager) == InteractionHand.MAIN_HAND,
                "water they take too, and clink with");
        check(helper, asks(helper, player, villager).equals(List.of(53, 29, 29)), "but that makes up for nothing: " + asks(helper, player, villager));
        villager.removeData(DrinkEffects.TREAT);
        player.setItemInHand(InteractionHand.MAIN_HAND, beer());
        Cheers.raise(player, villager, InteractionHand.MAIN_HAND);
        check(helper, ItemStack.matches(Treats.glass(villager), beer()) && player.getMainHandItem().isEmpty(), "treated to a beer");
        check(helper, asks(helper, player, villager).equals(List.of(19, 19, 19)), "at the old price, less the one of a good word: " + asks(helper, player, villager));
        check(helper, villager.getOffers().stream().map(MerchantOffer::getDemand).toList().equals(List.of(0, 0, -24)), "what sells badly keeps its margin");
        check(helper, villager.getOffers().stream().allMatch(offer -> offer.getUses() == 5), "and nothing is there again that was sold");
        other.setItemInHand(InteractionHand.MAIN_HAND, beer());
        Cheers.raise(other, villager, InteractionHand.MAIN_HAND);
        check(helper, Cheers.clinks(other), "the other clinks with them");
        other.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(helper, asks(helper, other, villager).equals(List.of(29, 29, 29)), "but it was not theirs, and nothing is forgiven them: " + asks(helper, other, villager));
        helper.succeed();
    }

    /** What {@code villager} asks {@code player}, whose hands are empty, for each trade. */
    private static List<Integer> asks(GameTestHelper helper, ServerPlayer player, Villager villager) {
        player.interactOn(villager, InteractionHand.MAIN_HAND, villager.position());
        check(helper, player.containerMenu instanceof MerchantMenu, "no trade is opened");
        List<Integer> asks = villager.getOffers().stream().map(offer -> offer.getCostA().getCount()).toList();
        player.closeContainer();
        villager.setTradingPlayer(null);
        return asks;
    }

    private static void saved(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (Treat treat : List.of(new Treat(beer(), Optional.of(UUID.randomUUID()), 123_456_789_012L, false), new Treat(HandDrinks.emptied(beer()), Optional.empty(), 7, true))) {
            var ops = registries.createSerializationContext(NbtOps.INSTANCE);
            Treat read = Treat.CODEC.codec().parse(ops, Treat.CODEC.codec().encodeStart(ops, treat).getOrThrow()).getOrThrow();
            check(helper, same(read, treat) && read.giver().equals(treat.giver()), "saved as it is: " + read);
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            Treat.STREAM_CODEC.encode(buffer, treat);
            Treat told = Treat.STREAM_CODEC.decode(buffer);
            check(helper, same(told, treat) && told.giver().isEmpty() && !buffer.isReadable(), "told as it is, but for by whom: " + told);
            buffer.release();
        }
        Villager villager = guest(helper, EntityTypes.VILLAGER, 3.5, 4.5, 180);
        villager.setData(DrinkEffects.TREAT, new Treat(beer(), Optional.empty(), 50, false));
        Owed kept = new Owed(whisky(), UUID.randomUUID());
        villager.setData(DrinkEffects.OWED, List.of(kept));
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, registries);
        villager.saveWithoutId(out);
        check(helper, out.buildResult().toString().contains("nookcask:treat"), "and kept with the villager");
        Villager again = EntityTypes.VILLAGER.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        again.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registries, out.buildResult()));
        check(helper, same(treat(again), treat(villager)) && owed(again).size() == 1 && owed(again).getFirst().whose().equals(kept.whose())
                && ItemStack.matches(owed(again).getFirst().vessel(), kept.vessel()), "who has it all again: " + treat(again) + ", " + owed(again));
        again.discard();
        helper.succeed();
    }

    private static boolean same(Treat one, Treat other) {
        return ItemStack.matches(one.glass(), other.glass()) && one.drinks() == other.drinks() && one.drunk() == other.drunk();
    }
}
