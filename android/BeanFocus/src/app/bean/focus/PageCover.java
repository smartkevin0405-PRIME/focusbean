package app.bean.focus;
import android.accessibilityservice.AccessibilityService;
import android.graphics.*;
import android.os.Build;
import android.view.*;
import android.widget.*;

/** Covers only the page of a browser. The toolbars stay usable, so another site is one tap away. */
final class PageCover {
 interface Buttons {void here();void chrome();void back();}
 /** CHECKING and LEFT are short notes; HELD stays and offers a way on. */
 static final int CHECKING=0,LEFT=1,HELD=2;
 private final AccessibilityService service;private final WindowManager manager;private final Buttons buttons;
 private View view;private WindowManager.LayoutParams params;private final Rect area=new Rect();private int kind;private boolean chrome;
 PageCover(AccessibilityService s,Buttons b){service=s;buttons=b;manager=(WindowManager)s.getSystemService(android.content.Context.WINDOW_SERVICE);}
 boolean shown(){return view!=null;}

 /** Returns true when a new note was put over the page. */
 boolean show(Rect page,int what,boolean offerChrome){
  if(page.isEmpty())return false;
  if(view!=null&&kind==what&&chrome==offerChrome){if(!area.equals(page)){area.set(page);place();View same=view;manager.updateViewLayout(same,params);same.post(()->align(same));}return false;}
  View old=view;view=null;area.set(page);kind=what;chrome=offerChrome;
  params=new WindowManager.LayoutParams(1,1,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,PixelFormat.OPAQUE);
  params.gravity=Gravity.TOP|Gravity.LEFT;params.setTitle("집중콩 유튜브 가림막");
  // Measure from the real screen corner, also beside a camera hole.
  if(Build.VERSION.SDK_INT>=30){params.setFitInsetsTypes(0);params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;}
  else if(Build.VERSION.SDK_INT>=28)params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
  place();View panel=panel();
  // Some phones still shift overlays; correct the distance once the real position is known.
  panel.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->v.post(()->align(v)));
  // The new note goes up before the old one comes down, so the page never shows between them.
  try{manager.addView(panel,params);view=panel;return true;}finally{remove(old);}
 }
 void hide(){View old=view;view=null;remove(old);}
 private void remove(View old){if(old!=null)try{manager.removeViewImmediate(old);}catch(RuntimeException ignored){}}

 private void place(){params.x=area.left;params.y=area.top;params.width=area.width();params.height=area.height();}
 private void align(View v){
  if(v!=view)return;int[] at=new int[2];v.getLocationOnScreen(at);int dx=area.left-at[0],dy=area.top-at[1];
  if(dx==0&&dy==0)return;if(Math.abs(params.x+dx-area.left)>area.width()||Math.abs(params.y+dy-area.top)>area.height())return;
  params.x+=dx;params.y+=dy;manager.updateViewLayout(v,params);
 }
 private View panel(){
  float dp=service.getResources().getDisplayMetrics().density;int pad=(int)(20*dp);
  LinearLayout list=new LinearLayout(service);list.setOrientation(LinearLayout.VERTICAL);list.setGravity(Gravity.CENTER);list.setPadding(pad,pad,pad,pad);
  text(list,kind==CHECKING?"쇼츠인지 확인하고 있어요":kind==LEFT?"쇼츠는 차단했어요":"삼성 브라우저의 유튜브를 가렸어요",18,Color.rgb(29,60,49));
  if(kind==HELD){
   text(list,"이 브라우저는 화면 내용을 알려 주지 않아 쇼츠만 골라 막을 수 없을 때가 있어요. 일반 영상은 아래에서 이어 보세요.",14,Color.DKGRAY);
   button(list,"집중콩 웹 화면에서 이어 보기",v->buttons.here());
   if(chrome)button(list,"크롬에서 이어 보기",v->buttons.chrome());
   button(list,"뒤로",v->buttons.back());
   text(list,"다른 사이트는 주소창에서 바로 갈 수 있어요.",12,Color.GRAY);
  }
  ScrollView scroll=new ScrollView(service);scroll.setFillViewport(true);scroll.setBackgroundColor(Color.rgb(238,246,240));scroll.addView(list);return scroll;
 }
 private void text(LinearLayout list,String value,int size,int color){TextView t=new TextView(service);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setPadding(0,size/2,0,size);list.addView(t);}
 private void button(LinearLayout list,String value,View.OnClickListener click){Button b=new Button(service);b.setText(value);b.setAllCaps(false);b.setOnClickListener(click);list.addView(b,new LinearLayout.LayoutParams(-1,-2));}
}
