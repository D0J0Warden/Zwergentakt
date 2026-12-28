package app.zwergentakt;
class Sync{static java.util.Set<Integer> on=new java.util.HashSet<>();static void stop(android.content.Context c,int id){on.remove(id);} static boolean active(android.content.Context c,int id){return on.contains(id);} static String code(android.content.Context c,int id){return "";} static boolean locked(android.content.Context c,int id){return false;}}
class Sounds{static final int NONE=-1;static int playing=NONE;static String name(){return "Meer";}}
class Media{static void forget(android.content.Context c,int id){}}
