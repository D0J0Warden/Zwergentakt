package app.lichtblick.schlummerzeit;
import java.time.*; import java.util.*;
public class D{static int fails;static void ok(boolean b,String s){System.out.println((b?"ok   ":"FAIL ")+s);if(!b)fails++;}
 static ZoneId z=ZoneId.of("Europe/Berlin"); static long t(int d,int h,int m){return LocalDateTime.of(2026,12,d,h,m).atZone(z).toInstant().toEpochMilli();}
 static Appointment ap(){Appointment p=new Appointment();p.title="U5";p.at=t(23,10,0);p.cancelled=1;p.who="Arzt krank";return p;}
 public static void main(String[] a){SleepMath.Settings s=new SleepMath.Settings();s.birthDay=LocalDate.of(2026,6,8).toEpochDay();
  List<SleepMath.Sleep> l=new ArrayList<>();for(int d=15;d<=24;d++){boolean ill=d>=22;l.add(new SleepMath.Sleep(t(d,9,30),t(d,10,30)));l.add(new SleepMath.Sleep(t(d,ill?12:13,ill?35:30),t(d,14,30)));l.add(new SleepMath.Sleep(t(d,19,30),t(d+1,6,30)));}
  long now=t(25,7,0);SleepMath.Forecast well=SleepMath.forecast(l,s,now,z);
  s.sick.add(new long[]{t(22,8,0),0});SleepMath.Forecast ill=SleepMath.forecast(l,s,now,z);
  ok(ill.sick&&!well.sick&&ill.typical<well.typical&&ill.plan.get(0).from<well.plan.get(0).from,"krank: "+well.typical+" -> "+ill.typical);ok(ill.samples<well.samples,"kranke Tage nicht gelernt "+well.samples+" -> "+ill.samples);
  s.sick.get(0)[1]=t(25,6,0);SleepMath.Forecast rec=SleepMath.forecast(l,s,now,z);ok(!rec.sick&&rec.typical>=well.typical,"gesund: "+rec.typical);
  LocalDate b=LocalDate.of(2026,6,8);ok(Guide.checkup(0,b)[0].equals(LocalDate.of(2026,6,10))&&Guide.checkup(0,b)[1].equals(LocalDate.of(2026,6,17)),"U2");ok(Guide.checkup(3,b)[0].equals(LocalDate.of(2026,11,8))&&Guide.checkup(3,b)[1].equals(LocalDate.of(2027,1,7)),"U5 "+Arrays.toString(Guide.checkup(3,b)));ok(Guide.checkup(1,b)[0].equals(b.plusDays(21)),"U3");
  Event e=new Event();e.type=Event.TEMPERATURE;e.at=t(24,8,0);e.value=38.5;e.text="=SUM(1);\"x\"";Event f=new Event();f.type=Event.BOTTLE;f.at=t(24,9,0);f.value=120;
  String c=Csv.write(l.subList(0,1),Arrays.asList(e,f),Arrays.asList(ap()),s,z);System.out.println(c);ok(c.contains("Termin;23.12.2026 10:00;;;;;\"U5. Abgesagt durch Praxis (Arzt krank)\"")&&c.contains("Temperatur;24.12.2026 08:00;;;38,5;°C;\"'=SUM(1);\"\"x\"\"\"")&&c.contains(";120;ml;")&&c.startsWith("\uFEFF"),"CSV");
  SleepMath.Settings p=new SleepMath.Settings();p.birthDay=LocalDate.of(2026,9,25).toEpochDay();double born=SleepMath.age(p,now,z);p.dueDay=p.birthDay+14;ok(SleepMath.age(p,now,z)==born&&!SleepMath.early(p),"zwei Wochen frueh: kein Unterschied");
  p.dueDay=SleepMath.NO_DAY;int wake=SleepMath.forecast(new ArrayList<>(),p,now,z).typical;p.dueDay=p.birthDay+56;ok(Math.abs(SleepMath.age(p,now,z)-(91-56)/30.4375)<.01&&SleepMath.forecast(new ArrayList<>(),p,now,z).typical<wake,"acht Wochen frueh: "+born+" -> "+SleepMath.age(p,now,z)+", Wachzeit "+wake+" -> "+SleepMath.forecast(new ArrayList<>(),p,now,z).typical);
  p.birthDay=LocalDate.of(2024,12,20).toEpochDay();p.dueDay=p.birthDay+56;ok(SleepMath.age(p,now,z)>24,"ab zwei Jahren Geburtstag");ok(SleepMath.checkDue(100,300)!=null&&SleepMath.checkDue(100,50)!=null&&SleepMath.checkDue(100,170)==null&&SleepMath.checkDue(100,SleepMath.NO_DAY)==null,"Terminpruefung");
  p.birthDay=LocalDate.of(2026,9,10).toEpochDay();p.dueDay=p.birthDay+56;int fever=0,preterm=0;for(Guide.Tip tip:Guide.TIPS)if(tip.title.startsWith("Fieber in den ersten")){preterm=Guide.fits(tip,p,now,z)?1:0;p.dueDay=SleepMath.NO_DAY;fever=Guide.fits(tip,p,now,z)?1:0;}ok(preterm==1&&fever==0,"Fiebertipp bleibt bei Fruehgeborenen laenger");
  System.out.println("Fehler: "+fails);}}
