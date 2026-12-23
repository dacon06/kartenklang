package de.kartenklang;
import java.awt.*; import java.awt.geom.*; import java.awt.image.*; import java.io.File; import java.util.*; import java.util.List; import java.util.concurrent.*; import javax.imageio.ImageIO;
/** Wie ScanTest, aber mit der ganzen Seite: Nachbarkarten sind mit im Bild. Aufruf: PageTest <Testseite.png> */
public class PageTest { static final double Q=150/25.4; static final String[] NR={"172","085","131","151","049","218","155","112","189"};
 static int[] one(BufferedImage p,int w,int h,int frame,double f,int c,double rot,int bl,double off){
  double k=f*frame/(45*Q),cx=(7.5+65*(c%3)+32.5)*Q,cy=(15+85*(c/3)+31.5)*Q; BufferedImage o=new BufferedImage(w,h,BufferedImage.TYPE_BYTE_GRAY); Graphics2D g=o.createGraphics(); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR); g.setColor(new Color(40,40,40)); g.fillRect(0,0,w,h);
  AffineTransform t=AffineTransform.getTranslateInstance(w/2.0+off*frame*f,h/2.0); t.rotate(Math.toRadians(rot)); t.scale(k,k); t.translate(-cx,-cy); g.drawImage(p,t,null);
  byte[] z=((DataBufferByte)o.getRaster().getDataBuffer()).getData(),b=new byte[w*h*3/2]; SplittableRandom r=new SplittableRandom(c*31+w);
  for(int y=0;y<h;y++){double wy=Math.sin(y*.35);for(int x=0;x<w;x++){int v=z[y*w+x]&255; if(bl>1&&x>=bl&&y>=bl){int u=0;for(int i=0;i<bl;i++)u+=(z[(y-i)*w+x-i]&255)+(z[(y-i)*w+x]&255)+(z[y*w+x-i]&255);v=u/(3*bl);} double e=v*(1+.12*Math.sin(x*.9)*wy)+r.nextInt(17)-8;b[y*w+x]=(byte)Math.max(0,Math.min(255,e));}}
  String want="MK-"+NR[c],x=new QrDecoder().read(b,w,h); long t0=System.nanoTime(); String n=new QrDecoder().readCenter(b,w,h,frame); int us=(int)((System.nanoTime()-t0)/1000);
  return new int[]{1,want.equals(x)?1:0,x!=null&&!want.equals(x)?1:0,want.equals(n)?1:0,n!=null&&!want.equals(n)?1:0,us};}
 public static void main(String[] a) throws Exception { BufferedImage p=ImageIO.read(new File(a[0])); ExecutorService ex=Executors.newFixedThreadPool(4); Map<String,List<Future<int[]>>> jobs=new LinkedHashMap<>();
  for(double f:new double[]{.35,.5,.7,.9,1.1}) for(int[] s:new int[][]{{1280,960,400},{1920,1080,600}}) for(int c:new int[]{0,3,4,7,8}) for(int v=0;v<4;v++){final int V=v; jobs.computeIfAbsent("Codebreite "+f+" des Rahmens",i->new ArrayList<>()).add(ex.submit(()->one(p,s[0],s[1],s[2],f,c,(V&1)==0?90:82,(V&2)==0?1:5,V==0||V==3?0:.12)));}
  System.out.println("[Bilder, ganzes Bild richtig, falsche Karte, nur Rahmen richtig, falsche Karte]"); int[] all=new int[6];
  for(var e:jobs.entrySet()){int[] q=new int[6];for(var f:e.getValue()){int[] r=f.get();for(int i=0;i<6;i++){q[i]+=r[i];all[i]+=r[i];}} System.out.println("  "+e.getKey()+" "+Arrays.toString(Arrays.copyOf(q,5)));System.out.flush();}
  System.out.println("gesamt "+Arrays.toString(Arrays.copyOf(all,5))+", "+all[5]/all[0]/1000+" ms je Bild"); System.exit(0);}}
