package app.bean.focus;

/**
 * Decides what to do about YouTube in a browser that hides its page from accessibility services and
 * shows only the site name in its address bar (Samsung Browser 30). The look of the page is a cheap
 * first check; only the full address proves a Short. What cannot be checked is covered, not allowed.
 *
 * The look is not trusted blindly either. Until it has found one real Short on this phone, ordinary
 * looking pages are checked by address too, less and less often. If it keeps missing Shorts, or this
 * browser never reveals an address, every YouTube page is covered from then on.
 * Two other modes use only one of the two: the look alone, or the address alone.
 * No Android types, so the whole order of events is unit-tested.
 */
final class YoutubeGuard {
 /** What the service does next. CHECK reads the full address behind the cover; BENEATH looks under it. */
 static final int NONE=0,LOOK=1,CHECK=2,COVER=3,CLEAR=4,BACK=5,HOME=6,BENEATH=7;
 /** Outcome of an address check. NO_BAR: the toolbar is scrolled away, which says nothing about this browser. */
 static final int SHORTS=1,OTHER=2,FAILED=3,NO_BAR=4;
 /** What is known about telling Shorts by their look on this phone. */
 static final int UNPROVEN=0,GOOD=1,BAD=2;
 static final long LOOK_EVERY=1500,RECHECK=30000,PROBE=15000,RETRY=3000,SETTLE=900,LEAVING=6000;
 /** The look alone has nothing else to wait for, so it looks more often. */
 static final long LOOK_FAST=800;
 /** Address alone: pause between two checks, and between checks of a page that cannot be pictured. */
 static final long CHANGED=4000,UNSEEN=12000;
 static final int BLIND_LIMIT=3,UNREAD_LIMIT=3,MISS_LIMIT=2,PROBE_STEPS=7;
 private boolean covered,checking,whole,full;private int blind;
 private long lookedAt=-LOOK_EVERY,otherAt=-1,leftAt=-1,quietUntil=-1;
 // Kept when the browser is left: what this phone has shown so far.
 private int trust,unread,missed,calm;private long probeAt=-1;
 private String note="아직 확인 안 함";
 private int policy=ShortsMode.BOTH;private boolean unreadable; // address alone, and this browser does not give it
 YoutubeGuard(int trust){this.trust=trust;}
 /** Another mode was chosen, or the same one again: start afresh. */
 void policy(int value){policy=value;unreadable=false;unread=0;probeAt=-1;note="아직 확인 안 함";}
 /** This mode cannot tell Shorts apart on this phone, so everything is covered. */
 boolean gaveUp(){return policy==ShortsMode.ADDRESS?unreadable:policy==ShortsMode.BOTH&&trust==BAD;}
 int trust(){return trust;}
 void trust(int value){if(value!=trust){unread=0;missed=0;calm=0;probeAt=-1;}trust=value;}

 /**
  * One scan of the browser.
  * @param youtube the window shows YouTube and its page cannot be read
  * @param all cover every YouTube page, not only Shorts
  * @param canLook a screenshot can be taken on this phone
  */
 int scan(long now,boolean youtube,boolean all,boolean canLook){
  if(checking)return NONE;
  if(!youtube){boolean was=covered;forget();return was?CLEAR:NONE;}
  all|=gaveUp();
  if(covered){
   if(all)return NONE;
   if(whole){covered=false;whole=false;return CLEAR;} // the switch was turned off, or the lock is over
   if(now-lookedAt<LOOK_EVERY)return NONE;
   lookedAt=now;return BENEATH;
  }
  if(now<quietUntil)return NONE;
  if(!canLook&&(all||policy!=ShortsMode.ADDRESS))return cover(now,all,"화면을 볼 수 없어 가림");
  if(now-lookedAt<(policy==ShortsMode.LOOK?LOOK_FAST:LOOK_EVERY))return NONE;
  lookedAt=now;whole=all;return LOOK;
 }
 /**
  * The picture asked for by LOOK, or UNKNOWN when it could not be taken.
  * @param changed the page looks different from the one whose address was read last
  * @param bar the address bar is on screen
  */
 int looked(long now,int look,boolean changed,boolean bar){
  if(checking||covered)return NONE;
  if(whole)return cover(now,true,"유튜브 전체 가림");
  if(look==PageLook.UNKNOWN&&policy==ShortsMode.ADDRESS){full=false;return !bar||probeAt>=0&&now<probeAt+(unread>0?0:UNSEEN-CHANGED)?NONE:check();}
  if(look==PageLook.UNKNOWN)return ++blind>=BLIND_LIMIT?cover(now,false,"화면을 볼 수 없어 가림"):NONE;
  blind=0;full=look==PageLook.FULL;
  if(!full){
   otherAt=-1;note="일반 화면";
   if(policy==ShortsMode.LOOK||policy==ShortsMode.BOTH&&trust!=UNPROVEN||!bar||probeAt>=0&&(now<probeAt||unread==0&&!changed))return NONE;
  }else if(policy==ShortsMode.LOOK)return leave(now,"화면 모양: 쇼츠");
  else if(otherAt>=0&&now-otherAt<(policy==ShortsMode.ADDRESS&&changed?CHANGED:RECHECK))return NONE;
  return check();
 }
 private int check(){checking=true;note="주소 확인 중";return CHECK;}
 /** BACK, or HOME when the way back led to another Short. */
 private int leave(long now,String why){boolean again=leftAt>=0&&now-leftAt<LEAVING;leftAt=now;quiet(now);note=why;return again?HOME:BACK;}
 /** The page under the cover: the person may have moved on with the browser's own buttons. */
 int beneath(long now,int look){
  if(!covered||whole||look!=PageLook.PAGE)return NONE;
  covered=false;otherAt=-1;lookedAt=now;note="일반 화면";return CLEAR;
 }
 int checked(long now,int result){
  checking=false;
  if(result==OTHER){
   unread=0;otherAt=now;leftAt=-1;note="주소 확인: 쇼츠 아님";
   if(policy==ShortsMode.ADDRESS)probeAt=now+CHANGED;
   else if(!full){probeAt=now+(PROBE<<calm);calm=Math.min(calm+1,PROBE_STEPS);}
   return CLEAR;
  }
  if(result==SHORTS){
   unread=0;
   if(full){trust=GOOD;missed=0;}
   else if(policy==ShortsMode.ADDRESS)probeAt=-1; // the look has no say here
   // Once can be a Short that was still loading and looked empty.
   else if(++missed>=MISS_LIMIT){trust=BAD;return cover(now,true,"화면 모양으로 쇼츠를 구분하지 못해 유튜브 전체 가림");}
   else{calm=0;probeAt=-1;}
   return leave(now,"주소 확인: 쇼츠");
  }
  if(result==FAILED&&(policy==ShortsMode.ADDRESS||trust==UNPROVEN)&&++unread>=UNREAD_LIMIT){
   if(policy==ShortsMode.ADDRESS)unreadable=true;else trust=BAD;
   return cover(now,true,"주소를 읽지 못해 유튜브 전체 가림");
  }
  if(full)return cover(now,false,"쇼츠로 보이지만 주소를 읽지 못해 가림");
  probeAt=now+RETRY;note="일반 화면으로 보임 · 주소는 읽지 못함";return CLEAR;
 }
 /** The person used a button on the cover: look again once the page has settled. */
 void left(long now){covered=false;checking=false;otherAt=-1;quiet(now);}
 boolean covered(){return covered;}
 boolean checking(){return checking;}
 String note(){return note;}
 void forget(){covered=false;checking=false;whole=false;full=false;blind=0;lookedAt=-LOOK_EVERY;otherAt=-1;leftAt=-1;quietUntil=-1;}
 private void quiet(long now){quietUntil=now+SETTLE;lookedAt=-LOOK_EVERY;}
 private int cover(long now,boolean all,String why){covered=true;whole=all;lookedAt=now;note=why;return COVER;}
}
