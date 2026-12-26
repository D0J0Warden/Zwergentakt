package app.lichtblick.schlummerzeit;
import com.sun.net.httpserver.*; import java.net.*; import java.time.*; import java.util.*;
public class S {
  static int fails; static void ok(boolean b,String s){System.out.println((b?"ok   ":"FAIL ")+s); if(!b)fails++;}
  static int polls;
  static void reply(HttpExchange x,int c,String s)throws java.io.IOException{byte[] b=s.getBytes("UTF-8");x.sendResponseHeaders(c,b.length);x.getResponseBody().write(b);x.close();}
  public static void main(String[] a)throws Exception{
    ZoneId z=ZoneId.of("Europe/Berlin"); SleepMath.Settings s=new SleepMath.Settings(); s.birthDay=LocalDate.of(2026,6,20).toEpochDay();
    LocalDate d=LocalDate.of(2026,12,20); List<SleepMath.Sleep> l=new ArrayList<>();
    int[][] day={{540,600},{780,840},{990,1020},{1190,120},{150,380}};
    for(int[] e:day){long[] t=Stats.span(d,e[0],e[1],s,z);l.add(new SleepMath.Sleep(t[0],t[1]));}
    for(SleepMath.Sleep x:l) ok(Stats.dayOf(x.start,s,z).equals(d),"gehört zum Tag "+Instant.ofEpochMilli(x.start).atZone(z)+" - "+Instant.ofEpochMilli(x.end).atZone(z).toLocalTime());
    int n=l.size(); for(int k=1;k<=4;k++)for(int i=0;i<n;i++)l.add(Stats.moved(l.get(i),k,z));
    long now=LocalDateTime.of(2026,12,25,9,0).atZone(z).toInstant().toEpochMilli();
    List<Stats.Day> ds=Stats.days(l,s,now,z,LocalDate.of(2026,12,25),7); Stats.Average v=Stats.average(ds,z);
    ok(v.days==5,"5 vollständige Tage: "+v.days); ok(v.naps==150*60000L,"Schläfchen 150 min"); ok(v.night==(370+230)*60000L,"Nacht 600 min"); ok(v.wakings==1&&v.napCount==3,"1x wach, 3 Schläfchen");
    ok(v.bed==1190&&v.morning==380,"Bett "+v.bed+" auf "+v.morning); ok(v.longest==370*60000L,"längster Schlaf");
    SleepMath.Wakes w=SleepMath.wakes(l,s,now,z,new int[]{120,240}); System.out.println(w.slot);
    ok(w.slot.get(0).size()>=4&&w.slot.get(0).get(0)==160,"morgens 160"); ok(w.slot.get(1).get(0)==180,"mittags 180"); ok(w.slot.get(2).get(0)==170,"abends 170");
    SleepMath.Forecast f=SleepMath.forecast(l,s,now,z); for(SleepMath.Step p:f.plan)System.out.println(Instant.ofEpochMilli(p.from).atZone(z).toLocalTime()+"-"+Instant.ofEpochMilli(p.to).atZone(z).toLocalTime()+(p.night?" N":""));
    ok(f.plan.get(f.plan.size()-1).night,"Nacht am Ende");
    // Zeitumstellung: Uhrzeit bleibt
    SleepMath.Sleep m=Stats.moved(new SleepMath.Sleep(LocalDateTime.of(2026,10,24,9,0).atZone(z).toInstant().toEpochMilli(),LocalDateTime.of(2026,10,24,10,0).atZone(z).toInstant().toEpochMilli()),1,z); ok(SleepMath.minuteOfDay(m.start,z)==540,"Zeitumstellung");
    HttpServer h=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
    h.createContext("/device/code",x->reply(x,200,"{\"device_code\":\"D\",\"user_code\":\"ABCD-EFGH\",\"verification_url\":\"https://www.google.com/device\",\"expires_in\":1800,\"interval\":5}"));
    h.createContext("/token",x->{String b=new String(x.getRequestBody().readAllBytes(),"UTF-8");if(b.contains("grant_type=refresh_token")){reply(x,b.contains("refresh_token=OLD")?400:200,b.contains("refresh_token=OLD")?"{\"error\":\"invalid_grant\",\"error_description\":\"expired\"}":"{\"access_token\":\"A\",\"expires_in\":3600}");}else if(polls++==0)reply(x,428,"{\"error\":\"authorization_pending\"}");else if(polls==2)reply(x,403,"{\"error\":\"slow_down\"}");else reply(x,200,"{\"access_token\":\"A\",\"refresh_token\":\"R\",\"expires_in\":3600}");});
    h.createContext("/playlists",x->{boolean p2=x.getRequestURI().getQuery().contains("pageToken=N");reply(x,"Bearer A".equals(x.getRequestHeaders().getFirst("Authorization"))?200:401,"{"+(p2?"":"\"nextPageToken\":\"N\",")+"\"items\":[{\"id\":\"PL"+(p2?2:1)+"\",\"snippet\":{\"title\":\"Schlaf ü\"},\"contentDetails\":{\"itemCount\":3}}]}");});
    h.createContext("/playlistItems",x->reply(x,200,"{\"items\":[{\"contentDetails\":{\"videoId\":\"M7lc1UVf-VE\"}},{\"contentDetails\":{\"videoId\":\"x');\"}}]}"));
    h.start(); String u="http://127.0.0.1:"+h.getAddress().getPort();
    YouTubeApi y=new YouTubeApi("i","k",""); y.auth=y.api=u; YouTubeApi.Code c=y.requestCode(); ok(c.user.equals("ABCD-EFGH"),"Code");
    ok(y.poll(c)==null,"wartet"); ok(y.poll(c)==null&&c.interval==10,"langsamer"); ok("R".equals(y.poll(c)),"Token");
    List<YouTubeApi.Playlist> pl=y.playlists(); ok(pl.size()==3&&pl.get(2).id.equals("PL2")&&pl.get(1).title.equals("Schlaf ü"),"Playlists über zwei Seiten"); ok(y.videos("PL1").equals(Arrays.asList("M7lc1UVf-VE")),"nur gültige Videos");
    YouTubeApi o=new YouTubeApi("i","k","OLD"); o.auth=o.api=u; try{o.playlists();ok(false,"abgelaufen");}catch(YouTubeApi.Failure e){ok(e.code.equals("invalid_grant"),"abgelaufen erkannt");}
    h.stop(0);
    try{new YouTubeApi("x.apps.googleusercontent.com","k","").requestCode();ok(false,"echtes Google");}catch(YouTubeApi.Failure e){ok(e.code.equals("invalid_client"),"echtes Google antwortet: "+e.getMessage());}
    System.out.println("Fehler: "+fails);
  }}
