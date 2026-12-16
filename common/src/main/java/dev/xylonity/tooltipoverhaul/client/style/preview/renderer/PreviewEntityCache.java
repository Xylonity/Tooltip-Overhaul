package dev.xylonity.tooltipoverhaul.client.style.preview.renderer;

import net.minecraft.world.entity.EntityTypes;
import com.mojang.authlib.GameProfile;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.UUID;

public final class PreviewEntityCache {

    private static final GameProfile PROFILE = new GameProfile(new UUID(0L, 0L), "");
    private static final PlayerSkin SKIN = new PlayerSkin(new ClientAsset.ResourceTexture(TooltipOverhaul.pathOf("preview/dummy")), null, null, PlayerModelType.WIDE, true);

    // Preview entities never join the level, but 26.3 refuses to read the id of an entity that never got one
    private static final int ARMOR_STAND_ID = -0x7A11;
    private static final int PLAYER_ID = -0x7A12;

    private static ArmorStand armorStand;
    private static PreviewPlayer player;

    public static void clear() {
        armorStand = null;
        player = null;
    }

    static ArmorStand armorStand(ClientLevel level) {
        if (armorStand == null || armorStand.level() != level) {
            armorStand = new ArmorStand(EntityTypes.ARMOR_STAND, level);
            armorStand.setNoBasePlate(true);
            armorStand.setId(ARMOR_STAND_ID);
        }

        return armorStand;
    }

    static RemotePlayer player(ClientLevel level, boolean usePlayerSkin) {
        if (player == null || player.level() != level) {
            player = new PreviewPlayer(level);
            player.setId(PLAYER_ID);
        }

        player.usePlayerSkin = usePlayerSkin;

        return player;
    }

    private static final class PreviewPlayer extends RemotePlayer {

        private boolean usePlayerSkin;

        private PreviewPlayer(ClientLevel level) {
            super(level, PROFILE);
        }

        @Override
        public PlayerSkin getSkin() {
            final var local = Minecraft.getInstance().player;
            return usePlayerSkin && local != null ? local.getSkin() : SKIN;
        }

    }

}
