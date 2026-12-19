package net.bananemdnsa.historystages.data.graph.look;

/**
 * The few values the graph view and the stage window share. Colours are {@code 0xRRGGBB}.
 *
 * <p>The defaults are the editor's own yellow look, so a pack that never opens the base-style
 * editor keeps the graph it had.
 */
public record BaseLook(int accent, int box, int border, int text, int dim,
                       Look.BorderKind borderKind, Look.Corners corners, Look.ShadowKind shadow,
                       Look.ButtonKind buttonKind, int button) {

    public static final BaseLook DEFAULT = new BaseLook(0xFFCC00, 0x1A1A1A, 0x3D3D3D, 0xDDDDDD, 0x7C7C7C,
            Look.BorderKind.LINE, Look.Corners.SQUARE, Look.ShadowKind.HARD,
            Look.ButtonKind.BAR, 0x4A4126);
}
