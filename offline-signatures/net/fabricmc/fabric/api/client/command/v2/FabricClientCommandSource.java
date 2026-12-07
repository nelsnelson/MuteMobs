package net.fabricmc.fabric.api.client.command.v2;
public interface FabricClientCommandSource { boolean attended(); net.minecraft.client.Minecraft getClient(); void sendFeedback(net.minecraft.network.chat.Component c); }
