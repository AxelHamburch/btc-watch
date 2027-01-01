package app.btcwatch;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.util.Collections;

/** Pure Java without Android classes, so it can be tested on the PC. */
final class Qr {
    /** Text of the QR code in a grayscale image (one byte per pixel, extra data ignored), or null. */
    static String decode(byte[] gray, int width, int height) {
        PlanarYUVLuminanceSource image = new PlanarYUVLuminanceSource(
                gray, width, height, 0, 0, width, height, false);
        try {
            return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(image)),
                    Collections.singletonMap(DecodeHintType.TRY_HARDER, Boolean.TRUE)).getText();
        } catch (ReaderException e) {
            return null;
        }
    }
}
