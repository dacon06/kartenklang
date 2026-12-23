import com.google.zxing.*; import com.google.zxing.common.*; import com.google.zxing.qrcode.*;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.nio.file.*; import java.util.*;
/** Songliste.csv -> druckbares HTML. Aufruf: Karten <csv> <html> [Nr,Nr,...] */
public class Karten {
  static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;");}
  static String qr(String text) throws Exception {
    Map<EncodeHintType,Object> h=new HashMap<>(); h.put(EncodeHintType.ERROR_CORRECTION,ErrorCorrectionLevel.H); h.put(EncodeHintType.MARGIN,0);
    BitMatrix m=new QRCodeWriter().encode(text,BarcodeFormat.QR_CODE,1,1,h);
    StringBuilder p=new StringBuilder(); int n=m.getWidth();
    for(int y=0;y<n;y++)for(int x=0;x<n;x++)if(m.get(x,y)){int w=1;while(x+w<n&&m.get(x+w,y))w++;p.append("M"+x+" "+y+"h"+w+"v1h-"+w+"z");x+=w;}
    return "<svg viewBox='0 0 "+n+" "+n+"' shape-rendering='crispEdges'><path d='"+p+"'/></svg>";
  }
  public static void main(String[] a) throws Exception {
    List<String[]> k=new ArrayList<>(); Set<String> nur=a.length>2?new LinkedHashSet<>(Arrays.asList(a[2].split(","))):null;
    for(String l:Files.readAllLines(Path.of(a[0]))){String[] f=l.replace("\uFEFF","").split(";"); if(f[0].equals("Nr"))continue; if(nur==null||nur.contains(f[0]))k.add(f);}
    StringBuilder b=new StringBuilder("<!DOCTYPE html><html lang=de><meta charset=utf-8><title>Musikkarten</title><style>"
     +"@page{size:210mm 297mm;margin:0}*{box-sizing:border-box}body{margin:0;font-family:Arial,sans-serif;color:#000}"
     +".s{position:relative;width:210mm;height:296.9mm;overflow:hidden;break-after:page}.s:last-child{break-after:auto}"
     +".k{position:absolute;width:65mm;height:85mm}.q,.t{position:absolute;left:0;width:65mm}.q{top:0;height:65mm}.t{top:65mm;height:20mm;padding:1.5mm 2.5mm;display:flex;align-items:center;gap:2.5mm}"
     +".q svg{position:absolute;left:10mm;top:9mm;width:45mm;height:45mm}.n{position:absolute;bottom:3mm;width:100%;text-align:center;font-size:7pt}"
     +".j{font-size:19pt;font-weight:bold}.x{min-width:0;flex:1;font-size:9pt;line-height:1.2}.x b{display:block}.t .n{bottom:.8mm;left:0;right:2mm;width:auto;text-align:right;font-size:6pt}"
     +".l{position:absolute;background:#888}.m{position:absolute;left:55mm;top:281mm;width:100mm;height:3mm;border:solid #000;border-width:0 .3mm .3mm}.h{position:absolute;top:285.5mm;width:210mm;text-align:center;font-size:7.5pt}</style>");
    for(int i=0;i<k.size();i+=9){
      b.append("<div class=s>");
      for(int j=i;j<Math.min(i+9,k.size());j++){String[] f=k.get(j);int c=(j-i)%3,r=(j-i)/3;
        b.append("<div class=k style='left:"+(7.5+65*c)+"mm;top:"+(15+85*r)+"mm'><div class=q>"+qr("MK-"+f[0])+"<div class=n>"+f[0]+"</div></div><div class=t><div class=j>"+f[1]+"</div><div class=x><b>"+esc(f[2])+"</b>"+esc(f[3])+"</div><div class=n>"+f[0]+"</div></div></div>");}
      for(int c=0;c<4;c++)b.append("<i class=l style='left:"+(7.4+65*c)+"mm;top:15mm;width:.2mm;height:255mm'></i>");
      for(int r=0;r<3;r++)for(int o:new int[]{0,65})b.append("<i class=l style='left:7.5mm;top:"+(14.9+85*r+o)+"mm;width:195mm;height:.2mm'></i>");
      b.append("<i class=l style='left:7.5mm;top:269.9mm;width:195mm;height:.2mm'></i><div class=m></div><div class=h>Diese Linie muss genau 100 mm lang sein. Sonst mit „Tatsächliche Größe“ (100 %) drucken.</div></div>");
    }
    Files.writeString(Path.of(a[1]),b.append("</html>"));
    System.out.println(k.size()+" Karten");
  }
}
