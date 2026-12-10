package traincraft.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

import traincraft.vehicle.entity.RollingStockEntity;

/**
 * The couplings of a piece of stock that has no panel of its own.
 *
 * <p>A passenger car carries nothing and drives nothing, so there is nothing to hang the coupling
 * controls off; this is the whole of what it opens. Stock that does have a panel shows the same
 * controls in it rather than behind a second click.
 */
public final class CouplingScreen extends Screen {

    private static final int WIDTH = 170;
    private static final int HEIGHT = 62;
    private static final int BUTTON_W = WIDTH - 16;

    /** Squared blocks, matching the reach the server checks before it acts on a click. */
    private static final double REACH_SQUARED = 64.0;

    private final RollingStockEntity stock;
    private long builtCoupling;

    public CouplingScreen(RollingStockEntity stock) {
        super(stock.getDisplayName());
        this.stock = stock;
    }

    private int left() {
        return width / 2 - WIDTH / 2;
    }

    private int top() {
        return height / 2 - HEIGHT / 2;
    }

    @Override
    protected void init() {
        builtCoupling = CouplingButtons.state(stock);
        CouplingButtons.add(
                stock,
                font,
                minecraft.level,
                left() + 8,
                top() + HEIGHT - 8 - CouplingButtons.HEIGHT,
                BUTTON_W,
                false,
                (x, y, w, h, label, onPress) -> new PanelButton(x, y, w, h, label, onPress),
                this::addRenderableWidget);
    }

    @Override
    public void tick() {
        super.tick();
        if (stock.isRemoved()
                || minecraft == null
                || minecraft.player == null
                || minecraft.player.distanceToSqr(stock) > REACH_SQUARED) {
            onClose();
            return;
        }
        if (builtCoupling != CouplingButtons.state(stock)) {
            rebuildWidgets();
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.renderBackground(graphics, mouseX, mouseY, partial);
        // the panel goes with the background, so the buttons are drawn over it
        int l = left();
        int t = top();
        Dash.panel(graphics, l, t, WIDTH, HEIGHT);
        Dash.text(graphics, font, font.plainSubstrByWidth(stock.getDisplayName().getString(), WIDTH - 16), l + 8, t + 6, Dash.TEXT);
        Dash.text(graphics, font, Dash.tr("gui.tc.stock.mass") + ": " + Dash.tr("gui.tc.stock.tons", Math.round(stock.weightKg())),
                l + 8, t + 17, Dash.DIM);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
