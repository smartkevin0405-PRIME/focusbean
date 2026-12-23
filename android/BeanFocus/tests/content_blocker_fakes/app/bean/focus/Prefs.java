package app.bean.focus;
import android.content.*;
public final class Prefs {
 private static final SharedPreferences preferences=new SharedPreferences();
 static SharedPreferences get(Context c){return preferences;}
 static boolean shorts(Context c){return preferences.getBoolean("enabled",true)&&preferences.getBoolean("shorts",true);}
}
