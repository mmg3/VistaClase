import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import javax.imageio.ImageIO;

class DownloadQr {
    public static void main(String[] args) throws Exception {
        String tag = args[0];
        if (!tag.matches("v[0-9]+[.][0-9]+[.][0-9]+")) throw new IllegalArgumentException(tag);
        String url = "https://github.com/mmg3/VistaClase/releases/latest/download/VistaClase.apk";
        int size = 600;
        var matrix = new MultiFormatWriter().encode(url, BarcodeFormat.QR_CODE, size, size,
                Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.Q, EncodeHintType.MARGIN, 4));
        var img = new BufferedImage(size, size+54, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, size, img.getHeight());
        for (int y=0; y<size; y++)
            for (int x=0; x<size; x++)
                if (matrix.get(x,y)) img.setRGB(x,y,0x062f30);
        g.setColor(new Color(0x075957));
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font("SansSerif", Font.BOLD, 30));
        String caption = "Vista Clase  ·  " + tag;
        g.drawString(caption, (size-g.getFontMetrics().stringWidth(caption))/2, size+31);
        g.dispose();
        File file = new File("docs/android.png");
        ImageIO.write(img,"png",file);
        var saved = ImageIO.read(file);
        var pixels = saved.getRGB(0,0,size,saved.getHeight(),null,0,size);
        var source = new RGBLuminanceSource(size,saved.getHeight(),pixels);
        var decoded = new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(source)));
        if (!url.equals(decoded.getText())) throw new IllegalStateException("QR inválido");
        System.out.println(decoded.getText());
    }
}
