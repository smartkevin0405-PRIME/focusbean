package app.bean.focus;
import java.util.*;
/** Opening and closing the address bar on a simulated clock. */
public class AddressCheckTest {
 static int n;static void ok(boolean b,String message){n++;if(!b)throw new AssertionError(message);}
 /** A browser with an address bar that opens after a delay and may show less than the full address. */
 static class Fake implements AddressCheck.Browser {
  long time,opens=160,closes=80,reveals=0;boolean pressable=true,never,keyboard=true,focusOnly;long personCloses=-1;String bar="m.youtube.com",full;int ignoredBacks,backs,pageBacks;
  long openedAt=-1;boolean open;final PriorityQueue<Object[]> queue=new PriorityQueue<>((a,b)->Long.compare((Long)a[0],(Long)b[0]));
  Fake(String full){this.full=full;}
  public long now(){return time;}
  public boolean open(boolean again){if(!pressable)return false;if(!never&&(!focusOnly||again))later(()->{open=true;openedAt=time;if(personCloses>=0)later(()->open=false,personCloses);},opens);return true;}
  public String editing(){return !open?null:time-openedAt>=reveals?full:bar;}
  public void back(){backs++;if(!open){pageBacks++;return;}if(ignoredBacks>0){ignoredBacks--;return;}later(()->open=false,closes);}
  public void keyboard(boolean allowed){keyboard=allowed;}
  public void later(Runnable r,long delay){queue.add(new Object[]{time+delay,r});}
  void run(){while(!queue.isEmpty()){Object[] next=queue.remove();time=(Long)next[0];((Runnable)next[1]).run();}}
 }
 static int kind;static String address;static int answers;static AddressCheck last;
 static Fake check(Fake f,boolean showsPath){kind=0;address=null;answers=0;last=new AddressCheck(f,showsPath);ok(last.start((k,s)->{kind=k;address=s;answers++;}),"started");f.run();
  ok(answers==1,"exactly one answer");ok(f.keyboard,"keyboard allowed again");ok(!last.busy(),"finished");ok(f.pageBacks==0,"BACK never reaches the page");return f;}
 public static void main(String[] a){
  Fake f=check(new Fake("https://m.youtube.com/shorts/abc?feature=share"),false);
  ok(kind==YoutubeGuard.SHORTS,"Short");ok(!f.open&&f.backs==1,"bar closed with one BACK");ok(f.time<700,"quick: "+f.time);ok(last.showsPath(),"this phone reveals paths");
  check(new Fake("m.youtube.com/shorts/abc"),false);ok(kind==YoutubeGuard.SHORTS,"without a scheme");
  check(new Fake("https://m.youtube.com/watch?v=lecture"),false);ok(kind==YoutubeGuard.OTHER&&address.contains("watch"),"lecture");
  check(new Fake("https://m.youtube.com/"),false);ok(kind==YoutubeGuard.OTHER,"home page written out");
  check(new Fake("https://example.org/shorts/x"),false);ok(kind==YoutubeGuard.OTHER,"another site");
  // The full text appears a little after the bar opens.
  f=new Fake("https://m.youtube.com/shorts/late");f.reveals=300;check(f,false);ok(kind==YoutubeGuard.SHORTS,"late text");
  // A bar that keeps showing only the site name proves nothing, unless this phone has shown paths before.
  f=check(new Fake("m.youtube.com"),false);ok(kind==YoutubeGuard.FAILED,"site name only");ok(!f.open,"closed anyway");ok(!last.showsPath(),"nothing learned");
  check(new Fake("m.youtube.com"),true);ok(kind==YoutubeGuard.OTHER,"known to show paths: this is the home page");
  check(new Fake(""),true);ok(kind==YoutubeGuard.FAILED,"empty bar");check(new Fake("유튜브 검색"),true);ok(kind==YoutubeGuard.FAILED,"search words are no address");
  // Nothing opened: nothing to close.
  f=new Fake("x");f.pressable=false;check(f,false);ok(kind==YoutubeGuard.NO_BAR&&f.backs==0&&f.time==0,"no address bar on screen");
  f=new Fake("x");f.never=true;check(f,false);ok(kind==YoutubeGuard.FAILED&&f.backs==0,"press had no effect");
  f=new Fake("https://m.youtube.com/shorts/abc");f.focusOnly=true;check(f,false);ok(kind==YoutubeGuard.SHORTS&&f.backs==1,"a bar that ignores the press still opens by focus");
  // The person closes the bar, or leaves the app, at the same moment.
  f=new Fake("https://m.youtube.com/shorts/abc");f.opens=90;f.personCloses=40;check(f,false);ok(f.backs==0&&kind==YoutubeGuard.FAILED,"closed between two reads: no BACK");
  f=new Fake("https://m.youtube.com/shorts/abc");f.reveals=900;f.personCloses=200;check(f,false);ok(f.backs==0&&kind==YoutubeGuard.FAILED,"closed before the full text: no BACK");
  // The first BACK only lowers a keyboard.
  f=new Fake("https://m.youtube.com/shorts/abc");f.ignoredBacks=1;check(f,false);ok(kind==YoutubeGuard.SHORTS&&!f.open&&f.backs==2,"second BACK closes the bar");
  f=new Fake("https://m.youtube.com/shorts/abc");f.ignoredBacks=99;check(f,false);ok(kind==YoutubeGuard.SHORTS&&f.backs==AddressCheck.CLOSE_TRIES,"gives up closing after a few tries");
  // Stopped halfway: no answer, keyboard restored, and a new check is not disturbed by old timers.
  f=new Fake("https://m.youtube.com/shorts/abc");answers=0;AddressCheck c=new AddressCheck(f,false);c.start((k,s)->answers++);ok(!c.start((k,s)->answers+=100),"one at a time");ok(!f.keyboard,"keyboard held down");c.cancel();ok(f.keyboard&&!c.busy(),"cancelled");c.start((k,s)->{answers+=10;kind=k;});f.run();ok(answers==10&&kind==YoutubeGuard.SHORTS,"only the new check answers");
  System.out.println("Address check: "+n+" checks passed (simulated browser, not a device test)");
 }
}
