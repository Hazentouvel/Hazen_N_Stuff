package net.hazen.hazennstuff.Client;

import net.hazen.hazennstuff.Item.Block.Starforge.StarForgeBlockEntity;
import net.hazen.hazennstuff.Item.Block.Starforge.StarForgeSoundInstance;
import net.hazen.hazentouvelib.Registries.HLKeybinds;
import net.minecraft.client.Minecraft;

public final class HnSClientHelper {
    private HnSClientHelper() {
    }

    public static long getClientGameTime() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null ? mc.level.getGameTime() : 0L;
    }

    public static boolean consumeAbility1Click() {
        return HLKeybinds.ABILITY_1.consumeClick();
    }

    public static void playStarForgeActivate(StarForgeBlockEntity forge) {
        StarForgeSoundInstance.playActivate(forge);
    }

    public static void playStarForgeLoop(StarForgeBlockEntity forge) {
        StarForgeSoundInstance.playLoop(forge);
    }
}
