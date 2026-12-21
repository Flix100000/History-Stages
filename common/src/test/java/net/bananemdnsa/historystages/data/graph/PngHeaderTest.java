package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PngHeaderTest {

    private static byte[] png(int w, int h) {
        byte[] b = new byte[24];
        byte[] sig = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
        System.arraycopy(sig, 0, b, 0, 8);
        b[11] = 13;
        b[12] = 'I'; b[13] = 'H'; b[14] = 'D'; b[15] = 'R';
        b[16] = (byte) (w >>> 24); b[17] = (byte) (w >>> 16); b[18] = (byte) (w >>> 8); b[19] = (byte) w;
        b[20] = (byte) (h >>> 24); b[21] = (byte) (h >>> 16); b[22] = (byte) (h >>> 8); b[23] = (byte) h;
        return b;
    }

    @Test
    void readsWidthAndHeight() {
        assertArrayEquals(new int[]{1920, 1080}, PngHeader.size(png(1920, 1080)));
    }

    @Test
    void somethingThatIsNotAPngHasNoSize() {
        byte[] jpeg = png(64, 64);
        jpeg[1] = 'X';
        assertNull(PngHeader.size(jpeg));
    }

    @Test
    void aMissingIhdrHasNoSize() {
        byte[] b = png(64, 64);
        b[12] = 'X';
        assertNull(PngHeader.size(b));
    }

    @Test
    void aShortFileOrZeroSizeHasNoSize() {
        assertNull(PngHeader.size(new byte[10]));
        assertNull(PngHeader.size(png(0, 64)));
    }
}
