package dev.nookcask.machine;

import java.util.List;

import dev.nookcask.NookCask;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * What a drink machine's open screen is told of it whenever any of it changes: its tanks, how far its work is, its heat,
 * its power and whether that is enough, the cup being poured, its redstone mode, and its own status line - the same words a click and Jade give.
 */
public record MachineSheet(int menu, List<Held> tanks, int done, int all, boolean fire, int poured, int energy, int capacity,
        MachineStatus.Tone power, RedstoneMode redstone, MachineStatus.Tone tone, Component said) implements CustomPacketPayload {
    /** What one tank holds. */
    public record Held(Fluid fluid, int amount, int capacity) {
        static final StreamCodec<RegistryFriendlyByteBuf, Held> CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(Registries.FLUID), Held::fluid, ByteBufCodecs.VAR_INT, Held::amount, ByteBufCodecs.VAR_INT, Held::capacity,
                Held::new);
    }

    public static final Type<MachineSheet> TYPE = new Type<>(NookCask.id("machine_sheet"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Held>> TANKS = Held.CODEC.apply(ByteBufCodecs.list());
    public static final StreamCodec<RegistryFriendlyByteBuf, MachineSheet> STREAM_CODEC = StreamCodec.of((buf, sheet) -> {
        buf.writeVarInt(sheet.menu);
        TANKS.encode(buf, sheet.tanks);
        buf.writeVarInt(sheet.done);
        buf.writeVarInt(sheet.all);
        buf.writeBoolean(sheet.fire);
        buf.writeVarInt(sheet.poured);
        buf.writeVarInt(sheet.energy);
        buf.writeVarInt(sheet.capacity);
        buf.writeVarInt(sheet.power.ordinal());
        buf.writeVarInt(sheet.redstone.ordinal());
        buf.writeVarInt(sheet.tone.ordinal());
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, sheet.said);
    }, buf -> new MachineSheet(buf.readVarInt(), TANKS.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(),
            buf.readVarInt(), buf.readVarInt(), tone(buf.readVarInt()), RedstoneMode.byId(buf.readVarInt()), tone(buf.readVarInt()),
            ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf)));

    private static MachineStatus.Tone tone(int told) {
        return MachineStatus.Tone.values()[Math.clamp(told, 0, MachineStatus.Tone.values().length - 1)];
    }

    /** A screen not told anything yet. */
    static final MachineSheet BLANK = new MachineSheet(-1, List.of(), 0, 0, false, 0, 0, 0, MachineStatus.Tone.QUIET, RedstoneMode.DEFAULT, MachineStatus.Tone.QUIET,
            Component.empty());

    /** {@code machine} as it is now, for the menu numbered {@code menu}. */
    static MachineSheet of(int menu, DrinkMachineBlockEntity machine) {
        CupStand cups = machine.cups();
        return new MachineSheet(menu, machine.tanks().stream().map(tank -> new Held(tank.fluid(), tank.amount(), tank.capacity())).toList(),
                machine.done(), machine.all(), machine.fire(), cups == null ? 0 : cups.poured(), machine.guiEnergy(), machine.guiEnergyCapacity(),
                machine.powerTone(), machine.redstoneMode(), machine.guiStatus().tone(), machine.said());
    }

    public Held tank(int i) {
        return i < this.tanks.size() ? this.tanks.get(i) : new Held(Fluids.EMPTY, 0, 1);
    }

    /** How far the work is, 0 to 1. */
    public float progress() {
        return this.all <= 0 ? 0 : Math.min(1.0F, this.done / (float) this.all);
    }

    @Override
    public Type<MachineSheet> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = NookCask.MODID)
    static final class Network {
        private Network() {}

        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(TYPE, STREAM_CODEC, (sheet, context) -> {
                if (context.player().containerMenu instanceof DrinkMenu menu && menu.containerId == sheet.menu) {
                    menu.told(sheet);
                }
            });
        }
    }
}
