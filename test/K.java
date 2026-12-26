package app.lichtblick.schlummerzeit;
import java.time.*; import java.util.*;
/** Vorrat, Zähne, Codes, Rückblick, Wecken nach Plan und Abgleich des Vorrats. */
public class K {
  static int fails; static void ok(boolean b,String s){System.out.println((b?"ok   ":"FAIL ")+s); if(!b)fails++;}
  static final ZoneId z=ZoneId.of("Europe/Berlin"); static final long H=3_600_000L,D=24*H;
  static long t(int m,int d,int h,int mi){return LocalDateTime.of(2026,m,d,h,mi).atZone(z).toInstant().toEpochMilli();}
  static Stock st(int kind,double n,long at,int place){Stock s=new Stock();s.kind=kind;s.amount=n;s.at=at;s.moved=at;s.place=place;return s;}
  static Event ev(int type,long at,double v,String x){Event e=new Event();e.type=type;e.at=at;e.value=v;e.text=x;return e;}
  public static void main(String[] a)throws Exception{
    long now=t(12,20,14,0);
    ok(st(0,1,now,Stock.FRIDGE).until(z)==now+4*D,"Kühlschrank 4 Tage"); ok(st(0,1,now,Stock.FREEZER).until(z)==LocalDateTime.of(2027,6,20,14,0).atZone(z).toInstant().toEpochMilli(),"6 Monate");
    ok(st(0,1,now,Stock.ICEBOX).until(z)==now+14*D&&st(0,1,now,Stock.ROOM).until(z)==now+6*H&&st(0,1,now,Stock.THAWED).until(z)==now+2*D&&st(0,1,now,Stock.WARM).until(z)==now+2*H,"andere Zeiten");
    Stock f=st(0,1,now,Stock.FREEZER); ok(Arrays.equals(f.moves(now,z),new int[]{4,5}),"gefroren nur auftauen"); f.place=Stock.THAWED; ok(Arrays.equals(f.moves(now,z),new int[]{5}),"nie wieder einfrieren"); f.place=Stock.FRIDGE; ok(f.moves(now+5*D,z).length==0,"abgelaufen nicht umlagern");
    Stock fr=st(0,100,now-3*D,Stock.FRIDGE), fz=st(0,120,now-3*D,Stock.FREEZER), th=st(0,90,now-60*D,Stock.THAWED); th.moved=now-H; List<Stock> l=new ArrayList<>(Arrays.asList(fz,th,fr));
    ok(Pantry.milk(l,z).get(0)==fr&&Pantry.milk(l,z).get(2)==fz,"zuerst Ablaufendes");
    List<Alarm> al=Pantry.alarms(l,now-4*H,z); for(Alarm x:al)System.out.println(Instant.ofEpochMilli(x.at).atZone(z)+" "+x.title+": "+x.text);
    for(Alarm x:al){int h=Instant.ofEpochMilli(x.at).atZone(z).getHour(); ok(h>=8&&h<=20,"Erinnerung am Tag "+h);} ok(al.size()==3,"drei Erinnerungen "+al.size());
    // Windeln: 72 gekauft, 7 am Tag aus dem Tagebuch, von Hand 3
    List<Event> e=new ArrayList<>(); for(int d=5;d>=0;d--)for(int k=0;k<7;k++)e.add(ev(Event.DIAPER,now-d*D-k*H,0,"nass"));
    List<Stock> w=new ArrayList<>(); w.add(st(1,72,now-10*D,0)); Stock u=st(Stock.USE,3,now-H/2,0); u.of=1; w.add(u);
    Pantry.Level v=Pantry.level(w,e,1,"",now,z); ok(v.left==72-42-3,"Bestand 27: "+v.left); ok(v.today()==10,"heute 10: "+v.today()); ok(Math.abs(v.perDay-45/5.25)<0.01,"am Tag "+v.perDay); ok(v.low(),"unter 4 Tagen knapp "+v.days());
    ok(Pantry.missing(w,e,now,z).equals(Arrays.asList("Windeln")),"auf der Einkaufsliste"); w.add(st(1,72,now-H/4,0)); ok(Pantry.level(w,e,1,"",now,z).left==99&&Pantry.missing(w,e,now,z).isEmpty(),"neue Packung");
    Stock c=st(1,50,now-H/8,0); c.level=true; w.add(c); ok(Pantry.level(w,e,1,"",now,z).left==49,"nachgezählt"); ok(Pantry.latest(w,1,null).amount==72,"letzte Packung ohne Zählung");
    ok(Pantry.level(w,e,2,"",now,z)==null,"kein Pulver eingetragen");
    Stock p=st(2,800,now-3*D,0); p.per=13; w.add(p); e.add(ev(0,now-2*D,200,"")); e.add(ev(0,now-D,100,Pantry.BREAST)); v=Pantry.level(w,e,2,"",now,z); ok(v.left==774,"Pulver ohne Muttermilch "+v.left);
    Stock o=st(3,80,now-3*D,0); o.title="Feuchttücher"; w.add(o); Stock q=st(3,1,now-3*D,0); q.title="Creme"; w.add(q); Stock x1=st(Stock.USE,1,now-H,0); x1.of=3; x1.title="Creme"; w.add(x1);
    ok(Pantry.level(w,e,3,"Feuchttücher",now,z).left==80&&Pantry.level(w,e,3,"Creme",now,z).left==0,"Dinge getrennt"); ok(Pantry.missing(w,e,now,z).equals(Arrays.asList("Creme")),"Creme fehlt"); ok(Pantry.products(w).equals(Arrays.asList("Feuchttücher","Creme")),"Namen");
    // Zähne
    Set<String> n=new HashSet<>(); for(int[] r:new int[][]{Teeth.UPPER,Teeth.LOWER})for(int i:r){ok(Teeth.valid(i),"Zahn "+i);n.add(Teeth.name(i));} ok(n.size()==20,"20 Namen"); ok(Teeth.name("71").equals("unten links, mittlerer Schneidezahn")&&Teeth.name("99").equals("99")&&Teeth.name("xy").equals("xy"),"Namen aus Text");
    // Codes: QR gerendert, gedreht und als EAN
    String code=Codes.create(); com.google.zxing.common.BitMatrix m=Codes.qr(code); int k=6,s=(m.getWidth()+8)*k; byte[] y=new byte[(s+16)*s]; Arrays.fill(y,(byte)235);
    for(int i=0;i<s;i++)for(int j=0;j<s;j++){int gx=j/k-4,gy=i/k-4; if(gx>=0&&gy>=0&&gx<m.getWidth()&&gy<m.getHeight()&&m.get(gx,gy))y[i*(s+16)+j]=20;} ok(code.equals(new Codes().read(y,s+16,s,s)),"QR gelesen "+code);
    com.google.zxing.common.BitMatrix b=new com.google.zxing.oned.EAN13Writer().encode("4006381333931",com.google.zxing.BarcodeFormat.EAN_13,600,200);
    for(int turn=0;turn<2;turn++){int W=turn==0?1280:720,HH=turn==0?720:1280; byte[] g=new byte[W*HH]; Random rnd=new Random(1); for(int i=0;i<g.length;i++)g[i]=(byte)(200+rnd.nextInt(20)); for(int i=0;i<600;i++)for(int j=0;j<200;j++){int X=turn==0?300+i:200+j,Y=turn==0?250+j:300+i; if(b.get(i,j))g[Y*W+X]=(byte)(30+rnd.nextInt(20));} ok("4006381333931".equals(new Codes().read(g,W,W,HH)),"EAN "+(turn==0?"quer":"hochkant"));}
    byte[] nz=new byte[1280*720]; int wrong=0; for(int i=0;i<30;i++){new Random(i).nextBytes(nz); if(new Codes().read(nz,1280,1280,720)!=null)wrong++;} ok(wrong==0,"Rauschen ergibt keinen Code: "+wrong);
    // Sonntag
    ok(Digest.next(t(12,20,17,0),z)==t(12,20,18,0),"heute Abend, Sonntag"); ok(Digest.next(t(12,20,18,0),z)==t(12,27,18,0),"nächste Woche"); ok(Digest.next(t(10,19,18,0),z)==t(10,25,18,0),"über die Zeitumstellung");
    // Wecken nach Plan
    SleepMath.Settings se=new SleepMath.Settings(); se.birthDay=LocalDate.of(2026,6,20).toEpochDay(); List<SleepMath.Sleep> sl=new ArrayList<>(); sl.add(new SleepMath.Sleep(t(12,19,19,0),t(12,20,7,0))); sl.add(new SleepMath.Sleep(t(12,20,16,0),0));
    SleepMath.Forecast fc=SleepMath.forecast(sl,se,t(12,20,16,30),z); System.out.println("wecken "+Instant.ofEpochMilli(fc.wakeBy).atZone(z)+" bett "+se.bed); ok(fc.wakeBy>t(12,20,16,29)&&fc.wakeBy<t(12,20,19,0),"Weckzeit vor der Bettzeit");
    sl.set(1,new SleepMath.Sleep(t(12,20,20,0),0)); ok(SleepMath.forecast(sl,se,t(12,20,23,0),z).wakeBy==0,"nachts nie"); sl.set(1,new SleepMath.Sleep(t(12,20,16,0),0)); se.birthDay=LocalDate.of(2026,10,20).toEpochDay(); ok(SleepMath.forecast(sl,se,t(12,20,16,30),z).wakeBy==0,"Neugeborene nie");
    // Rückblick
    se.birthDay=LocalDate.of(2026,6,20).toEpochDay(); e.add(ev(Event.TOOTH,now-D,0,"71")); e.add(ev(Event.FOOD,now-20*D,1,"Möhre")); e.add(ev(Event.FOOD,now-D,1,"Möhre, Birne")); e.add(ev(Event.MILESTONE,now-D,0,"Dreht sich")); e.sort((p1,p2)->Long.compare(p1.at,p2.at));
    List<String> r=Digest.week(sl,e,l,se,LocalDate.of(2026,12,20),now,z); for(String i:r)System.out.println("  "+i); ok(String.join("",r).contains("Neu probiert: Birne."),"nur Neues"); for(String i:Digest.handover(sl,e.subList(e.size()-9,e.size()),z))System.out.println("  "+i);
    // Speichern und Abgleich
    android.content.Context c1=new android.content.Context(new android.content.SharedPreferences()),c2=new android.content.Context(new android.content.SharedPreferences()); Store s1=new Store(c1),s2=new Store(c2); long real=System.currentTimeMillis(); s1.me="Mama"; s2.me="Papa";
    Stock bag=st(0,120,real-H,Stock.FRIDGE); bag.code=code; s1.stock.add(bag); s1.events.add(ev(Event.BOTTLE,real-H,150,"")); s1.save(); ok(new Store(c1).stock.get(0).code.equals(code),"gespeichert");
    ok(s2.merge(s1.share()),"abgeglichen"); ok(s2.stock.size()==1&&s2.unseen.size()==1,"Beutel und Neuigkeit angekommen "+s2.unseen); s2.stock.get(0).used=real; s2.stock.add(st(Stock.USE,2,real,0)); s2.save(); ok(s1.merge(s2.share())&&s1.stock.get(0).used==real&&s1.stock.size()==2&&s1.unseen.isEmpty(),"verbraucht auf beiden"); ok(!s2.merge(s1.share()),"Ruhe danach");
    ok(new Store(c2).unseen.size()==1,"Neuigkeit bleibt bis gesehen"); Store.check(s1.backup()); ok(new Store(c1).removed().isEmpty(),"nichts gelöscht"); String id=s1.stock.get(0).id; s1.stock.remove(0); s1.save(); ok(s1.removed().contains(id),"gelöscht gemerkt");
    try{s1.merge(s2.share().replace("\"version\":4","\"version\":5"));ok(false,"neuere Version");}catch(org.json.JSONException x){ok(true,"neuere Version abgelehnt");}
    System.out.println("Fehler: "+fails);
  }}
