package io.github.dcckaue.focusflow;

import com.google.zxing.*;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import io.github.dcckaue.focusflow.core.net.PairingTicket;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import java.util.Map;

/** Draw the actual 081 protocol ticket, in memory only. */
final class PairingQr {
    private PairingQr(){}
    static WritableImage image(PairingTicket ticket)throws WriterException{
        var bits=new QRCodeWriter().encode(ticket.toUri(),BarcodeFormat.QR_CODE,320,320,
            Map.of(EncodeHintType.ERROR_CORRECTION,ErrorCorrectionLevel.M,EncodeHintType.MARGIN,4));
        var img=new WritableImage(bits.getWidth(),bits.getHeight());var writer=img.getPixelWriter();
        for(int y=0;y<bits.getHeight();y++)for(int x=0;x<bits.getWidth();x++)writer.setColor(x,y,bits.get(x,y)?Color.BLACK:Color.WHITE);
        return img;
    }
}
