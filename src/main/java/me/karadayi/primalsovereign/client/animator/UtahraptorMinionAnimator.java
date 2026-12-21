package me.karadayi.primalsovereign.client.animator;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.UtahraptorMinionEntity;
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
 * AzureLib 3.x animator for {@link UtahraptorMinionEntity}.
 * Reuses the Utahraptor animations and hides the alpha's {@code eye_sword} bone.
 */
public class UtahraptorMinionAnimator extends AzEntityAnimator<UtahraptorMinionEntity> {
    private static final ResourceLocation ANIMATIONS =
            new ResourceLocation(Primalsovereign.MODID, "animations/cyclops_utahraptor.animation.json");

    private static final AzCommand CANCEL_LOCOMOTION =
            AzCommand.controllerBuilder().cancel("locomotion").build();
    private static final AzCommand CANCEL_ACTIONS =
            AzCommand.controllerBuilder().cancel("actions").build();

    private final Map<String, AzCommand> loopLocoCommands = new HashMap<>();
    private final Map<String, AzCommand> actionCommands = new HashMap<>();

    private String lastLocoAnim = "";
    private float lastLocoSpeed = 1.0F;
    private String lastActionAnim = "";
    private int lastActionSeq = -1;

    public UtahraptorMinionAnimator() {
        super(AzAnimatorConfig.defaultConfig());
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<UtahraptorMinionEntity> container) {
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
    public ResourceLocation getAnimationLocation(UtahraptorMinionEntity animatable) {
        return ANIMATIONS;
    }

    @Override
    protected void preAnimationSetup(UtahraptorMinionEntity animatable, double animTime, float partialTick) {
        super.preAnimationSetup(animatable, animTime, partialTick);
        updateLocomotionController(animatable);
        updateActionController(animatable);
    }

    @Override
    public void setCustomAnimations(UtahraptorMinionEntity animatable, float partialTick) {
        super.setCustomAnimations(animatable, partialTick);
        AzBone sword = this.context().boneCache().getBakedModel().getBoneOrNull("eye_sword");
        if (sword != null) {
            sword.setHidden(true);
        }
    }

    private void updateLocomotionController(UtahraptorMinionEntity entity) {
        String targetAnim = "";
        float targetSpeed = 1.0F;
        AzPlayBehavior behavior = AzPlayBehaviors.LOOP;

        if (entity.isDeadOrDying()) {
            targetAnim = "death";
            behavior = AzPlayBehaviors.HOLD_ON_LAST_FRAME;
        } else if (!entity.getCurrentAction().isEmpty()) {
            targetAnim = "";
        } else {
            double speed = entity.getClientHorizSpeed();
            boolean moving = entity.hasClientMoveGrace() || speed > 0.015D;
            if (moving) {
                boolean running = entity.isSprintingAnim() || speed > 0.25D;
                if (running) {
                    targetAnim = "Run";
                    targetSpeed = Mth.clamp((float) (speed / 0.34D), 0.95F, 1.45F);
                } else {
                    targetAnim = "walk";
                    targetSpeed = Mth.clamp((float) (speed / 0.20D), 0.90F, 1.35F);
                }
            } else {
                targetAnim = "idle";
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
        } else if (Math.abs(targetSpeed - this.lastLocoSpeed) > 0.04F) {
            this.lastLocoSpeed = targetSpeed;
            dispatchClient(AzCommand.controllerBuilder().setSpeed("locomotion", targetSpeed).build());
        }
    }

    private void updateActionController(UtahraptorMinionEntity entity) {
        if (entity.isDeadOrDying()) {
            if (!this.lastActionAnim.isEmpty()) {
                this.lastActionAnim = "";
                this.lastActionSeq = -1;
                dispatchClient(CANCEL_ACTIONS);
            }
            return;
        }

        String action = entity.getCurrentAction();
        int seq = entity.getActionSeq();
        if (action.isEmpty()) {
            if (!this.lastActionAnim.isEmpty()) {
                this.lastActionAnim = "";
                this.lastActionSeq = -1;
                dispatchClient(CANCEL_ACTIONS);
            }
            return;
        }

        if (!action.equals(this.lastActionAnim) || seq != this.lastActionSeq) {
            boolean restartSame = action.equals(this.lastActionAnim) && seq != this.lastActionSeq;
            this.lastActionAnim = action;
            this.lastActionSeq = seq;
            if (restartSame) {
                dispatchClient(CANCEL_ACTIONS);
            }
            AzPlayBehavior behavior = "latch_hold".equals(action)
                    ? AzPlayBehaviors.LOOP
                    : AzPlayBehaviors.PLAY_ONCE;
            AzCommand cmd = this.actionCommands.computeIfAbsent(
                    action + ":" + behavior.name(),
                    key -> AzCommand.create("actions", action, behavior)
            );
            dispatchClient(cmd);
        }
    }

    private void dispatchClient(AzCommand command) {
        for (AzAction action : command.actions()) {
            action.handle(AzDispatchSide.CLIENT, this);
        }
    }
}
