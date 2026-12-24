package pl.thyron;

import imgui.*;
import imgui.flag.*;
import imgui.gl3.ImGuiImplGl3;
import imgui.glfw.ImGuiImplGlfw;
import imgui.type.ImString;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import net.minecraft.text.Text;
import java.nio.file.*;
import java.util.*;

public class ClickGui extends Screen {
    private static final float[][] ACCENTS = {{0.55f, 0.45f, 1f}, {0.25f, 0.6f, 1f}, {1f, 0.35f, 0.55f}, {0.2f, 0.82f, 0.6f}};
    private static final String[] CATS = {"Combat", "Movement", "Misc", "Render"};
    private static final int LOOK = 4;
    // {kategoria, nazwa, ustawienia...}: t=przelacznik, s=suwak (min,max,start), m=tryb
    private static final String[][] MODS = {
        {"0", "Aim Assist", "t:Teams", "t:Ignore Friends", "m:Checks:Block Break,None", "t:Silent Aim", "m:Interpolation:Linear,Smooth"},
        {"0", "Auto Totem", "s:Swap Delay:0:10:1", "m:Factor:Health,Crystals,Fall", "t:Legit"},
        {"0", "Criticals", "m:Mode:Packet,Jump", "t:Magic Crit"},
        {"0", "Kill Aura", "s:Range:3:6:3", "t:Teams"},
        {"1", "Sprint", "t:Omni"}, {"1", "Speed", "s:Value:1:5:1"}, {"1", "Fly", "m:Mode:Vanilla,Glide"},
        {"2", "Auto Eat", "s:Hunger:1:20:14"}, {"2", "Auto Reconnect", "s:Delay:1:30:5"},
        {"1", "Step", "s:Height:1:3:1"}, {"1", "No Fall", "m:Mode:Packet,Ground"},
        {"2", "Fast Place", "s:Delay:0:4:1"}, {"2", "Auto Tool", "t:Swap Back"},
        {"3", "Tracers", "t:Players", "s:Width:1:5:1"}, {"3", "Name Tags", "t:Health", "t:Armor"},
        {"3", "ESP", "t:Players", "t:Mobs"}, {"3", "Fullbright", "s:Gamma:1:10:5"}};

    private static final ImGuiImplGlfw GLFW = new ImGuiImplGlfw();
    private static final ImGuiImplGl3 GL3 = new ImGuiImplGl3();
    private static boolean ready;
    private static float k = 1, baseK = 1;
    private static final float WIN_W = 800, WIN_H = 520, SIDE_W = 170, CTRL_W = 140;
    private static int cat = 0, lastCat = 0;
    private final ImString search = new ImString(32);
    private boolean binding;
    private String toast = "";
    private float toastTime;
    private final Map<String, Float> anims = new HashMap<>();

    // plynne dochodzenie do celu, niezalezne od FPS
    private float anim(String id, float target, float speed) {
        float v = anims.getOrDefault(id, id.startsWith("t:") || id.startsWith("side") ? target : 0f);
        v += (target - v) * Math.min(1f, ImGui.getIO().getDeltaTime() * speed);
        anims.put(id, v);
        return v;
    }

    private static final String[] BG_NAMES = {"Brak", "Aurora", "Gwiazdy", "Fale", "Plazma", "Heksy"};
    private static final ShaderProgramKey[] BG = {null, shader("aurora"), shader("stars"), shader("waves"), shader("plasma"), shader("hex")};
    private static final ShaderProgramKey GLOW = shader("glow");

    private static ShaderProgramKey shader(String name) {
        return new ShaderProgramKey(Identifier.of("thyrongui", "core/" + name), VertexFormats.POSITION_TEXTURE_COLOR, Defines.EMPTY);
    }

    // 0 = bez shaderow; stare ustawienie cfg.shaders=false nadal dziala
    private static int bg() {
        int def = "false".equals(Thyron.CFG.getProperty("cfg.shaders")) ? 0 : 1;
        return Math.floorMod(Thyron.num("cfg.bg", def), BG_NAMES.length);
    }

    // poswiata i tlo okna rysowane shaderami, dokladnie pod oknem ImGui
    private void background(DrawContext ctx) {
        float open = anims.getOrDefault("open", 0f);
        float gs = (float) client.getWindow().getScaleFactor();
        float sw = client.getWindow().getFramebufferWidth(), sh = client.getWindow().getFramebufferHeight();
        float w = Math.min(WIN_W * k, sw - 20), h = Math.min(WIN_H * k, sh - 20);
        float x0 = (sw - w) / 2 / gs, y0 = ((sh - h) / 2 + (1 - open) * 40 * k) / gs;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float[] c = theme();
        // promien w jednostkach projektu (shader zaklada okno 800x520)
        RenderSystem.setShaderColor(c[0], c[1], c[2], rounding() * k * WIN_W / w / 100f);
        if (glow()) quad(ctx, GLOW, x0, y0, w / gs, h / gs, 40, open);
        if (bg() > 0) quad(ctx, BG[bg()], x0, y0, w / gs, h / gs, 0, open);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    // margin w jednostkach projektu (okno 800x520)
    private void quad(DrawContext ctx, ShaderProgramKey key, float x, float y, float w, float h, float margin, float alpha) {
        float[] a = accent();
        int col = (int) (255 * alpha) << 24 | (int) (a[0] * 255) << 16 | (int) (a[1] * 255) << 8 | (int) (a[2] * 255);
        float mx = margin * w / WIN_W, my = margin * h / WIN_H;
        float u = WIN_W / 2 + margin, v = WIN_H / 2 + margin;
        RenderSystem.setShader(key);
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        b.vertex(m, x - mx, y - my, 0).texture(-u, -v).color(col);
        b.vertex(m, x - mx, y + h + my, 0).texture(-u, v).color(col);
        b.vertex(m, x + w + mx, y + h + my, 0).texture(u, v).color(col);
        b.vertex(m, x + w + mx, y - my, 0).texture(u, -v).color(col);
        BufferRenderer.drawWithGlobalProgram(b.end());
    }

    static int hudColor() {
        float[] a = accent();
        return 0xFF000000 | (int) (a[0] * 255) << 16 | (int) (a[1] * 255) << 8 | (int) (a[2] * 255);
    }

    // ---- wyglad ----
    private static final String[] THEMES = {"Ciemny", "Czarny", "Granat", "Grafit"};
    private static final float[][] THEME_BG = {{0.055f, 0.055f, 0.075f}, {0.008f, 0.008f, 0.01f}, {0.045f, 0.075f, 0.14f}, {0.12f, 0.12f, 0.128f}};
    private static final String[] SIZES = {"80%", "90%", "100%", "110%", "120%"};

    private static float[] theme() { return THEME_BG[Math.floorMod(Thyron.num("look.theme", 0), THEMES.length)]; }
    private static int rounding() { return Math.max(0, Math.min(24, Thyron.num("look.round", 14))); }
    private static float cardAlpha() { return Math.max(30, Math.min(100, Thyron.num("look.cards", 90))) / 100f; }
    private static int size() { return Math.max(0, Math.min(SIZES.length - 1, Thyron.num("look.size", 2))); }
    private static boolean glow() { return !"false".equals(Thyron.CFG.getProperty("look.glow")); }

    private static void shade(int id, float add) {
        float[] c = theme();
        color(id, c[0] + add, c[1] + add, c[2] + add);
    }

    // stosowane co klatke, wiec zmiany widac od razu
    private void applyLook() {
        float scale = 0.8f + size() * 0.1f;
        k = baseK * scale;
        ImGui.getIO().setFontGlobalScale(scale);
        ImGuiStyle s = ImGui.getStyle();
        float r = rounding() * k;
        s.setWindowRounding(r); s.setChildRounding(r * 0.7f); s.setPopupRounding(r * 0.6f);
        s.setFrameRounding(r * 0.45f); s.setGrabRounding(r * 0.45f);
        shade(ImGuiCol.PopupBg, 0.035f);
        shade(ImGuiCol.Border, 0.095f);
        shade(ImGuiCol.FrameBg, 0.065f);
        shade(ImGuiCol.FrameBgHovered, 0.095f);
        shade(ImGuiCol.FrameBgActive, 0.115f);
        shade(ImGuiCol.Button, 0.065f);
        shade(ImGuiCol.ButtonHovered, 0.115f);
        shade(ImGuiCol.ButtonActive, 0.145f);
        shade(ImGuiCol.Header, 0.075f);
        shade(ImGuiCol.HeaderHovered, 0.055f);
        shade(ImGuiCol.HeaderActive, 0.075f);
    }

    private void row(String label) {
        ImGui.alignTextToFramePadding();
        ImGui.textDisabled(label);
        ImGui.sameLine(ImGui.getWindowContentRegionMaxX() - 200 * k);
        ImGui.setNextItemWidth(200 * k);
    }

    private void combo(String label, String key, String[] options, int current) {
        row(label);
        if (ImGui.beginCombo("##" + key, options[current])) {
            for (int i = 0; i < options.length; i++)
                if (ImGui.selectable(options[i], i == current)) Thyron.CFG.setProperty(key, "" + i);
            ImGui.endCombo();
        }
    }

    private void slider(String label, String key, int value, int min, int max, String format) {
        bar(key, label, value, min, max, String.format(format, value));
    }

    private void appearance() {
        float[] c = theme();
        ImGui.pushStyleColor(ImGuiCol.ChildBg, c[0] + 0.025f, c[1] + 0.025f, c[2] + 0.03f, cardAlpha());
        float height = ImGui.getStyle().getWindowPaddingY() * 2 + 9 * ImGui.getFrameHeight() + 8 * ImGui.getStyle().getItemSpacingY() + 2 * barHeight() + 2;
        ImGui.beginChild("look", 0, height, true, ImGuiWindowFlags.NoScrollbar);
        combo("Motyw", "look.theme", THEMES, Math.floorMod(Thyron.num("look.theme", 0), THEMES.length));

        row("Kolor");
        float dot = ImGui.getFrameHeight();
        for (int i = 0; i < ACCENTS.length; i++) {
            if (i > 0) ImGui.sameLine();
            float x = ImGui.getCursorScreenPosX(), y = ImGui.getCursorScreenPosY();
            if (ImGui.invisibleButton("##accent" + i, dot, dot)) Thyron.CFG.setProperty("accent", "" + i);
            ImDrawList d = ImGui.getWindowDrawList();
            float r = dot / 2;
            d.addCircleFilled(x + r, y + r, r * (ImGui.isItemHovered() ? 0.68f : 0.55f),
                    ImGui.getColorU32(ACCENTS[i][0], ACCENTS[i][1], ACCENTS[i][2], 1f), 24);
            if (ACCENTS[i] == accent()) d.addCircle(x + r, y + r, r * 0.85f, ImGui.getColorU32(1f, 1f, 1f, 0.9f), 24, 1.5f * k);
        }

        combo("Shader", "cfg.bg", BG_NAMES, bg());
        combo("Rozmiar okna", "look.size", SIZES, size());
        slider("Zaokraglenie", "look.round", rounding(), 0, 24, "%d");
        slider("Krycie kart", "look.cards", Math.round(cardAlpha() * 100), 30, 100, "%d%%");
        ImGui.alignTextToFramePadding();
        ImGui.textDisabled("Poswiata");
        ImGui.sameLine(ImGui.getWindowContentRegionMaxX() - toggleWidth());
        toggle("look.glow", true);
        row("Klawisz menu");
        String bind = InputUtil.fromKeyCode(Thyron.num("bind", 344), 0).getLocalizedText().getString();
        if (ImGui.button((binding ? "Wcisnij klawisz..." : bind) + "###bind", 200 * k, 0)) binding = true;
        if (ImGui.button("Przywroc domyslne", -1, 0)) {
            for (String key : new String[]{"look.theme", "look.round", "look.cards", "look.size", "look.glow", "cfg.bg", "cfg.shaders", "accent"})
                Thyron.CFG.remove(key);
            notify("Domyslny wyglad");
        }
        ImGui.endChild();
        ImGui.popStyleColor();
    }

    public ClickGui() { super(Text.literal("Thyron")); }

    private void init(long window) {
        ImGui.createContext();
        ImGuiIO io = ImGui.getIO();
        io.setIniFilename(null);
        baseK = k = Math.max(1f, client.getWindow().getFramebufferHeight() / 900f);
        String font = "C:\\Windows\\Fonts\\segoeui.ttf";
        if (Files.exists(Path.of(font))) io.getFonts().addFontFromFileTTF(font, 18 * k);
        ImGuiStyle s = ImGui.getStyle();
        s.setWindowRounding(14); s.setChildRounding(10); s.setFrameRounding(6);
        s.setPopupRounding(8); s.setGrabRounding(6); s.setScrollbarRounding(8);
        s.setWindowPadding(14, 14); s.setFramePadding(10, 5); s.setItemSpacing(10, 9);
        s.setWindowBorderSize(0); s.setChildBorderSize(1); s.setScrollbarSize(8);
        s.scaleAllSizes(k);
        color(ImGuiCol.WindowBg, 0.055f, 0.055f, 0.075f);
        ImGui.getStyle().setColor(ImGuiCol.ChildBg, 0f, 0f, 0f, 0f);
        color(ImGuiCol.PopupBg, 0.09f, 0.09f, 0.12f);
        color(ImGuiCol.Border, 0.15f, 0.15f, 0.2f);
        color(ImGuiCol.FrameBg, 0.12f, 0.12f, 0.16f);
        color(ImGuiCol.FrameBgHovered, 0.15f, 0.15f, 0.2f);
        color(ImGuiCol.FrameBgActive, 0.17f, 0.17f, 0.23f);
        color(ImGuiCol.Button, 0.12f, 0.12f, 0.16f);
        color(ImGuiCol.ButtonHovered, 0.17f, 0.17f, 0.23f);
        color(ImGuiCol.Header, 0.13f, 0.13f, 0.18f);
        color(ImGuiCol.HeaderHovered, 0.11f, 0.11f, 0.15f);
        color(ImGuiCol.HeaderActive, 0.13f, 0.13f, 0.18f);
        color(ImGuiCol.ButtonActive, 0.2f, 0.2f, 0.27f);
        color(ImGuiCol.TextDisabled, 0.56f, 0.56f, 0.66f);
        color(ImGuiCol.Separator, 0.16f, 0.16f, 0.22f);
        GLFW.init(window, true);
        GL3.init("#version 150");
        ready = true;
    }

    private static void color(int id, float r, float g, float b) { ImGui.getStyle().setColor(id, r, g, b, 1f); }

    private void toggle(String key) { toggle(key, false); }

    private void toggle(String key, boolean def) {
        boolean on = Boolean.parseBoolean(Thyron.CFG.getProperty(key, "" + def));
        float size = toggleWidth();
        float x = ImGui.getCursorScreenPosX(), y = ImGui.getCursorScreenPosY();
        if (ImGui.invisibleButton("##" + key, size, size)) Thyron.CFG.setProperty(key, "" + !on);
        float t = anim("t:" + key, on ? 1 : 0, 14);
        ImDrawList d = ImGui.getWindowDrawList();
        float round = 4 * k;
        d.addRectFilled(x, y, x + size, y + size, ImGui.getColorU32(ImGuiCol.FrameBg), round);
        d.addRect(x, y, x + size, y + size, ImGui.getColorU32(1f, 1f, 1f, ImGui.isItemHovered() ? 0.3f : 0.1f), round);
        if (t > 0.01f) {
            d.addRectFilled(x, y, x + size, y + size, accentColor(t), round);
            int tick = ImGui.getColorU32(1f, 1f, 1f, t);
            d.addLine(x + size * 0.24f, y + size * 0.52f, x + size * 0.43f, y + size * 0.70f, tick, 2 * k);
            d.addLine(x + size * 0.43f, y + size * 0.70f, x + size * 0.77f, y + size * 0.32f, tick, 2 * k);
        }
    }

    private static float[] accent() { return ACCENTS[Math.floorMod(Thyron.num("accent", 0), ACCENTS.length)]; }

    private static int accentColor(float alpha) {
        float[] a = accent();
        return ImGui.getColorU32(a[0], a[1], a[2], alpha);
    }

    private static float toggleWidth() { return ImGui.getFrameHeight() * 0.66f; }

    private static float barHeight() { return 10 * k; }

    // suwak: nazwa po lewej, wartosc po prawej, pod spodem cienka linia z kropka
    private void bar(String key, String label, int value, int min, int max, String text) {
        float left = ImGui.getCursorPosX(), top = ImGui.getCursorPosY();
        float right = ImGui.getWindowContentRegionMaxX();
        ImVec2 ts = new ImVec2();
        ImGui.calcTextSize(ts, text);
        ImGui.alignTextToFramePadding();
        ImGui.textDisabled(label);
        ImGui.sameLine(right - ts.x);
        float[] a = accent();
        ImGui.textColored(a[0], a[1], a[2], 1f, text.replace("%", "%%")); // ImGui czyta % jak format
        ImGui.setCursorPos(left, top + ImGui.getFrameHeight());
        float w = right - left, h = barHeight();
        float x = ImGui.getCursorScreenPosX(), y = ImGui.getCursorScreenPosY();
        ImGui.invisibleButton("##" + key, w, h);
        float pad = 5 * k;
        if (ImGui.isItemActive()) {
            float f = Math.max(0, Math.min(1, (ImGui.getMousePosX() - x - pad) / (w - 2 * pad)));
            value = min + Math.round(f * (max - min));
            Thyron.CFG.setProperty(key, "" + value);
        }
        float pos = x + pad + (w - 2 * pad) * anim("s:" + key, (value - min) / (float) (max - min), 18);
        float cy = y + h / 2;
        ImDrawList d = ImGui.getWindowDrawList();
        d.addRectFilled(x, cy - 1.5f * k, x + w, cy + 1.5f * k, ImGui.getColorU32(1f, 1f, 1f, 0.1f), 2 * k);
        d.addRectFilled(x, cy - 1.5f * k, pos, cy + 1.5f * k, accentColor(1f), 2 * k);
        d.addCircleFilled(pos, cy, (ImGui.isItemHovered() || ImGui.isItemActive() ? 5.5f : 4.5f) * k, ImGui.getColorU32(1f, 1f, 1f, 1f), 16);
    }

    private void notify(String text) { toast = text; toastTime = 2f; }

    // wysokosc karty liczona z faktycznych rozmiarow, zeby nic nie bylo ucinane
    private float cardHeight(String[] m) {
        ImGuiStyle s = ImGui.getStyle();
        float rows = m.length - 2;
        return s.getWindowPaddingY() * 2 + ImGui.getFrameHeight() * (rows + 1)
                + s.getItemSpacingY() * rows + 1
                + barHeight() * Arrays.stream(m).filter(p -> p.startsWith("s:")).count();
    }

    private void card(String[] m, float width) {
        float[] c0 = theme();
        ImGui.pushStyleColor(ImGuiCol.ChildBg, c0[0] + 0.025f, c0[1] + 0.025f, c0[2] + 0.03f, cardAlpha());
        ImGui.beginChild(m[1], width, cardHeight(m), true,
                ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse);
        float right = ImGui.getWindowContentRegionMaxX();
        float[] a = accent();
        float hover = anim("h:" + m[1], ImGui.isWindowHovered(ImGuiHoveredFlags.ChildWindows) ? 1 : 0, 10);
        float active = anim("a:" + m[1], Thyron.on(m[1]) ? 1 : 0, 8);
        float x = ImGui.getWindowPosX(), y = ImGui.getWindowPosY(), w = ImGui.getWindowWidth(), h = ImGui.getWindowHeight();
        ImDrawList d = ImGui.getWindowDrawList();
        d.addRect(x, y, x + w, y + h, accentColor(hover * 0.6f), ImGui.getStyle().getChildRounding());
        if (active > 0.01f) d.addRectFilled(x + 12 * k, y, x + 12 * k + (w - 24 * k) * active, y + 3 * k, accentColor(active), 2 * k);

        // naglowek: klikniecie nazwy tez przelacza modul
        ImGui.alignTextToFramePadding();
        ImGui.textColored(0.92f + (a[0] - 0.92f) * active, 0.92f + (a[1] - 0.92f) * active, 0.95f + (a[2] - 0.95f) * active, 1f, m[1]);
        if (ImGui.isItemClicked()) Thyron.CFG.setProperty(m[1], "" + !Thyron.on(m[1]));
        ImGui.sameLine(right - toggleWidth());
        ImGui.setCursorPosY(ImGui.getCursorPosY() + ImGui.getFrameHeight() * 0.17f);
        toggle(m[1]);
        // linia i poczatek ustawien w stalym miejscu
        float lineY = ImGui.getStyle().getWindowPaddingY() + ImGui.getFrameHeight() + ImGui.getStyle().getItemSpacingY() / 2;
        if (m.length > 2) d.addLine(x + 14 * k, y + lineY, x + w - 14 * k, y + lineY, ImGui.getColorU32(ImGuiCol.Separator), 1);
        float rowY = ImGui.getStyle().getWindowPaddingY() + ImGui.getFrameHeight() + ImGui.getStyle().getItemSpacingY() + 1;

        for (int i = 2; i < m.length; i++) {
            String[] p = m[i].split(":");
            String key = m[1] + "." + p[1];
            ImGui.setCursorPos(ImGui.getStyle().getWindowPaddingX(), rowY);
            rowY += ImGui.getFrameHeight() + ImGui.getStyle().getItemSpacingY();
            if (p[0].equals("s")) {
                int min = Integer.parseInt(p[2]), max = Integer.parseInt(p[3]);
                int v = Math.max(min, Math.min(max, Thyron.num(key, Integer.parseInt(p[4]))));
                bar(key, p[1], v, min, max, "" + v);
                rowY += barHeight();
                continue;
            }
            ImGui.alignTextToFramePadding();
            ImGui.textDisabled(p[1]);
            if (p[0].equals("t")) {
                ImGui.sameLine(right - toggleWidth());
                ImGui.setCursorPosY(ImGui.getCursorPosY() + ImGui.getFrameHeight() * 0.17f);
                toggle(key);
                continue;
            }
            ImGui.sameLine(right - CTRL_W * k);
            ImGui.setNextItemWidth(CTRL_W * k);
            String[] opts = p[2].split(",");
            int idx = Math.floorMod(Thyron.num(key, 0), opts.length);
            if (ImGui.beginCombo("##" + key, opts[idx])) {
                for (int o = 0; o < opts.length; o++)
                    if (ImGui.selectable(opts[o], o == idx)) Thyron.CFG.setProperty(key, "" + o);
                ImGui.endCombo();
            }
        }
        ImGui.endChild();
        ImGui.popStyleColor();
    }

    private void sidebar() {
        float[] a = accent();
        ImGui.beginChild("side", SIDE_W * k, 0, false, ImGuiWindowFlags.NoScrollbar);
        ImGui.textColored(a[0], a[1], a[2], 1f, "THYRON");
        ImGui.sameLine();
        ImGui.textDisabled("client");
        ImGui.spacing();
        ImGui.spacing();

        float rowH = 32 * k, row = rowH + ImGui.getStyle().getItemSpacingY();
        float w = ImGui.getContentRegionAvailX();
        float top = ImGui.getCursorScreenPosY(), left = ImGui.getCursorScreenPosX();
        boolean searching = !search.get().isEmpty();
        ImDrawList d = ImGui.getWindowDrawList();
        if (!searching && cat != LOOK) {
            float sel = top + anim("side", cat * row, 14);
            d.addRectFilled(left, sel, left + w, sel + rowH, accentColor(0.2f), 7 * k);
            d.addRectFilled(left, sel + 8 * k, left + 3 * k, sel + rowH - 8 * k, accentColor(1f), 2 * k);
        }
        float textY = (rowH - ImGui.getFontSize()) / 2;
        for (int i = 0; i < CATS.length; i++) {
            float y = ImGui.getCursorScreenPosY();
            if (ImGui.selectable("##cat" + i, false, 0, w, rowH)) { cat = i; lastCat = i; search.set(""); anims.put("page", 0f); }
            d.addText(left + 14 * k, y + textY, ImGui.getColorU32(ImGuiCol.Text), CATS[i]);
            // ile modulow wlaczonych w tej kategorii
            String c = "" + i;
            long n = Arrays.stream(MODS).filter(m -> m[0].equals(c) && Thyron.on(m[1])).count();
            if (n > 0) d.addText(left + w - 20 * k, y + textY, accentColor(1f), "" + n);
        }
        ImGui.spacing();
        long enabled = Arrays.stream(MODS).filter(m -> Thyron.on(m[1])).count();
        ImGui.textDisabled("Aktywne: " + enabled + "/" + MODS.length);

        gear();
        ImGui.endChild();
    }

    // zebatka w rogu: otwiera i zamyka ustawienia wygladu
    private void gear() {
        float size = 34 * k;
        ImGui.setCursorPosY(ImGui.getWindowHeight() - size);
        float x = ImGui.getCursorScreenPosX(), y = ImGui.getCursorScreenPosY();
        if (ImGui.invisibleButton("##gear", size, size)) {
            cat = cat == LOOK ? lastCat : LOOK;
            if (cat == LOOK) search.set("");
            anims.put("page", 0f);
        }
        boolean hover = ImGui.isItemHovered(), open = cat == LOOK;
        if (hover) ImGui.setTooltip("Wyglad i klawisz");
        ImDrawList d = ImGui.getWindowDrawList();
        float cx = x + size / 2, cy = y + size / 2;
        if (hover || open) d.addRectFilled(x, y, x + size, y + size, accentColor(0.2f), 8 * k);
        int color = open ? accentColor(1f) : ImGui.getColorU32(1f, 1f, 1f, hover ? 0.95f : 0.6f);
        // obraca sie po najechaniu
        float spin = anim("gear", hover || open ? 1 : 0, 8) * 0.8f;
        for (int t = 0; t < 8; t++) {
            double a = spin + t * Math.PI / 4;
            float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
            d.addLine(cx + dx * 7 * k, cy + dy * 7 * k, cx + dx * 11.5f * k, cy + dy * 11.5f * k, color, 4 * k);
        }
        d.addCircle(cx, cy, 6.2f * k, color, 24, 4 * k);
    }

    private void topBar() {
        ImGuiStyle s = ImGui.getStyle();
        float btn = 76 * k, prof = ImGui.getFrameHeight();
        float buttons = 3 * prof + 2 * 3 * k + 2 * btn + 3 * s.getItemSpacingX();
        ImGui.setNextItemWidth(Math.max(80 * k, ImGui.getContentRegionAvailX() - buttons));
        ImGui.inputTextWithHint("##search", "Szukaj modulu...", search);
        for (int p = 1; p <= 3; p++) {
            ImGui.sameLine(0, p == 1 ? s.getItemSpacingX() : 3 * k);
            boolean current = Thyron.profile == p;
            float[] a = accent();
            if (current) ImGui.pushStyleColor(ImGuiCol.Button, a[0] * 0.55f, a[1] * 0.55f, a[2] * 0.55f, 1f);
            if (ImGui.button(p + "##profile", prof, prof) && !current) {
                Thyron.switchProfile(p);
                notify("Profil " + p);
            }
            if (current) ImGui.popStyleColor();
            if (ImGui.isItemHovered()) ImGui.setTooltip("Profil " + p);
        }
        ImGui.sameLine();
        if (ImGui.button("Zapisz", btn, 0)) notify(Thyron.save() ? "Zapisano profil " + Thyron.profile : "Blad zapisu");
        ImGui.sameLine();
        if (ImGui.button("Wczytaj", btn, 0)) notify(Thyron.load() ? "Wczytano profil " + Thyron.profile : "Brak zapisu dla profilu " + Thyron.profile);
    }

    private void modules(float open) {
        float page = anim("page", 1, 9);
        ImGui.pushStyleVar(ImGuiStyleVar.Alpha, Math.max(0.01f, page * open));
        ImGui.setCursorPosY(ImGui.getCursorPosY() + (1 - page) * 24 * k);
        ImGui.beginChild("list", 0, 0, false);
        if (cat == LOOK && search.get().isEmpty()) {
            appearance();
            ImGui.endChild();
            ImGui.popStyleVar();
            return;
        }
        float width = (ImGui.getContentRegionAvailX() - ImGui.getStyle().getItemSpacingX()) / 2;
        String q = search.get().trim().toLowerCase(Locale.ROOT);
        // kazda karta trafia do krotszej kolumny
        List<List<String[]>> cols = List.of(new ArrayList<>(), new ArrayList<>());
        float[] used = {0, 0};
        for (String[] m : MODS) {
            if (q.isEmpty() ? Integer.parseInt(m[0]) != cat : !m[1].toLowerCase(Locale.ROOT).contains(q)) continue;
            int c = used[0] <= used[1] ? 0 : 1;
            used[c] += cardHeight(m) + ImGui.getStyle().getItemSpacingY();
            cols.get(c).add(m);
        }
        if (cols.get(0).isEmpty()) ImGui.textDisabled("Nic nie znaleziono.");
        for (int col = 0; col < 2; col++) {
            if (col == 1) ImGui.sameLine();
            ImGui.beginGroup();
            for (String[] m : cols.get(col)) card(m, width);
            ImGui.dummy(width, 1);
            ImGui.endGroup();
        }
        ImGui.endChild();
        ImGui.popStyleVar();
    }

    private void drawToast() {
        if (toastTime <= 0) return;
        toastTime -= ImGui.getIO().getDeltaTime();
        float alpha = Math.max(0, Math.min(1, toastTime * 3));
        ImVec2 size = new ImVec2();
        ImGui.calcTextSize(size, toast);
        float x = ImGui.getWindowPosX() + ImGui.getWindowWidth() - size.x - 40 * k;
        float y = ImGui.getWindowPosY() + ImGui.getWindowHeight() - size.y - 34 * k;
        ImDrawList d = ImGui.getForegroundDrawList();
        d.addRectFilled(x, y, x + size.x + 24 * k, y + size.y + 14 * k, ImGui.getColorU32(0.12f, 0.12f, 0.16f, alpha), 8 * k);
        d.addRect(x, y, x + size.x + 24 * k, y + size.y + 14 * k, accentColor(alpha), 8 * k);
        d.addText(x + 12 * k, y + 7 * k, ImGui.getColorU32(1f, 1f, 1f, alpha), toast);
    }

    private void ui() {
        float[] a = accent();
        for (int id : new int[]{ImGuiCol.SliderGrab, ImGuiCol.SliderGrabActive, ImGuiCol.CheckMark}) ImGui.getStyle().setColor(id, a[0], a[1], a[2], 1f);
        float sw = ImGui.getIO().getDisplaySizeX(), sh = ImGui.getIO().getDisplaySizeY();
        float open = anim("open", 1, 10);
        ImGui.pushStyleVar(ImGuiStyleVar.Alpha, Math.max(0.01f, open));
        ImGui.setNextWindowPos(sw / 2, sh / 2 + (1 - open) * 40 * k, ImGuiCond.Always, 0.5f, 0.5f);
        ImGui.setNextWindowSize(Math.min(WIN_W * k, sw - 20), Math.min(WIN_H * k, sh - 20));
        applyLook();
        ImGui.getStyle().setColor(ImGuiCol.WindowBg, theme()[0], theme()[1], theme()[2], bg() > 0 ? 0f : 1f);
        ImGui.begin("Thyron", ImGuiWindowFlags.NoDecoration | ImGuiWindowFlags.NoMove);
        sidebar();
        ImGui.sameLine();
        ImGui.beginGroup();
        topBar();
        modules(open);
        ImGui.endGroup();
        drawToast();
        ImGui.end();
        ImGui.popStyleVar();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0x77000000);
        ctx.draw();
        if (!ready) init(client.getWindow().getHandle());
        background(ctx);
        GLFW.newFrame();
        ImGui.newFrame();
        ui();
        ImGui.render();
        GL3.renderDrawData(ImGui.getDrawData());
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (binding) {
            if (key != 256) Thyron.CFG.setProperty("bind", "" + key);
            binding = false;
            return true;
        }
        // ten sam klawisz otwiera i zamyka (chyba ze wpisujesz w wyszukiwarce)
        if ((key == 344 || key == Thyron.num("bind", 344)) && !(ready && ImGui.getIO().getWantTextInput())) {
            close();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
    @Override
    public void close() { Thyron.save(); super.close(); }
    @Override
    public boolean shouldPause() { return false; }
}
