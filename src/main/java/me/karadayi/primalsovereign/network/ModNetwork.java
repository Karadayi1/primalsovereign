package me.karadayi.primalsovereign.network;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.client.cinematic.BossIntroClientController;
import me.karadayi.primalsovereign.client.cinematic.MinionLatchTracker;
import me.karadayi.primalsovereign.client.cinematic.PinPlayerTracker;
import me.karadayi.primalsovereign.client.cinematic.PonchoGlideTracker;
import me.karadayi.primalsovereign.client.cinematic.ShieldSlamAnimTracker;
import me.karadayi.primalsovereign.item.UtahraptorPonchoItem;
import me.karadayi.primalsovereign.world.ClawBootsHandler;
import me.karadayi.primalsovereign.world.PonchoGlideHandler;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/**
 * Network channel for Primal Sovereign server-to-client cinematic and combat events.
 */
public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Primalsovereign.MODID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextPacketId = 0;

    private ModNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(BossIntroPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BossIntroPacket::encode)
                .decoder(BossIntroPacket::decode)
                .consumerMainThread(BossIntroPacket::handle)
                .add();
        CHANNEL.messageBuilder(CameraShakePacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CameraShakePacket::encode)
                .decoder(CameraShakePacket::decode)
                .consumerMainThread(CameraShakePacket::handle)
                .add();
        CHANNEL.messageBuilder(BossPhase2Packet.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BossPhase2Packet::encode)
                .decoder(BossPhase2Packet::decode)
                .consumerMainThread(BossPhase2Packet::handle)
                .add();
        CHANNEL.messageBuilder(ShieldSlamPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShieldSlamPacket::encode)
                .decoder(ShieldSlamPacket::decode)
                .consumerMainThread(ShieldSlamPacket::handle)
                .add();
        CHANNEL.messageBuilder(CyclopsIntroPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CyclopsIntroPacket::encode)
                .decoder(CyclopsIntroPacket::decode)
                .consumerMainThread(CyclopsIntroPacket::handle)
                .add();
        CHANNEL.messageBuilder(PinPlayerPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PinPlayerPacket::encode)
                .decoder(PinPlayerPacket::decode)
                .consumerMainThread(PinPlayerPacket::handle)
                .add();
        CHANNEL.messageBuilder(MinionLatchPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MinionLatchPacket::encode)
                .decoder(MinionLatchPacket::decode)
                .consumerMainThread(MinionLatchPacket::handle)
                .add();
        CHANNEL.messageBuilder(CyclopsPhase2Packet.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CyclopsPhase2Packet::encode)
                .decoder(CyclopsPhase2Packet::decode)
                .consumerMainThread(CyclopsPhase2Packet::handle)
                .add();
        CHANNEL.messageBuilder(PonchoGlideC2SPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PonchoGlideC2SPacket::encode)
                .decoder(PonchoGlideC2SPacket::decode)
                .consumerMainThread(PonchoGlideC2SPacket::handle)
                .add();
        CHANNEL.messageBuilder(PonchoGlideS2CPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PonchoGlideS2CPacket::encode)
                .decoder(PonchoGlideS2CPacket::decode)
                .consumerMainThread(PonchoGlideS2CPacket::handle)
                .add();
        CHANNEL.messageBuilder(WallJumpC2SPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WallJumpC2SPacket::encode)
                .decoder(WallJumpC2SPacket::decode)
                .consumerMainThread(WallJumpC2SPacket::handle)
                .add();
    }

    public static void sendWallJumpToServer(Direction wallDir) {
        CHANNEL.sendToServer(new WallJumpC2SPacket((byte) wallDir.get2DDataValue()));
    }

    public static void sendPonchoGlideToServer(boolean gliding, byte throttle) {
        CHANNEL.sendToServer(new PonchoGlideC2SPacket(gliding, throttle));
    }

    public static void broadcastPonchoGlide(ServerLevel level, ServerPlayer player, boolean gliding) {
        AABB box = player.getBoundingBox().inflate(64.0D, 32.0D, 64.0D);
        PonchoGlideS2CPacket pkt = new PonchoGlideS2CPacket(player.getId(), gliding);
        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (sp.getId() != player.getId()) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), pkt);
            }
        }
    }

    public static void sendCyclopsPhase2(ServerPlayer player, int bossEntityId,
                                         Vec3 carBreachPos, Vec3 commsBreachPos, Vec3 centerPos, int durationTicks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CyclopsPhase2Packet(
                bossEntityId,
                carBreachPos.x, carBreachPos.y, carBreachPos.z,
                commsBreachPos.x, commsBreachPos.y, commsBreachPos.z,
                centerPos.x, centerPos.y, centerPos.z,
                durationTicks
        ));
    }

    public static void sendMinionLatchMask(ServerLevel level, Vec3 origin, int playerEntityId, int mask) {
        AABB box = new AABB(
                origin.x - 48.0D, origin.y - 24.0D, origin.z - 48.0D,
                origin.x + 48.0D, origin.y + 24.0D, origin.z + 48.0D
        );
        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new MinionLatchPacket(playerEntityId, mask));
        }
    }

    public static void sendPinPlayer(ServerLevel level, Vec3 origin, int playerEntityId, int bossEntityId, boolean pinned) {
        AABB box = new AABB(
                origin.x - 48.0D, origin.y - 24.0D, origin.z - 48.0D,
                origin.x + 48.0D, origin.y + 24.0D, origin.z + 48.0D
        );
        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new PinPlayerPacket(playerEntityId, bossEntityId, pinned));
        }
    }

    public static void sendCyclopsIntro(ServerPlayer player, int bossEntityId,
                                        Vec3 carPos, Vec3 perchPos, Vec3 landPos, int durationTicks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CyclopsIntroPacket(
                bossEntityId,
                carPos.x, carPos.y, carPos.z,
                perchPos.x, perchPos.y, perchPos.z,
                landPos.x, landPos.y, landPos.z,
                durationTicks
        ));
    }

    public static void sendShieldSlam(ServerLevel level, int playerEntityId, Vec3 origin) {
        AABB box = new AABB(
                origin.x - 48.0D, origin.y - 48.0D, origin.z - 48.0D,
                origin.x + 48.0D, origin.y + 48.0D, origin.z + 48.0D
        );
        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new ShieldSlamPacket(playerEntityId));
        }
    }

    public static void sendBossIntro(ServerPlayer player, int bossEntityId, int durationTicks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BossIntroPacket(bossEntityId, durationTicks));
    }

    public static void sendBossPhase2(ServerPlayer player, int bossEntityId, int durationTicks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BossPhase2Packet(bossEntityId, durationTicks));
    }

    public static void sendCameraShake(ServerLevel level, Vec3 origin, double maxRadius, float baseIntensity, int durationTicks) {
        if (maxRadius <= 0.0D || baseIntensity <= 0.0F) {
            return;
        }
        AABB box = new AABB(
                origin.x - maxRadius, origin.y - maxRadius, origin.z - maxRadius,
                origin.x + maxRadius, origin.y + maxRadius, origin.z + maxRadius
        );
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            double dist = Math.sqrt(player.distanceToSqr(origin));
            if (dist >= maxRadius) {
                continue;
            }
            float falloff = (float) (1.0D - (dist / maxRadius));
            float scaled = baseIntensity * falloff * falloff;
            if (scaled > 0.02F) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CameraShakePacket(scaled, durationTicks));
            }
        }
    }

    public record CameraShakePacket(float intensity, int durationTicks) {
        public static void encode(CameraShakePacket msg, FriendlyByteBuf buf) {
            buf.writeFloat(msg.intensity);
            buf.writeVarInt(msg.durationTicks);
        }

        public static CameraShakePacket decode(FriendlyByteBuf buf) {
            return new CameraShakePacket(buf.readFloat(), buf.readVarInt());
        }

        public static void handle(CameraShakePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    BossIntroClientController.addCombatShake(msg.intensity, msg.durationTicks)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record BossIntroPacket(int bossEntityId, int durationTicks) {
        public static void encode(BossIntroPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.bossEntityId);
            buf.writeVarInt(msg.durationTicks);
        }

        public static BossIntroPacket decode(FriendlyByteBuf buf) {
            return new BossIntroPacket(buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(BossIntroPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    BossIntroClientController.startIntro(msg.bossEntityId, msg.durationTicks)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record BossPhase2Packet(int bossEntityId, int durationTicks) {
        public static void encode(BossPhase2Packet msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.bossEntityId);
            buf.writeVarInt(msg.durationTicks);
        }

        public static BossPhase2Packet decode(FriendlyByteBuf buf) {
            return new BossPhase2Packet(buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(BossPhase2Packet msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    BossIntroClientController.startPhase2(msg.bossEntityId, msg.durationTicks)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record ShieldSlamPacket(int playerEntityId) {
        public static void encode(ShieldSlamPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.playerEntityId);
        }

        public static ShieldSlamPacket decode(FriendlyByteBuf buf) {
            return new ShieldSlamPacket(buf.readVarInt());
        }

        public static void handle(ShieldSlamPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    ShieldSlamAnimTracker.trigger(msg.playerEntityId)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record CyclopsIntroPacket(
            int bossEntityId,
            double carX, double carY, double carZ,
            double perchX, double perchY, double perchZ,
            double landX, double landY, double landZ,
            int durationTicks
    ) {
        public static void encode(CyclopsIntroPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.bossEntityId);
            buf.writeDouble(msg.carX);
            buf.writeDouble(msg.carY);
            buf.writeDouble(msg.carZ);
            buf.writeDouble(msg.perchX);
            buf.writeDouble(msg.perchY);
            buf.writeDouble(msg.perchZ);
            buf.writeDouble(msg.landX);
            buf.writeDouble(msg.landY);
            buf.writeDouble(msg.landZ);
            buf.writeVarInt(msg.durationTicks);
        }

        public static CyclopsIntroPacket decode(FriendlyByteBuf buf) {
            return new CyclopsIntroPacket(
                    buf.readVarInt(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readVarInt()
            );
        }

        public static void handle(CyclopsIntroPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    BossIntroClientController.startCyclopsIntro(
                            msg.bossEntityId,
                            new Vec3(msg.carX, msg.carY, msg.carZ),
                            new Vec3(msg.perchX, msg.perchY, msg.perchZ),
                            new Vec3(msg.landX, msg.landY, msg.landZ),
                            msg.durationTicks
                    )
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record PinPlayerPacket(int playerEntityId, int bossEntityId, boolean pinned) {
        public static void encode(PinPlayerPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.playerEntityId);
            buf.writeVarInt(msg.bossEntityId);
            buf.writeBoolean(msg.pinned);
        }

        public static PinPlayerPacket decode(FriendlyByteBuf buf) {
            return new PinPlayerPacket(buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
        }

        public static void handle(PinPlayerPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    PinPlayerTracker.setPinned(msg.playerEntityId, msg.bossEntityId, msg.pinned)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record MinionLatchPacket(int playerEntityId, int mask) {
        public static void encode(MinionLatchPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.playerEntityId);
            buf.writeVarInt(msg.mask);
        }

        public static MinionLatchPacket decode(FriendlyByteBuf buf) {
            return new MinionLatchPacket(buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(MinionLatchPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    MinionLatchTracker.setMask(msg.playerEntityId, msg.mask)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record CyclopsPhase2Packet(
            int bossEntityId,
            double carX, double carY, double carZ,
            double commsX, double commsY, double commsZ,
            double centerX, double centerY, double centerZ,
            int durationTicks
    ) {
        public static void encode(CyclopsPhase2Packet msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.bossEntityId);
            buf.writeDouble(msg.carX);
            buf.writeDouble(msg.carY);
            buf.writeDouble(msg.carZ);
            buf.writeDouble(msg.commsX);
            buf.writeDouble(msg.commsY);
            buf.writeDouble(msg.commsZ);
            buf.writeDouble(msg.centerX);
            buf.writeDouble(msg.centerY);
            buf.writeDouble(msg.centerZ);
            buf.writeVarInt(msg.durationTicks);
        }

        public static CyclopsPhase2Packet decode(FriendlyByteBuf buf) {
            return new CyclopsPhase2Packet(
                    buf.readVarInt(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readVarInt()
            );
        }

        public static void handle(CyclopsPhase2Packet msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    BossIntroClientController.startCyclopsPhase2(
                            msg.bossEntityId,
                            new Vec3(msg.carX, msg.carY, msg.carZ),
                            new Vec3(msg.commsX, msg.commsY, msg.commsZ),
                            new Vec3(msg.centerX, msg.centerY, msg.centerZ),
                            msg.durationTicks
                    )
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record PonchoGlideC2SPacket(boolean gliding, byte throttle) {
        public static void encode(PonchoGlideC2SPacket msg, FriendlyByteBuf buf) {
            buf.writeBoolean(msg.gliding);
            buf.writeByte(msg.throttle);
        }

        public static PonchoGlideC2SPacket decode(FriendlyByteBuf buf) {
            return new PonchoGlideC2SPacket(buf.readBoolean(), buf.readByte());
        }

        public static void handle(PonchoGlideC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    if (msg.gliding && !UtahraptorPonchoItem.isWearingPoncho(player)) {
                        return;
                    }
                    PonchoGlideHandler.setServerGliding(player, msg.gliding, msg.throttle);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    public record PonchoGlideS2CPacket(int playerEntityId, boolean gliding) {
        public static void encode(PonchoGlideS2CPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.playerEntityId);
            buf.writeBoolean(msg.gliding);
        }

        public static PonchoGlideS2CPacket decode(FriendlyByteBuf buf) {
            return new PonchoGlideS2CPacket(buf.readVarInt(), buf.readBoolean());
        }

        public static void handle(PonchoGlideS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    PonchoGlideTracker.setGliding(msg.playerEntityId, msg.gliding)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record WallJumpC2SPacket(byte wallDir2D) {
        public static void encode(WallJumpC2SPacket msg, FriendlyByteBuf buf) {
            buf.writeByte(msg.wallDir2D);
        }

        public static WallJumpC2SPacket decode(FriendlyByteBuf buf) {
            return new WallJumpC2SPacket(buf.readByte());
        }

        public static void handle(WallJumpC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    Direction dir = Direction.from2DDataValue(msg.wallDir2D & 3);
                    ClawBootsHandler.handleServerWallJump(player, dir);
                }
            });
            ctx.setPacketHandled(true);
        }
    }
}
