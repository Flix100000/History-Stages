package net.bananemdnsa.historystages.data.graph;

/** Width and height from the first 24 bytes of a PNG file, without decoding the picture. */
public final class PngHeader {

    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private PngHeader() {}

    /** {@code {width, height}}, or null when the bytes are not the start of a PNG with a size. */
    public static int[] size(byte[] head) {
        if (head == null || head.length < 24) return null;
        for (int i = 0; i < SIGNATURE.length; i++) {
            if (head[i] != SIGNATURE[i]) return null;
        }
        if (head[12] != 'I' || head[13] != 'H' || head[14] != 'D' || head[15] != 'R') return null;
        int w = readInt(head, 16), h = readInt(head, 20);
        return w > 0 && h > 0 ? new int[]{w, h} : null;
    }

    private static int readInt(byte[] b, int at) {
        return ((b[at] & 0xFF) << 24) | ((b[at + 1] & 0xFF) << 16) | ((b[at + 2] & 0xFF) << 8) | (b[at + 3] & 0xFF);
    }
}
