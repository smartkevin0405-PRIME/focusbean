package app.bean.focus;
import android.content.*;

/** Tells once that a lock ran out by itself. An early release leaves no duration and is never told. */
final class LockEnd {
 /** Later than this, for example after the phone was off, the news is old. */
 static final long FRESH=10*60000L;
 private LockEnd(){}

 /** Wall-clock time at which the running lock ends, or -1. One second late, so that it is over by then. */
 static long at(Context c,long now){long left=FocusLock.remaining(c);return left>0?now+left+1000:-1;}

 /** Minutes of the lock that has just run out, or 0. The second call for the same lock returns 0. */
 static int take(Context c,long now){
  SharedPreferences p=Prefs.get(c);String id=p.getString("lock_id","");long duration=p.getLong("lock_duration",0);
  if(id.isEmpty()||duration<=0||id.equals(p.getString("lock_end_told",""))||FocusLock.active(c))return 0;
  p.edit().putString("lock_end_told",id).apply();
  return Math.abs(now-p.getLong("lock_start_wall",0)-duration)<=FRESH?(int)(duration/60000):0;
 }
}
