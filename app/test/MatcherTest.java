package de.kartenklang;
import java.io.*; import java.util.*;
public class MatcherTest {
  static int bad=0;
  static String ascii(String s){return s.replace("ä","ae").replace("ö","oe").replace("ü","ue").replace("ß","ss").replaceAll("[’“”]","").replaceAll("[?/\"!:*]","_");}
  static void run(String name,List<Song> songs,java.util.function.Function<Song,Matcher.Track> f){
    List<Matcher.Track> t=new ArrayList<>(); for(Song s:songs)t.add(f.apply(s));
    // Stoerdateien, die nirgends landen duerfen
    t.add(new Matcher.Track("X1","Jeff Buckley - Hallelujah.mp3","Hallelujah","Jeff Buckley"));
    t.add(new Matcher.Track("X2","Gloria Gaynor - Never Can Say Goodbye.mp3",null,null));
    t.add(new Matcher.Track("X3","Leona Lewis - Run.mp3","Run","Leona Lewis"));
    t.add(new Matcher.Track("X4","Miley Cyrus - Jolene.mp3","Jolene","Miley Cyrus"));
    Collections.shuffle(t,new Random(1)); Map<String,String> m=Matcher.match(songs,t); int ok=0;
    for(Song s:songs){ if(s.nr.equals(m.get(s.nr)))ok++; else {bad++;System.out.println("  "+name+": "+s.title+" / "+s.artist+" -> "+m.get(s.nr));}}
    System.out.println(name+": "+ok+"/"+songs.size());
  }
  static void eq(String what,Object a,Object b){ if(!Objects.equals(a,b)){bad++;System.out.println("FEHLER "+what+": "+a+" statt "+b);} }
  public static void main(String[] a) throws Exception {
    List<Song> s=Song.read(new FileInputStream(a[0])); eq("Anzahl",s.size(),235);
    run("Tags",s,x->new Matcher.Track(x.nr,"track.mp3",x.title,x.artist));
    run("Tags remastered",s,x->new Matcher.Track(x.nr,"01.m4a",x.title+" (2011 Remaster)",x.artist));
    run("Datei Kuenstler - Titel",s,x->new Matcher.Track(x.nr,ascii(x.artist+" - "+x.title)+".mp3",null,null));
    run("Datei Titel - Kuenstler",s,x->new Matcher.Track(x.nr,ascii(x.title+" - "+x.artist)+".mp3",null,null));
    run("Datei mit Nummer",s,x->new Matcher.Track(x.nr,"07 "+ascii(x.artist+" - "+x.title).toLowerCase()+".flac",null,null));
    run("YouTube-artig",s,x->new Matcher.Track(x.nr,ascii(x.artist+" - "+x.title)+" (Official Video) [HD].mp3","",""));
    Map<String,String> m=Matcher.match(s,Arrays.asList(
      new Matcher.Track("live","Queen - Bohemian Rhapsody (Live).mp3",null,null), new Matcher.Track("studio","Queen - Bohemian Rhapsody.mp3",null,null),
      new Matcher.Track("cover","Panic - Bohemian Rhapsody.mp3","Bohemian Rhapsody","Panic! at the Disco"),
      new Matcher.Track("solo","Roxanne.mp3",null,null), new Matcher.Track("zwei","The House of the Rising Sun.mp3",null,null),
      new Matcher.Track("layla","Eric Clapton - Layla.mp3",null,null), new Matcher.Track("acdc","ACDC - Highway to Hell.mp3",null,null),
      new Matcher.Track("aha","aha - Take On Me.mp3",null,null)));
    Map<String,String> by=new HashMap<>(); for(Song x:s) if(m.containsKey(x.nr)) by.put(x.title,m.get(x.nr));
    eq("Studio vor Live",by.get("Bohemian Rhapsody"),"studio"); eq("Titel allein",by.get("Roxanne"),"solo");
    eq("Doppeldeutig",by.get("The House of the Rising Sun"),null); eq("Layla",by.get("Layla"),"layla");
    eq("ACDC",by.get("Highway to Hell"),"acdc"); eq("aha",by.get("Take On Me"),"aha"); eq("nur diese",by.size(),5);
    System.out.println(bad==0?"ALLES OK":bad+" Fehler"); System.exit(bad==0?0:1);
  }
}
