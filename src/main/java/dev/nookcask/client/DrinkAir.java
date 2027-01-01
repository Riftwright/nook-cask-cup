package dev.nookcask.client;

import dev.nookcask.NookCask;
import dev.nookcask.drink.Steaming;
import dev.nookcask.registry.DrinkParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * What is in the air on a client ({@link DrinkParticles}): how each looks, and the steam off the hot drinks and dishes standing
 * about ({@link Steaming}). (Vanilla asks a block near the player for its particles about once in two seconds; a cup of tea
 * steams all the time.)
 */
@EventBusSubscriber(modid = NookCask.MODID, value = Dist.CLIENT)
public final class DrinkAir {
    /** Looked for once in so many ticks, as far as so many blocks from the player; and what is hot lets a wisp go once in so many looks. */
    private static final int EVERY = 4;
    private static final double NEAR = 14;
    private static final int STEAMS = 3;

    private DrinkAir() {}

    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(ClientRegistries.PARTICLE_PROVIDER, particles -> {
            particles.register(BuiltInRegistries.PARTICLE_TYPE.getKey(DrinkParticles.STEAM.get()),
                    ParticleResources.instantiateSpriteParticleRegistration(DrinkParticles.STEAM.get(), sprites -> new SteamParticle.Provider(sprites, false)));
            particles.register(BuiltInRegistries.PARTICLE_TYPE.getKey(DrinkParticles.VAPOUR.get()),
                    ParticleResources.instantiateSpriteParticleRegistration(DrinkParticles.VAPOUR.get(), sprites -> new SteamParticle.Provider(sprites, true)));
            particles.register(BuiltInRegistries.PARTICLE_TYPE.getKey(DrinkParticles.DROP.get()),
                    ParticleResources.instantiateSpriteParticleRegistration(DrinkParticles.DROP.get(), DropParticle.Provider::new));
        });
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null || minecraft.isPaused() || !level.tickRateManager().runsNormally()
                || level.getGameTime() % EVERY != 0) {
            return;
        }
        Vec3 eye = minecraft.player.getEyePosition();
        for (int x = chunk(eye.x - NEAR); x <= chunk(eye.x + NEAR); x++) {
            for (int z = chunk(eye.z - NEAR); z <= chunk(eye.z + NEAR); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity set : chunk.getBlockEntities().values()) {
                    if (!set.isRemoved() && set.getBlockPos().closerToCenterThan(eye, NEAR)) {
                        steam(level, set, level.getRandom());
                    }
                }
            }
        }
    }

    private static int chunk(double at) {
        return (int) Math.floor(at) >> 4;
    }

    private static void steam(ClientLevel level, BlockEntity set, RandomSource random) {
        for (Steaming.Place place : Steaming.on(level, set)) {
            if (random.nextInt(STEAMS) == 0) {
                DrinkParticles.wisp(level, place.at(), place.round(), random);
            }
        }
    }
}
