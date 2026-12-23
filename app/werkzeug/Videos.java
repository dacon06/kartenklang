package de.kartenklang;
import java.io.*; import java.net.*; import java.net.http.*; import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.regex.*;
/** Sucht YouTube-Kennungen bei Wikidata und prueft sie per oEmbed (nur einbettbare Videos antworten mit 200). */
public class Videos {
  static final HttpClient H=HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build();
  static String q(String s){return "\""+s.replace("\\","").replace("\"","\\\"")+"\"";}
  static String sparql(String query) throws Exception {
    HttpRequest r=HttpRequest.newBuilder(URI.create("https://query.wikidata.org/sparql")).timeout(java.time.Duration.ofSeconds(60)).header("User-Agent","songlist-video-check/1.0").header("Accept","text/tab-separated-values")
      .header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString("query="+URLEncoder.encode(query,StandardCharsets.UTF_8))).build();
    HttpResponse<String> a=H.send(r,HttpResponse.BodyHandlers.ofString()); if(a.statusCode()!=200) throw new IOException("Wikidata "+a.statusCode()+" "+a.body().substring(0,Math.min(200,a.body().length()))); return a.body();
  }
  static String field(String json,String k){Matcher2 m=new Matcher2(json,"\""+k+"\":\"((?:[^\"\\\\]|\\\\.)*)\"");return m.v;}
  static class Matcher2{String v="";Matcher2(String s,String p){java.util.regex.Matcher m=Pattern.compile(p).matcher(s);if(m.find()){v=m.group(1);java.util.regex.Matcher u=Pattern.compile("\\\\u([0-9a-fA-F]{4})").matcher(v);StringBuffer b=new StringBuffer();while(u.find())u.appendReplacement(b,java.util.regex.Matcher.quoteReplacement(""+(char)Integer.parseInt(u.group(1),16)));u.appendTail(b);v=b.toString().replace("\\/","/").replace("\\\"","\"");}}}
  public static void main(String[] a) throws Exception {
    List<Song> songs=Song.read(new FileInputStream(a[0])); Set<String> labels=new LinkedHashSet<>();
    for(Song s:songs) for(String t:new String[]{s.title,s.title.replaceAll("\\s*\\([^)]*\\)\\s*","")}) for(String u:new String[]{t,t.replace("’","'").replaceAll("[“”]","")}) if(!u.isEmpty()) labels.add(u);
    List<String> l=new ArrayList<>(labels); List<Callable<String>> jobs=new ArrayList<>();
    for(int i=0;i<l.size();i+=70){StringBuilder v=new StringBuilder(); for(String t:l.subList(i,Math.min(i+70,l.size()))) for(String g:new String[]{"en","de"}) v.append(q(t)).append("@").append(g).append(" ");
      String query="SELECT DISTINCT ?t ?p ?y WHERE { VALUES ?t { "+v+"} ?s rdfs:label ?t ; wdt:P1651 ?y ; wdt:P175 ?pi . ?pi rdfs:label ?p . FILTER(lang(?p) IN (\"en\",\"de\",\"mul\")) }"; jobs.add(()->sparql(query));}
    ExecutorService ex=Executors.newFixedThreadPool(3); Map<String,Set<String>> cand=new TreeMap<>(); int rows=0;
    for(Future<String> f:ex.invokeAll(jobs)) for(String line:f.get().split("\n")){String[] c=line.split("\t"); if(c.length!=3||c[0].startsWith("?"))continue; rows++;
      String t=c[0].replaceAll("^\"|\"@\\w+$",""),p=c[1].replaceAll("^\"|\"@\\w+$",""),y=c[2].replaceAll("[\"\r]","");
      for(Song s:songs) if(de.kartenklang.Matcher.score(s,new de.kartenklang.Matcher.Track("","x",t,p),false)>=100) cand.computeIfAbsent(s.nr,k->new LinkedHashSet<>()).add(y);}
    System.out.println(rows+" Zeilen, Kandidaten fuer "+cand.size()+"/"+songs.size()+" Songs");
    PrintWriter w=new PrintWriter("app/build/yt/kandidaten.tsv","UTF-8"); List<Callable<String>> chk=new ArrayList<>();
    for(Song s:songs) for(String y:cand.getOrDefault(s.nr,Set.of())) chk.add(()->{HttpResponse<String> r=H.send(HttpRequest.newBuilder(URI.create("https://www.youtube.com/oembed?format=json&url=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3D"+y)).timeout(java.time.Duration.ofSeconds(15)).build(),HttpResponse.BodyHandlers.ofString());
      return s.nr+"\t"+s.title+"\t"+s.artist+"\t"+y+"\t"+r.statusCode()+"\t"+field(r.body(),"title")+"\t"+field(r.body(),"author_name");});
    Set<String> ok=new HashSet<>(); Map<String,Integer> codes=new TreeMap<>();
    for(Future<String> f:Executors.newFixedThreadPool(4).invokeAll(chk)){String x=f.get(); w.println(x); String[] c=x.split("\t"); codes.merge(c[4],1,Integer::sum); if(c[4].equals("200")) ok.add(c[0]);}
    w.close(); System.out.println("oEmbed-Antworten "+codes+", einbettbar fuer "+ok.size()+" Songs"); System.exit(0);
  }
}
