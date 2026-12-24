package app.bean.focus;
class FocusService {
 static boolean on;static int reloads;
 static boolean allowed(android.content.Context c){return on;}
 static void reload(){reloads++;}
}
