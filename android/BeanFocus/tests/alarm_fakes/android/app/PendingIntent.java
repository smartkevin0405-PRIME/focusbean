package android.app;
import android.content.*;
public class PendingIntent {
 public static final int FLAG_UPDATE_CURRENT=1<<27,FLAG_IMMUTABLE=1<<26;
 public static PendingIntent getBroadcast(Context c,int request,Intent intent,int flags){return new PendingIntent();}
}
