package de.kartenklang;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

/**
 * Liest den QR-Code aus einem Kamerabild. Die Karten haben sehr große Kästchen; in voller Auflösung scheitert
 * ZXing daran oft. Deshalb wird das Bild auch verkleinert probiert, was zugleich Rauschen und Unschärfe mindert.
 */
final class QrDecoder {
    private final QRCodeReader reader = new QRCodeReader();

    /** Helligkeitswerte (Anfang eines NV21-Bildes) lesen; null, wenn kein Code gefunden wurde. */
    String read(byte[] luma, int w, int h) {
        byte[] d = luma;
        for (int level = 0; level < 4 && Math.min(w, h) >= 100; level++) {
            LuminanceSource s = new PlanarYUVLuminanceSource(d, w, h, 0, 0, w, h, false);
            for (int i = 0; i < 2; i++) {
                try {
                    return reader.decode(new BinaryBitmap(i == 0 ? new HybridBinarizer(s) : new GlobalHistogramBinarizer(s))).getText();
                } catch (ReaderException | RuntimeException ignored) {
                    // nächster Versuch
                }
            }
            d = half(d, w, h);
            w /= 2;
            h /= 2;
        }
        return null;
    }

    private static byte[] half(byte[] d, int w, int h) {
        int hw = w / 2, hh = h / 2;
        byte[] out = new byte[hw * hh];
        for (int y = 0; y < hh; y++) {
            int p = 2 * y * w;
            for (int x = 0; x < hw; x++, p += 2) {
                out[y * hw + x] = (byte) (((d[p] & 255) + (d[p + 1] & 255) + (d[p + w] & 255) + (d[p + w + 1] & 255)) >> 2);
            }
        }
        return out;
    }
}
