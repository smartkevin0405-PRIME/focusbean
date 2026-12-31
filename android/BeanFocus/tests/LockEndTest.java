package app.bean.focus;
import android.content.Context;
import android.os.SystemClock;
/** The end of a lock is told once, and only when the lock ran out by itself. */
public class LockEndTest {
 static int n;
 static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  Context c=new Context();long minute=60000,start=System.currentTimeMillis();
  check(LockEnd.take(c,start)==0&&LockEnd.at(c,start)==-1,"nothing before the first lock");
  FocusLock.start(c,50);
  check(LockEnd.at(c,start)==start+50*minute+1000,"alarm one second after the end");
  check(LockEnd.take(c,start)==0,"not while it runs");
  SystemClock.now+=50*minute;long end=start+50*minute;
  check(LockEnd.at(c,end)==-1,"no alarm once it is over");
  check(LockEnd.take(c,end)==50&&LockEnd.take(c,end)==0,"told once");
  FocusLock.start(c,20);FocusLock.request(c);SystemClock.now+=10*minute;FocusLock.release(c);
  check(LockEnd.take(c,start+10*minute)==0,"an early release is not told");
  SystemClock.now+=30*minute;check(LockEnd.take(c,start+20*minute)==0,"nor later");
  FocusLock.start(c,5);SystemClock.now+=60*minute;
  check(LockEnd.take(c,start+60*minute)==0,"old news after the phone was off");
  check(LockEnd.take(c,start+5*minute)==0,"and it stays silent");
  System.out.println("End of lock: "+n+" checks passed (in-memory Android API fakes)");
 }
}
