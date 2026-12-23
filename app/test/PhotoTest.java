package de.kartenklang;
import java.awt.*; import java.awt.image.*; import java.io.File; import javax.imageio.ImageIO;
/** Liest ein echtes Bild wie eine Kameravorschau. Aufruf: PhotoTest <Bild> <Rahmenmitte x> <y> <Rahmenbreite> */
public class PhotoTest { public static void main(String[] a) throws Exception { BufferedImage p=ImageIO.read(new File(a[0])); int cx=Integer.parseInt(a[1]),cy=Integer.parseInt(a[2]),fr=Integer.parseInt(a[3]);
 for(int[] s:new int[][]{{1920,1080,662},{1280,960,400}}) for(int rot:new int[]{0,270}){ BufferedImage o=new BufferedImage(s[0],s[1],BufferedImage.TYPE_BYTE_GRAY); Graphics2D g=o.createGraphics(); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR); double k=s[2]/(double)fr;
  g.translate(s[0]/2.0,s[1]/2.0); g.rotate(Math.toRadians(rot)); g.scale(k,k); g.translate(-cx,-cy); g.drawImage(p,0,0,null); byte[] z=((DataBufferByte)o.getRaster().getDataBuffer()).getData();
  System.out.println(s[0]+"x"+s[1]+" Drehung "+rot+": Rahmen="+new QrDecoder().readCenter(z,s[0],s[1],s[2])+" ganzes Bild="+new QrDecoder().read(z,s[0],s[1])); } } }
