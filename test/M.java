package app.lichtblick.schlummerzeit; import android.content.*; import java.util.*;
public class M{static int f;static void ok(boolean b,String s){System.out.println((b?"ok   ":"FAIL ")+s);if(!b)f++;}
static Store n(){return new Store(new Context(new SharedPreferences()));}
static void sync(Store s,String[] file)throws Exception{if(!file[0].isEmpty())s.merge(file[0]);file[0]=s.share();}
static String key(Store s){return s.share();}
public static void main(String[] z)throws Exception{long H=3600000,t0=System.currentTimeMillis()-100*H;
SharedPreferences p=new SharedPreferences();p.m.put("sleeps","[["+t0+","+(t0+H)+"],["+(t0+3*H)+","+(t0+4*H)+",2]]");p.m.put("birthDay",20000L);p.m.put("name","Emma");p.m.put("more","{\"events\":[{\"type\":5,\"at\":"+t0+",\"end\":0,\"text\":\"Zahnen\"}],\"checkups\":[\"U5\"]}");
Store a=new Store(new Context(p)),b=n();a.me="Mama";b.me="Papa";String[] file={""};sync(a,file);b.yieldProfile();sync(b,file);
ok(b.hasBirthDay&&b.name.equals("Emma")&&b.sleeps.size()==2&&b.sleeps.get(1).mood==2&&b.sickNow()!=null&&b.checkups.contains("U5"),"Partner uebernimmt Profil");ok(key(a).equals(key(b)),"gleicher Stand");
String same=file[0];sync(a,file);ok(same.equals(file[0]),"ohne Aenderung kein Schreiben");
a.sleeps.add(new SleepMath.Sleep(t0+10*H,0));a.save();Thread.sleep(3);b.sleeps.add(new SleepMath.Sleep(t0+10*H+120000,t0+11*H));b.save();sync(a,file);sync(b,file);sync(a,file);
ok(a.sleeps.size()==3&&key(a).equals(key(b))&&a.last().end==t0+11*H&&a.last().by.equals("Mama"),"doppelt eingetragener Schlaf wird einer");
SleepMath.Sleep gone=a.sleeps.get(0);a.sleeps.remove(gone);a.save();sync(a,file);sync(b,file);sync(a,file);ok(b.sleeps.size()==2&&a.sleeps.size()==2,"Loeschen kommt an");
Thread.sleep(3);b.sleeps.get(0).mood=4;b.save();a.events.get(0).end=t0+50*H;a.save();a.checkups.remove("U5");a.save();b.name="Emma M";b.save();sync(b,file);sync(a,file);sync(b,file);ok(a.sleeps.get(0).mood==4&&b.sickNow()==null&&!b.checkups.contains("U5")&&a.name.equals("Emma M")&&key(a).equals(key(b)),"Aenderungen in beide Richtungen");
String k=key(a);for(String bad:new String[]{"kaputt","{}",file[0].substring(0,file[0].length()/2),file[0].replace("\"version\":4","\"version\":5"),a.backup()}){try{a.merge(bad);ok(false,"kaputt");}catch(org.json.JSONException e){}}ok(k.equals(key(a)),"kaputte Datei aendert nichts");
Store v1=n();v1.merge(file[0].replace("\"version\":4","\"version\":1").replaceAll(",\"(again|loud|remind|repeat)\":[^,}\\]]+",""));ok(v1.sleeps.size()==a.sleeps.size()&&v1.events.size()==a.events.size(),"Datei von 1.4 lesbar");Store re=n();re.restore(a.backup());ok(re.sleeps.size()==a.sleeps.size()&&re.sleeps.get(0).id.equals(a.sleeps.get(0).id),"Sicherung");
SharedPreferences q=new SharedPreferences();Store l=new Store(new Context(q));l.merge(file[0]);l=new Store(new Context(q));ok(l.share().equals(key(b)),"nach Neustart gleich");
Random R=new Random(7);int bad=0;for(int run=0;run<300;run++){Store[] s={n(),n(),n()};String[] d={""};s[0].hasBirthDay=true;s[0].settings.birthDay=20000;s[0].save();
 for(int i=0;i<40;i++){Store x=s[R.nextInt(3)];int what=R.nextInt(6);if(what<2){long st=t0+R.nextInt(5000)*60000L;long en=R.nextInt(6)==0?0:st+(20+R.nextInt(100))*60000L;if(x.check(null,st,en)==null)x.sleeps.add(new SleepMath.Sleep(st,en));}else if(what==2&&!x.sleeps.isEmpty())x.sleeps.remove(R.nextInt(x.sleeps.size()));else if(what==3&&!x.sleeps.isEmpty())x.sleeps.get(R.nextInt(x.sleeps.size())).mood=R.nextInt(5);else if(what==4){Event e=new Event();e.type=R.nextInt(11);e.at=t0+R.nextInt(999);x.events.add(e);}else if(R.nextBoolean())x.checkups.add("U6");else x.checkups.remove("U6");x.save();if(R.nextInt(3)==0)sync(x,d);}
 for(int i=0;i<4;i++)for(Store x:s)sync(x,d);boolean good=key(s[0]).equals(key(s[1]))&&key(s[1]).equals(key(s[2]));for(int i=0;i+1<s[0].sleeps.size();i++){SleepMath.Sleep u=s[0].sleeps.get(i),v=s[0].sleeps.get(i+1);if(u.end==0||v.start<u.end)good=false;}if(!good)bad++;}
ok(bad==0,"300 zufaellige Verlaeufe mit 3 Handys, abweichend: "+bad);System.out.println("Fehler: "+f);}}
