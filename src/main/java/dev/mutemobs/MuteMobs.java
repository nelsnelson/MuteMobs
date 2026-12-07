package dev.mutemobs;

import com.mojang.blaze3d.platform.InputConstants;
import dev.mutemobs.mixin.SoundManagerAccessor;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.EntityHitResult;

public final class MuteMobs implements ClientModInitializer {
    static Rules rules = new Rules();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("mutemobs.properties");
    private static final System.Logger LOG = System.getLogger("MuteMobs");
    private static ClientLevel armedLevel;
    private static boolean openConfig;

    @Override
    public void onInitializeClient() {
        MinecartDiagnostics.initialized();
        KeyMapping openSettings = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.mutemobs.open_settings", InputConstants.Type.KEYSYM, InputConstants.KEY_K,
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("mutemobs", "controls"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openSettings.consumeClick()) {
                if (client.level != null && client.gui.screen() == null) {
                    client.gui.setScreen(SettingsScreen.create(null));
                }
            }
        });
        try {
            rules = Rules.load(FILE);
        } catch (IOException | IllegalArgumentException e) {
            LOG.log(System.Logger.Level.ERROR, "Cannot load MuteMobs settings", e);
        }
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(
            ClientCommands.literal("mutemob")
                .requires(FabricClientCommandSource::attended)
                .executes(command -> {
                    Minecraft client = command.getSource().getClient();
                    if (client.level == null) return 0;
                    armedLevel = client.level;
                    command.getSource().sendFeedback(Component.literal(
                        "MuteMobs: right-click a mob, minecart or boat with an empty main hand to toggle its mute."));
                    return 1;
                })
                .then(ClientCommands.literal("cancel").executes(command -> {
                    armedLevel = null;
                    command.getSource().sendFeedback(Component.literal("MuteMobs: selection cancelled."));
                    return 1;
                }))
                .then(ClientCommands.literal("config").executes(command -> {
                    openConfig = true;
                    return 1;
                }))));
    }

    static String type(Entity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
    }

    static String customName(Entity e) {
        Component name = e.getCustomName();
        return name == null ? null : name.getString();
    }

    public static float volume(Entity entity) {
        return supported(entity) ? rules.volume(entity.getUUID(), type(entity), customName(entity)) / 100.0f : 1.0f;
    }

    public static boolean supported(Entity entity) {
        return entity instanceof Mob || entity instanceof AbstractMinecart || entity instanceof AbstractBoat;
    }

    public static String minecartDiagnostic(Entity entity) {
        String type = type(entity);
        String name = customName(entity);
        return "id=" + entity.getUUID() + " type=" + type + " name=" + name
            + " enabled=" + rules.enabled + " typeRule=" + rules.types.contains(type)
            + " typeVolume=" + rules.typeVolume(type)
            + " individualRule=" + rules.individuals.containsKey(entity.getUUID())
            + " nameRule=" + (name != null && rules.names.contains(new Rules.Named(type, name)))
            + " effectiveVolume=" + rules.volume(entity.getUUID(), type, name);
    }

    static boolean save() {
        refreshSounds();
        try {
            rules.save(FILE);
            return true;
        } catch (IOException e) {
            LOG.log(System.Logger.Level.ERROR, "Cannot save MuteMobs settings", e);
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) client.player.sendSystemMessage(Component.literal(
                "MuteMobs: changes apply now, but saving failed. See the game log."));
            return false;
        }
    }

    static Path exportBackup(Rules source) throws IOException {
        byte[] bytes = RuleBackup.encode(source);
        RuleBackup.decode(bytes);
        Path directory = FILE.getParent().resolve("mutemobs-backups");
        Files.createDirectories(directory);
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path file = Files.createTempFile(directory, "mutemobs-" + stamp + "-", ".json");
        try {
            Files.write(file, bytes);
            return file;
        } catch (IOException e) {
            Files.deleteIfExists(file);
            throw e;
        }
    }

    static void importBackup(Rules imported, RuleBackup.Mode mode) throws IOException {
        Rules replacement = RuleBackup.combine(rules, imported, mode);
        // Ensure the merged configuration can itself be exported and restored.
        RuleBackup.decode(RuleBackup.encode(replacement));
        exportBackup(rules);
        replacement.save(FILE);
        rules = replacement;
        refreshSounds();
    }

    static void refreshSounds() {
        var manager = Minecraft.getInstance().getSoundManager();
        ((LiveSoundController) ((SoundManagerAccessor) manager).mutemobs$getSoundEngine()).mutemobs$refreshVolumes();
    }

    public static void tick(Minecraft client) {
        if (armedLevel != client.level) armedLevel = null;
        if (openConfig) {
            openConfig = false;
            if (client.level != null) client.gui.setScreen(SettingsScreen.create(null));
        }
    }

    public static boolean select(Minecraft client) {
        if (armedLevel == null || armedLevel != client.level || client.player == null
            || !client.player.getMainHandItem().isEmpty()
            || !(client.hitResult instanceof EntityHitResult hit) || !supported(hit.getEntity())) {
            return false;
        }
        Entity mob = hit.getEntity();
        armedLevel = null;
        String label = mob.getName().getString() + " [" + type(mob) + "]";
        boolean selected = rules.individuals.containsKey(mob.getUUID());
        if (selected) {
            rules.individuals.remove(mob.getUUID());
            rules.unmutedIndividuals.remove(mob.getUUID());
            rules.individualVolumes.remove(mob.getUUID());
        }
        else rules.individuals.put(mob.getUUID(), label);
        save();
        String state = selected ? "Individual mute removed" : "Individual mute added";
        if (selected && rules.mutesType(type(mob))) state += " (type rule still matches)";
        else if (selected && rules.matchesName(type(mob), customName(mob))) state += " (name rule still matches)";
        if (!rules.enabled) state += " (muting is disabled in settings)";
        client.player.sendSystemMessage(Component.literal("MuteMobs: " + state + ": " + label));
        return true;
    }

    static DoubleSupplier positionVolume(ClientLevel level, SoundEvent event, SoundSource source,
                                         double x, double y, double z) {
        if (level != Minecraft.getInstance().level) return null;
        String sound = event.location().toString();
        boolean generic = SoundMatch.genericMobSound(sound);
        if (!generic && !sound.contains(":entity.")) return null;
        List<SoundMatch.LiveCandidate<Entity>> matches = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) {
            if (!supported(e) || e.getSoundSource() != source) continue;
            double dx = e.getX() - x;
            double dy = e.getY() - y;
            double dz = e.getZ() - z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance > 4.0) continue;
            if (!generic && !SoundMatch.matchesFamily(sound, type(e))) continue;
            matches.add(new SoundMatch.LiveCandidate<>(e, distance));
        }
        if (matches.stream().noneMatch(match -> match.distanceSquared() <= 1.5 * 1.5)) {
            String type = source == SoundSource.NEUTRAL ? SoundMatch.unambiguousType(sound) : null;
            if (type == null) return null;
            return () -> rules.effectiveTypeVolume(type) / 100.0;
        }
        return () -> SoundMatch.liveVolume(matches,
            e -> rules.volume(e.getUUID(), type(e), customName(e))) / 100.0;
    }
}
