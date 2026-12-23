import com.google.zxing.*; import com.google.zxing.common.*; import com.google.zxing.qrcode.*;
import java.awt.image.BufferedImage; import java.io.File; import javax.imageio.ImageIO;
/** Schneidet jede Karte aus der gerenderten Seite und liest QR. Aufruf: Pruefen <dpi> <png>... */
public class Pruefen { public static void main(String[] a) throws Exception { double d=Integer.parseInt(a[0])/25.4;
 for(int p=1;p<a.length;p++){BufferedImage g=ImageIO.read(new File(a[p])); System.out.println(a[p]+" "+g.getWidth()/d+" x "+g.getHeight()/d+" mm");
  for(int i=0;i<9;i++){BufferedImage s=g.getSubimage((int)((7.5+65*(i%3))*d)+2,(int)((15+85*(i/3))*d)+2,(int)(65*d)-4,(int)(65*d)-4);
   int w=s.getWidth(),h=s.getHeight(),x0=w,x1=0; int[] px=s.getRGB(0,0,w,h,null,0,w);
   for(int y=(int)(9.5*d);y<53*d;y++)for(int x=0;x<w;x++)if((px[y*w+x]&255)<80){x0=Math.min(x0,x);x1=Math.max(x1,x);}
   String t; try{t=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w,h,px)))).getText();}catch(ReaderException e){t="NICHT LESBAR";}
   System.out.printf("  %s  QR-Breite %.1f mm%n",t,(x1-x0+1)/d);}}}}
