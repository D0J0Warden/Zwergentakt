package app.zwergentakt;
public class H { static int e; static void ok(boolean b,String s){ if(!b)e++; System.out.println((b?"ok   ":"FEHLER ")+s);} 
public static void main(String[] x)throws Exception{ long d=1000*SleepMath.DAY; String share="{\"app\":\"x\"}";
 Phones a=Phones.load(""), b=Phones.load(""); a.read("{}",d); ok(a.old==0,"erste Datei ohne Liste ist kein Hinweis"); a.me("a","Mama",12,"1.11",d); String f=a.attach(share); a.wrote=d; new org.json.JSONObject(f);
 b.read(f,d); b.me("b","Papa \"P\"",13,"1.12",d); String g=b.attach(share); a=Phones.load(a.save()); a.read(g,d); System.out.println(a.different("a",12,"1.11",d)); ok(a.different("a",12,"1.11",d).get(0).contains("schon Version 1.12"),"neuer"); ok(b.different("b",13,"1.12",d).get(0).equals("Mama hat noch Version 1.11, hier läuft 1.12. Bitte dort aktualisieren."),"veraltet");
 a.me("a","Mama",12,"1.11",d); ok(a.attach(share).equals(g),"danach Ruhe, kein Hin und Her");
 a.read(share,d+5); ok(a.different("a",12,"1.11",d).size()==2,"alte Version erkannt"); a=Phones.load(a.save()); a.me("a","Mama",13,"1.12",d); System.out.println(a.different("a",13,"1.12",d)); a.read(g,d+6); ok(a.old!=0,"bleibt bis Neues kommt");
 b.me("c","Oma",13,"1.12",d); a.read(b.attach(share),d+7); ok(a.different("a",13,"1.12",d+7).isEmpty(),"alle gleich"); a.me("a","Mama",13,"1.12",d+40*SleepMath.DAY); ok(a.all.size()==1,"lange weg vergessen");
 backup(d,share); remove(d,share); System.out.println("Fehler: "+e);}
/** Sicherungen der anderen: a und b sind neu, o ist eine ältere App, die die Angabe weglässt. */
static void backup(long d,String share)throws Exception{ long day=d/SleepMath.DAY; Phones a=Phones.load(""), b=Phones.load("");
 a.me("a","Mama",38,"3.8.1",d,0); ok(a.backups("a").isEmpty(),"allein: kein Hinweis auf andere"); String f=a.attach(share); b.read(f,d); b.me("b","Papa",38,"3.8.1",d,0);
 ok(b.backups("b").startsWith("Auch die anderen"),"niemand hat eine"); b.me("b","Papa",38,"3.8.1",d,day); ok(!b.same("b",share,f),"neue Sicherung wird mitgeteilt"); f=b.attach(share); a=Phones.load(a.save()); a.read(f,d); a.me("a","Mama",38,"3.8.1",d,0);
 System.out.println(a.backups("a")+" | "+a.list("a")); ok(a.backups("a").startsWith("Papa: Sicherung vom "),"Papa hat eine"); ok(a.same("a",share,f),"danach Ruhe");
 String stripped=f.replaceAll(",\"backup\":\\d+",""); ok(!a.same("a",share,stripped),"unter neuen Handys zählt die Angabe");
 Phones o=Phones.load(""); o.read(f,d); o.me("o","Oma",37,"3.8",d); String g=o.attach(share).replaceAll(",\"backup\":\\d+",""); a.read(g,d); a.me("a","Mama",38,"3.8.1",d,0); ok(a.same("a",share,g),"ältere App lässt sie weg: kein Hin und Her"); ok(a.backups("a").startsWith("Papa: Sicherung"),"bleibt hier trotzdem bekannt"); a.read(g.replace("\"at\":"+d,"\"at\":"+(d+SleepMath.DAY)),d+SleepMath.DAY); ok(a.backups("a").startsWith("Papa: Sicherung"),"auch am nächsten Tag"); n0(g,d);
 Phones n=Phones.load(""); n.me("o","Oma",37,"3.8",d); n.me("a","Mama",38,"3.8.1",d,0); ok(n.backups("a").startsWith("Noch unbekannt"),"ältere App: unbekannt"); }
static void n0(String g,long d){ Phones n=Phones.load(""); n.read(g,d); n.me("n","Opa",38,"3.8.1",d,0); ok(n.backups("n").startsWith("Noch unbekannt"),"weggelassen heißt unbekannt, nicht ohne Sicherung"); }
/** Entfernte Handys: a und b sind neu, alt gibt es nicht mehr. */
static void remove(long d,String share)throws Exception{ long D=SleepMath.DAY; Phones a=Phones.load(""), b=Phones.load(""), x=Phones.load("");
 x.me("alt","Papa",20,"1.19",d); String f=x.attach(share); a.read(f,d); a.me("a","Mama",23,"2.1",d); f=a.attach(share); b.read(f,d); b.me("b","Papa",23,"2.1",d); f=b.attach(share); a.read(f,d); a.me("a","Mama",23,"2.1",d);
 ok(a.others("a",d).size()==2&&a.others("a",d).get("alt").startsWith("Papa: Version 1.19, zuletzt am "),"zwei andere zur Auswahl");
 a.remove(java.util.Arrays.asList("alt")); a=Phones.load(a.save()); a.read(f,d); a.me("a","Mama",23,"2.1",d); ok(a.list("a").size()==2&&a.different("a",23,"2.1",d).isEmpty()&&a.others("a",d).size()==1,"entfernt, auch wenn die Datei es noch nennt");
 String g=a.attach(share); b.read(g,d); b.me("b","Papa",23,"2.1",d); ok(b.list("b").size()==2&&b.different("b",23,"2.1",d).isEmpty(),"auch beim anderen Handy weg"); ok(b.attach(share).equals(g),"danach Ruhe");
 x.me("alt","Papa",20,"1.19",d+D); a.read(x.attach(share),d+D); ok(a.others("a",d+D).containsKey("alt"),"meldet es sich später, ist es wieder da");
 a.remove(java.util.Arrays.asList("b")); g=a.attach(share); b.read(g,d); b.me("b","Papa",23,"2.1",d); String h=b.attach(share); a.read(h,d); a.me("a","Mama",23,"2.1",d); ok(a.others("a",d).containsKey("b"),"noch benutztes Handy kommt zurück"); g=a.attach(share); b.read(g,d); b.me("b","Papa",23,"2.1",d); ok(b.attach(share).equals(g),"auch dann Ruhe");
 a.me("a","Mama",23,"2.1",d+9*D); ok(a.all.size()==1,"Vermerke verschwinden von selbst");
 a.wrote=d; a.read(share,d+9*D); ok(a.others("a",d+9*D).containsKey(""),"ohne Liste steht zur Auswahl"); a.remove(java.util.Arrays.asList("")); ok(a.others("a",d+9*D).isEmpty()&&a.different("a",23,"2.1",d+9*D).isEmpty(),"und lässt sich entfernen");} }
