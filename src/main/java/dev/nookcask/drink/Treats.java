package dev.nookcask.drink;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.liquid.Liquid;
import dev.nookcask.mixin.MerchantOfferAccessor;
import dev.nookcask.registry.DrinkEffects;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookcask.registry.DrinkMilk;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * A villager treated to a drink (the user, 2026-12-25: 「ふたつともいいよ」, of 「村人に一杯おごると、グラスを手に持って乾杯の相手をしてくれる」 -
 * so that one who plays alone has somebody to clink with): a drink used on a grown villager or a wandering trader is theirs. They
 * hold it before them ({@link FoldedArms}), turn to whoever gave it and stay by; a second glass is clinked with theirs
 * ({@link Cheers}), and they come up for it. Then they drink up - alone, if nobody clinks with them for a minute -, with what the
 * drink does to anyone, and throw the empty vessel back - to whoever gave it, for whom they keep it while they are away, though
 * another may treat them meanwhile ({@link Owed}).
 * <p>
 * It is kept beside what they hold otherwise, which the game shows and takes away as it likes (the goods of a trade), saved with
 * them, and dropped where they die, turn into something else or leave the world.
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class Treats {
    /** Ticks they wait with a full glass for somebody to clink with. */
    public static final int WAITS = 1200;
    /** Ticks after the last gulp until they give the vessel back. */
    static final int AFTER = 12;
    /** How near whoever gave it has to be for them to stand by, and to throw it back. */
    private static final int NEAR = 8;
    /** How many vessels they keep for those who are away. */
    private static final int KEEPS = 8;
    /** How near they come to a glass held out to them: as far as they reach with no room for a step. */
    private static final double BESIDE = 1.6;
    private static final float WALKS = 0.5F;

    private Treats() {}

    /**
     * What a villager has been treated to.
     *
     * @param giver  by whom, to whom the vessel goes back
     * @param drinks the game time from which they drink, or drank, {@link HandDrinks#TICKS} long
     * @param drunk  whether they have: what is in the vessel then is not theirs
     */
    public record Treat(ItemStack glass, Optional<UUID> giver, long drinks, boolean drunk) {
        public static final Treat NONE = new Treat(ItemStack.EMPTY, Optional.empty(), 0, true);
        public static final MapCodec<Treat> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ItemStack.OPTIONAL_CODEC.fieldOf("glass").forGetter(Treat::glass),
                UUIDUtil.CODEC.optionalFieldOf("giver").forGetter(Treat::giver),
                Codec.LONG.optionalFieldOf("drinks", 0L).forGetter(Treat::drinks),
                Codec.BOOL.optionalFieldOf("drunk", false).forGetter(Treat::drunk)).apply(instance, Treat::new));
        /** For whoever sees them: not by whom. */
        public static final StreamCodec<RegistryFriendlyByteBuf, Treat> STREAM_CODEC = StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, Treat::glass,
                ByteBufCodecs.VAR_LONG, Treat::drinks, ByteBufCodecs.BOOL, Treat::drunk, (glass, drinks, drunk) -> new Treat(glass, Optional.empty(), drinks, drunk));

        private Treat at(long drinks) {
            return new Treat(this.glass, this.giver, drinks, this.drunk);
        }
    }

    /**
     * A vessel a villager has of one who was away when another treated them: a bottle has glasses left in it, and went to whoever
     * came next (a review, 2026-12-26).
     */
    public record Owed(ItemStack vessel, UUID whose) {
        public static final MapCodec<List<Owed>> CODEC = RecordCodecBuilder.<Owed>create(instance -> instance.group(
                ItemStack.CODEC.fieldOf("vessel").forGetter(Owed::vessel),
                UUIDUtil.CODEC.fieldOf("whose").forGetter(Owed::whose)).apply(instance, Owed::new)).listOf().fieldOf("vessels");
    }

    /** {@code who}, if they are one to treat: a villager or a wandering trader, grown up and awake; null for anyone else. */
    public static @Nullable AbstractVillager guest(@Nullable Entity who) {
        return (who instanceof Villager || who instanceof WanderingTrader) && who instanceof AbstractVillager villager && villager.isAlive()
                && !villager.isBaby() && !villager.isSleeping() ? villager : null;
    }

    private static @Nullable Treat of(AbstractVillager villager) {
        return villager.getExistingDataOrNull(DrinkEffects.TREAT);
    }

    /** The full glass {@code villager} waits with; nothing once they drink from it. */
    public static ItemStack glass(AbstractVillager villager) {
        Treat treat = of(villager);
        return treat == null || treat.drunk || villager.level().getGameTime() >= treat.drinks ? ItemStack.EMPTY : treat.glass;
    }

    /** Whether {@code villager} is drinking up. */
    public static boolean drinks(AbstractVillager villager) {
        Treat treat = of(villager);
        return treat != null && !treat.drunk && villager.level().getGameTime() >= treat.drinks;
    }

    /**
     * {@code villager} takes one of what {@code player} has in {@code hand}, a drink; a vessel of the player's that they still have
     * goes back to them for it. False if they have a full one, which can be clinked with.
     */
    static boolean treat(ServerPlayer player, AbstractVillager villager, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (sells(villager, stack)) {
            return true; // the click has opened that
        }
        Treat had = of(villager);
        if (had != null && !had.drunk) {
            return drinks(villager);
        }
        if (villager.isTrading()) {
            Cheers.say(player, Component.translatable("message.nookcask.cheers.trading", villager.getDisplayName()));
            return true;
        }
        ServerLevel level = player.level();
        if (had != null) {
            putAway(villager, had, player);
        }
        villager.setData(DrinkEffects.TREAT, new Treat(stack.copyWithCount(1), Optional.of(player.getUUID()), level.getGameTime() + WAITS, false));
        if (Cheers.drink(stack) != Fluids.WATER) { // which they clink with too, but it is no treat
            makeUp(villager, player);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY(0.9), villager.getZ(), 5, 0.4, 0.3, 0.4, 0);
        }
        stack.consume(1, player);
        if (villager instanceof WanderingTrader trader) {
            trader.setWanderTarget(null); // wherever they were going
        }
        villager.makeSound(villager.getNotifyTradeSound());
        level.gameEvent(player, GameEvent.ENTITY_INTERACT, villager.position());
        return true;
    }

    /**
     * The vessel {@code had}, of the last drink, makes room for the one {@code player} gives now: thrown to them if it is theirs (or
     * nobody knows whose), else kept for whoever it is of - with too many of those, the oldest goes to whoever is there.
     */
    private static void putAway(AbstractVillager villager, Treat had, ServerPlayer player) {
        ItemStack back = had.glass;
        if (!back.isEmpty() && had.giver.isPresent() && !had.giver.get().equals(player.getUUID())) {
            List<Owed> owed = new ArrayList<>(villager.getData(DrinkEffects.OWED));
            owed.add(new Owed(back, had.giver.get()));
            back = owed.size() > KEEPS ? owed.removeFirst().vessel : ItemStack.EMPTY;
            villager.setData(DrinkEffects.OWED, List.copyOf(owed));
        }
        if (!back.isEmpty()) {
            BehaviorUtils.throwItem(villager, back, player.position());
        }
    }

    /** Those of {@code owed} whose owners {@code villager} sees near by are thrown to them. */
    private static void giveBack(AbstractVillager villager, List<Owed> owed, ServerLevel level) {
        List<Owed> kept = new ArrayList<>();
        for (Owed one : owed) {
            Player whose = near(villager, one.whose, level);
            if (whose != null && !villager.isSleeping() && villager.hasLineOfSight(whose)) {
                BehaviorUtils.throwItem(villager, one.vessel, whose.position());
            } else {
                kept.add(one);
            }
        }
        if (kept.isEmpty()) {
            villager.removeData(DrinkEffects.OWED);
        } else if (kept.size() < owed.size()) {
            villager.setData(DrinkEffects.OWED, List.copyOf(kept));
        }
    }

    /**
     * What has become dearer with {@code villager} costs what it did (the user, 2026-12-26: 「安くするよりも、「高くなったものを戻す」方が嬉しいな」): what
     * much was bought of, for anyone, and all of it for {@code player}, if there is something they hold against them. Nothing becomes
     * cheaper than that, what is cheaper already stays so, and what is sold out is not there again.
     */
    private static void makeUp(AbstractVillager villager, ServerPlayer player) {
        for (MerchantOffer offer : villager.getOffers()) {
            if (offer.getDemand() > 0) {
                ((MerchantOfferAccessor) offer).nookcask$setDemand(0);
            }
        }
        if (villager instanceof Villager one) {
            one.getGossips().remove(player.getUUID(), GossipType.MINOR_NEGATIVE); // was hit by them
            one.getGossips().remove(player.getUUID(), GossipType.MAJOR_NEGATIVE); // or saw them kill another
        }
    }

    /** Whether {@code villager} gives something for {@code stack}: then it is a trade they are asked for. */
    private static boolean sells(AbstractVillager villager, ItemStack stack) {
        return villager.getOffers().stream().anyMatch(offer -> offer.getItemCostA().test(stack) || offer.getItemCostB().filter(cost -> cost.test(stack)).isPresent());
    }

    /** The glasses are brought together, {@code villager}'s with them: as they part, the villager drinks. */
    static void clinked(AbstractVillager villager) {
        Treat treat = of(villager);
        if (treat != null) {
            villager.setData(DrinkEffects.TREAT, treat.at(villager.level().getGameTime() + CheersPose.STAY));
            villager.playCelebrateSound();
        }
    }

    /** One tick of a villager with a vessel of somebody's: they drink when it is time, and give it back. */
    private static void tick(AbstractVillager villager, Treat treat, ServerLevel level) {
        long into = level.getGameTime() - treat.drinks;
        if (into < -WAITS) {
            villager.setData(DrinkEffects.TREAT, treat.at(level.getGameTime() + WAITS)); // by the clock of another world
        } else if (treat.drunk) {
            Player giver = giver(villager, treat, level);
            if (into >= HandDrinks.TICKS + AFTER && giver != null && !villager.isSleeping() && villager.hasLineOfSight(giver)) {
                villager.removeData(DrinkEffects.TREAT);
                BehaviorUtils.throwItem(villager, treat.glass, giver.position());
            }
        } else if (into >= 0 && villager.isSleeping()) {
            villager.setData(DrinkEffects.TREAT, treat.at(level.getGameTime() + 100)); // in the morning, then
        } else if (into >= HandDrinks.TICKS) {
            Fluid drink = Cheers.drink(treat.glass);
            Liquid liquid = DrinkLiquids.liquidOf(drink);
            if (liquid != null) {
                Drinks.drink(villager, liquid);
            } else if (drink == DrinkMilk.fluid()) {
                villager.removeAllEffects(); // as for anyone (DrinkMilk)
            }
            level.gameEvent(villager, GameEvent.DRINK, villager.position());
            ItemStack left = treat.glass.getItem() instanceof BottledDrinkItem bottle ? bottle.lessOne(treat.glass) : HandDrinks.emptied(treat.glass);
            villager.setData(DrinkEffects.TREAT, new Treat(left, treat.giver, treat.drinks, true));
        } else if (into > HandDrinks.TICKS / 5 && into % 4 == 0) {
            villager.playSound(SoundEvents.GENERIC_DRINK.value(), 0.5F, 0.9F + villager.getRandom().nextFloat() * 0.1F);
        }
    }

    /** Whoever treated {@code villager}, if they are near; null if not. */
    private static @Nullable Player giver(AbstractVillager villager, Treat treat, ServerLevel level) {
        return treat.giver.map(who -> near(villager, who, level)).orElse(null);
    }

    private static @Nullable Player near(AbstractVillager villager, UUID who, ServerLevel level) {
        Player player = level.getPlayerByUUID(who);
        return player != null && player.isAlive() && !player.isSpectator() && villager.closerThan(player, NEAR) ? player : null;
    }

    /**
     * Whom {@code villager} turns to: one who holds a glass out to them, before the one who treated them; null for nobody. With an
     * empty one they have their own ways again while its owner is behind a wall.
     */
    private static @Nullable Player attends(AbstractVillager villager) {
        Treat treat = of(villager);
        if (treat == null || !(villager.level() instanceof ServerLevel level)) {
            return null;
        }
        for (ServerPlayer player : level.players()) {
            if (Cheers.offers(player) == villager) {
                return player;
            }
        }
        Player giver = giver(villager, treat, level);
        return giver != null && (!treat.drunk || villager.hasLineOfSight(giver)) ? giver : null;
    }

    /** Whether they have to come nearer for it. */
    private static boolean comes(AbstractVillager villager, Player to) {
        return Cheers.offers(to) == villager && villager.position().subtract(to.position()).horizontalDistance() > BESIDE;
    }

    /** Every vessel {@code villager} has of anybody's, no longer theirs to keep. */
    private static List<ItemStack> given(AbstractVillager villager) {
        List<ItemStack> all = new ArrayList<>();
        Treat treat = villager.removeData(DrinkEffects.TREAT);
        if (treat != null && !treat.glass.isEmpty()) {
            all.add(treat.glass);
        }
        List<Owed> owed = villager.removeData(DrinkEffects.OWED);
        if (owed != null) {
            owed.forEach(one -> all.add(one.vessel));
        }
        return all;
    }

    private static void drop(AbstractVillager villager, ServerLevel level) {
        given(villager).forEach(vessel -> villager.spawnAtLocation(level, vessel));
    }

    /**
     * Whether a click with {@code hand}, which holds no drink, is to be left to the other, which does: {@code villager} has a glass
     * to clink with, or drinks from it, as after a toast with the button held on.
     */
    public static boolean othersTurn(Player player, InteractionHand hand, AbstractVillager villager) {
        return hand == InteractionHand.MAIN_HAND && Cheers.drink(player.getOffhandItem()) != null && (Cheers.hand(villager) != null || drinks(villager));
    }

    /** A drink used on a villager is theirs, or clinked with theirs, as the client says next ({@link Cheers.Raise}): it opens no trade. */
    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSecondaryUseActive()) {
            AbstractVillager villager = guest(event.getTarget());
            ItemStack stack = player.getItemInHand(event.getHand());
            if (villager != null && (Cheers.drink(stack) != null ? !sells(villager, stack) : othersTurn(player, event.getHand(), villager))) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.PASS);
            }
        }
    }

    /** A villager's own mind made up for them, before they look about themselves: unless they are in fear. */
    @SubscribeEvent
    static void beforeTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Villager villager && !villager.level().isClientSide() && of(villager) != null) {
            Brain<?> brain = villager.getBrain();
            Player to = brain.isActive(Activity.PANIC) || brain.isActive(Activity.RAID) || brain.isActive(Activity.PRE_RAID) || brain.isActive(Activity.HIDE)
                    ? null : attends(villager);
            if (to != null && !villager.isSleeping()) {
                villager.getLookControl().setLookAt(to); // at once: by the memory they do as soon as they have looked round for who is there
                brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(to, true));
                brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new EntityTracker(to, false), WALKS, comes(villager, to) ? 0 : 2 * NEAR));
            }
        }
    }

    @SubscribeEvent
    static void afterTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof AbstractVillager villager && villager.level() instanceof ServerLevel level && villager.isAlive()) {
            Treat treat = of(villager);
            List<Owed> owed = villager.getExistingDataOrNull(DrinkEffects.OWED);
            if ((treat != null || owed != null) && villager instanceof WanderingTrader trader && trader.getDespawnDelay() == 1 && !trader.isTrading()) {
                drop(trader, level); // the trader's last tick here
                return;
            }
            if (owed != null) {
                giveBack(villager, owed, level);
            }
            if (treat != null) {
                tick(villager, treat, level);
            }
        }
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof WanderingTrader trader && !event.getLevel().isClientSide()) {
            trader.goalSelector.addGoal(2, new StaysBy(trader));
        }
    }

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof AbstractVillager villager) {
            for (ItemStack vessel : given(villager)) {
                ItemEntity dropped = new ItemEntity(villager.level(), villager.getX(), villager.getY(), villager.getZ(), vessel);
                dropped.setDefaultPickUpDelay();
                event.getDrops().add(dropped);
            }
        }
    }

    /** One who turns into a zombie, or a witch, dies without a drop. */
    @SubscribeEvent
    static void onConversion(LivingConversionEvent.Post event) {
        if (event.getEntity() instanceof AbstractVillager villager && villager.level() instanceof ServerLevel level) {
            drop(villager, level);
        }
    }

    /** A wandering trader, who has goals where a villager has a mind: what {@link #beforeTick} does. */
    private static final class StaysBy extends Goal {
        private final WanderingTrader trader;
        private @Nullable Player to;

        StaysBy(WanderingTrader trader) {
            this.trader = trader;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            this.to = attends(this.trader);
            return this.to != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.trader.getLookControl().setLookAt(this.to);
            if (comes(this.trader, this.to)) {
                this.trader.getNavigation().moveTo(this.to, WALKS);
            } else {
                this.trader.getNavigation().stop();
            }
        }

        @Override
        public void stop() {
            this.to = null;
            this.trader.getNavigation().stop();
        }
    }
}
