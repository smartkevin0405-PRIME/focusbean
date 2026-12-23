package app.bean.focus;
import android.content.Context;
final class FocusLock{
 static volatile boolean active;
 static boolean active(Context c){return active;}
}
