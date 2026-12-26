package app.lichtblick.schlummerzeit; import android.content.*; import java.time.*; import java.util.*;
public class N{static int f;static void ok(boolean b,String s){System.out.println((b?"ok   ":"FAIL ")+s);if(!b)f++;}
static ZoneId Z=ZoneId.of("Europe/Berlin");static long at(int y,int mo,int d,int h,int m){return ZonedDateTime.of(y,mo,d,h,m,0,0,Z).toInstant().toEpochMilli();}
static Event e(int t,long at,double v,String x){Event e=new Event();e.type=t;e.at=at;e.value=v;e.text=x;return e;}
public static void main(String[] q)throws Exception{long M=60000,H=60*M;
LocalDate b=LocalDate.of(2026,6,8);
String[][] w={{"2026-06-10","2026-06-21"},{"2026-06-22","2026-08-02"},{"2026-07-08","2026-10-22"},{"2026-10-08","2027-02-07"},{"2027-02-08","2027-08-07"},{"2028-01-08","2028-09-07"},{"2029-02-08","2029-08-07"},{"2029-12-08","2030-08-07"},{"2031-03-08","2031-12-07"}};
for(int i=0;i<9;i++){LocalDate[] t=Guide.tolerance(i,b),c=Guide.checkup(i,b);ok(t[0].toString().equals(w[i][0])&&t[1].toString().equals(w[i][1])&&!t[0].isAfter(c[0])&&!t[1].isBefore(c[1]),Guide.CHECKUPS[i]+" "+t[0]+" bis "+t[1]);}
ok(Guide.phase(3,b,LocalDate.of(2026,10,7))==0&&Guide.phase(3,b,LocalDate.of(2026,10,8))==1&&Guide.phase(3,b,LocalDate.of(2026,11,8))==2&&Guide.phase(3,b,LocalDate.of(2027,1,8))==3&&Guide.phase(3,b,LocalDate.of(2027,2,8))==4,"Lage U5");
Appointment a=new Appointment();a.title="X";a.at=at(2026,3,1,9,0);a.remind=120;a.repeat=1;
ok(Alarm.next(a,at(2026,4,2,9,0),Z)==at(2026,4,3,9,0)&&Alarm.next(a,at(2026,4,2,8,59),Z)==at(2026,4,2,9,0),"taeglich ueber Zeitumstellung");
a.repeat=2;ok(Alarm.next(a,at(2026,4,2,9,0),Z)==at(2026,4,5,9,0),"woechentlich");a.at=at(2026,1,31,9,0);a.repeat=3;ok(Alarm.next(a,at(2026,2,1,0,0),Z)==at(2026,2,28,9,0)&&Alarm.next(a,at(2026,3,1,0,0),Z)==at(2026,3,31,9,0),"monatlich am 31.");
a.repeat=0;a.at=at(2026,5,5,9,0);List<Appointment> l=new ArrayList<>(List.of(a));List<Event> ev=new ArrayList<>();
ok(Alarm.upcoming(l,ev,at(2026,5,5,6,59),Z).get(0).at==at(2026,5,5,7,0)&&Alarm.upcoming(l,ev,at(2026,5,5,7,0),Z).isEmpty(),"Vorlauf 2 Std");a.cancelled=1;ok(Alarm.upcoming(l,ev,0,Z).isEmpty(),"abgesagt still");
a.cancelled=0;a.repeat=1;ok(Alarm.upcoming(l,ev,at(2026,5,6,7,0),Z).get(0).at==at(2026,5,7,7,0),"Wiederholung mit Vorlauf");a.remind=-1;
Event m=e(8,at(2026,5,5,8,0),0,"Saft"),m2=e(8,at(2026,5,5,12,0),0,"Saft");int med=Event.MEDICINE;m.type=m2.type=med;m.again=6;m2.again=6;ev.add(m);ev.add(m2);List<Alarm> u=Alarm.upcoming(l,ev,at(2026,5,5,12,1),Z);ok(u.size()==1&&u.get(0).at==at(2026,5,5,18,0),"nur letzte Gabe zaehlt");m2.again=0;ok(Alarm.upcoming(l,ev,at(2026,5,5,8,1),Z).isEmpty(),"abgeschaltet");
SleepMath.Settings s=new Store(new Context(new SharedPreferences())).settings;List<Event> d=new ArrayList<>();
for(int i=0;i<4;i++)for(int h=7;h<=19;h+=3){d.add(e(Event.NURSING,at(2026,5,1+i,h,0),10,"links"));d.add(e(Event.BOTTLE,at(2026,5,1+i,h,25),100,""));}
Feeding g=Feeding.of(d,s,at(2026,5,4,20,0),Z);ok(g.gap==3*H&&g.last==at(2026,5,4,19,0)&&g.next==at(2026,5,4,22,0)&&g.mealsToday==5&&g.mlToday==500&&g.mlUsual==500,"Trinken "+g.gap/M+" "+g.mealsToday+" "+g.mlToday+" "+g.mlUsual);
Feeding none=Feeding.of(new ArrayList<>(),s,at(2026,5,4,20,0),Z);ok(none.last==0&&none.next==0,"leer");ok(Feeding.of(d.subList(0,4),s,at(2026,5,1,11,0),Z).next==0,"zu wenig");
Store x=new Store(new Context(new SharedPreferences()));ok(Quick.bottle(x)==null&&x.events.isEmpty(),"keine erste Flasche");long t=System.currentTimeMillis()-30*M;ok(!Quick.nextIsRight(x),"erst links");Quick.nurse(x,false,t);x.save();Quick.swap(x,t+7*M);Quick.pause(x,t+10*M);Quick.pause(x,t+20*M);Event n=Quick.finish(x,t+22*M);ok(n.value==12&&n.text.equals("links 7 Min, rechts 5 Min")&&n.at==t&&x.nurseStart==0,"Stilluhr "+n.value+" "+n.text);ok(!Quick.nextIsRight(x),"danach links");
Quick.nurse(x,true,t);ok(Quick.finish(x,t+5000)==null,"zu kurz");Quick.nurse(x,false,t);ok(Quick.finish(x,t+5*M).text.equals("links")&&Quick.nextIsRight(x),"danach rechts");
Event z=e(med,t,0,"Saft");z.again=6;z.loud=true;x.events.add(z);x.save();ok(Quick.medicine(x,z.id).loud&&Quick.medicine(x,"weg")==null,"Gegeben");
System.out.println("Fehler: "+f);}}
