package org.trivait.minigamesmod.gui.widget;

import me.shedaniel.autoconfig.AutoConfigClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ScaledWidgetSprites;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.trivait.minigamesmod.config.Config;

public class MainConfigButton extends SpriteIconButton {

    private static final Identifier DEFAULT_TEXTURE = Identifier.fromNamespaceAndPath("minigamesmod", "icon/config");
    private static final Identifier HOVER_TEXTURE = Identifier.fromNamespaceAndPath("minigamesmod", "icon/config_hover");

    public MainConfigButton(int x, int y) {
        super(x, y, 20, 20, Component.empty(), new ScaledWidgetSprites(new WidgetSprites(DEFAULT_TEXTURE, HOVER_TEXTURE), 20, 20), DisplayState.ICON_ONLY, button -> {
            Minecraft client = Minecraft.getInstance();
            Screen screen = client.gui.screen();
            screen.onClose();
            client.gui.setScreen(AutoConfigClient.getConfigScreen(Config.class, screen).get());
        }, Tooltip.create(Component.translatable("minigame.config.btn")), Button.DEFAULT_NARRATION, false);
    }
}