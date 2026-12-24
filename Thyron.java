package pl.thyron;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.util.InputUtil;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class Thyron implements ClientModInitializer {
    public static final Properties CFG = new Properties();
    public static int profile = 1;
    private boolean wasDown, openRequested;

    private static Path file() { return Path.of("config", "thyron-" + profile + ".properties"); }
    public static boolean on(String k) { return Boolean.parseBoolean(CFG.getProperty(k, "false")); }
    public static int num(String k, int def) {
        try { return Integer.parseInt(CFG.getProperty(k, "" + def)); } catch (NumberFormatException e) { return def; }
    }
    public static boolean save() {
        try {
            Files.createDirectories(file().getParent());
            try (Writer w = Files.newBufferedWriter(file())) { CFG.store(w, "Thyron"); }
            return true;
        } catch (IOException e) { return false; }
    }
    // nieudany odczyt nie kasuje biezacych ustawien
    public static boolean load() {
        Properties read = new Properties();
        try (Reader r = Files.newBufferedReader(file())) { read.load(r); }
        catch (IOException e) { return false; }
        CFG.clear();
        CFG.putAll(read);
        return true;
    }
    private static final Path LAST = Path.of("config", "thyron-profile.txt");
    public static void switchProfile(int next) {
        save();
        profile = next;
        if (!load()) CFG.clear(); // nowy profil startuje z domyslnymi
        try { Files.writeString(LAST, "" + next); } catch (IOException ignored) { }
    }
    private static void loadLastProfile() {
        try { profile = Math.max(1, Math.min(3, Integer.parseInt(Files.readString(LAST).trim()))); }
        catch (IOException | NumberFormatException ignored) { }
        load();
    }

    @Override
    public void onInitializeClient() {
        loadLastProfile();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
                dispatcher.register(ClientCommandManager.literal("thyron").executes(ctx -> {
                    openRequested = true; // otwieramy w nastepnym ticku, po zamknieciu czatu
                    return 1;
                })));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            long window = mc.getWindow().getHandle();
            // prawy Shift (344) dziala zawsze, plus klawisz ustawiony w Bind
            boolean down = InputUtil.isKeyPressed(window, 344) || InputUtil.isKeyPressed(window, num("bind", 344));
            if (mc.currentScreen == null && (openRequested || down && !wasDown)) {
                openRequested = false;
                mc.setScreen(new ClickGui());
            }
            wasDown = down;
        });
        HudRenderCallback.EVENT.register((ctx, tick) -> {
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            if (mc.options.hudHidden || mc.currentScreen instanceof ClickGui) return;
            int accent = ClickGui.hudColor();
            ctx.drawTextWithShadow(mc.textRenderer, "Thyron Client", 4, 4, accent);
            ctx.drawTextWithShadow(mc.textRenderer, "FPS: " + mc.getCurrentFps(), 4, 15, 0xFFFFFFFF);
            ctx.drawTextWithShadow(mc.textRenderer, "Menu: prawy Shift lub /thyron", 4, 26, 0xFFAAAAAA);
            // wlaczone moduly, najdluzsze nazwy u gory
            List<String> names = new ArrayList<>();
            for (String k : CFG.stringPropertyNames()) if (!k.contains(".") && on(k)) names.add(k);
            names.sort(Comparator.<String>comparingInt(mc.textRenderer::getWidth).reversed().thenComparing(Comparator.naturalOrder()));
            int y = 4;
            for (String s : names) {
                ctx.drawTextWithShadow(mc.textRenderer, s, ctx.getScaledWindowWidth() - mc.textRenderer.getWidth(s) - 4, y, accent);
                y += 11;
            }
        });
    }
}
