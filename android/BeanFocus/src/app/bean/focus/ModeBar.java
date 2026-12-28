package app.bean.focus;
import android.accessibilityservice.AccessibilityService;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.*;
import android.widget.*;

/**
 * A small bar over the browser for trying the modes one after another without going back to the app. It keeps
 * clear of both side edges of the page, which is where the look of the page is judged.
 */
final class ModeBar {
 interface Press {void on(int button);}
 static final int BEFORE=0,NEXT=1,CLOSE=2,YES=3,NO=4,PREPARE=5,KEEP=6,RESULTS=7;
 /** What the two lower buttons offer. */
 static final int ASK=0,MISSING=1,WORKED=2,FINISHED=3;
 private static final int INK=Color.rgb(29,60,49),GREEN=Color.rgb(36,116,92),SOFT=Color.rgb(205,226,215);
 private final AccessibilityService service;private final WindowManager manager;private final Press press;private final float dp;
 private LinearLayout view;private TextView title,line,first,second;private WindowManager.LayoutParams params;private int offer=-1;
 ModeBar(AccessibilityService s,Press p){service=s;press=p;manager=(WindowManager)s.getSystemService(android.content.Context.WINDOW_SERVICE);dp=s.getResources().getDisplayMetrics().density;}
 boolean shown(){return view!=null;}

 /** @param top first row below the browser's toolbar */
 void show(Rect window,int top,String name,String text,int what){
  int width=Math.min(window.width()-px(28),px(420)),x=window.left+(window.width()-width)/2,y=Math.max(top,window.top+px(32))+px(8);
  if(view==null){
   build();params=new WindowManager.LayoutParams(width,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
   params.gravity=Gravity.TOP|Gravity.LEFT;params.setTitle("집중콩 모드 시험 막대");if(Build.VERSION.SDK_INT>=30){params.setFitInsetsTypes(0);params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;}
   params.x=x;params.y=y;fill(name,text,what);manager.addView(view,params);return;
  }
  fill(name,text,what);
  if(params.x!=x||params.y!=y||params.width!=width){params.x=x;params.y=y;params.width=width;manager.updateViewLayout(view,params);}
 }
 void hide(){View old=view;view=null;offer=-1;if(old!=null)try{manager.removeViewImmediate(old);}catch(RuntimeException ignored){}}
 /** Back on top after a cover was put over the page. */
 void raise(){if(view!=null)try{manager.removeViewImmediate(view);manager.addView(view,params);}catch(RuntimeException e){view=null;offer=-1;}}
 /** Where the bar lies on the screen; empty when it is not there. */
 Rect area(){Rect r=new Rect();if(view!=null&&view.getHeight()>0){int[] at=new int[2];view.getLocationOnScreen(at);r.set(at[0],at[1],at[0]+view.getWidth(),at[1]+view.getHeight());}return r;}

 private int px(int n){return (int)(n*dp+.5f);}
 private void fill(String name,String text,int what){
  if(!name.contentEquals(title.getText()))title.setText(name);if(!text.contentEquals(line.getText()))line.setText(text);
  if(offer==what)return;offer=what;
  first.setText(what==ASK?"막혀요":what==MISSING?"준비하기":what==WORKED?"이 모드 쓰기":"결과 보기");
  second.setText(what==ASK?"안 막혀요":what==MISSING?"건너뛰기":what==WORKED?"다음 모드":"처음부터");
 }
 private void build(){
  view=new LinearLayout(service);view.setOrientation(LinearLayout.VERTICAL);view.setPadding(px(6),px(4),px(6),px(8));view.setBackground(round(INK,18));
  LinearLayout top=new LinearLayout(service);top.setGravity(Gravity.CENTER_VERTICAL);view.addView(top);
  top.addView(arrow("‹","이전 모드",BEFORE),new LinearLayout.LayoutParams(px(48),px(44)));
  title=label(17,Color.WHITE,true);title.setGravity(Gravity.CENTER);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  top.addView(arrow("›","다음 모드",NEXT),new LinearLayout.LayoutParams(px(48),px(44)));
  TextView close=label(13,SOFT,false);close.setText("끝내기");close.setGravity(Gravity.CENTER);close.setOnClickListener(v->press.on(CLOSE));top.addView(close,new LinearLayout.LayoutParams(px(54),px(44)));
  LinearLayout low=new LinearLayout(service);low.setGravity(Gravity.CENTER_VERTICAL);low.setPadding(px(8),0,px(4),0);view.addView(low);
  line=label(13,Color.WHITE,false);line.setMaxLines(4);line.setMinLines(2);low.addView(line,new LinearLayout.LayoutParams(0,-2,1));
  first=choice(low,true);second=choice(low,false);
  first.setOnClickListener(v->press.on(offer==ASK?YES:offer==MISSING?PREPARE:offer==WORKED?KEEP:RESULTS));
  second.setOnClickListener(v->press.on(offer==ASK?NO:NEXT));
 }
 private TextView label(int size,int color,boolean bold){TextView t=new TextView(service);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
 private TextView arrow(String sign,String what,int button){TextView t=label(28,Color.WHITE,true);t.setText(sign);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);t.setContentDescription(what);t.setOnClickListener(v->press.on(button));return t;}
 private TextView choice(LinearLayout row,boolean strong){
  TextView t=label(13,strong?INK:Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setPadding(px(10),0,px(10),0);t.setMinWidth(px(68));t.setBackground(round(strong?Color.WHITE:GREEN,12));
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,px(40));p.leftMargin=px(6);row.addView(t,p);return t;
 }
 private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(px(radius));return d;}
}
