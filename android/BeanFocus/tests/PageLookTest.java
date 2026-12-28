package app.bean.focus;
/**
 * Pages drawn with the sizes measured on the real m.youtube.com (2026-12-24, 412 x 724 page): 16:9 pictures from
 * edge to edge, 92 of text, 48 of header, 57 of see-through bar at the bottom, and a Short filling the page.
 */
public class PageLookTest {
 static int n;static void ok(boolean b,String message){n++;if(!b)throw new AssertionError(message);}
 static final int W=1080,U=W*1000/412,H=724*U/1000,WHITE=0xffffffff,DARK=0xff0f0f0f,BLACK=0xff000000;
 static int px(int css){return css*U/1000;}
 /** A moving picture: no two rows share one exact colour at the edge. */
 static int video(int x,int y){return 0xff000000|(x*7+y*13)%256<<16|(x*3+y*29+80)%256<<8|(x+y*17+30)%256;}
 static PageLook look(PageLook.Pixels p){return PageLook.of(p,0,0,W,H);}
 static void is(int want,PageLook got,String message){n++;if(got.kind!=want)throw new AssertionError(message+": kind "+got.kind+", tall "+got.tall+"%");}
 static final int PAGE=PageLook.PAGE,FULL=PageLook.FULL,UNKNOWN=PageLook.UNKNOWN;
 /** YouTube's own bar lets the page shine through, so its rows are not one plain colour. */
 static int shine(int page,int x,int y){return page==WHITE?0xfff0f0f0+(x+y*5)%9*0x010101:0xff181818+(x+y*5)%9*0x010101;}
 static int feed(int page,int x,int y,int from){if(y<px(48))return page;if(y>H-px(57))return shine(page,x,y);int at=(y+from)%px(323);return at<px(231)?video(x,y):page;}
 static int shelf(int page,int x,int y,int from){if(y>H-px(57))return shine(page,x,y);int at=(y+from)%px(310);return at<px(1)||Math.abs(x-W/2)<=px(1)/2+1?page:video(x,y);}
 public static void main(String[] a){
  for(int page:new int[]{WHITE,DARK}){
   for(int from=0;from<323;from+=17){int f=px(from);is(PAGE,look((x,y)->feed(page,x,y,f)),"home or search at scroll "+from);}
   for(int from=0;from<310;from+=31){int f=px(from);is(PAGE,look((x,y)->shelf(page,x,y,f)),"a channel's Shorts tab, two columns, at scroll "+from);}
   is(PAGE,look((x,y)->y<px(48)+px(231)&&y>px(48)?video(x,y):page),"watch page");
   is(PAGE,look((x,y)->x<px(12)||x>W-px(12)?page:video(x,y)),"cards with a margin");
   // A scroll bar over the outermost pixels does not turn a page into a video.
   is(PAGE,look((x,y)->x>W-7&&y<900?0xff888888:x<px(12)||x>W-px(12)?page:video(x,y)),"scroll bar");
   is(FULL,look((x,y)->y<px(48)?page:video(x,y)),"a Short below the header, as after tapping Shorts");
   is(FULL,look((x,y)->y<px(48)||y>H-px(57)?page:video(x,y)),"a Short between two plain bars");
   is(FULL,look((x,y)->y<px(156)||y>px(568)?page:video(x,y)),"square video on a plain background");
   is(PAGE,look((x,y)->page),"empty page");
  }
  is(FULL,look(PageLookTest::video),"a Short filling the page");ok(look(PageLookTest::video).tall==175,"tall as measured: "+look(PageLookTest::video).tall);
  is(FULL,look((x,y)->y<px(246)||y>px(478)?BLACK:video(x,y)),"wide video in a Short: black bars are not a page");
  is(FULL,look((x,y)->x<60||x>W-60?BLACK:video(x,y)),"narrow video with black sides");
  is(FULL,look((x,y)->y<px(250)?WHITE:video(x,y)),"bright sky in the upper third");
  is(FULL,look((x,y)->(y/px(8))%9==0?WHITE:video(x,y)),"single plain rows inside a video");
  // Night scenes come close to the dark page colour but are never one exact colour.
  is(FULL,look((x,y)->{int v=8+(x*5+y*11)%23;return 0xff000000|v<<16|v<<8|v;}),"dark video");
  is(FULL,look((x,y)->0xffd03020),"one bright colour is a picture, not a page");
  // An upright video on a watch page cannot be told from a Short by its look; its address can.
  is(FULL,look((x,y)->y<px(515)?video(x,y):WHITE),"upright video on a watch page");
  is(UNKNOWN,look((x,y)->BLACK),"protected or empty picture");
  is(UNKNOWN,PageLook.of(PageLookTest::video,0,0,30,H),"too narrow");is(UNKNOWN,PageLook.of(PageLookTest::video,0,0,W,50),"too low");
  // An unfolded phone: the page is wider than high.
  is(FULL,PageLook.of(PageLookTest::video,0,0,2000,1700),"Short on a wide screen");is(PAGE,PageLook.of((x,y)->y%700<450&&x>40&&x<1960?video(x,y):WHITE,0,0,2000,1700),"ordinary page on a wide screen");
  // Only the page area counts: toolbars around it are the browser's.
  is(FULL,PageLook.of((x,y)->y<200||y>1700?WHITE:video(x,y),0,200,W,1700),"toolbars left out");
  // The outline tells a new or scrolled page from the same page with its video playing.
  PageLook watch=look((x,y)->y<px(231)?video(x,y):WHITE);ok(!watch.differs(look((x,y)->y<px(231)?video(x+9,y+5):WHITE)),"video playing in place");
  ok(watch.differs(look((x,y)->feed(WHITE,x,y,px(120))))&&watch.differs(null)&&watch.differs(look((x,y)->WHITE)),"scrolled, unknown or another page");
  night();ours();
  System.out.println("Page look: "+n+" checks passed (drawn pages, not a device test)");
 }
 static PageLook dim(PageLook.Pixels p){return PageLook.of(p,0,0,W,H,true);}
 /** Text on a black page: mostly black rows with some light letters. */
 static int text(int x,int y){return (y/6)%3==0&&x>px(60)&&x<px(330)&&(x/5+y/3)%3==0?0xfff0f0f0:BLACK;}
 /** Samsung Browser's own dark mode may turn a white page pure black, which is also the colour around a wide video. */
 static void night(){
  for(int from=0;from<323;from+=17){int f=px(from);is(PAGE,dim((x,y)->feed(BLACK,x,y,f)),"black list at scroll "+from);}
  for(int from=0;from<310;from+=31){int f=px(from);is(PAGE,dim((x,y)->shelf(BLACK,x,y,f)),"black Shorts tab, two columns, at scroll "+from);}
  is(PAGE,dim((x,y)->y>px(48)&&y<px(279)?video(x,y):y<px(48)?BLACK:text(x,y)),"black watch page");
  is(PAGE,dim((x,y)->x<px(12)||x>W-px(12)?BLACK:video(x,y)),"black page, cards with a margin");
  is(PAGE,dim((x,y)->y<px(48)?text(x,y):BLACK),"black page still loading");is(UNKNOWN,dim((x,y)->BLACK),"nothing drawn yet");
  is(FULL,dim(PageLookTest::video),"a Short in dark mode");
  is(FULL,dim((x,y)->y<px(246)||y>px(478)?BLACK:video(x,y)),"wide video in a Short");
  is(FULL,dim((x,y)->y<px(200)||y>px(500)?text(x,y):y<px(246)||y>px(478)?BLACK:video(x,y)),"with a caption above and below");
  is(FULL,dim((x,y)->y<px(156)||y>px(568)?BLACK:video(x,y)),"square video in a Short");
  is(PAGE,dim((x,y)->y<px(246)||y>px(478)?DARK:video(x,y)),"one picture in the middle of a grey page");is(PAGE,look((x,y)->y<px(246)||y>px(478)?WHITE:video(x,y)),"or of a white one");
  // Without dark mode black is never the page; the rule above would only lose Shorts there.
  is(FULL,look((x,y)->feed(BLACK,x,y,0)),"black counts as video on a light browser");
  // Grey dark pages were never a problem and stay as they are.
  for(int from=0;from<323;from+=40){int f=px(from);is(PAGE,dim((x,y)->feed(DARK,x,y,f)),"grey list in dark mode");}
  ok(PageLook.dark((x,y)->x>200&&x<800?0xff303030:BLACK,0,W,5)&&!PageLook.dark((x,y)->x>200&&x<800?0xffe8e8e8:WHITE,0,W,5),"dark or light address bar");
  ok(PageLook.dark((x,y)->x%40<9?WHITE:0xff202020,0,W,5),"letters on a dark bar");
 }
 /** The test bar lies on the page, clear of both edges, and must not change what is seen. */
 static void ours(){
  for(boolean night:new boolean[]{false,true}){int page=night?BLACK:WHITE;int left=px(14),low=px(120);
   PageLook.Pixels[] pages={(x,y)->feed(page,x,y,px(60)),(x,y)->shelf(page,x,y,px(90)),PageLookTest::video,(x,y)->BLACK,(x,y)->y<px(246)||y>px(478)?BLACK:video(x,y)};
   for(int i=0;i<pages.length;i++){PageLook.Pixels p=pages[i],covered=(x,y)->x>left&&x<W-left&&y>px(8)&&y<low?0:p.at(x,y);PageLook a=PageLook.of(p,0,0,W,H,night),b=PageLook.of(covered,0,0,W,H,night);ok(a.kind==b.kind&&a.tall==b.tall&&!a.differs(b),"page "+i+(night?" at night":"")+": "+a.kind+"/"+a.tall+" became "+b.kind+"/"+b.tall);}
  }
 }
}
