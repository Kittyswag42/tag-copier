package com.kittyswag.tagcopier;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import java.util.stream.Collectors;

@Mod(value = TagCopier.MODID, dist = Dist.CLIENT)
public class TagCopier {
    public static final String MODID = "tagcopier";

    public static final KeyMapping COPY_TAGS = new KeyMapping(
            "key.tagcopier.copy_tags",
            KeyConflictContext.UNIVERSAL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            "key.categories.tagcopier");

    public TagCopier(IEventBus modBus) {
        modBus.addListener(this::registerKeys);
        NeoForge.EVENT_BUS.addListener(this::onScreenKey);
        NeoForge.EVENT_BUS.addListener(this::onTick);
    }

    private void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(COPY_TAGS);
    }

    /** Inventory, chest, creative and similar screens: copy the tags of the slot under the mouse. */
    private void onScreenKey(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        if (!COPY_TAGS.matches(event.getKeyCode(), event.getScanCode())) return;
        // Don't steal the letter while typing in a search or rename box.
        if (screen.getFocused() instanceof EditBox box && box.canConsumeInput()) return;
        Slot slot = screen.getSlotUnderMouse();
        if (slot == null || !slot.hasItem()) return;
        copyTags(slot.getItem());
        event.setCanceled(true);
    }

    /** No screen open: copy the tags of the item in the main hand. */
    private void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            while (COPY_TAGS.consumeClick()) { /* discard */ }
            return;
        }
        while (COPY_TAGS.consumeClick()) {
            ItemStack held = mc.player.getMainHandItem();
            if (!held.isEmpty()) copyTags(held);
        }
    }

    private static void copyTags(ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!mc.options.advancedItemTooltips) {
            mc.player.displayClientMessage(Component.translatable("message.tagcopier.need_advanced"), true);
            return;
        }
        String text = stack.getTags()
                .map(tag -> "#" + tag.location())
                .sorted()
                .collect(Collectors.joining("\n"));
        if (text.isEmpty()) {
            mc.player.displayClientMessage(Component.translatable("message.tagcopier.none"), true);
            return;
        }
        mc.keyboardHandler.setClipboard(text);
        long count = text.lines().count();
        mc.player.displayClientMessage(Component.translatable("message.tagcopier.copied", count), true);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
