package dev.nookcask.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.RandomSource;

/**
 * A drop of a liquid, in its colour ({@code registry/DrinkParticles#drop}). Thrown up - out of a glass being filled - it
 * falls back into it and is gone; let fall, it splashes where it lands.
 */
public class DropParticle extends SingleQuadParticle {
    /** Ticks a splash is seen, and one thrown up is in the air. */
    private static final int SPLASH = 7;
    private static final int UP = 6;

    private final SpriteSet sprites;
    private boolean landed;

    private DropParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, ColorParticleOption colour, SpriteSet sprites) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.gravity = dy > 0 ? 0.6F : 0.9F;
        this.hasPhysics = dy <= 0;
        this.lifetime = dy > 0 ? UP : 40;
        this.quadSize *= 0.55F;
        this.setSize(0.01F, 0.01F);
        this.setColor(colour.getRed(), colour.getGreen(), colour.getBlue());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.onGround && !this.landed) {
            this.landed = true;
            this.lifetime = this.age + SPLASH;
            this.setSprite(this.sprites.get(1, 1)); // its last picture
        }
    }

    @Override
    protected SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.OPAQUE;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<ColorParticleOption> {
        @Override
        public Particle createParticle(ColorParticleOption options, ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                RandomSource random) {
            return new DropParticle(level, x, y, z, dx, dy, dz, options, this.sprites);
        }
    }
}
