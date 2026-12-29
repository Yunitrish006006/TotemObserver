package dev.totem.nexus.client;

import dev.totem.nexus.network.SpaceUnitFriendsPayload;
import dev.totem.nexus.network.SpaceUnitMapPayload;
import dev.totem.nexus.network.SpaceUnitRegistrationPreviewPayload;
import dev.totem.nexus.space.TeleportInterfaceType;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;

/** Test-only constructor bridge for Nexus package-private production screens. */
public final class ObserverNexusIntegrationFixture {
    private ObserverNexusIntegrationFixture() {}

    public static Screen friends(SpaceUnitFriendsPayload payload) {
        return new NexusSpaceUnitFriendsScreen(null, payload);
    }

    public static Screen registration(SpaceUnitRegistrationPreviewPayload payload) {
        return new NexusSpaceUnitRegistrationPreviewScreen(payload);
    }

    public static String mapName(Screen screen) {
        return ((NexusSpaceUnitMapScreen) screen).observerPayload().sourceName();
    }

    public static boolean isFilledMap(Screen screen, int mapId) {
        SpaceUnitMapPayload payload = ((NexusSpaceUnitMapScreen) screen).observerPayload();
        return payload.interfaceType() == TeleportInterfaceType.FILLED_MAP && payload.mapId() == mapId;
    }

    public static void prepareZoomedMapView(Screen screen) {
        NexusSpaceUnitMapScreen map = (NexusSpaceUnitMapScreen) screen;
        var client = net.minecraft.client.Minecraft.getInstance();
        // Production zoom depends on the initialized Screen and actual map scale.
        // A synthetic ID without terrain is intentionally limited to 100%.
        var data = net.minecraft.world.level.saveddata.maps.MapItemSavedData.createForClient(
                (byte) 1, false, client.level.dimension());
        java.util.Arrays.fill(data.colors, net.minecraft.world.level.material.MapColor.GRASS
                .getPackedId(net.minecraft.world.level.material.MapColor.Brightness.NORMAL));
        client.level.overrideMapData(new net.minecraft.world.level.saveddata.maps.MapId(
                map.observerPayload().mapId()), data);
        client.setScreenAndShow(map);
        if (!map.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_EQUALS, 0, 0, false))
                || !map.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_DOWN, 0, com.mojang.blaze3d.platform.InputConstants.MOD_SHIFT, false))) {
            throw new AssertionError("Nexus map did not accept zoom and keyboard pan controls");
        }
        if (!hasZoomedMapView(map)) {
            throw new AssertionError("Nexus source fixture did not reach zoom 2 and pan (0, -16)");
        }
    }

    public static boolean hasZoomedMapView(Screen screen) {
        NexusSpaceUnitMapScreen map = (NexusSpaceUnitMapScreen) screen;
        return map.observerMapZoom() == 2
                && map.observerMapPanX() == 0
                && map.observerMapPanY() == -16;
    }

    public static boolean isCompass(Screen screen) {
        SpaceUnitMapPayload payload = ((NexusSpaceUnitMapScreen) screen).observerPayload();
        return payload.interfaceType() == TeleportInterfaceType.COMPASS
                && payload.mapId() == SpaceUnitMapPayload.NO_MAP_ID
                && ((NexusSpaceUnitMapScreen) screen).compassTeleportPresentationForVisualTest();
    }

    public static boolean isRecoveryCompass(Screen screen) {
        SpaceUnitMapPayload payload = ((NexusSpaceUnitMapScreen) screen).observerPayload();
        return payload.interfaceType() == TeleportInterfaceType.RECOVERY_COMPASS
                && payload.mapId() == SpaceUnitMapPayload.NO_MAP_ID
                && ((NexusSpaceUnitMapScreen) screen).compassTeleportPresentationForVisualTest();
    }

    public static boolean isManagementOnly(Screen screen, TeleportInterfaceType interfaceType) {
        SpaceUnitMapPayload payload = ((NexusSpaceUnitMapScreen) screen).observerPayload();
        return payload.interfaceType() == interfaceType
                && payload.mapId() == SpaceUnitMapPayload.NO_MAP_ID
                && ((NexusSpaceUnitMapScreen) screen).managementOnlyPresentationForVisualTest();
    }

    public static int friendCount(Screen screen) {
        return ((NexusSpaceUnitFriendsScreen) screen).observerPayload().entries().size();
    }

    public static int registrationTier(Screen screen) {
        return ((NexusSpaceUnitRegistrationPreviewScreen) screen).observerPayload().tier();
    }

    public static int deathEntryCount(Screen screen) {
        return ((NexusDeathNodeAdminScreen) screen).observerPayload().entries().size();
    }
}
