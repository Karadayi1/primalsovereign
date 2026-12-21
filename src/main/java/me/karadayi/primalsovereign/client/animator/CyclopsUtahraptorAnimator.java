package me.karadayi.primalsovereign.client.animator;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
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
 * AzureLib 3.x animator for {@link CyclopsUtahraptorEntity}.
 * Tracks action sequence counters so repeated actions cleanly restart from frame 0,
 * locks combat stalking cleanly to {@code walk} and flanks/chases to {@code Run},
 * and scales playback speed smoothly from smoothed client horizontal speed.
 */
public class CyclopsUtahraptorAnimator extends AzEntityAnimator<CyclopsUtahraptorEntity> {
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

    public CyclopsUtahraptorAnimator() {
        super(AzAnimatorConfig.defaultConfig());
    }

    @Override
    public void registerControllers(AzAnimationControllerContainer<CyclopsUtahraptorEntity> container) {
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
    public ResourceLocation getAnimationLocation(CyclopsUtahraptorEntity animatable) {
        return ANIMATIONS;
    }

    @Override
    protected void preAnimationSetup(CyclopsUtahraptorEntity animatable, double animTime, float partialTick) {
        super.preAnimationSetup(animatable, animTime, partialTick);
        updateLocomotionController(animatable);
        updateActionController(animatable);
    }

    @Override
    public void setCustomAnimations(CyclopsUtahraptorEntity animatable, float partialTick) {
        super.setCustomAnimations(animatable, partialTick);

        if (animatable.isDeadOrDying() || !animatable.getCurrentAction().isEmpty()) {
            return;
        }

        float lean = animatable.getSmoothedTurnLean(partialTick);
        if (Math.abs(lean) <= 0.005F) {
            return;
        }

        addBoneRotation("body", 0.0F, -lean * 6.0F, lean * 3.0F);
        addBoneRotation("head", 0.0F, -lean * 10.0F, 0.0F);
        addBoneRotation("tail_1", 0.0F, lean * 7.0F, 0.0F);
        addBoneRotation("tail_2", 0.0F, lean * 10.0F, 0.0F);
        addBoneRotation("tail_3", 0.0F, lean * 13.0F, 0.0F);
    }

    private void updateLocomotionController(CyclopsUtahraptorEntity entity) {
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
                boolean running = entity.isAggressive()
                        ? entity.isSprintingAnim()
                        : (entity.isSprintingAnim() || speed > 0.34D);
                if (running) {
                    targetAnim = "Run";
                    targetSpeed = Mth.clamp((float) (speed / 0.48D), 0.90F, 1.38F);
                } else {
                    targetAnim = "walk";
                    targetSpeed = Mth.clamp((float) (speed / 0.24D), 0.85F, 1.32F);
                }
            } else {
                targetAnim = entity.isThreatening() ? "threat_pose" : "idle";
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

    private void updateActionController(CyclopsUtahraptorEntity entity) {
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
            AzPlayBehavior behavior = ("pounce_charge".equals(action)
                    || "high_pounce".equals(action)
                    || "pounce_pin".equals(action)
                    || "pounce_rebound".equals(action))
                    ? AzPlayBehaviors.HOLD_ON_LAST_FRAME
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

    private void addBoneRotation(String boneName, float degX, float degY, float degZ) {
        AzBone bone = this.context().boneCache().getBakedModel().getBoneOrNull(boneName);
        if (bone == null) {
            return;
        }
        if (degX != 0.0F) bone.setRotX(bone.getRotX() + degX * Mth.DEG_TO_RAD);
        if (degY != 0.0F) bone.setRotY(bone.getRotY() + degY * Mth.DEG_TO_RAD);
        if (degZ != 0.0F) bone.setRotZ(bone.getRotZ() + degZ * Mth.DEG_TO_RAD);
    }
}
