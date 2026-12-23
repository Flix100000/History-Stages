package net.bananemdnsa.historystages.client.editor.graph.card;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.api.editor.widget.Badge;
import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.bananemdnsa.historystages.client.editor.graph.node.AuraPainter;
import net.bananemdnsa.historystages.client.editor.graph.node.AuraTextures;
import net.bananemdnsa.historystages.client.editor.graph.node.EntityIcons;
import net.bananemdnsa.historystages.client.editor.graph.node.NodeShapes;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.client.editor.graph.style.LookPainter;
import net.bananemdnsa.historystages.client.editor.widget.MarqueeText;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.WindowLook;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a {@link StageCardContent} as the stage window card, for the real window and for the
 * stage-window editor's preview alike.
 *
 * <p>Measuring and drawing are one walk over the content: with no {@link GuiGraphics} the walk
 * only adds up heights. Two separate passes would sooner or later disagree about a line break
 * and leave text hanging out of the box.
 */
public final class StageCardRenderer {

    /** Inner padding of the card; the scrollbar lives in the right-hand one. */
    public static final int PAD = 10;
    public static final int BUTTON_H = 20;
    private static final int LINE_H = 11;
    private static final int SUBTITLE_LINE_H = 10;
    private static final int SUBTITLE_GAP = 3;
    private static final int SUBTITLE_MAX_LINES = 2;
    /** How much of the tile a creature fills. */
    private static final float CREATURE_SHARE = 0.8f;
    /** Narrowest title worth keeping beside the badges in the compact header. */
    private static final int COMPACT_MIN_TITLE = 40;

    // The Research Pedestal's requirement palette, so both views agree on what green and red mean.
    private static final int MET = 0x2E8B57;
    private static final int OPEN = 0xAA3333;
    private static final int NEUTRAL = 0x777777;
    private static final int TYPE_COLOR = 0xBBBBBB;

    private final Font font;
    private WindowLook look;
    private String hovered;
    private GraphStyleSource styles = GraphStyleSource.SAVED;
    /** Null follows the config. */
    private Boolean animations;

    /**
     * A box of the card as last drawn, in the coordinates it was drawn at.
     *
     * @param tab   the stage window editor's tab that styles it
     * @param block what it is: header, description, lines, heading, stages, unlocks, items, other, button
     */
    public record Part(String tab, String block, int x, int y, int w, int h) {}

    private final List<Part> parts = new ArrayList<>();

    /** Everything drawn since the last {@link #frame}. */
    public List<Part> parts() {
        return parts;
    }

    /** Node styles and animation from values that are still being edited. */
    public void setPreview(GraphStyleSource styles, boolean animations) {
        this.styles = styles;
        this.animations = animations;
    }

    private ResolvedStyle style(String stageId, boolean individual, NodeState state) {
        return styles.style(stageId == null ? "" : stageId, individual, state);
    }

    public StageCardRenderer(Font font, WindowLook look) {
        this.font = font;
        this.look = look;
    }

    public void setLook(WindowLook look) {
        this.look = look;
    }

    public WindowLook look() {
        return look;
    }

    /** Text for a tooltip over what the cursor is on (a slot, a cut-off chip), or null. */
    public String hoveredName() {
        return hovered;
    }

    // --- Frame and button ----------------------------------------------------------------------

    /** Background, border, accent edge and shadow of the whole card. */
    public void frame(GuiGraphics g, int x, int y, int w, int h, float alpha) {
        parts.clear();
        WindowLook l = look;
        boolean bevel = l.corners() == Look.Corners.BEVELED;
        int a = Math.round(255 * l.opacity() / 100f * alpha);
        LookPainter.shadow(g, x, y, w, h, l.shadow(), bevel && w >= 6 && h >= 6);
        if (l.background() == Look.WindowBackground.TEXTURE) {
            // The box colour only stands in for a texture the pack does not ship: drawn under a
            // see-through texture it would hide the screen the opacity is meant to show.
            if (!LookPainter.textureFill(g, x, y, w, h, l.texture(), LookPainter.tilePx(l.tileScale()),
                    l.textureDarken(), a)) {
                LookPainter.shape(g, x, y, w, h, bevel, (a << 24) | l.boxColor());
            }
        } else {
            LookPainter.shape(g, x, y, w, h, bevel, (a << 24) | l.boxColor());
        }
        LookPainter.border(g, x, y, w, h, l.borderKind(), l.borderColor(), l.borderWidth(), bevel);
        int inset = bevel ? 2 : 0;
        int edge = Fade.rgba(l.accent(), alpha);
        switch (l.accentEdge()) {
            case TOP -> g.fill(x + inset, y, x + w - inset, y + 2, edge);
            case LEFT -> g.fill(x, y + inset, x + 2, y + h - inset, edge);
            default -> { }
        }
    }

    /** The button's rect inside a card of the given inner bounds: {x, y, w, h}. */
    public int[] buttonRect(int left, int right, int bottom) {
        int w = switch (look.buttonPosition()) {
            case FULL -> right - left;
            default -> Math.min(100, right - left);
        };
        int x = switch (look.buttonPosition()) {
            case CENTER -> (left + right - w) / 2;
            case RIGHT -> right - w;
            case FULL -> left;
        };
        return new int[]{x, bottom - BUTTON_H, w, BUTTON_H};
    }

    public void button(GuiGraphics g, Component text, int[] r, float hover) {
        parts.add(new Part("button", "button", r[0], r[1], r[2], r[3]));
        LookPainter.button(g, font, text, r[0], r[1], r[2], r[3], look.buttonKind(), look.buttonColor(),
                look.buttonAccent(), look.textColor(), hover, true);
    }

    // --- Header ----------------------------------------------------------------------------------

    /** Height the header takes at this width, divider included. */
    public int headerHeight(StageCardContent c, int width) {
        return header(null, c, 0, 0, width, -1, -1);
    }

    public int header(GuiGraphics g, StageCardContent c, int x, int y, int w, int mouseX, int mouseY) {
        WindowLook l = look;
        boolean large = l.titleSize() == Look.TitleSize.LARGE;
        float titleScale = large ? 1.5f : 1f;
        int titleH = Math.round(9 * titleScale);
        int h;
        boolean creature = c.creature() != null && l.creature() != Look.CreatureSize.OFF;
        int tileSize = StageCardLayout.headerTile(l.headerLayout(), l.iconTile(), l.creature(), creature,
                creature && hasAura(c), w);
        boolean tile = tileSize > 0;
        switch (l.headerLayout()) {
            case LARGE -> {
                boolean centred = l.tilePosition() == Look.Align.CENTER;
                List<FormattedCharSequence> sub = subtitle(c, centred || !tile ? w : w - tileSize - 8);
                int nameH = titleH + subtitleHeight(sub);
                int stack = nameH + 4 + Badge.HEIGHT + (l.showStageId() ? 2 + LINE_H : 0);
                if (centred) {
                    h = (tile ? tileSize + 6 : 0) + stack;
                } else {
                    h = Math.max(tileSize, stack);
                }
                if (g != null) {
                    if (centred) {
                        int ty = y;
                        if (tile) {
                            iconTile(g, c, x + w / 2 - tileSize / 2, ty, tileSize);
                            ty += tileSize + 6;
                        }
                        title(g, c, x + w / 2, ty, w, titleScale, true);
                        subtitle(g, sub, x + w / 2, ty + titleH, true);
                        badges(g, c, x + w / 2, ty + nameH + 4, true);
                        if (l.showStageId()) idLine(g, c, x + w / 2, ty + nameH + 6 + Badge.HEIGHT, w, true);
                    } else {
                        int tx = x;
                        if (tile) {
                            iconTile(g, c, x, y + (h - tileSize) / 2, tileSize);
                            tx += tileSize + 8;
                        }
                        int ty = y + (h - stack) / 2;
                        title(g, c, tx, ty, x + w - tx, titleScale, false);
                        subtitle(g, sub, tx, ty + titleH, false);
                        badges(g, c, tx, ty + nameH + 4, false);
                        if (l.showStageId()) idLine(g, c, tx, ty + nameH + 6 + Badge.HEIGHT, x + w - tx, false);
                    }
                }
            }
            case COMPACT -> {
                int tx = x + (tile ? tileSize + 6 : 0);
                int badgesW = badgesWidth(c);
                // Too narrow for title and badges side by side: the badges go on a line of their own.
                boolean stacked = x + w - badgesW - 6 - tx < COMPACT_MIN_TITLE;
                int titleRight = stacked ? x + w : x + w - badgesW - 6;
                List<FormattedCharSequence> sub = subtitle(c, titleRight - tx);
                int nameH = titleH + subtitleHeight(sub);
                int rowH = Math.max(tileSize, stacked ? nameH : Math.max(nameH, Badge.HEIGHT));
                h = stacked ? rowH + 3 + Badge.HEIGHT : rowH;
                if (g != null) {
                    if (tile) iconTile(g, c, x, y + (rowH - tileSize) / 2, tileSize);
                    int ty = y + (rowH - nameH) / 2;
                    title(g, c, tx, ty, titleRight - tx, titleScale, false);
                    subtitle(g, sub, tx, ty + titleH, false);
                    if (stacked) {
                        badges(g, c, tx, y + rowH + 3, false);
                    } else {
                        badges(g, c, x + w - badgesW, y + (rowH - Badge.HEIGHT) / 2, false);
                    }
                }
            }
            default -> {
                List<FormattedCharSequence> sub = subtitle(c, w);
                h = titleH + subtitleHeight(sub);
                if (g != null) {
                    subtitle(g, sub, x, y + titleH, false);
                    String state = Component.translatable(stateKey(c.state())).getString();
                    int sw = font.width(state);
                    title(g, c, x, y, w - sw - 8, titleScale, false);
                    g.drawString(font, state, x + w - sw, y + (titleH - 8) / 2,
                            0xFF000000 | stateColor(c.stageId(), c.individual(), c.state()), false);
                }
            }
        }
        int divider = 6;
        if (g != null) {
            g.fill(x, y + h + 5, x + w, y + h + 6, 0x30FFFFFF);
            parts.add(new Part("header", "header", x, y, w, h));
        }
        return h + divider + 4;
    }

    /** The header's band or texture, across the full card width; drawn before the header. */
    public void headerBackground(GuiGraphics g, int cardX, int top, int cardW, int height) {
        switch (look.headerBackground()) {
            case BAND -> g.fill(cardX, top, cardX + cardW, top + height, Fade.rgba(look.accent(), 0.10f));
            case TEXTURE -> LookPainter.textureFill(g, cardX, top, cardW, height, look.texture(),
                    LookPainter.tilePx(look.tileScale()), Math.min(90, look.textureDarken() + 20), 255);
            default -> { }
        }
    }

    private void title(GuiGraphics g, StageCardContent c, int x, int y, int room, float scale, boolean centred) {
        String text = MarqueeText.truncate(font, c.title().getString(), Math.max(8, Math.round(room / scale)));
        int color = 0xFF000000 | look.titleColor();
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        int tx = centred ? -font.width(text) / 2 : 0;
        g.drawString(font, text, tx, 0, color, true);
        g.pose().popPose();
    }

    /** The subtitle's lines at this width, the last one cut with dots when there is more. */
    private List<FormattedCharSequence> subtitle(StageCardContent c, int room) {
        if (!look.showSubtitle() || c.subtitle() == null) return List.of();
        int w = Math.max(8, room);
        List<FormattedText> lines = font.getSplitter().splitLines(c.subtitle(), w, Style.EMPTY);
        List<FormattedCharSequence> out = new ArrayList<>();
        for (int i = 0; i < Math.min(lines.size(), SUBTITLE_MAX_LINES); i++) {
            FormattedText line = lines.get(i);
            if (i == SUBTITLE_MAX_LINES - 1 && lines.size() > SUBTITLE_MAX_LINES) {
                line = FormattedText.composite(font.substrByWidth(line, w - font.width("...")), FormattedText.of("..."));
            }
            out.add(Language.getInstance().getVisualOrder(line));
        }
        return out;
    }

    private static int subtitleHeight(List<FormattedCharSequence> lines) {
        return lines.isEmpty() ? 0 : SUBTITLE_GAP + lines.size() * SUBTITLE_LINE_H - 1;
    }

    /** @param y just below the title */
    private void subtitle(GuiGraphics g, List<FormattedCharSequence> lines, int x, int y, boolean centred) {
        int ly = y + SUBTITLE_GAP;
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, centred ? x - font.width(line) / 2 : x, ly, 0xFF000000 | look.textColor(), false);
            ly += SUBTITLE_LINE_H;
        }
    }

    private int badgesWidth(StageCardContent c) {
        return badgeWidth(Component.translatable(stateKey(c.state())).getString())
                + 4 + badgeWidth(Component.translatable(typeKey(c)).getString());
    }

    private int badgeWidth(String text) {
        return look.stateStyle() == Look.StateStyle.TEXT ? font.width(text) : Badge.width(font, text);
    }

    private void badges(GuiGraphics g, StageCardContent c, int x, int y, boolean centred) {
        if (centred) x -= badgesWidth(c) / 2;
        int px = badge(g, Component.translatable(stateKey(c.state())).getString(), x, y,
                stateColor(c.stageId(), c.individual(), c.state()));
        badge(g, Component.translatable(typeKey(c)).getString(), px + 4, y, TYPE_COLOR);
    }

    /** @return x just past the badge */
    private int badge(GuiGraphics g, String text, int x, int y, int rgb) {
        switch (look.stateStyle()) {
            case FILLED -> {
                int w = Badge.width(font, text);
                g.fill(x, y, x + w, y + Badge.HEIGHT, 0xFF000000 | rgb);
                g.drawString(font, text, x + (w - font.width(text)) / 2, y + 2, 0xFF101010, false);
                return x + w;
            }
            case TEXT -> {
                g.drawString(font, text, x, y + 2, 0xFF000000 | rgb, false);
                return x + font.width(text);
            }
            default -> {
                return Badge.draw(g, font, text, x, y, rgb);
            }
        }
    }

    private void idLine(GuiGraphics g, StageCardContent c, int x, int y, int room, boolean centred) {
        String shownId = c.anonymous() ? net.bananemdnsa.historystages.data.logic.StageLogicGate.HIDDEN_NAME : c.stageId();
        String id = MarqueeText.truncate(font, shownId, Math.max(8, room));
        int tx = centred ? x - font.width(id) / 2 : x;
        g.drawString(font, id, tx, y, 0xFF000000 | look.dimColor(), false);
    }

    private boolean hasAura(StageCardContent c) {
        ResolvedStyle.Extras e = style(c.stageId(), c.individual(), c.state()).extras();
        return !e.aura().isEmpty() && e.auraOpacity() > 0 && AuraTextures.get(e.aura()) != AuraTextures.NONE;
    }

    private void iconTile(GuiGraphics g, StageCardContent c, int x, int y, int size) {
        int r = size / 2;
        int cx = x + r;
        int cy = y + r;
        int stateRgb = stateColor(c.stageId(), c.individual(), c.state());
        ResolvedStyle s = style(c.stageId(), c.individual(), c.state());
        ResolvedStyle.Extras extras = s.extras();
        boolean creature = c.creature() != null && look.creature() != Look.CreatureSize.OFF
                && !EntityIcons.isBroken(c.creature());
        // "None" shows as a stand-in ring around an item; around a creature it would hide the aura
        // and look unlike the map, where the creature stands free.
        boolean framed = switch (look.iconTile()) {
            case STAGE_SHAPE -> !(creature && "NONE".equals(s.shape()));
            case SQUARE -> true;
            default -> false;
        };
        int frameR = StageCardLayout.frameRadius(size, extras.auraSize());
        if (size == StageCardLayout.AURA_TILE) {
            AuraPainter.draw(g, extras, cx, cy, StageCardLayout.auraRadius(size, extras.auraSize(), frameR),
                    System.currentTimeMillis(), animations != null ? animations : GraphConfig.GRAPH.animations.get());
        }
        if (framed) switch (look.iconTile()) {
            case STAGE_SHAPE -> {
                NodeShapes.drawPreview(g, s.shape(), cx, cy, frameR - 1, s.fillArgb(), 0xFF000000 | s.border(),
                        Math.max(1, s.borderWidth()));
            }
            case SQUARE -> LookPainter.box(g, cx - frameR, cy - frameR, frameR * 2, frameR * 2, 0xC0101010, Look.BorderKind.LINE, stateRgb, 1,
                    Look.Corners.SQUARE, Look.ShadowKind.NONE);
            default -> { }
        }
        if (creature && creature(g, c.creature(), extras, x, y, size, framed ? frameR * 2 : 0)) return;
        if (!c.icon().isEmpty()) {
            float scale = size >= StageCardLayout.LARGE_TILE ? 1.25f : 1f;
            g.pose().pushPose();
            g.pose().translate(cx - 8 * scale, cy - 8 * scale, 0);
            g.pose().scale(scale, scale, 1f);
            g.renderItem(c.icon(), 0, 0);
            g.pose().popPose();
        }
    }

    /** {@link GuiGraphics#enableScissor} for a card drawn scaled or moved, which that one knows nothing about. */
    public static void scissor(GuiGraphics g, int x0, int y0, int x1, int y1) {
        Matrix4f m = g.pose().last().pose();
        g.enableScissor(Math.round(m.m00() * x0 + m.m30()), Math.round(m.m11() * y0 + m.m31()),
                Math.round(m.m00() * x1 + m.m30()), Math.round(m.m11() * y1 + m.m31()));
    }

    /** False when it cannot be shown, so the item icon takes its place. */
    private static boolean creature(GuiGraphics g, String id, ResolvedStyle.Extras extras, int x, int y, int size,
                                    int frame) {
        // Inside a frame it keeps clear of the edge; on its own it may fill the whole tile.
        float box = frame > 0 ? frame * 0.95f : size;
        // A beating wing can reach past the measured pose; it still stops short of the title.
        scissor(g, x - PAD, y - PAD, x + size + 7, y + size + 5);
        boolean drawn = EntityIcons.renderFitted(g, id, x + size / 2f, y + size / 2f, (frame > 0 ? frame : size) * CREATURE_SHARE, box, extras);
        g.disableScissor();
        return drawn;
    }

    // --- Body --------------------------------------------------------------------------------------

    public int bodyHeight(StageCardContent c, int width) {
        return body(null, c, 0, 0, width, -1, -1);
    }

    /**
     * Description and blocks from {@code y} down. Returns the height used.
     *
     * @param mouseX -1 when nothing should count as hovered
     */
    public int body(GuiGraphics g, StageCardContent c, int x, int y, int w, int mouseX, int mouseY) {
        if (g != null) hovered = null;
        int gap = StageCardLayout.gap(look.spacing());
        int cursor = y;
        if (c.description() != null) {
            int h = description(g, c.description(), x, cursor, w);
            if (g != null) parts.add(new Part("text", "description", x, cursor, w, h));
            cursor += h + gap * 2;
        }
        for (StageCardContent.Block block : c.blocks()) {
            switch (block) {
                case StageCardContent.Lines lines -> {
                    int from = cursor;
                    for (StageCardContent.Line line : lines.lines()) {
                        for (FormattedCharSequence seq : font.split(line.text(), Math.max(1, w))) {
                            if (g != null) g.drawString(font, seq, x, cursor, line.argb(), false);
                            cursor += LINE_H;
                        }
                    }
                    if (g != null) parts.add(new Part("text", "lines", x, from, w, cursor - from));
                    cursor += gap * 2;
                }
                case StageCardContent.Section section -> {
                    cursor += section(g, section, x, cursor, w, mouseX, mouseY) + gap * 2;
                }
            }
        }
        return Math.max(0, cursor - y - gap * 2);
    }

    private int description(GuiGraphics g, Component text, int x, int y, int w) {
        Look.Description kind = look.description();
        int indent = switch (kind) {
            case BOX -> 6;
            case INDENT, QUOTE -> 8;
            case PLAIN -> 0;
        };
        Component shown = kind == Look.Description.QUOTE ? text.copy().withStyle(ChatFormatting.ITALIC) : text;
        List<FormattedCharSequence> lines = font.split(shown, Math.max(1, w - indent * 2));
        int pad = kind == Look.Description.BOX ? 5 : 0;
        int h = pad * 2 + lines.size() * LINE_H - (lines.isEmpty() ? 0 : 2);
        if (g == null) return h;
        if (kind == Look.Description.BOX) g.fill(x, y, x + w, y + h, 0x14FFFFFF);
        if (kind == Look.Description.QUOTE) g.fill(x, y, x + 2, y + h, Fade.rgba(look.accent(), 0.6f));
        int color = 0xFF000000 | (kind == Look.Description.INDENT ? look.dimColor() : look.textColor());
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), x + indent, y + pad + i * LINE_H, color, false);
        }
        return h;
    }

    private int section(GuiGraphics g, StageCardContent.Section s, int x, int y, int w, int mouseX, int mouseY) {
        int h = look.headingKind() == Look.HeadingKind.BAND ? 13 : 11;
        if (g != null) {
            LookPainter.heading(g, font, s.heading(), look.counters() ? s.counter() : null, x, x + w, y,
                    look.headingKind(), look.headingAlign(), look.headingColor(), look.dimColor());
        }
        int top = y + h + 4;
        int body = switch (s.kind()) {
            case STAGES -> stages(g, s.entries(), x, top, w, mouseX, mouseY);
            case ITEMS -> items(g, s.entries(), x, top, w, mouseX, mouseY);
            default -> textEntries(g, s.entries(), x, top, w, s.kind() == StageCardContent.SectionKind.TEXT);
        };
        if (g != null) {
            parts.add(new Part("text", "heading", x, y, w, h));
            parts.add(new Part("entries", switch (s.kind()) {
                case STAGES -> s.counted() ? "stages" : "unlocks";
                case ITEMS -> "items";
                default -> "other";
            }, x, top, w, body));
        }
        return h + 4 + body;
    }

    // --- Stage entries -----------------------------------------------------------------------------

    private int stages(GuiGraphics g, List<StageCardContent.Entry> entries, int x, int y, int w,
                       int mouseX, int mouseY) {
        int gap = StageCardLayout.gap(look.spacing());
        int[] widths = new int[entries.size()];
        for (int i = 0; i < widths.length; i++) widths[i] = Math.min(w, chipWidth(entries.get(i)));
        int height = StageCardLayout.stageBlockHeight(widths, w, look.spacing(), look.stageEntries());
        if (g == null) return height;
        switch (look.stageEntries()) {
            case CHIPS -> {
                List<int[]> placed = FlowLayout.place(widths, w, gap);
                for (int i = 0; i < entries.size(); i++) {
                    int cx = x + placed.get(i)[0];
                    int cy = y + placed.get(i)[1] * (StageCardLayout.CHIP_H + gap);
                    chip(g, entries.get(i), cx, cy, widths[i], mouseX, mouseY);
                }
            }
            case ROWS -> {
                for (int i = 0; i < entries.size(); i++) {
                    int ry = y + i * (StageCardLayout.ROW_H + gap);
                    StageCardContent.Entry e = entries.get(i);
                    int rgb = entryColor(e);
                    int tx = marker(g, x, ry, StageCardLayout.ROW_H - 2, rgb);
                    String label = MarqueeText.truncate(font, e.label().getString(), x + w - tx);
                    g.drawString(font, label, tx, ry + 1, 0xFF000000 | look.textColor(), false);
                    if (!label.equals(e.label().getString()) && inside(mouseX, mouseY, x, ry, w, StageCardLayout.ROW_H)) {
                        hovered = e.label().getString();
                    }
                }
            }
            case TILES -> {
                int tw = StageCardLayout.tileWidth(w);
                int per = StageCardLayout.perLine(tw, w, gap);
                for (int i = 0; i < entries.size(); i++) {
                    int tx = x + (i % per) * (tw + gap);
                    int ty = y + (i / per) * (StageCardLayout.TILE_H + gap);
                    tile(g, entries.get(i), tx, ty, tw, mouseX, mouseY);
                }
            }
        }
        return height;
    }

    private int chipWidth(StageCardContent.Entry e) {
        return font.width(e.label()) + 8 + markerWidth();
    }

    private int markerWidth() {
        return look.stateMarker() == Look.StateMarker.STRIPE ? 5 : 9;
    }

    private void chip(GuiGraphics g, StageCardContent.Entry e, int x, int y, int w, int mouseX, int mouseY) {
        int h = StageCardLayout.CHIP_H;
        int rgb = entryColor(e);
        g.fill(x, y, x + w, y + h, Fade.rgba(rgb, 0.14f));
        LookPainter.border(g, x, y, w, h, Look.BorderKind.LINE, rgb, 1, false);
        int tx = marker(g, x + 3, y + 2, h - 4, rgb);
        String full = e.label().getString();
        String label = MarqueeText.truncate(font, full, x + w - 4 - tx);
        g.drawString(font, label, tx, y + 3, 0xFF000000 | look.textColor(), false);
        if (!label.equals(full) && inside(mouseX, mouseY, x, y, w, h)) hovered = full;
    }

    private void tile(GuiGraphics g, StageCardContent.Entry e, int x, int y, int w, int mouseX, int mouseY) {
        int h = StageCardLayout.TILE_H;
        int rgb = entryColor(e);
        g.fill(x, y, x + w, y + h, Fade.rgba(rgb, 0.12f));
        LookPainter.border(g, x, y, w, h, Look.BorderKind.LINE, rgb, 1, false);
        NodeState state = e.stageState() != null ? e.stageState() : NodeState.LOCKED;
        ResolvedStyle s = style(e.stageId(), e.individual(), state);
        NodeShapes.drawPreview(g, s.shape(), x + w / 2, y + 12, 7, s.fillArgb(), 0xFF000000 | rgb, 1);
        String full = e.label().getString();
        String label = MarqueeText.truncate(font, full, w - 4);
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + h - 12, 0xFF000000 | look.textColor(), false);
        if (inside(mouseX, mouseY, x, y, w, h)) hovered = full;
    }

    /** Draws the state marker at the left of an entry; returns where the text may start. */
    private int marker(GuiGraphics g, int x, int y, int h, int rgb) {
        int c = 0xFF000000 | rgb;
        switch (look.stateMarker()) {
            case DIAMOND -> NodeShapes.diamond(g, x + 3, y + h / 2, 3, c, c, 1);
            case DOT -> g.fill(x + 1, y + h / 2 - 1, x + 4, y + h / 2 + 2, c);
            case STRIPE -> g.fill(x, y - 1, x + 2, y + h + 1, c);
        }
        return x + markerWidth();
    }

    // --- Item entries ------------------------------------------------------------------------------

    private int items(GuiGraphics g, List<StageCardContent.Entry> entries, int x, int y, int w,
                      int mouseX, int mouseY) {
        int height = StageCardLayout.itemBlockHeight(entries.size(), w, look.itemEntries(), look.spacing());
        if (g == null) return height;
        switch (look.itemEntries()) {
            case LIST -> {
                int gap = StageCardLayout.gap(look.spacing());
                for (int i = 0; i < entries.size(); i++) {
                    StageCardContent.Entry e = entries.get(i);
                    int ry = y + i * (StageCardLayout.ITEM_ROW_H + gap);
                    int rgb = entryColor(e);
                    int tx = marker(g, x, ry + 4, 9, rgb);
                    ItemStack icon = e.shownIcon();
                    if (!icon.isEmpty()) g.renderItem(icon, tx, ry + 1);
                    tx += 20;
                    int amountW = e.amount().isEmpty() ? 0 : font.width(e.amount()) + 6;
                    String label = MarqueeText.truncate(font, e.label().getString(), x + w - amountW - tx);
                    g.drawString(font, label, tx, ry + 5, 0xFF000000 | look.textColor(), false);
                    if (!e.amount().isEmpty()) {
                        g.drawString(font, e.amount(), x + w - font.width(e.amount()), ry + 5,
                                0xFF000000 | look.dimColor(), false);
                    }
                    if (inside(mouseX, mouseY, x, ry, w, StageCardLayout.ITEM_ROW_H)
                            && !label.equals(e.label().getString())) {
                        hovered = e.label().getString();
                    }
                }
            }
            default -> {
                int size = look.itemEntries() == Look.ItemEntries.GRID ? StageCardLayout.GRID_SLOT : StageCardLayout.SLOT;
                int per = StageCardLayout.perLine(size, w, StageCardLayout.SLOT_GAP);
                for (int i = 0; i < entries.size(); i++) {
                    int sx = x + (i % per) * (size + StageCardLayout.SLOT_GAP);
                    int sy = y + (i / per) * (size + StageCardLayout.SLOT_GAP);
                    slot(g, entries.get(i), sx, sy, size, mouseX, mouseY);
                }
            }
        }
        return height;
    }

    private void slot(GuiGraphics g, StageCardContent.Entry e, int x, int y, int size, int mouseX, int mouseY) {
        switch (look.slotStyle()) {
            case VANILLA -> {
                g.fill(x, y, x + size, y + size, 0xFF8B8B8B);
                g.fill(x, y, x + size - 1, y + 1, 0xFF373737);
                g.fill(x, y, x + 1, y + size - 1, 0xFF373737);
                g.fill(x + 1, y + size - 1, x + size, y + size, 0xFFFFFFFF);
                g.fill(x + size - 1, y + 1, x + size, y + size, 0xFFFFFFFF);
            }
            case DARK -> {
                g.fill(x, y, x + size, y + size, 0x70000000);
                LookPainter.border(g, x, y, size, size, Look.BorderKind.LINE, 0x505050, 1, false);
            }
            case BORDERLESS -> g.fill(x, y, x + size, y + size, 0x20FFFFFF);
        }
        int ix = x + (size - 16) / 2;
        int iy = y + (size - 16) / 2;
        ItemStack icon = e.shownIcon();
        if (!icon.isEmpty()) {
            ItemStack shown = e.count() > 1 ? icon.copyWithCount(Math.min(e.count(), 999)) : icon;
            g.renderItem(shown, ix, iy);
            g.renderItemDecorations(font, shown, ix, iy);
        } else {
            g.drawString(font, "?", x + (size - font.width("?")) / 2, y + (size - 8) / 2, 0xFFAAAAAA, false);
        }
        if (e.met() != null) {
            // Status as a strip along the slot's foot, above the item so it is never hidden.
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.fill(x + 1, y + size - 3, x + size - 1, y + size - 1, 0xFF000000 | (e.met() ? MET : OPEN));
            g.pose().popPose();
        }
        if (inside(mouseX, mouseY, x, y, size, size)) {
            hovered = e.label().getString() + (e.amount().isEmpty() ? "" : "  " + e.amount());
        }
    }

    // --- Other entries -----------------------------------------------------------------------------

    private int textEntries(GuiGraphics g, List<StageCardContent.Entry> entries, int x, int y, int w, boolean plain) {
        int gap = plain ? 1 : StageCardLayout.gap(look.spacing()) / 2 + 1;
        int cursor = y;
        for (int i = 0; i < entries.size(); i++) {
            StageCardContent.Entry e = entries.get(i);
            boolean marked = !plain;
            int textLeft = x + (marked ? markerWidth() : 0);
            int amountW = e.amount().isEmpty() ? 0 : font.width(e.amount()) + 6;
            List<FormattedCharSequence> lines = font.split(e.label(), Math.max(1, x + w - amountW - textLeft));
            int h = Math.max(1, lines.size()) * LINE_H - 2;
            if (g != null) {
                if (marked) marker(g, x, cursor, Math.min(h, 9), entryColor(e));
                // In a trigger list the first line is the "all of / any of" rule: dimmer than the conditions.
                int color = 0xFF000000 | (plain && i == 0 ? look.dimColor() : look.textColor());
                for (int j = 0; j < lines.size(); j++) {
                    g.drawString(font, lines.get(j), textLeft, cursor + j * LINE_H, color, false);
                }
                if (!e.amount().isEmpty()) {
                    g.drawString(font, e.amount(), x + w - font.width(e.amount()), cursor,
                            0xFF000000 | look.dimColor(), false);
                }
            }
            cursor += h + (i < entries.size() - 1 ? gap + 2 : 0);
        }
        return cursor - y;
    }

    // --- Colours -----------------------------------------------------------------------------------

    /** Met/open for requirements, the stage's state for stage entries, grey for the rest. */
    private int entryColor(StageCardContent.Entry e) {
        if (e.stageState() != null && e.met() == null) return stateColor(e.stageId(), e.individual(), e.stageState());
        if (e.stageState() != null) {
            return e.met() ? stateColor(e.stageId(), e.individual(), NodeState.UNLOCKED)
                    : stateColor(e.stageId(), e.individual(), e.stageState());
        }
        if (e.met() == null) return NEUTRAL;
        return e.met() ? MET : OPEN;
    }

    /** A state's colour: the stage's own node style, or the window's own four colours. */
    public int stateColor(String stageId, boolean individual, NodeState state) {
        if (look.stateColors() == Look.StateColors.OWN) return look.ownStateColor(state.ordinal());
        ResolvedStyle s = style(stageId, individual, state);
        // Locked borders are deliberately dark on the canvas; as text on a dark card they would vanish.
        return state == NodeState.LOCKED ? 0x999999 : s.border();
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private static String stateKey(NodeState state) {
        return switch (state) {
            case UNLOCKED -> "editor.historystages.graph.state.unlocked";
            case REACHABLE -> "editor.historystages.graph.state.reachable";
            case LOCKED -> "editor.historystages.graph.state.locked";
            case BLOCKED -> "editor.historystages.graph.state.blocked";
        };
    }

    private static String typeKey(StageCardContent c) {
        return c.individual() ? "editor.historystages.stage_type.individual" : "editor.historystages.stage_type.global";
    }
}
