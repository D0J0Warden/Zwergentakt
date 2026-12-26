package app.zwergentakt; import java.time.*; import java.util.*;
public class W{static int f;static void ok(boolean b,String s){System.out.println((b?"ok   ":"FAIL ")+s);if(!b)f++;}
static ZoneId Z=ZoneId.of("Europe/Berlin");static LocalDate D=LocalDate.of(2026,12,25);static long t(int d,int h,int m){return SleepMath.at(D.minusDays(d),h*60+m,Z);}
static String c(long t){return Instant.ofEpochMilli(t).atZone(Z).toLocalTime().toString();}
static List<SleepMath.Sleep> days(int n){List<SleepMath.Sleep> l=new ArrayList<>();for(int i=n;i>0;i--){int j=i%3*5;l.add(new SleepMath.Sleep(t(i,9,0),t(i,9,40+j)));l.add(new SleepMath.Sleep(t(i,13,0),t(i,14,50+j-5)));l.add(new SleepMath.Sleep(t(i,19,30),t(i-1,2,0)));l.add(new SleepMath.Sleep(t(i-1,2,20),t(i-1,7,0+j)));}return l;}
public static void main(String[] q){SleepMath.Settings s=new SleepMath.Settings();s.birthDay=LocalDate.of(2026,4,1).toEpochDay();
List<SleepMath.Sleep> l=days(8);l.add(new SleepMath.Sleep(t(0,9,5),0));SleepMath.Forecast a=SleepMath.forecast(l,s,t(0,9,20),Z);ok(c(a.wakeAt).equals("09:50")&&a.wakeSamples==8&&a.wakeSpread==10*60000,"morgens kurzes Schlaefchen "+c(a.wakeAt)+" "+a.wakeSamples);
l.get(l.size()-1).end=t(0,9,45);l.add(new SleepMath.Sleep(t(0,13,0),0));a=SleepMath.forecast(l,s,t(0,13,20),Z);ok(c(a.wakeAt).compareTo("14:45")>=0&&c(a.wakeAt).compareTo("15:00")<=0,"mittags langes "+c(a.wakeAt));
l.get(l.size()-1).end=t(0,14,50);a=SleepMath.forecast(l,s,t(0,15,0),Z);SleepMath.Step n=a.plan.get(a.plan.size()-1);ok(a.wakeAt==0&&n.night&&Instant.ofEpochMilli(n.wake).atZone(Z).toLocalDate().equals(D.plusDays(1))&&c(n.wake).compareTo("06:45")>0&&c(n.wake).compareTo("07:05")<0,"Bettzeit mit Morgen "+c(n.wake));for(SleepMath.Step x:a.plan)ok(x.wake>x.from,"Aufwachen danach");
l.add(new SleepMath.Sleep(t(0,19,30),0));a=SleepMath.forecast(l,s,t(0,21,0),Z);long m=a.wakeAt;ok(m==n.wake,"Nacht gleich "+c(m));l.get(l.size()-1).end=t(-1,2,0);l.add(new SleepMath.Sleep(t(-1,2,30),0));a=SleepMath.forecast(l,s,t(-1,3,0),Z);ok(a.wakeAt==m,"nach naechtlichem Aufwachen gleich "+c(a.wakeAt));
SleepMath.Settings v=s.shifted(-60);a=SleepMath.forecast(l,v,t(-1,3,0),Z);ok(Math.abs(m-a.wakeAt-60*60000)<=5*60000,"verschoben "+c(a.wakeAt));
l.clear();l.add(new SleepMath.Sleep(t(0,19,30),0));a=SleepMath.forecast(l,s,t(0,20,0),Z);ok(c(a.wakeAt).equals("06:30")&&a.wakeSamples==0,"Richtwert");l.get(0).start=t(0,12,0);a=SleepMath.forecast(l,s,t(0,18,0),Z);ok(c(a.wakeAt).equals("13:15")&&a.plan.get(0).from>t(0,18,0),"ueberfaellig");
System.out.println("Fehler: "+f);}}
