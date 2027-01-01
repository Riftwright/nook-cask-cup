package dev.nookcask.registry;

import dev.nookcask.NookCask;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Every registry the add-on fills, registered on the mod bus by {@link #register}. */
public final class DrinkRegistries {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NookCask.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NookCask.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, NookCask.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NookCask.MODID);
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, NookCask.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, NookCask.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE,
            NookCask.MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
            NookCask.MODID);

    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, NookCask.MODID);

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NookCask.MODID);

    private DrinkRegistries() {}

    public static void register(IEventBus bus) {
        DrinkLiquids.init();
        DrinkMilk.init();
        DrinkEffects.init();
        DrinkParticles.init();
        DrinkVessels.init();
        DrinkMachines.init();
        DrinkBottling.init();
        DrinkCrops.init();
        DrinkBar.init();
        DrinkCafe.init();
        DrinkKitchen.init();
        DrinkSounds.init(bus);
        DrinkTabs.init();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FLUIDS.register(bus);
        BLOCK_ENTITY_TYPES.register(bus);
        MOB_EFFECTS.register(bus);
        PARTICLES.register(bus);
        TABS.register(bus);
        MENUS.register(bus);
        ATTACHMENT_TYPES.register(bus);
        COMPONENTS.register(bus);
        DrinkBottling.COMPONENTS.register(bus);
    }
}
