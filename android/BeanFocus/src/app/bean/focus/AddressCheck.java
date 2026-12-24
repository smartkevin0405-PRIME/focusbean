package app.bean.focus;

/**
 * Reads the full address of the open page. Samsung Browser shows only the site name until its
 * address bar is opened, so this opens the bar for a moment, with the keyboard kept down, and closes
 * it again. BACK is sent only while the bar is still open; otherwise it would leave the page.
 * No Android types, so the timing is unit-tested.
 */
final class AddressCheck {
 // A busy phone can take a second to act on BACK. Asking again too early would leave the page.
 static final long STEP=80,OPEN_LIMIT=1500,TEXT_LIMIT=600,CLOSE_LIMIT=1500;
 static final int CLOSE_TRIES=2;
 interface Browser {
  long now();
  /** Presses the address bar, or on the second try only focuses it; false when it is not on screen. */
  boolean open(boolean again);
  /** Text of the address bar while it is being edited, or null when it is closed. */
  String editing();
  void back();
  void keyboard(boolean allowed);
  void later(Runnable step,long delay);
 }
 interface Done {void result(int kind,String address);}
 private final Browser browser;private Done done;private boolean reading,again,pressed;private long since,openAt;private int tries;private String address="";
 // A bare host means the home page only on a phone whose bar is known to reveal paths.
 private boolean showsPath;
 AddressCheck(Browser browser,boolean showsPath){this.browser=browser;this.showsPath=showsPath;}
 boolean busy(){return done!=null;}
 boolean showsPath(){return showsPath;}

 boolean start(Done then){
  if(busy())return false;
  done=then;address="";reading=true;again=false;pressed=false;tries=0;openAt=-1;since=browser.now();
  browser.keyboard(false);
  if(!browser.open(false)){finish();return true;}
  pressed=true;
  next();return true;
 }
 /** Stops without an answer, for example when the service ends. */
 void cancel(){if(!busy())return;done=null;browser.keyboard(true);}

 private void next(){Done mine=done;browser.later(()->{if(done==mine&&mine!=null)step();},STEP);}
 private void step(){
  long now=browser.now();String text=browser.editing();
  if(reading){
   if(text==null){
    // Closed by the person, or it never opened. There is nothing to close, so no BACK.
    if(openAt>=0||now-since>OPEN_LIMIT){finish();return;}
    if(!again&&now-since>OPEN_LIMIT/2){again=true;browser.open(true);}
    next();return;
   }
   if(openAt<0)openAt=now;
   String value=BrowserAddress.clean(text);
   if(UrlRules.parse(value)!=null&&!value.contains(" "))address=value;
   if(!full(address)&&now-openAt<TEXT_LIMIT){next();return;}
   reading=false;close(now);return;
  }
  if(text==null){finish();return;}
  if(now-since<=CLOSE_LIMIT)next();else if(tries<CLOSE_TRIES)close(now);else finish();
 }
 private void close(long now){tries++;since=now;browser.back();next();}
 private void finish(){
  Done then=done;done=null;browser.keyboard(true);
  if(full(address))showsPath=true;
  then.result(pressed?kind(address,showsPath):YoutubeGuard.NO_BAR,address);
 }
 /** The bar shows more than a site name: a path, or a home page written out with its scheme or slash. */
 static boolean full(String address){
  java.net.URI u=UrlRules.parse(address);if(u==null||!u.getHost().contains("."))return false;
  return address.contains("://")||BrowserAddress.hasPath(address)||address.endsWith("/")||u.getQuery()!=null;
 }
 static int kind(String address,boolean showsPath){
  if(UrlRules.isShorts(address))return YoutubeGuard.SHORTS;
  if(!BrowserAddress.known(address))return YoutubeGuard.FAILED;
  return full(address)||showsPath||!UrlRules.isYouTube(address)?YoutubeGuard.OTHER:YoutubeGuard.FAILED;
 }
}
