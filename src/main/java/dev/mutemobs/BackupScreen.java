package dev.mutemobs;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class BackupScreen extends Screen {
    private final Screen parent;
    private EditBox source;
    private Button showFolder;
    private Path exportedFile;
    private String status = "Enter an HTTPS URL or a local file path.";
    private boolean busy;
    private boolean closed;

    BackupScreen(Screen parent) {
        super(Component.literal("MuteMobs import / export"));
        this.parent = parent;
    }

    @Override protected void init() {
        int width = Math.min(420, this.width - 20);
        int x = (this.width - width) / 2;
        source = new EditBox(font, x, 50, width, 20, Component.literal("URL or local file path"));
        source.setMaxLength(4096);
        source.setHint(Component.literal("https://... or local file path"));
        addRenderableWidget(source);
        int buttonWidth = (width - 8) / 3;
        addRenderableWidget(Button.builder(Component.literal("Fetch / Import"), b -> start(RuleBackup.Mode.REPLACE))
            .bounds(x, 80, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Merge (replace existing)"), b -> start(RuleBackup.Mode.MERGE_REPLACE))
            .bounds(x + buttonWidth + 4, 80, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Merge (keep existing)"), b -> start(RuleBackup.Mode.MERGE_KEEP))
            .bounds(x + (buttonWidth + 4) * 2, 80, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Export JSON"), b -> {
            if (busy) return;
            try {
                Path file = MuteMobs.exportBackup(MuteMobs.rules);
                exportedFile = file.toAbsolutePath();
                showFolder.visible = true;
                status = "Exported: " + file.toAbsolutePath();
            } catch (IOException e) { status = "Export failed: " + e.getMessage(); }
        }).bounds(x, 110, buttonWidth, 20).build());
        showFolder = addRenderableWidget(Button.builder(Component.literal("Show in folder"), b -> showExport())
            .bounds(x + buttonWidth + 4, 110, buttonWidth, 20).build());
        showFolder.visible = exportedFile != null;
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
            .bounds((this.width - 150) / 2, this.height - 26, 150, 20).build());
    }

    private void showExport() {
        Path file = exportedFile;
        if (file == null) return;
        if (!busy) status = "Exported: " + file;
        CompletableFuture.runAsync(() -> {
            try {
                openExportLocation(file);
            } catch (IOException | RuntimeException e) {
                throw new java.util.concurrent.CompletionException(e);
            }
        }).whenComplete((unused, error) -> {
            if (error != null) Minecraft.getInstance().execute(() -> {
                if (!closed && !busy && file.equals(exportedFile)) {
                    Throwable cause = error.getCause() == null ? error : error.getCause();
                    status = "Exported: " + file + " (Could not open folder: " + cause.getMessage() + ")";
                }
            });
        });
    }

    private static void openExportLocation(Path file) throws IOException {
        if (!Files.exists(file)) throw new IOException("Exported file no longer exists");
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[] command = null;
        boolean windows = os.startsWith("windows");
        if (os.contains("mac") || os.contains("darwin")) {
            command = new String[] {"open", "-R", file.toString()};
        } else if (windows) {
            command = new String[] {"explorer.exe", "/select,", file.toString()};
        } else if (os.contains("linux")) {
            command = new String[] {"xdg-open", file.getParent().toString()};
        }
        IOException failure = null;
        if (command != null) {
            try {
                Process process = new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                // Explorer may return a nonzero exit code even when it opens the window.
                if (windows || !process.waitFor(5, TimeUnit.SECONDS) || process.exitValue() == 0) return;
                failure = new IOException("File manager command failed");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Opening the folder was interrupted", e);
            } catch (IOException e) {
                failure = e;
            }
        }
        if (Desktop.isDesktopSupported()) {
            Desktop desktop = Desktop.getDesktop();
            if (desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
                try {
                    desktop.browseFileDirectory(file.toFile());
                    return;
                } catch (UnsupportedOperationException | IllegalArgumentException ignored) {
                    // Open the folder when selecting a file is unavailable.
                }
            }
            if (desktop.isSupported(Desktop.Action.OPEN)) {
                desktop.open(file.getParent().toFile());
                return;
            }
        }
        throw failure != null ? failure : new IOException("Opening folders is unavailable");
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && exportedFile != null && status.startsWith("Exported: ")) {
            String remaining = status;
            int y = 145;
            while (!remaining.isEmpty() && y < height - 35) {
                String shown = font.plainSubstrByWidth(remaining, width - 20);
                if (shown.isEmpty()) break;
                if (event.x() >= 10 && event.x() < 10 + font.width(shown)
                    && event.y() >= y && event.y() < y + 10) {
                    showExport();
                    return true;
                }
                remaining = remaining.substring(shown.length());
                y += 10;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void start(RuleBackup.Mode mode) {
        if (busy) return;
        String input = source.getValue().trim();
        if (input.isEmpty()) { status = "Enter a URL or file path."; return; }
        busy = true;
        status = "Loading...";
        CompletableFuture.supplyAsync(() -> {
            try {
                byte[] bytes;
                if (input.regionMatches(true, 0, "https://", 0, 8)) bytes = BackupDownload.fetch(input);
                else {
                    if (input.contains("://")) throw new IOException("Only HTTPS URLs are supported");
                    try (var stream = Files.newInputStream(Path.of(input))) { bytes = RuleBackup.read(stream); }
                }
                return RuleBackup.decode(bytes);
            } catch (Exception e) { throw new java.util.concurrent.CompletionException(e); }
        }).orTimeout(25, java.util.concurrent.TimeUnit.SECONDS).whenComplete((imported, error) -> Minecraft.getInstance().execute(() -> {
            if (closed) return;
            busy = false;
            if (error != null) {
                Throwable cause = error.getCause() == null ? error : error.getCause();
                status = cause instanceof java.util.concurrent.TimeoutException ? "Import timed out."
                    : "Import failed: " + cause.getMessage();
                return;
            }
            try {
                MuteMobs.importBackup(imported, mode);
                Minecraft.getInstance().gui.setScreen(SettingsScreen.create(parent));
            } catch (IOException e) { status = "Import failed: " + e.getMessage(); }
        }));
    }

    @Override public void onClose() {
        Minecraft.getInstance().gui.setScreen(SettingsScreen.create(parent));
    }

    @Override public void removed() {
        closed = true;
        super.removed();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, getTitle(), width / 2, 20, 0xffffffff);
        String remaining = status;
        int y = 145;
        while (!remaining.isEmpty() && y < height - 35) {
            String shown = font.plainSubstrByWidth(remaining, width - 20);
            if (shown.isEmpty()) break;
            boolean link = exportedFile != null && status.startsWith("Exported: ");
            graphics.text(font, Component.literal(shown), 10, y, link ? 0xff55aaff : 0xffffffff);
            if (link) graphics.fill(10, y + 9, 10 + font.width(shown), y + 10, 0xff55aaff);
            remaining = remaining.substring(shown.length());
            y += 10;
        }
    }
}
