package dev.nookcask.client;

import java.util.function.Consumer;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Block entity renderers go into vanilla's client registry of them since 26.4 (NeoForge's
 * {@code EntityRenderersEvent.RegisterRenderers} is gone), keyed by their block entity type's id, as Nookworks registers
 * its own.
 */
public final class BlockRenderers {
    private BlockRenderers() {}

    /** Runs {@code body} when {@code event} is the block entity renderers' registry, with a helper that adds to it. */
    public static void register(RegisterEvent event, Consumer<Adder> body) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, helper -> body.accept(new Adder(helper)));
    }

    /** Adds renderers to the registry, each under its block entity type's id. */
    public record Adder(RegisterEvent.RegisterHelper<BlockEntityRendererProvider<?, ?>> helper) {
        public <T extends BlockEntity, S extends BlockEntityRenderState> void add(BlockEntityType<? extends T> type,
                BlockEntityRendererProvider<T, S> renderer) {
            this.helper.register(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), renderer);
        }
    }
}
