package me.karadayi.primalsovereign.client.animator;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import mod.azure.azurelib.animation.AzAnimatorConfig;
import mod.azure.azurelib.animation.controller.AzAnimationController;
import mod.azure.azurelib.animation.controller.AzAnimationControllerContainer;
import mod.azure.azurelib.animation.dispatch.AzDispatchSide;
import mod.azure.azurelib.animation.dispatch.command.AzCommand;
import mod.azure.azurelib.animation.dispatch.command.action.AzAction;
import mod.azure.azurelib.animation.impl.AzEntityAnimator;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehavior;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehaviors;
import mod.azure.azurelib.model.AzBone;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/**
 * AzureLib 3.x animator for {@link AcrocanthosaurusEntity}, managing locomotion,
 * combat action overrides, dynamic speed scaling, and additive turn banking.
 */
public class AcrocanthosaurusAnimator extends AzEntityAnimator<AcrocanthosaurusEntity> {
    private static final ResourceLocation ANIMATIONS =
            new ResourceLocation(Primalsovereign.MODID, "animations/acrocanthosaurus.animation.json");

    private static final AzCommand CANCEL_LOCOMOTION =
            AzCommand.controllerBuilder().cancel("locomotion").build();
    private static final AzCommand CANCEL_ACTIONS =
            AzCommand.controllerBuilder().cancel("actions").build();

    private final Map<String, AzCommand> loopLocoCommands = new HashMap<>();
    private final Map<String, AzCommand> actionCommands = new HashMap<>();

    private String lastLocoAnim = "";
    private float lastLocoSpeed = 1.0F;
    private String lastActionAnim = "";

    public AcrocanthosaurusAnimator() {
        super(AzAnimatorConfig.defaultConfig());
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<AcrocanthosaurusEntity> container) {
        container.add(
                AzAnimationController.builder(this, "locomotion")
                        .setTransitionLength(4)
                        .build(),
                AzAnimationController.builder(this, "actions")
                        .setTransitionLength(2)
                        .build()
        );
    }

    @Override
    public ResourceLocation getAnimationLocation(AcrocanthosaurusEntity animatable) {
        return ANIMATIONS;
    }

    @Override
    protected void preAnimationSetup(AcrocanthosaurusEntity animatable, double animTime, float partialTick) {
        super.preAnimationSetup(animatable, animTime, partialTick);
        updateLocomotionController(animatable);
        updateActionController(animatable);
    }

    @Override
    public void setCustomAnimations(AcrocanthosaurusEntity animatable, float partialTick) {
        super.setCustomAnimations(animatable, partialTick);

        float lean = animatable.getSmoothedTurnLean(partialTick);
        if (Math.abs(lean) <= 0.005F) {
            return;
        }

        // Additive yaw/roll curve on top of walk/run without overwriting pitch or leg cycles
        addBoneRotation("body_1", 0.0F, -lean * 7.0F, lean * 3.0F);
        addBoneRotation("head_1", 0.0F, -lean * 9.0F, 0.0F);
        addBoneRotation("line", 0.0F, lean * 8.0F, 0.0F);
        addBoneRotation("line2", 0.0F, lean * 11.0F, 0.0F);
        addBoneRotation("line3", 0.0F, lean * 14.0F, 0.0F);
    }

    private void updateLocomotionController(AcrocanthosaurusEntity entity) {
        String targetAnim = "";
        float targetSpeed = 1.0F;
        AzPlayBehavior behavior = AzPlayBehaviors.LOOP;

        if (entity.isDeadOrDying()) {
            targetAnim = "death";
            behavior = AzPlayBehaviors.HOLD_ON_LAST_FRAME;
        } else if (entity.isSleeping()) {
            targetAnim = "idle";
        } else {
            String action = entity.getCurrentAction();
            if ("charge".equals(action)) {
                targetAnim = "charge";
                targetSpeed = 1.15F;
            } else if ("combo_rush".equals(action) || "wild_hunt_rush".equals(action)) {
                targetAnim = "animation.run";
                targetSpeed = entity.isPhase2() ? 1.20F : 1.00F;
            } else if ("grab_drag".equals(action)) {
                targetAnim = "grab_drag";
            } else if (!action.isEmpty()) {
                targetAnim = "";
            } else if (entity.isShielding()) {
                targetAnim = "shield_walk";
            } else {
                double dx = entity.getX() - entity.xo;
                double dz = entity.getZ() - entity.zo;
                double moveSq = dx * dx + dz * dz;
                if (entity.hasClientMoveGrace() || moveSq > 1.0E-4D) {
                    boolean running = entity.isAggressive() || moveSq > 0.012D;
                    if (running) {
                        targetAnim = "animation.run";
                        targetSpeed = entity.isPhase2() ? 1.20F : 0.90F;
                    } else {
                        targetAnim = "walk";
                    }
                } else {
                    float bodyTurnRate = Mth.wrapDegrees(entity.yBodyRot - entity.yBodyRotO);
                    if (bodyTurnRate > 2.2F) {
                        targetAnim = "turn_right";
                    } else if (bodyTurnRate < -2.2F) {
                        targetAnim = "turn_left";
                    } else {
                        targetAnim = "idle_combat";
                    }
                }
            }
        }

        if (targetAnim.isEmpty()) {
            if (!this.lastLocoAnim.isEmpty()) {
                this.lastLocoAnim = "";
                dispatchClient(CANCEL_LOCOMOTION);
            }
            return;
        }

        if (!targetAnim.equals(this.lastLocoAnim)) {
            this.lastLocoAnim = targetAnim;
            this.lastLocoSpeed = targetSpeed;
            String finalTargetAnim = targetAnim;
            AzPlayBehavior finalBehavior = behavior;
            AzCommand cmd = this.loopLocoCommands.computeIfAbsent(
                    finalTargetAnim + ":" + finalBehavior.name(),
                    k -> AzCommand.create("locomotion", finalTargetAnim, finalBehavior)
            );
            dispatchClient(cmd);
            dispatchClient(AzCommand.controllerBuilder().setSpeed("locomotion", targetSpeed).build());
        } else if (Math.abs(targetSpeed - this.lastLocoSpeed) > 0.01F) {
            this.lastLocoSpeed = targetSpeed;
            dispatchClient(AzCommand.controllerBuilder().setSpeed("locomotion", targetSpeed).build());
        }
    }

    private void updateActionController(AcrocanthosaurusEntity entity) {
        if (entity.isDeadOrDying()) {
            if (!this.lastActionAnim.isEmpty()) {
                this.lastActionAnim = "";
                dispatchClient(CANCEL_ACTIONS);
            }
            return;
        }

        String action = entity.getCurrentAction();
        if (action.isEmpty() || "charge".equals(action) || "combo_rush".equals(action)
                || "wild_hunt_rush".equals(action) || "grab_drag".equals(action)) {
            if (!this.lastActionAnim.isEmpty()) {
                this.lastActionAnim = "";
                dispatchClient(CANCEL_ACTIONS);
            }
            return;
        }

        if (!action.equals(this.lastActionAnim)) {
            this.lastActionAnim = action;
            AzCommand cmd = this.actionCommands.computeIfAbsent(
                    action,
                    key -> AzCommand.create("actions", key, AzPlayBehaviors.PLAY_ONCE)
            );
            dispatchClient(cmd);
        }
    }

    private void dispatchClient(AzCommand command) {
        for (AzAction action : command.actions()) {
            action.handle(AzDispatchSide.CLIENT, this);
        }
    }

    private void addBoneRotation(String boneName, float degX, float degY, float degZ) {
        AzBone bone = this.context().boneCache().getBakedModel().getBoneOrNull(boneName);
        if (bone == null) {
            return;
        }
        if (degX != 0.0F) {
            bone.setRotX(bone.getRotX() + degX * Mth.DEG_TO_RAD);
        }
        if (degY != 0.0F) {
            bone.setRotY(bone.getRotY() + degY * Mth.DEG_TO_RAD);
        }
        if (degZ != 0.0F) {
            bone.setRotZ(bone.getRotZ() + degZ * Mth.DEG_TO_RAD);
        }
    }
}
