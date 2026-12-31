package app.bean.focus;
import android.app.*;
import android.content.*;

/** One alarm that wakes a sleeping phone. Cheap to call on every beat: Android is only asked on a change. */
final class WakeAlarm {
 static final long UNKNOWN=0,NONE=-1;
 private final int request;private final Class<?> receiver;
 // What this process last asked Android for. A new process starts at UNKNOWN and sets it again.
 private long armed=UNKNOWN;
 WakeAlarm(int request,Class<?> receiver){this.request=request;this.receiver=receiver;}
 long armed(){return armed;}
 /** The alarm rang, so it is used up. */
 void rang(){armed=UNKNOWN;}
 void set(Context c,long at){
  // The end of a running lock is estimated anew each time, so it moves by a few milliseconds.
  if(at==armed||at>0&&armed>0&&Math.abs(at-armed)<2000)return;
  AlarmManager alarms=c.getSystemService(AlarmManager.class);
  PendingIntent ring=PendingIntent.getBroadcast(c,request,new Intent(c,receiver),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  if(at==NONE)alarms.cancel(ring);
  else try{alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,ring);}
  // On Android 12 the user can turn exact alarms off. A late alarm is still better than none.
  catch(SecurityException e){alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,ring);}
  armed=at;
 }
}
