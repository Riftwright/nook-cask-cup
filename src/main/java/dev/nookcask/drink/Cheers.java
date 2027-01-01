package dev.nookcask.drink;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import dev.nookcask.bottling.BottledDrinkItem;
import dev.nookcask.drink.CheersPose.One;
import dev.nookcask.drink.CheersPose.Place;
import dev.nookcask.drink.DrinkingPose.Vessel;
import dev.nookcask.registry.DrinkBottling;
import dev.nookcask.registry.DrinkEffects;
import dev.nookcask.registry.DrinkLiquids;
import dev.nookworks.decor.TablewareBlock;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Glasses clinked (the user, 2026-12-25: 「乾杯できるようにならないかな」). A drink in the hand - a glass, mug or cup, or a bottle
 * of the Bottler's - used on someone who holds one too is held out to them; if they look that way and are near enough, theirs
 * comes to meet it, and the glasses ring in the middle. Whoever else stands round with a drink and looks on joins in. If they
 * are not ready the glass is held out for a moment, and rings when they are. The button held down goes on to drinking.
 * <p>
 * Players and mannequins alike, and villagers who have been treated to a drink ({@link Treats}). The server says who clinks with
 * whom; how it looks and when it is heard is reckoned on each client from where they stand ({@link CheersPose}, client/CheersSeen).
 */
@EventBusSubscriber(modid = NookCask.MODID)
public final class Cheers {
    /** Ticks a glass is held out for someone who is not ready, and until one who keeps the button down drinks without them. */
    public static final int OFFER = 100;
    public static final int PATIENCE = 20;
    /** How many clink at once. */
    private static final int MOST = 8;
    /**
     * How far aside of where they look someone still sees a glass held out to them, in degrees; and a villager, who in a round looks
     * to whoever treated them, not to the middle.
     */
    private static final float ASIDE = 65;
    private static final float GUESTS_ASIDE = 80;
    /** How the glass of someone is shown who is not seen by the server: about as all are. */
    private static final Vessel ANY = new Vessel(4, 2, false, 0.54F);

    private Cheers() {}

    /** What there is to drink in {@code stack}, a vessel or a bottled drink; null for an empty one and anything else. */
    public static @Nullable Fluid drink(ItemStack stack) {
        return stack.getItem() instanceof BottledDrinkItem bottle ? DrinkLiquids.fluid(bottle.liquid()) : HandDrinks.in(stack);
    }

    /** {@code stack} as it is held out, full or empty, shown so large: two bottles meet with their shoulders, under the neck. */
    public static @Nullable Vessel vessel(ItemStack stack, float scale) {
        Item bottle = bottle(stack);
        if (bottle != null) {
            return bottle == DrinkBottling.EMPTY_BEER_BOTTLE.get() ? new Vessel(5, 2, false, scale)
                    : bottle == DrinkBottling.EMPTY_WINE_BOTTLE.get() ? new Vessel(7, 2, false, scale) : new Vessel(6, 3, false, scale);
        }
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof TablewareBlock vessel
                ? Vessel.of(TablewareBlock.vessel(vessel.defaultBlockState()), scale) : null;
    }

    /** The same one as it is drunk from: a bottle, from the end of its neck. */
    public static @Nullable Vessel mouth(ItemStack stack, float scale) {
        Item bottle = bottle(stack);
        return bottle == null ? vessel(stack, scale) : bottle == DrinkBottling.EMPTY_BEER_BOTTLE.get() ? new Vessel(9, 1.1F, false, scale)
                : bottle == DrinkBottling.EMPTY_WINE_BOTTLE.get() ? new Vessel(10.5F, 0.9F, false, scale) : new Vessel(9.5F, 1.3F, false, scale);
    }

    /** The empty bottle of what is in {@code stack}, a bottled drink or an empty bottle; null for anything else. */
    private static @Nullable Item bottle(ItemStack stack) {
        Item item = stack.getItem() instanceof BottledDrinkItem drink ? drink.empty() : stack.getItem();
        return item == DrinkBottling.EMPTY_BEER_BOTTLE.get() || item == DrinkBottling.EMPTY_WINE_BOTTLE.get()
                || item == DrinkBottling.EMPTY_SPIRITS_BOTTLE.get() ? item : null;
    }

    /** Whether it rings as glass does, and not as china. */
    public static boolean rings(ItemStack stack) {
        return !(stack.getItem() instanceof BlockItem item) || item.getBlock().defaultBlockState().getSounds().equals(Optional.of(BlockSoundSets.GLASS));
    }

    /** How high it rings: a shot glass before a wine glass, a tumbler and a heavy mug; a small cup before a large one. */
    public static float pitch(ItemStack stack) {
        if (stack.getItem() instanceof BottledDrinkItem bottle) {
            return bottle.empty() == DrinkBottling.EMPTY_BEER_BOTTLE.get() ? 0.95F : 0.85F;
        }
        Vessel vessel = vessel(stack, 1);
        if (vessel == null) {
            return 1;
        }
        return !rings(stack) ? 1.85F - 0.17F * vessel.rim() : vessel.handle() ? 0.82F : vessel.half() < 2 ? 1.45F : vessel.rim() > 5 ? 1.2F : 1.05F;
    }

    /** {@code who}, if they are one who can hold a glass out: a player, a mannequin, or a grown villager; null for anyone else. */
    public static @Nullable LivingEntity drinker(@Nullable Entity who) {
        return who instanceof Avatar avatar ? avatar : Treats.guest(who);
    }

    /** What {@code one} has in {@code hand} to clink with or drink: a villager, in both, what they are treated to. */
    public static ItemStack held(LivingEntity one, InteractionHand hand) {
        return one instanceof AbstractVillager villager ? hand == InteractionHand.MAIN_HAND ? Treats.glass(villager) : ItemStack.EMPTY : one.getItemInHand(hand);
    }

    /** The hand {@code one} holds a drink in, the main one before the other; null for neither. */
    public static @Nullable InteractionHand hand(LivingEntity one) {
        return drink(held(one, InteractionHand.MAIN_HAND)) != null ? InteractionHand.MAIN_HAND
                : drink(held(one, InteractionHand.OFF_HAND)) != null ? InteractionHand.OFF_HAND : null;
    }

    /** What the server keeps of one who holds a glass out or has just clinked; not saved. */
    public static final class Glass {
        private @Nullable LivingEntity to;
        private InteractionHand hand = InteractionHand.MAIN_HAND;
        /** For how many ticks it is still held out. */
        private int left;
        /** Whether a line of ours is over their hotbar: what it waits for, or that another's is held out to them. */
        private boolean told;
        /** The game time until which the glasses are together. */
        private long clinks;
    }

    /**
     * {@code player} holds the drink in {@code hand} out to {@code whom}, as their client says: they clink, now or once they can. A
     * villager with nothing in their hands takes it.
     */
    public static void raise(ServerPlayer player, @Nullable Entity whom, InteractionHand hand) {
        Glass glass = player.getData(DrinkEffects.CHEERS);
        LivingEntity to = drinker(whom);
        if (to == null || to == player || !holds(player, hand) || !player.isWithinEntityInteractionRange(to, 1)
                || to instanceof AbstractVillager villager && Treats.treat(player, villager, hand) || hand(to) == null) {
            takeBack(player, glass, hand);
            return;
        }
        boolean anew = glass.to != to || glass.hand != hand;
        glass.to = to;
        glass.hand = hand;
        glass.left = OFFER;
        Component wants = meet(player, glass, to);
        if (wants == null) {
            return;
        }
        if (!(to instanceof AbstractVillager)) { // who comes of themselves
            say(player, wants);
        }
        if (anew) {
            tell(player, new Held(player.getId(), hand, to.getId()));
            say(to, Component.translatable("message.nookcask.cheers.offered", player.getDisplayName()));
        }
    }

    /** One tick of a glass held out: rung once the other is ready, taken back when it has waited long enough or either is gone. */
    public static void tick(ServerPlayer player) {
        Glass glass = player.getExistingDataOrNull(DrinkEffects.CHEERS);
        LivingEntity to = glass == null ? null : glass.to;
        if (to == null) {
            return;
        }
        if (--glass.left <= 0 || !to.isAlive() || to.level() != player.level() || player.distanceToSqr(to) > 25 || hand(to) == null
                || !holds(player, glass.hand) || !faces(player, to.position())) {
            takeBack(player, glass, glass.hand);
        } else {
            meet(player, glass, to);
        }
    }

    /** Whether {@code one}'s glass is with the others' now. */
    public static boolean clinks(LivingEntity one) {
        Glass glass = one.getExistingDataOrNull(DrinkEffects.CHEERS);
        return glass != null && one.level().getGameTime() < glass.clinks;
    }

    /** Whom {@code one} holds a glass out to, not ready yet; null for nobody. */
    public static @Nullable LivingEntity offers(LivingEntity one) {
        Glass glass = one.getExistingDataOrNull(DrinkEffects.CHEERS);
        return glass == null ? null : glass.to;
    }

    private static void takeBack(ServerPlayer player, Glass glass, InteractionHand hand) {
        if (glass.to != null) {
            hush(glass.to);
            hush(player);
        }
        glass.to = null;
        tell(player, new Held(player.getId(), hand, -1));
    }

    static void say(LivingEntity who, Component line) {
        if (who instanceof ServerPlayer player) {
            player.sendOverlayMessage(line);
            player.getData(DrinkEffects.CHEERS).told = true;
        }
    }

    /** The line taken away again. */
    private static void hush(LivingEntity who) {
        Glass glass = who.getExistingDataOrNull(DrinkEffects.CHEERS);
        if (glass != null && glass.told && who instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.empty());
            glass.told = false;
        }
    }

    /** Whether {@code one} has a drink in that hand and the hand free for it. */
    private static boolean holds(LivingEntity one, InteractionHand hand) {
        return drink(held(one, hand)) != null && free(one);
    }

    private static boolean free(LivingEntity one) {
        return one.isAlive() && !one.isSpectator() && !one.isUsingItem() && !clinks(one) && (one.hasPose(Pose.STANDING) || one.hasPose(Pose.CROUCHING));
    }

    private static boolean faces(LivingEntity one, Vec3 place) {
        return Math.abs(Mth.wrapDegrees(one.getYHeadRot() - CheersPose.turnedTo(one.position(), place))) <= (one instanceof AbstractVillager ? GUESTS_ASIDE : ASIDE);
    }

    /** {@code player} and {@code to} clink, and whoever is ready round them; or what is wanting for it. */
    private static @Nullable Component meet(ServerPlayer player, Glass glass, LivingEntity to) {
        InteractionHand theirs = hand(to);
        if (theirs == null || !free(to)) {
            return Component.translatable("message.nookcask.cheers.busy", to.getDisplayName());
        }
        if (!faces(to, player.position())) {
            return Component.translatable("message.nookcask.cheers.away", to.getDisplayName());
        }
        List<Guest> guests = new ArrayList<>(List.of(new Guest(player, glass.hand), new Guest(to, theirs)));
        Met met = together(guests);
        if (met == null) {
            return Component.translatable("message.nookcask.cheers.closer", to.getDisplayName());
        }
        ServerLevel level = player.level();
        Vec3 middle = CheersPose.places(guests.stream().map(Guest::one).toList()).getFirst().middle();
        List<LivingEntity> round = level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(middle, 6, 4, 6), one -> one != player && one != to
                && drinker(one) != null && free(one) && hand(one) != null && sees(one, middle));
        round.sort(Comparator.comparingDouble(one -> one.distanceToSqr(middle)));
        for (int before = 0; before < guests.size();) { // and the rest once more: with whoever joins, the middle moves
            before = guests.size();
            for (Iterator<LivingEntity> rest = round.iterator(); rest.hasNext() && guests.size() < MOST;) {
                LivingEntity one = rest.next();
                guests.add(new Guest(one, hand(one)));
                Met more = together(guests);
                if (more == null) {
                    guests.removeLast();
                } else {
                    met = more;
                    rest.remove();
                }
            }
        }
        for (Guest guest : guests) {
            hush(guest.who);
            Glass its = guest.who.getData(DrinkEffects.CHEERS);
            its.to = null;
            its.clinks = level.getGameTime() + CheersPose.LASTS;
            if (guest.who instanceof ServerPlayer one) {
                Drinks.award(one, "cheers");
            } else if (guest.who instanceof AbstractVillager villager) {
                Treats.clinked(villager);
            }
        }
        tell(player, met);
        level.gameEvent(player, GameEvent.ENTITY_INTERACT, middle);
        return null;
    }

    private static boolean sees(LivingEntity one, Vec3 place) {
        return one.level().clip(new ClipContext(one.getEyePosition(), place, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, one)).getType()
                == HitResult.Type.MISS;
    }

    /** The clink of all of them, if every one looks to the middle between them and reaches it; null if not. */
    private static @Nullable Met together(List<Guest> guests) {
        List<One> ones = guests.stream().map(Guest::one).toList();
        List<Place> places = CheersPose.places(ones);
        List<Met.Part> parts = new ArrayList<>();
        for (int i = 0; i < ones.size(); i++) {
            Guest guest = guests.get(i);
            One one = ones.get(i).stepping(guest.room(places.get(i)));
            if (!faces(guest.who, places.get(i).middle()) || !CheersPose.reaches(ANY, one, places.get(i))) {
                return null;
            }
            parts.add(new Met.Part(guest.who.getId(), guest.hand, one.steps()));
        }
        return new Met(parts);
    }

    /** Someone with a drink in that hand. */
    private record Guest(LivingEntity who, InteractionHand hand) {
        One one() {
            return Cheers.one(this.who, this.hand, this.who.position(), this.who.yBodyRot, false, false);
        }

        /** Whether they can step forward to {@code place}. */
        boolean room(Place place) {
            return !this.who.isPassenger() && !this.who.isCrouching() && this.who.onGround() && this.who.level().noCollision(this.who,
                    this.who.getBoundingBox().deflate(0.05).move(CheersPose.towards(place.way()).scale(0.3)));
        }
    }

    /** {@code who}, holding out what is in {@code hand}, standing {@code at} a place, their body {@code turned} so. */
    public static One one(LivingEntity who, InteractionHand hand, Vec3 at, float turned, boolean slim, boolean steps) {
        return new One(at, turned, who.getScale(), hand.asArm(who.getMainArm()) == HumanoidArm.RIGHT, slim, who.isCrouching(), who.isPassenger(), steps,
                who instanceof AbstractVillager);
    }

    /** Told to everyone who may see {@code about}, themselves among them. */
    private static void tell(ServerPlayer about, CustomPacketPayload payload) {
        for (ServerPlayer player : about.level().players()) {
            if (player.distanceToSqr(about) < 64 * 64 && player.connection.hasChannel(payload.type())) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player);
        }
    }

    /**
     * A client's own clicks on others who hold a drink, drink in hand: a new one holds the glass out, and the button held down,
     * which clicks again every four ticks, goes on to drinking once the glasses have rung, or when nobody comes to meet it. A
     * click on the same one soon after the clink drinks too.
     */
    public static final class Clicks {
        /** What a click does: hold the glass out, nothing yet, or whatever it does with nobody there. */
        public enum Does { RAISE, WAIT, DRINK }

        private static final int HELD = 5;
        private static final int SINCE = 100;
        private static final long NEVER = -1_000_000;

        private long clicked = NEVER;
        private long raised = NEVER;
        private long met = NEVER;
        private Set<Integer> with = Set.of();

        /** Whether the button is held down, as far as clicks can tell. */
        public boolean held(long now) {
            return now - this.clicked <= HELD;
        }

        /**
         * Whether one drinks on as the glasses part, {@code now}: with the button held, and a drink still in the hand that held theirs
         * out ({@code there}). What came into that hand since is not used without a click of its own.
         */
        public boolean goesOn(long now, ItemStack there) {
            return held(now) && drink(there) != null;
        }

        /** A click on {@code whom}, {@code now} in this client's ticks. */
        public Does click(long now, int whom) {
            boolean held = held(now);
            this.clicked = now;
            if (now - this.met < (held ? CheersPose.STAY : CheersPose.LASTS)) {
                return Does.WAIT;
            }
            if (held) {
                return this.raised > this.met && now - this.raised < PATIENCE ? Does.WAIT : Does.DRINK;
            }
            if (now - this.met < SINCE && this.with.contains(whom)) {
                return Does.DRINK;
            }
            this.raised = now;
            return Does.RAISE;
        }

        /** The glasses are brought together, those of {@code all}. */
        public void met(long now, Set<Integer> all) {
            this.met = now;
            this.with = all;
        }

        /** The one held out is taken back. */
        public void takenBack() {
            this.raised = NEVER;
        }
    }

    /** A client holds the drink in {@code hand} out {@code to} someone. */
    public record Raise(int to, InteractionHand hand) implements CustomPacketPayload {
        public static final Type<Raise> TYPE = new Type<>(NookCask.id("cheers_raise"));
        public static final StreamCodec<ByteBuf, Raise> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Raise::to,
                InteractionHand.STREAM_CODEC, Raise::hand, Raise::new);

        @Override
        public Type<Raise> type() {
            return TYPE;
        }
    }

    /** {@code who} holds a glass out {@code to} someone who is not ready, or takes it back (-1). */
    public record Held(int who, InteractionHand hand, int to) implements CustomPacketPayload {
        public static final Type<Held> TYPE = new Type<>(NookCask.id("cheers_held"));
        public static final StreamCodec<ByteBuf, Held> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Held::who,
                InteractionHand.STREAM_CODEC, Held::hand, ByteBufCodecs.INT, Held::to, Held::new);

        @Override
        public Type<Held> type() {
            return TYPE;
        }
    }

    /** They all bring their glasses together, now. */
    public record Met(List<Part> parts) implements CustomPacketPayload {
        /** Who, with which hand, and whether there is room for them to step forward. */
        public record Part(int who, InteractionHand hand, boolean steps) {
            static final StreamCodec<ByteBuf, Part> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Part::who,
                    InteractionHand.STREAM_CODEC, Part::hand, ByteBufCodecs.BOOL, Part::steps, Part::new);
        }

        public static final Type<Met> TYPE = new Type<>(NookCask.id("cheers_met"));
        public static final StreamCodec<ByteBuf, Met> STREAM_CODEC = Part.CODEC.apply(ByteBufCodecs.list(MOST)).map(Met::new, Met::parts);

        /** Everyone in it. */
        public Set<Integer> all() {
            return this.parts.stream().map(Part::who).collect(Collectors.toSet());
        }

        @Override
        public Type<Met> type() {
            return TYPE;
        }
    }

    @EventBusSubscriber(modid = NookCask.MODID)
    static final class Network {
        private Network() {}

        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(Raise.TYPE, Raise.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player) {
                    raise(player, player.level().getEntity(payload.to()), payload.hand());
                }
            }).playToClient(Held.TYPE, Held.STREAM_CODEC).playToClient(Met.TYPE, Met.STREAM_CODEC); // heard by client/CheersSeen
        }
    }
}
