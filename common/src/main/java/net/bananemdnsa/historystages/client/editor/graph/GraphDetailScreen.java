package net.bananemdnsa.historystages.client.editor.graph;

import net.minecraft.client.input.KeyEvent;
import net.bananemdnsa.historystages.util.TextColors;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.input.MouseButtonEvent;
import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.api.dependency.RequirementResult;
import net.bananemdnsa.historystages.client.cache.ClientDependencyCache;
import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.client.editor.widget.EditorTooltip;
import net.bananemdnsa.historystages.client.editor.widget.Scrollbar;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.network.serverbound.RequestStageDependencyPacket;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Everything known about one node of the stage graph, drawn as a card in the pack's window look.
 *
 * <p>Not an {@code AbstractModalScreen} any more: that base draws its own fixed frame, title and
 * buttons, and a card whose frame, header and button the pack styles has to draw all three
 * itself. What the base did besides — backdrop, the lift-in, and the depth that keeps item icons
 * from punching through — is kept here as it was.
 *
 * <p>Requirement data is shown exactly as received from {@link ClientDependencyCache}. The card
 * is rebuilt whenever the cache entry changes, because the reply to a dependency request can land
 * while this window is already open.
 */
public final class GraphDetailScreen extends Screen {

    /** Lifts the card above the ~232 {@code renderItem} draws the graph's icons at. */
    private static final int DIALOG_Z = 400;
    private static final int BACKDROP = 0xC0000000;
    private static final float OPEN_SCALE_FROM = 0.94f;

    private static final int MIN_WIDTH = 280;
    private static final int MAX_WIDTH = 420;
    private static final float MAX_HEIGHT_SHARE = 0.8f;
    private static final int MIN_BODY_H = 40;
    private static final int BUTTON_GAP = 8;
    private static final int PAD = StageCardRenderer.PAD;

    /** Two seconds between requests while no reply has landed. */
    private static final int REQUEST_RETRY_TICKS = 40;
    /**
     * How often this window asks before it stops and says so: the server drops a request for a
     * stage it no longer has, silently and by design, and "loading" forever reads as a hang.
     */
    private static final int MAX_REQUEST_ATTEMPTS = 3;

    private final Screen parent;
    private final StageGraphModel model;
    private final StageGraphModel.Node node;
    private final Scrollbar scrollbar = new Scrollbar();
    private final EditorTooltip tooltip = new EditorTooltip();
    private final Anim open = new Anim();
    private final Anim buttonHover = new Anim();

    private StageCardRenderer card;
    private LookResolver.Resolved appliedLook;
    private StageCardContent content;
    private RequirementResult builtFromDependency;

    private int boxX, boxY, boxW, boxH;
    private int headerH, bodyH, bodyVisible;

    private int requestAttempts;
    private int ticksSinceRequest;
    private boolean requestUnanswered;

    private float scroll;
    private float maxScroll;

    public GraphDetailScreen(Screen parent, StageGraphModel model, StageGraphModel.Node node) {
        super(Component.literal(node.label() == null || node.label().isEmpty() ? node.stageId() : node.label()));
        this.parent = parent;
        this.model = model;
        this.node = node;
    }

    @Override
    protected void init() {
        appliedLook = LookConfig.get();
        if (card == null) card = new StageCardRenderer(this.font, appliedLook.window());
        card.setLook(appliedLook.window());
        rebuildContent();
    }

    private void rebuildContent() {
        RequirementResult dep = ClientDependencyCache.get(node.stageId(), node.individual());
        builtFromDependency = dep;
        content = StageCardContent.forNode(model, node, dep, requestUnanswered);
        layout();
    }

    private void layout() {
        boxW = Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, this.width * 2 / 3));
        int inner = boxW - PAD * 2;
        headerH = card.headerHeight(content, inner);
        bodyH = card.bodyHeight(content, inner);
        int chrome = PAD + headerH + BUTTON_GAP + StageCardRenderer.BUTTON_H + PAD;
        int maxBody = Math.max(MIN_BODY_H, Math.round(this.height * MAX_HEIGHT_SHARE) - chrome);
        bodyVisible = Math.max(Math.min(MIN_BODY_H, bodyH), Math.min(bodyH, maxBody));
        boxH = chrome + bodyVisible;
        boxX = (this.width - boxW) / 2;
        boxY = (this.height - boxH) / 2;
        maxScroll = Math.max(0, bodyH - bodyVisible);
        scroll = Math.min(scroll, maxScroll);
    }

    @Override
    public void tick() {
        super.tick();
        boolean gaveUp = pollDependencies();
        RequirementResult current = ClientDependencyCache.get(node.stageId(), node.individual());
        if (current != builtFromDependency || gaveUp) rebuildContent();
    }

    /**
     * Asks the server for this node's requirement data, and asks again while nothing comes back.
     * A screen that is not current does not tick, so the retry lives here, next to the "loading"
     * line it would otherwise leave standing.
     *
     * @return true when this call was the one that gave up, so the caller rebuilds to say so
     */
    private boolean pollDependencies() {
        if (requestUnanswered) return false;
        if (ClientDependencyCache.get(node.stageId(), node.individual()) != null) return false;
        if (requestAttempts > 0 && ++ticksSinceRequest < REQUEST_RETRY_TICKS) return false;
        if (requestAttempts >= MAX_REQUEST_ATTEMPTS) {
            requestUnanswered = true;
            return true;
        }
        requestAttempts++;
        ticksSinceRequest = 0;
        PacketHandler.sendToServer(new RequestStageDependencyPacket(node.stageId(), node.individual()));
        return false;
    }

    // --- Drawing ------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
    }

    public void renderBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // render() draws the backdrop; this keeps 1.21's menu blur away.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        render(graphics, mouseX, mouseY, partialTick);
    }

    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (LookConfig.get() != appliedLook) {
            appliedLook = LookConfig.get();
            card.setLook(appliedLook.window());
            layout();
        }
        if (parent != null) {
            parent.extractRenderState(g, -1, -1, partialTick);
            // The parent batches text and items and would flush them over the card later.
            g.nextStratum();
        }

        float t = Ease.outCubic(open.ramp(1.0f, Timing.MODAL_MS));
        g.pose().pushMatrix();
        g.nextStratum();
        g.fill(0, 0, this.width, this.height, Fade.alpha(BACKDROP, t));

        float scale = Ease.lerp(OPEN_SCALE_FROM, 1.0f, t);
        float cx = boxX + boxW / 2.0f;
        float cy = boxY + boxH / 2.0f;
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale, scale);
        g.pose().translate(-cx, -cy);

        int left = boxX + PAD;
        int inner = boxW - PAD * 2;
        card.frame(g, boxX, boxY, boxW, boxH, t);
        card.headerBackground(g, boxX, boxY, boxW, PAD + headerH - 4);
        card.header(g, content, left, boxY + PAD, inner, mouseX, mouseY);

        int bodyTop = boxY + PAD + headerH;
        int bodyBottom = bodyTop + bodyVisible;
        boolean overBody = mouseX >= left && mouseX < left + inner && mouseY >= bodyTop && mouseY < bodyBottom;
        g.enableScissor(left, bodyTop, left + inner, bodyBottom);
        card.body(g, content, left, bodyTop - Math.round(scroll), inner,
                overBody ? mouseX : -1, overBody ? mouseY : -1);
        g.disableScissor();
        // In the right padding, so the list keeps the same width as the header above it.
        scrollbar.render(g, boxX + boxW - PAD + (PAD - Scrollbar.WIDTH) / 2, bodyTop, bodyBottom,
                scroll, maxScroll, mouseX, mouseY);

        int[] button = buttonRect();
        boolean overButton = isOpenSettled() && inside(mouseX, mouseY, button);
        float hover = Ease.outCubic(buttonHover.ramp(overButton, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));
        card.button(g, Component.translatable("editor.historystages.close"), button, hover);

        g.nextStratum();
        g.pose().popMatrix();

        String name = overBody ? card.hoveredName() : null;
        tooltip.render(g, this.font, name, name, mouseX, mouseY, this.width, this.height);
        g.pose().popMatrix();
    }

    private int[] buttonRect() {
        return card.buttonRect(boxX + PAD, boxX + boxW - PAD, boxY + boxH - PAD);
    }

    private boolean isOpenSettled() {
        return open.isAt(1.0f);
    }

    private static boolean inside(double mx, double my, int[] r) {
        return mx >= r[0] && my >= r[1] && mx < r[0] + r[2] && my < r[1] + r[3];
    }

    // --- Input --------------------------------------------------------------------------------

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll > 0) {
            scroll = (float) Math.max(0, Math.min(maxScroll, scroll - scrollY * 22));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return mouseClicked(event.x(), event.y(), event.button());
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // While the card is still scaling in, it is drawn away from where it hit-tests.
        if (!isOpenSettled()) return true;
        if (button == 0 && scrollbar.mouseClicked(mouseX, mouseY)) {
            scroll = scrollbar.scrollFor(mouseY);
            return true;
        }
        if (button == 0 && inside(mouseX, mouseY, buttonRect())) {
            onClose();
            return true;
        }
        return super.mouseClicked(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0)), false);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return mouseDragged(event.x(), event.y(), event.button(), dragX, dragY);
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (scrollbar.isDragging()) {
            scroll = scrollbar.scrollFor(mouseY);
            return true;
        }
        return super.mouseDragged(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0)), dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return mouseReleased(event.x(), event.y(), event.button());
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        scrollbar.mouseReleased();
        return super.mouseReleased(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0)));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return keyPressed(event.key(), event.scancode(), event.modifiers());
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256 || keyCode == 257 || keyCode == 335) { // ESC, ENTER, NUMPAD ENTER
            onClose();
            return true;
        }
        return super.keyPressed(new KeyEvent(keyCode, scanCode, modifiers));
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
