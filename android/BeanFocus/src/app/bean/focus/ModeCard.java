package app.bean.focus;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.VpnService;
import android.view.*;
import android.widget.*;

/**
 * The mode switch for Samsung Browser: one mode is shown at a time. The arrows, a swipe or a dot change it, and
 * the change is in force at once. A dot tells what came of trying that mode.
 */
final class ModeCard {
 static final int ASK_VPN=71;
 private static final int INK=Color.rgb(29,60,49),GREEN=Color.rgb(36,116,92),PALE=Color.rgb(232,242,236),RED=Color.rgb(179,38,30),GREY=Color.rgb(196,204,199),AMBER=Color.rgb(255,236,209),RUST=Color.rgb(122,62,0);
 private final MainActivity activity;
 private LinearLayout dial,rules;private TextView name,scope,does,limit,need,state,summary,assistant,locked;private Button test,chrome,copy;
 private final TextView[] dots=new TextView[ShortsMode.LIST.size()];private TextView before,next;private String drawn="";
 ModeCard(MainActivity a){activity=a;}

 void build(){
  LinearLayout c=activity.card();c.addView(activity.text("삼성 브라우저 쇼츠 차단 모드",20,INK));
  c.addView(activity.text("삼성 브라우저는 화면 내용을 알려 주지 않아 휴대폰마다 통하는 방식이 다릅니다. 모드를 바꿔 가며 막히는 것을 고르세요.",14,Color.DKGRAY));
  dial=new LinearLayout(activity);dial.setGravity(Gravity.CENTER_VERTICAL);dial.setBackground(round(PALE,18,0));LinearLayout.LayoutParams dp=new LinearLayout.LayoutParams(-1,-2);dp.topMargin=activity.dp(6);c.addView(dial,dp);
  before=arrow("‹","이전 모드",-1);dial.addView(before,new LinearLayout.LayoutParams(activity.dp(56),activity.dp(76)));
  LinearLayout middle=new LinearLayout(activity);middle.setOrientation(1);middle.setGravity(Gravity.CENTER);dial.addView(middle,new LinearLayout.LayoutParams(0,-2,1));
  name=activity.text("",24,INK);name.setTypeface(null,Typeface.BOLD);name.setGravity(Gravity.CENTER);name.setPadding(0,0,0,0);middle.addView(name);
  scope=activity.text("",13,GREEN);scope.setGravity(Gravity.CENTER);scope.setPadding(0,activity.dp(2),0,0);middle.addView(scope);
  next=arrow("›","다음 모드",1);dial.addView(next,new LinearLayout.LayoutParams(activity.dp(56),activity.dp(76)));
  GestureDetector swipe=new GestureDetector(activity,new GestureDetector.SimpleOnGestureListener(){
   @Override public boolean onDown(MotionEvent e){return true;}
   @Override public boolean onFling(MotionEvent from,MotionEvent to,float x,float y){if(Math.abs(x)<Math.abs(y)*1.5f)return false;step(x<0?1:-1);return true;}
  });
  middle.setOnTouchListener((v,e)->{if(e.getAction()==MotionEvent.ACTION_DOWN)v.getParent().requestDisallowInterceptTouchEvent(true);return swipe.onTouchEvent(e);});
  LinearLayout row=new LinearLayout(activity);row.setGravity(Gravity.CENTER);c.addView(row,new LinearLayout.LayoutParams(-1,-2));
  for(int i=0;i<dots.length;i++){
   ShortsMode m=ShortsMode.LIST.get(i);TextView d=new TextView(activity);d.setGravity(Gravity.CENTER);d.setTextSize(12);d.setTypeface(null,Typeface.BOLD);d.setOnClickListener(v->choose(m));
   FrameLayout spot=new FrameLayout(activity);spot.setOnClickListener(v->choose(m));spot.addView(d,new FrameLayout.LayoutParams(activity.dp(24),activity.dp(24),Gravity.CENTER));row.addView(spot,new LinearLayout.LayoutParams(0,activity.dp(44),1));dots[i]=d;
  }
  does=activity.text("",16,INK);c.addView(does);limit=activity.text("",13,Color.GRAY);c.addView(limit);
  need=note(c,AMBER,RUST);need.setOnClickListener(v->prepare());
  rules=new LinearLayout(activity);rules.setOrientation(1);c.addView(rules);rules(rules);
  chrome=activity.button(c,"",v->{ModeStore.moveToChrome(activity,!ModeStore.moveToChrome(activity));refresh();});
  state=activity.text("",13,GREEN);c.addView(state);
  test=activity.button(c,"삼성 브라우저에서 시험하기",v->test());test.setTextColor(Color.WHITE);test.setBackground(round(GREEN,14,0));
  c.addView(activity.text("시험하는 동안 브라우저 위에 작은 막대가 뜹니다. 쇼츠를 열어 보고, 안 막히면 막대에서 바로 다음 모드로 넘기세요.",13,Color.GRAY));
  summary=activity.text("",14,INK);c.addView(summary);
  copy=activity.button(c,"시험 결과 복사",v->copy("모드 시험 결과",ModeStore.report(activity),"시험 결과를 복사했어요"));
  assistant=note(c,AMBER,RUST);assistant.setText("기본 어시스턴트가 아직 집중콩입니다. 눌러서 되돌리세요.");assistant.setOnClickListener(v->ModeStore.openAssistantSettings(activity));
  locked=activity.text("",13,Color.GRAY);c.addView(locked);
  c.addView(activity.text("‘잠금 중 미지원 브라우저 제한’이 켜져 있으면 집중 잠금 중에는 어느 모드든 유튜브 전체를 가립니다. 화면 확인에는 화면 캡처를 쓰며, 기기 안에서 바로 판단하고 저장하거나 보내지 않습니다.",12,Color.GRAY));
 }
 /** Only shown in the mode where the browser itself does the blocking. */
 private void rules(LinearLayout c){
  c.addView(activity.text("방법 1 · 삼성에 등록된 차단 앱에 규칙 넣기",15,INK));
  c.addView(activity.text("규칙을 복사해 AdGuard Mini의 사용자 규칙 같은 곳에 붙여 넣고, 삼성 브라우저의 광고 차단 기능에서 그 앱을 켜세요.",13,Color.DKGRAY));
  activity.button(c,"쇼츠 규칙 복사",v->copy("쇼츠 차단 규칙",ShortsFilterRules.plain(),"쇼츠 규칙을 복사했어요"));
  c.addView(activity.text("방법 2 · 개발자 모드로 집중콩 켜기",15,INK));
  c.addView(activity.text(activity.getString(R.string.samsung_blocker_setup),13,Color.DKGRAY));
  activity.button(c,"개발자 모드 주소 복사",v->{copy("개발자 모드 주소","internet://contentblock","복사했어요. 삼성 브라우저 주소창에 붙여 넣으세요");ModeStore.openBrowser(activity,"https://m.youtube.com/");});
  activity.button(c,"광고 차단 기능 설정 열기",v->{if(!SamsungContentBlocker.openSettings(activity))toast("삼성 브라우저가 없거나 광고 차단 기능 설정을 열 수 없어요");});
  activity.button(c,"차단기 점검 · 결과 복사",v->activity.runSamsungCheck());
  c.addView(activity.text("집중 잠금 중에는 광고 차단 기능 화면에서 켜진 집중콩을 끄지 못하게 합니다.",12,Color.GRAY));
 }

 void refresh(){
  if(name==null)return;ShortsMode m=ModeStore.mode(activity);boolean lock=FocusLock.active(activity);String results=ModeStore.results(activity),missing=lock?"":ModeStore.missing(activity,m);
  state.setText(m==ShortsMode.RULES?SamsungContentBlocker.status(activity):m==ShortsMode.CUT&&!FocusService.connected()?SiteCut.state(activity):FocusService.youtubeStatus());state.setVisibility(state.length()==0?View.GONE:View.VISIBLE);
  assistant.setVisibility(!lock&&m!=ShortsMode.ASSIST&&AssistPage.chosen(activity)?View.VISIBLE:View.GONE);
  String now=m+"|"+lock+"|"+missing+"|"+results+"|"+ModeStore.moveToChrome(activity);if(now.equals(drawn))return;drawn=now;
  name.setText(m.name);scope.setText(m.number()+" / "+ShortsMode.LIST.size()+" · "+(m.whole?"유튜브 전체 막기":"쇼츠만 막기"));does.setText(m.does);limit.setText(m.limit);
  need.setText(missing.isEmpty()?"":"준비 필요 · "+missing+" ›");need.setVisibility(missing.isEmpty()?View.GONE:View.VISIBLE);
  rules.setVisibility(m==ShortsMode.RULES?View.VISIBLE:View.GONE);chrome.setVisibility(m==ShortsMode.MOVE?View.VISIBLE:View.GONE);chrome.setText(ModeStore.moveToChrome(activity)?"옮길 곳: 크롬 · 눌러서 바꾸기":"옮길 곳: 집중콩 웹 화면 · 눌러서 바꾸기");
  for(int i=0;i<dots.length;i++){
   ShortsMode k=ShortsMode.LIST.get(i);int r=ModeResults.result(results,k),color=r==ModeResults.WORKS?GREEN:r==ModeResults.FAILS?RED:GREY;boolean on=k==m;
   dots[i].setText(r==ModeResults.WORKS?"✓":r==ModeResults.FAILS?"✕":String.valueOf(i+1));dots[i].setTextColor(r==ModeResults.OPEN?INK:Color.WHITE);dots[i].setBackground(round(color,12,on?INK:0));
   float size=on?1.25f:1;dots[i].setScaleX(size);dots[i].setScaleY(size);((View)dots[i].getParent()).setContentDescription((i+1)+" "+k.name+", "+ModeResults.word(r)+(on?", 선택됨":""));dots[i].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  }
  summary.setText(ModeResults.summary(results));copy.setVisibility(results.isEmpty()?View.GONE:View.VISIBLE);
  test.setEnabled(!lock);test.setAlpha(lock?.4f:1);before.setAlpha(lock?.25f:1);next.setAlpha(lock?.25f:1);
  locked.setText("집중 잠금 중에는 모드를 바꿀 수 없습니다.");locked.setVisibility(lock?View.VISIBLE:View.GONE);
 }

 private void step(int by){choose(ModeStore.mode(activity).step(by),by);}
 private void choose(ShortsMode m){choose(m,m.number()-ModeStore.mode(activity).number());}
 private void choose(ShortsMode m,int way){
  if(!ModeStore.choose(activity,m)){toast("집중 잠금 중에는 모드를 바꿀 수 없어요");return;}
  refresh();float from=activity.dp(way<0?-40:40);
  for(View v:new View[]{name,scope,does,limit}){v.animate().cancel();v.setTranslationX(way==0?0:from);v.setAlpha(way==0?1:0);v.animate().translationX(0).alpha(1).setDuration(180).start();}
 }
 /** Opens what Android asks for before this mode can work. */
 void prepare(){
  ShortsMode m=ModeStore.mode(activity);
  if(m==ShortsMode.ASSIST){if(!ModeStore.openAssistantSettings(activity))toast("설정의 ‘기본 앱 선택’에서 디지털 어시스턴트 앱을 바꿔 주세요");return;}
  if(m!=ShortsMode.CUT)return;Intent ask=null;try{ask=VpnService.prepare(activity);}catch(RuntimeException e){toast("이 휴대폰에서는 VPN 연결을 만들 수 없어요");return;}
  if(ask==null)answered(ASK_VPN,Activity.RESULT_OK);else try{activity.startActivityForResult(ask,ASK_VPN);}catch(RuntimeException e){toast("VPN 허용 화면을 열지 못했어요");}
 }
 void answered(int request,int result){if(request!=ASK_VPN)return;if(result==Activity.RESULT_OK){SiteCut.chosen(activity);if(ModeStore.testing(activity))open();}refresh();}

 private void test(){
  if(FocusLock.active(activity))return;
  if(!FocusService.connected()){new AlertDialog.Builder(activity).setMessage("시험하려면 접근성에서 집중콩을 먼저 켜 주세요.").setNegativeButton("취소",null).setPositiveButton("접근성 설정 열기",(d,w)->activity.startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))).show();return;}
  Prefs.get(activity).edit().putBoolean("enabled",true).putBoolean("shorts",true).apply();ModeStore.testing(activity,true);
  if(!ModeStore.missing(activity,ModeStore.mode(activity)).isEmpty()){prepare();return;}
  open();
 }
 private void open(){if(!ModeStore.openBrowser(activity,UrlRules.HOME))toast("삼성 브라우저를 열지 못했어요");}
 private void copy(String label,String text,String done){ClipboardManager board=(ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE);if(board!=null){board.setPrimaryClip(ClipData.newPlainText(label,text));toast(done);}}
 private void toast(String s){Toast.makeText(activity,s,Toast.LENGTH_LONG).show();}

 private TextView arrow(String sign,String what,int by){TextView t=new TextView(activity);t.setText(sign);t.setTextSize(36);t.setTextColor(GREEN);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);t.setContentDescription(what);t.setOnClickListener(v->step(by));return t;}
 private TextView note(LinearLayout c,int back,int ink){TextView t=activity.text("",14,ink);t.setPadding(activity.dp(14),activity.dp(12),activity.dp(14),activity.dp(12));t.setBackground(round(back,14,0));t.setVisibility(View.GONE);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=activity.dp(6);p.bottomMargin=activity.dp(6);c.addView(t,p);return t;}
 private GradientDrawable round(int color,int radius,int ring){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(activity.dp(radius));if(ring!=0)d.setStroke(activity.dp(2),ring);return d;}
}
