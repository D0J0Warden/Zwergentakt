package app.lichtblick.schlummerzeit;
public class H { static int e; static void ok(boolean b,String s){ if(!b)e++; System.out.println((b?"ok   ":"FEHLER ")+s);} 
public static void main(String[] x)throws Exception{ long d=1000*SleepMath.DAY; String share="{\"app\":\"x\"}";
 Phones a=Phones.load(""), b=Phones.load(""); a.read("{}",d); ok(a.old==0,"erste Datei ohne Liste ist kein Hinweis"); a.me("a","Mama",12,"1.11",d); String f=a.attach(share); a.wrote=d; new org.json.JSONObject(f);
 b.read(f,d); b.me("b","Papa \"P\"",13,"1.12",d); String g=b.attach(share); a=Phones.load(a.save()); a.read(g,d); System.out.println(a.different("a",12,"1.11",d)); ok(a.different("a",12,"1.11",d).get(0).contains("schon Version 1.12"),"neuer"); ok(b.different("b",13,"1.12",d).get(0).equals("Mama hat noch Version 1.11, hier läuft 1.12. Bitte dort aktualisieren."),"veraltet");
 a.me("a","Mama",12,"1.11",d); ok(a.attach(share).equals(g),"danach Ruhe, kein Hin und Her");
 a.read(share,d+5); ok(a.different("a",12,"1.11",d).size()==2,"alte Version erkannt"); a=Phones.load(a.save()); a.me("a","Mama",13,"1.12",d); System.out.println(a.different("a",13,"1.12",d)); a.read(g,d+6); ok(a.old!=0,"bleibt bis Neues kommt");
 b.me("c","Oma",13,"1.12",d); a.read(b.attach(share),d+7); ok(a.different("a",13,"1.12",d+7).isEmpty(),"alle gleich"); a.me("a","Mama",13,"1.12",d+40*SleepMath.DAY); ok(a.all.size()==1,"lange weg vergessen"); System.out.println("Fehler: "+e);} }
