package app.bean.focus;
/** The order of events for YouTube in a browser that hides its page. */
public class YoutubeGuardTest {
 static int n;static YoutubeGuard g;static long t;
 static void ok(boolean b,String message){n++;if(!b)throw new AssertionError(message+" at "+t);}
 static void is(int want,int got,String message){n++;if(want!=got)throw new AssertionError(message+" at "+t+": wanted "+want+", got "+got);}
 static final int NONE=YoutubeGuard.NONE,LOOK=YoutubeGuard.LOOK,CHECK=YoutubeGuard.CHECK,COVER=YoutubeGuard.COVER,CLEAR=YoutubeGuard.CLEAR,BACK=YoutubeGuard.BACK,HOME=YoutubeGuard.HOME,BENEATH=YoutubeGuard.BENEATH;
 static final int UNKNOWN=PageLook.UNKNOWN,PAGE=PageLook.PAGE,FULL=PageLook.FULL,SHORTS=YoutubeGuard.SHORTS,OTHER=YoutubeGuard.OTHER,FAILED=YoutubeGuard.FAILED,NO_BAR=YoutubeGuard.NO_BAR;
 static void start(int trust){g=new YoutubeGuard(trust);t=1000;}
 static int scan(){return g.scan(t,true,false,true);}
 /** Two seconds pass, the browser is scanned and the picture shows this. */
 static int see(int look,boolean changed,boolean bar){t+=2000;is(LOOK,scan(),"look");t+=100;return g.looked(t,look,changed,bar);}
 static int see(int look){return see(look,true,true);}
 static int answer(int result){t+=500;return g.checked(t,result);}

 public static void main(String[] a){
  proven();unproven();covers();all();
  System.out.println("Hidden YouTube page guard: "+n+" checks passed");
 }
 /** The look has found a Short on this phone before. */
 static void proven(){
  start(YoutubeGuard.GOOD);is(NONE,g.scan(t,false,false,true),"another site is left alone");
  for(int i=0;i<5;i++)is(NONE,see(PAGE),"ordinary pages: pictures only, no cover and no address check");
  is(NONE,g.scan(t+300,true,false,true),"not more often than needed");
  // The Shorts tab: no event tells us, the next picture does.
  is(CHECK,see(FULL),"full-height video: read the address");ok(g.checking(),"checking");is(NONE,scan(),"wait for the address");is(NONE,g.looked(t,FULL,true,true),"late picture ignored");
  is(BACK,answer(SHORTS),"a Short is left");is(NONE,scan(),"page is still changing");t+=YoutubeGuard.SETTLE;is(LOOK,scan(),"then look again");is(NONE,g.looked(t,PAGE,true,true),"back on the home page");
  // BACK led to another Short.
  is(CHECK,see(FULL),"full again");is(HOME,answer(SHORTS),"second Short within seconds: home");is(NONE,g.scan(t,false,false,true),"browser left");
  // An ordinary full-height video is checked once, not all the time.
  is(CHECK,see(FULL),"full");is(CLEAR,answer(OTHER),"not a Short: allowed");for(int i=0;i<12;i++)is(NONE,see(FULL),"already known");t+=5000;is(CHECK,see(FULL),"known only for a while");is(CLEAR,answer(OTHER),"allowed again");
  is(NONE,see(PAGE),"an ordinary page in between");is(CHECK,see(FULL),"so this is a new video");
 }
 /** A phone where nothing is known yet: ordinary looking pages are checked by address too. */
 static void unproven(){
  start(YoutubeGuard.UNPROVEN);is(CHECK,see(PAGE),"first page is checked by address");is(CLEAR,answer(OTHER),"home page");
  for(int i=0;i<10;i++)is(NONE,see(PAGE,false,true),"a lecture playing in place is not interrupted");
  is(CHECK,see(PAGE),"another page after a while");is(CLEAR,answer(OTHER),"fine");for(int i=0;i<6;i++)is(NONE,see(PAGE),"but not at every scroll");
  is(CHECK,see(FULL),"a full view does not wait");is(BACK,answer(SHORTS),"Short found by its look");ok(g.trust()==YoutubeGuard.GOOD,"the look works here");
  t+=1000;for(int i=0;i<30;i++)is(NONE,see(PAGE),"no more extra checks");
  // A phone where no Short ever shows, for example because another blocker works: the checks fade out.
  start(YoutubeGuard.UNPROVEN);int checks=0;for(int i=0;i<1800;i++){if(i%200==199)is(NONE,g.scan(t,false,false,true),"browser left for a moment");if(see(PAGE)==CHECK){checks++;is(CLEAR,answer(OTHER),"fine");}}
  ok(checks>=5&&checks<=9,"few checks in an hour: "+checks);
  // A Short that was still loading looked like an empty page: left, and nothing is concluded from it.
  start(YoutubeGuard.UNPROVEN);is(CHECK,see(PAGE),"empty page");is(BACK,answer(SHORTS),"a Short all the same");ok(g.trust()==YoutubeGuard.UNPROVEN,"not held against the look");t+=1000;is(CHECK,see(FULL),"next Short, loaded");answer(SHORTS);ok(g.trust()==YoutubeGuard.GOOD,"the look works");
  // The look keeps missing Shorts: caught by address, and then the look is not used again.
  start(YoutubeGuard.UNPROVEN);is(CHECK,see(PAGE),"arrival");is(CLEAR,answer(OTHER),"home");int seconds=0,action;do{action=see(PAGE);seconds+=2;}while(action==NONE&&seconds<60);is(CHECK,action,"checked again");ok(seconds<=16,"within a quarter of a minute: "+seconds);
  is(BACK,answer(SHORTS),"left");t+=1000;is(CHECK,see(PAGE),"watched closely now");is(CLEAR,answer(OTHER),"home");for(seconds=0;(action=see(PAGE))==NONE&&seconds<60;)seconds+=2;is(CHECK,action,"checked again");
  is(COVER,answer(SHORTS),"second miss: covered");ok(g.trust()==YoutubeGuard.BAD,"the look fails here");is(NONE,scan(),"stays covered");
  is(CLEAR,g.scan(t,false,false,true),"another site");t+=2000;is(LOOK,scan(),"YouTube again");is(COVER,g.looked(t,PAGE,true,true),"all of YouTube is covered now");
  // This browser never reveals an address.
  start(YoutubeGuard.UNPROVEN);is(CHECK,see(PAGE),"arrival");is(CLEAR,answer(FAILED),"one failure can be chance");is(NONE,see(PAGE,false,true),"short pause");is(CHECK,see(PAGE,false,true),"tried again soon, also on the same page");is(CLEAR,answer(FAILED),"twice");is(NONE,see(PAGE,false,true),"pause");is(CHECK,see(PAGE,false,true),"last try");is(COVER,answer(FAILED),"nothing can be checked: cover");ok(g.trust()==YoutubeGuard.BAD,"remembered");
  start(YoutubeGuard.UNPROVEN);is(CHECK,see(PAGE),"arrival");is(CLEAR,answer(FAILED),"failure");is(NONE,see(PAGE),"pause");is(CHECK,see(PAGE),"again");is(CLEAR,answer(OTHER),"it was chance");ok(g.trust()==YoutubeGuard.UNPROVEN,"still open");
  // A toolbar scrolled off the screen says nothing about the browser.
  start(YoutubeGuard.UNPROVEN);for(int i=0;i<20;i++)is(NONE,see(PAGE,true,false),"nothing to press");is(CHECK,see(PAGE),"toolbar is back");
  start(YoutubeGuard.UNPROVEN);for(int i=0;i<4;i++){is(CHECK,see(FULL),"full");is(COVER,answer(NO_BAR),"full view without a toolbar is covered");g.left(t);t+=1000;}ok(g.trust()==YoutubeGuard.UNPROVEN,"and not held against the browser");
  // After a proven look, one unreadable address covers that page only.
  start(YoutubeGuard.GOOD);for(int i=0;i<5;i++){is(CHECK,see(FULL),"full");is(COVER,answer(FAILED),"cover");g.left(t);t+=1000;}ok(g.trust()==YoutubeGuard.GOOD,"trust kept");
 }
 static void covers(){
  start(YoutubeGuard.GOOD);is(CHECK,see(FULL),"full");is(COVER,answer(FAILED),"unreadable address: covered, never allowed");ok(g.covered(),"covered");is(NONE,scan(),"stays covered");
  t+=2000;is(BENEATH,scan(),"looks under the cover");is(NONE,g.beneath(t,FULL),"still a full view");t+=2000;is(BENEATH,scan(),"again later");is(NONE,g.beneath(t,UNKNOWN),"no picture: stays");ok(g.covered(),"still covered");
  is(CLEAR,g.scan(t,false,false,true),"another site lifts the cover");ok(!g.covered(),"lifted");
  // The browser's own back button led to an ordinary page: the cover goes without a press on it.
  is(CHECK,see(FULL),"full");is(COVER,answer(FAILED),"cover");t+=2000;is(BENEATH,scan(),"look under it");is(CLEAR,g.beneath(t,PAGE),"ordinary page: lifted");ok(!g.covered(),"usable again");is(NONE,g.beneath(t,PAGE),"late picture ignored");
  // The person goes back from the cover.
  is(CHECK,see(FULL),"full");is(COVER,answer(FAILED),"cover");g.left(t);ok(!g.covered(),"cover gone at once");is(NONE,scan(),"settling");t+=1000;is(LOOK,scan(),"look again");is(NONE,g.looked(t,PAGE,true,true),"home page is usable");
  // No picture possible: one failure is not enough, several are.
  start(YoutubeGuard.GOOD);for(int i=0;i<YoutubeGuard.BLIND_LIMIT-1;i++)is(NONE,see(UNKNOWN),"one bad picture");is(COVER,see(UNKNOWN),"cannot see the page: cover");
  start(YoutubeGuard.GOOD);is(COVER,g.scan(t,true,false,false),"phone without screenshots: cover at once");
 }
 /** Cover all of YouTube: chosen by the person or a strict lock. */
 static void all(){
  start(YoutubeGuard.GOOD);is(LOOK,g.scan(t,true,true,true),"one look, to pause a playing Short");is(COVER,g.looked(t,PAGE,true,true),"covered although it is an ordinary page");
  t+=2000;is(NONE,g.scan(t,true,true,true),"stays");is(NONE,g.beneath(t,PAGE),"an ordinary page does not lift it");is(CLEAR,scan(),"switched off or lock over");is(NONE,see(PAGE),"back to Shorts only");
  start(YoutubeGuard.UNPROVEN);is(LOOK,g.scan(t,true,true,true),"look");is(COVER,g.looked(t,UNKNOWN,true,true),"no picture needed to cover all");ok(g.trust()==YoutubeGuard.UNPROVEN,"says nothing about the look");
  // A lock that starts while an unreadable Short is covered keeps the cover.
  start(YoutubeGuard.GOOD);is(CHECK,see(FULL),"full");is(COVER,answer(FAILED),"cover");t+=2000;is(NONE,g.scan(t,true,true,true),"lock starts");t+=2000;is(BENEATH,scan(),"lock ends: look under it again");ok(g.covered(),"still covered");
 }
}
