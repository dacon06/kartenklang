package de.kartenklang;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.Result;
import com.google.zxing.ResultPoint;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

/**
 * Liest den QR-Code aus einem Kamerabild. Die Karten haben sehr große Kästchen; in voller Auflösung scheitert
 * ZXing daran oft. Deshalb wird das Bild auch verkleinert probiert, was zugleich Rauschen und Unschärfe mindert.
 */
final class QrDecoder {
    private final QRCodeReader reader = new QRCodeReader();

    /**
     * Liest nur den Code in der Bildmitte. Liegen mehrere Karten im Bild, bringt ZXing sonst deren Ecken durcheinander
     * oder liest die falsche Karte. frame = Kantenlänge des gelben Rahmens in Bildpunkten der Kamera.
     */
    String readCenter(byte[] luma, int w, int h, int frame) {
        for (double f : new double[]{1.15, 0.8, 1.6, 0.55}) {
            int side = Math.min((int) (frame * f), Math.min(w, h)) & ~7;
            if (side < 80) continue;
            byte[] crop = new byte[side * side];
            int x0 = (w - side) / 2, y0 = (h - side) / 2;
            for (int y = 0; y < side; y++) System.arraycopy(luma, (y0 + y) * w + x0, crop, y * side, side);
            String s = read(crop, side, side);
            if (s != null) return s;
        }
        return null;
    }

    /** Helligkeitswerte (Anfang eines NV21-Bildes) lesen; null, wenn kein Code gefunden wurde. */
    String read(byte[] luma, int w, int h) {
        byte[] d = luma;
        for (int level = 0; level < 4 && Math.min(w, h) >= 80; level++) {
            LuminanceSource s = new PlanarYUVLuminanceSource(d, w, h, 0, 0, w, h, false);
            for (int i = 0; i < 2; i++) {
                try {
                    Result r = reader.decode(new BinaryBitmap(i == 0 ? new HybridBinarizer(s) : new GlobalHistogramBinarizer(s)));
                    // Punkte 0 und 2 liegen sich schräg gegenüber, ihre Mitte ist die Mitte des Codes
                    ResultPoint[] p = r.getResultPoints();
                    float dx = (p[0].getX() + p[2].getX()) / 2 - w / 2f, dy = (p[0].getY() + p[2].getY()) / 2 - h / 2f;
                    if (Math.hypot(dx, dy) < 0.3 * Math.min(w, h)) return r.getText();
                } catch (ReaderException | IndexOutOfBoundsException | IllegalArgumentException ignored) {
                    // Kein lesbarer Code. Andere Fehler wären Programmfehler und werden nicht verschluckt.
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
