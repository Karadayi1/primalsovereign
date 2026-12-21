package me.karadayi.primalsovereign.client.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.CyclopsUtahraptorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Renders the custom feathered & diamond-sword pixel-art boss health bar for {@link CyclopsUtahraptorEntity},
 * dynamically shifting between Phase 1 (crimson-rust feathers with cream tips) and Phase 2 (flared amber-tipped fury).
 * Leaves the yellow 6-notch pack minion bar untouched underneath.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CyclopsBossBarRenderer {
    private static final ResourceLocation BOSSBAR_TEX =
            new ResourceLocation(Primalsovereign.MODID, "textures/gui/cyclops_bossbar.png");
    private static final int TEX_W = 256;
    private static final int TEX_H = 192;
    private static final int FRAME_W = 236;
    private static final int FRAME_H = 60;
    private static final int TROUGH_X = 22;
    private static final int TROUGH_Y = 25;
    private static final int FILL_W = 192;
    private static final int FILL_H = 10;

    private CyclopsBossBarRenderer() {
    }

    @SubscribeEvent
    public static void onRenderBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        LerpingBossEvent bossEvent = event.getBossEvent();
        String barName = bossEvent.getName().getString();

        // Keep the yellow 6-notch pack minion boss bar rendered normally underneath
        if (bossEvent.getColor() == BossEvent.BossBarColor.YELLOW
                || barName.equals(Component.translatable("bossbar.primalsovereign.cyclops_pack").getString())) {
            return;
        }

        List<CyclopsUtahraptorEntity> nearby = mc.level.getEntitiesOfClass(
                CyclopsUtahraptorEntity.class,
                mc.player.getBoundingBox().inflate(96.0D),
                CyclopsUtahraptorEntity::isAlive
        );
        if (nearby.isEmpty()) {
            return;
        }

        CyclopsUtahraptorEntity matched = null;
        for (CyclopsUtahraptorEntity boss : nearby) {
            if (boss.getDisplayName().getString().equals(barName)) {
                matched = boss;
                break;
            }
        }
        if (matched == null && !barName.toLowerCase().contains("cyclops")) {
            return;
        }

        event.setCanceled(true);
        event.setIncrement(72);

        boolean phase2 = matched != null && matched.isPhase2();

        GuiGraphics gui = event.getGuiGraphics();
        int screenW = event.getWindow().getGuiScaledWidth();
        int barX = (screenW - FRAME_W) / 2;
        int titleY = event.getY();
        int barY = titleY + 10;

        // 1. Dark recessed empty health trough behind the fill
        gui.fill(barX + TROUGH_X, barY + TROUGH_Y, barX + TROUGH_X + FILL_W, barY + TROUGH_Y + FILL_H, 0xFF141414);

        RenderSystem.enableBlend();
        // 2. Scaled health fill (Phase 1 deep crimson / Phase 2 molten amber-crimson)
        float progress = Mth.clamp(bossEvent.getProgress(), 0.0F, 1.0F);
        int currentFillW = Math.round(FILL_W * progress);
        if (currentFillW > 0) {
            int fillV = phase2 ? 144 : 128;
            gui.blit(BOSSBAR_TEX, barX + TROUGH_X, barY + TROUGH_Y, 0, fillV, currentFillW, FILL_H, TEX_W, TEX_H);
        }

        // 3. Feathered & diamond-sword frame overlay ON TOP
        int frameV = phase2 ? 64 : 0;
        gui.blit(BOSSBAR_TEX, barX, barY, 0, frameV, FRAME_W, FRAME_H, TEX_W, TEX_H);
        RenderSystem.disableBlend();

        // 4. Centered boss title directly above the bar
        Font font = mc.font;
        Component displayTitle = Component.translatable(
                phase2 ? "bossbar.primalsovereign.cyclops_utahraptor.phase2" : "bossbar.primalsovereign.cyclops_utahraptor"
        );
        int titleColor = phase2 ? 0xFFFF5A36 : 0xFFEAD9A8;
        int titleW = font.width(displayTitle);
        gui.drawString(font, displayTitle, (screenW - titleW) / 2, titleY, titleColor, true);
    }
}
