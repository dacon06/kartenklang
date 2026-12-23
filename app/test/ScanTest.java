package de.kartenklang;
import com.google.zxing.*; import com.google.zxing.common.*; import com.google.zxing.qrcode.*;
import java.awt.*; import java.awt.geom.*; import java.awt.image.*; import java.io.File; import java.util.*; import javax.imageio.ImageIO;
/** Stellt Kamerabilder einer gedruckten Karte nach und liest sie wie Scanner.java. Aufruf: ScanTest <Seite.png> <x mm> <y mm> <Text> */
public class ScanTest { static Random r=new Random(1);
 static byte[] frame(BufferedImage card,int w,int h,double fill,double rot,double shear,int blur,double light,int noise){
  BufferedImage o=new BufferedImage(w,h,BufferedImage.TYPE_BYTE_GRAY); Graphics2D g=o.createGraphics(); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
  g.setColor(new Color(120,120,120)); g.fillRect(0,0,w,h); double k=fill*h/card.getWidth(); AffineTransform t=AffineTransform.getTranslateInstance(w/2.0,h/2.0); t.rotate(Math.toRadians(rot)); t.shear(shear,0); t.scale(k,k); t.translate(-card.getWidth()/2.0,-card.getHeight()/2.0); g.drawImage(card,t,null);
  if(blur>1){float[] f=new float[blur];Arrays.fill(f,1f/blur);o=new ConvolveOp(new Kernel(blur,1,f)).filter(o,null);o=new ConvolveOp(new Kernel(1,blur,f)).filter(o,null);}
  byte[] b=new byte[w*h*3/2]; Raster a=o.getRaster(); for(int y=0;y<h;y++)for(int x=0;x<w;x++){double v=a.getSample(x,y,0)*light*(0.6+0.4*x/w)+r.nextGaussian()*noise;b[y*w+x]=(byte)Math.max(0,Math.min(255,v));} return b;}
 static String read(byte[] d,int w,int h,boolean hard){Map<DecodeHintType,Object> m=new HashMap<>(); if(hard)m.put(DecodeHintType.TRY_HARDER,true);
  try{return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new PlanarYUVLuminanceSource(d,w,h,0,0,w,h,false))),m).getText();}catch(ReaderException e){return null;}}
 public static void main(String[] a) throws Exception { BufferedImage p=ImageIO.read(new File(a[0])); double q=150/25.4; BufferedImage c=p.getSubimage((int)(Double.parseDouble(a[1])*q),(int)(Double.parseDouble(a[2])*q),(int)(65*q),(int)(65*q));
  int n=0,ok=0,ha=0; long ms=0; int leer=0; for(int i=0;i<20;i++){byte[] z=new byte[1280*960*3/2];for(int j=0;j<z.length;j++)z[j]=(byte)(100+r.nextGaussian()*25);long t=System.nanoTime();if(new QrDecoder().read(z,1280,960)!=null)leer++;ms+=System.nanoTime()-t;} System.out.println("ohne Code: "+leer+" Fehltreffer, "+ms/20000000+" ms je Bild"); Map<String,int[]> by=new TreeMap<>();
  for(int[] s:new int[][]{{1280,960},{1280,720},{640,480}}) for(double f:new double[]{.25,.4,.7,1,1.3}) for(double rot:new double[]{0,90,37,180}) for(double sh:new double[]{0,.2}) for(int bl:new int[]{1,7,15}) for(double li:new double[]{1,.3}){
   byte[] d=frame(c,s[0],s[1],f,rot,sh,bl,li,6); boolean x=a[3].equals(read(d,s[0],s[1],false)),y=a[3].equals(new QrDecoder().read(d,s[0],s[1])); n++; if(x)ok++; if(y)ha++;
   for(String key:new String[]{"Bild "+s[0]+"x"+s[1],"Groesse "+f,"Unschaerfe "+bl,"Drehung "+rot,"Licht "+li}){int[] z=by.computeIfAbsent(key,i->new int[3]);z[0]++;if(x)z[1]++;if(y)z[2]++;}}
  System.out.println("gesamt "+n+" vorher "+ok+" jetzt "+ha); by.forEach((k,z)->System.out.println("  "+k+": "+z[1]+" / "+z[2]+" von "+z[0])); }}
