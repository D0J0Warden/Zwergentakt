package app.zwergentakt;
import java.time.*; import java.util.*;
public class V {
  static ZoneId z=ZoneId.of("Europe/Berlin"); static int fails;
  static long t(int d,int h,int m){return LocalDateTime.of(2026,12,d,h,m).atZone(z).toInstant().toEpochMilli();}
  static String f(long x){return Instant.ofEpochMilli(x).atZone(z).toLocalTime().toString();}
  static void ok(boolean b,String s){System.out.println((b?"ok   ":"FAIL ")+s); if(!b)fails++;}
  static String show(SleepMath.Forecast f){StringBuilder b=new StringBuilder(f.typical+"min n="+f.samples+(f.nightWaking?" NACHT":""));for(SleepMath.Step s:f.plan)b.append(" ").append(f(s.from)).append("-").append(f(s.to)).append(s.night?"N":"");return b.toString();}
  public static void main(String[] a){
    SleepMath.Settings s=new SleepMath.Settings();
    for(int mo:new int[]{0,2,4,6,9,11,15,26}){
      s.birthDay=LocalDate.of(2026,12,25).toEpochDay()-(long)(mo*30.4375+3);
      List<SleepMath.Sleep> l=new ArrayList<>(); l.add(new SleepMath.Sleep(t(24,19,30),t(25,6,45)));
      SleepMath.Forecast f=SleepMath.forecast(l,s,t(25,7,0),z);
      System.out.println(mo+" Mon: "+show(f));
      ok(f.plan.get(f.plan.size()-1).night,"endet mit Nacht");
      ok(f.typical>=f.min&&f.typical<=f.max,"in Spanne");
      long p=0; boolean o=true; for(SleepMath.Step x:f.plan){o&=x.from>p&&x.to>x.from;p=x.to;} ok(o,"aufsteigend");
    }
    s.birthDay=LocalDate.of(2026,6,20).toEpochDay();
    List<SleepMath.Sleep> l=new ArrayList<>();
    l.add(new SleepMath.Sleep(t(24,19,30),t(25,2,0)));
    ok(SleepMath.forecast(l,s,t(25,2,10),z).nightWaking,"nachts wach");
    ok(!SleepMath.forecast(l,s,t(25,7,0),z).nightWaking,"morgens nicht nachts");
    l.clear(); for(int d=20;d<=24;d++){l.add(new SleepMath.Sleep(t(d,9,0),t(d,10,0)));l.add(new SleepMath.Sleep(t(d,12,20),t(d,13,20)));l.add(new SleepMath.Sleep(t(d,15,40),t(d,16,30)));}
    SleepMath.Forecast f=SleepMath.forecast(l,s,t(24,16,40),z); System.out.println(show(f));
    ok(f.samples>=10&&f.typical<180,"lernt kürzere Wachzeit"); ok(f.plan.get(0).night,"abends Bettzeit");
    l.add(new SleepMath.Sleep(t(25,9,0),0)); f=SleepMath.forecast(l,s,t(25,9,20),z); System.out.println("schläft: "+show(f)); ok(f.plan.get(0).from>t(25,11,0),"nach Schläfchen");
    ok(SleepMath.slept(l,t(24,0,0),t(25,0,0),t(25,9,20))==170*60000L,"Tagessumme");
    long jetzt=t(25,12,0), std=3600000L;
    List<SleepMath.Sleep> d=new ArrayList<>();
    ok(SleepMath.lastDay(d,jetzt)==0&&!SleepMath.fullDay(d,jetzt),"24 h: ohne Einträge");
    d.add(new SleepMath.Sleep(t(24,10,0),t(24,14,0)));
    ok(SleepMath.lastDay(d,jetzt)==2*std&&SleepMath.fullDay(d,jetzt),"24 h: Schlaf über die Grenze zählt anteilig");
    d.add(new SleepMath.Sleep(t(24,20,0),t(25,6,0)));
    d.add(new SleepMath.Sleep(t(25,5,0),t(25,7,0)));
    ok(SleepMath.lastDay(d,jetzt)==13*std,"24 h: Überschneidung zählt einmal, Nacht über Mitternacht ganz");
    List<SleepMath.Part> teile=SleepMath.parts(d,jetzt-24*std,jetzt,jetzt);
    ok(teile.size()==3&&teile.get(0).counted==2*std&&teile.get(0).before==2*std&&teile.get(1).counted==10*std&&teile.get(2).counted==std&&teile.get(2).twice==std,"24 h: Aufstellung je Eintrag");
    d.add(new SleepMath.Sleep(t(25,11,0),0));
    ok(SleepMath.lastDay(d,jetzt)==14*std,"24 h: laufender Schlaf zählt bis jetzt");
    ok(SleepMath.lastDay(d,t(25,14,0))==14*std,"24 h: Fenster wandert mit");
    SleepMath.Settings halb=new SleepMath.Settings(); halb.birthDay=LocalDate.of(2025,6,25).toEpochDay();
    long tief=Phases.first(new SleepMath.Sleep(t(25,10,0),0),halb,z)-t(25,10,0);
    ok(tief>8*60000L&&tief<13*60000L&&new Phases(6,false).deep(tief+1000),"Tiefschlaf beginnt mit 6 Monaten nach rund 9 bis 12 Minuten: "+tief/60000);
    SleepMath.Settings ein=new SleepMath.Settings();
    List<SleepMath.Sleep> doppelt=new ArrayList<>();
    doppelt.add(new SleepMath.Sleep(t(24,13,0),t(24,14,0)));
    doppelt.add(new SleepMath.Sleep(t(24,13,5),t(24,14,10)));
    doppelt.add(new SleepMath.Sleep(t(24,20,0),t(25,6,0)));
    doppelt.add(new SleepMath.Sleep(t(24,20,10),t(25,6,20)));
    doppelt.add(new SleepMath.Sleep(t(24,21,0),t(25,5,0)));
    Stats.Day tag=Stats.days(doppelt,ein,jetzt,z,LocalDate.of(2026,12,24),1).get(0);
    ok(tag.naps==70*60000L&&tag.napCount==1&&tag.night==620*60000L&&tag.nightParts==1&&tag.morning==t(25,6,20)&&tag.complete,"Doppelt eingetragener Schlaf zählt im Tag einmal");
    ok(SleepMath.forecast(new ArrayList<>(),s,t(25,9,0),z).plan.isEmpty(),"leer");
    l.clear(); l.add(new SleepMath.Sleep(t(25,20,0),0)); f=SleepMath.forecast(l,s,t(25,22,0),z); ok(f(f.plan.get(0).from).compareTo("08:00")>0,"Nachtschlaf -> morgen "+show(f));
    for(int i=0;i<Synth.NAMES.length;i++){Synth y=new Synth(i);double mx=0,sum=0;int N=Synth.RATE*30;for(int k=0;k<N;k++){double v=y.next();mx=Math.max(mx,Math.abs(v));sum+=v*v;} System.out.printf("%s peak %.2f rms %.3f%n",Synth.NAMES[i],mx,Math.sqrt(sum/N)); ok(mx<1.0&&sum>0,"Pegel");}
    System.out.println("Fehler: "+fails);
  }
}
