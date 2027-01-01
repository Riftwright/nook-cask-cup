package dev.nookcask.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.nookcask.client.TreatSeen;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;

/** The folded arms of a villager who holds a glass go with it, and the body bows to another's ({@link TreatSeen}); their clothes, a model of their own, too. */
@Mixin(VillagerModel.class)
abstract class VillagerModelMixin {
    @Shadow
    @Final
    private ModelPart head;
    @Shadow
    @Final
    private ModelPart rightLeg;
    @Shadow
    @Final
    private ModelPart leftLeg;
    @Shadow
    @Final
    private ModelPart arms;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)V", at = @At("TAIL"))
    private void nookcask$withAGlass(VillagerRenderState state, CallbackInfo info) {
        ModelPart root = ((Model<?>) (Object) this).root();
        if (root.hasChild("body")) {
            TreatSeen.pose(state, root.getChild("body"), this.head, this.arms, this.rightLeg, this.leftLeg);
        }
    }
}
