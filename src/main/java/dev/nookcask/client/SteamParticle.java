package dev.nookcask.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Steam ({@code registry/DrinkParticles}): a thin curl off a hot cup or out of a spout, standing on the place it is let go
 * at, or a puff of vapour from a boiling kettle, which swells as it goes up. Either rises at the speed it is let go at,
 * slower and slower, swaying a little, and comes apart ({@code tools/textures/gen_particle_textures.py}) and fades till it is gone.
 */
public class SteamParticle extends SingleQuadParticle {
    private final SpriteSet sprites;
    private final boolean puff;
    private final float sway;

    private SteamParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, boolean puff) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.puff = puff;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.friction = puff ? 0.97F : 0.985F;
        this.hasPhysics = false; // out of a spout, through a lid: it starts inside its machine
        this.lifetime = (puff ? 34 : 30) + this.random.nextInt(18);
        this.quadSize = (puff ? 0.14F : 0.18F) * (0.85F + this.random.nextFloat() * 0.3F);
        this.setPos(x, y + (puff ? 0 : this.quadSize / 2), z);
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.sway = this.random.nextFloat() * Mth.TWO_PI;
        this.uvFlip = UvFlip.randomHorizontal(this.random);
        this.setSize(0.02F, 0.02F);
        this.alpha = 0;
    }

    @Override
    public void tick() {
        super.tick();
        float t = Math.min(1, (float) this.age / this.lifetime);
        this.setSpriteFromAge(this.sprites);
        this.alpha = (this.puff ? 0.62F : 0.66F) * Math.min(1, t * 6) * (1 - t * t);
        this.xd += Mth.cos(this.sway + this.age * 0.17F) * 0.0005;
        this.zd += Mth.sin(this.sway + this.age * 0.13F) * 0.0005;
    }

    @Override
    public float getQuadSize(float partialTick) {
        float t = Math.min(1, (this.age + partialTick) / this.lifetime);
        return this.quadSize * (this.puff ? 0.6F + 0.9F * t : 0.8F + 0.4F * t);
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites, boolean puff) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType options, ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                RandomSource random) {
            return new SteamParticle(level, x, y, z, dx, dy, dz, this.sprites, this.puff);
        }
    }
}
