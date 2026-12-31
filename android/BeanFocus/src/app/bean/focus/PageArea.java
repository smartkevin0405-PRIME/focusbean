package app.bean.focus;
import android.graphics.Rect;
import java.util.List;

/** Where a browser shows the page: between its toolbars, so a cover never hides the way out. */
final class PageArea {
 private static final float BAND=.25f,BAR_HEIGHT=.2f,WIDE=.35f,KEEP=.4f;
 private PageArea(){}
 /** Small enough and near enough to the top or bottom edge to belong to a toolbar. */
 static boolean bar(Rect screen,Rect b){
  if(b.isEmpty()||b.height()>screen.height()*BAR_HEIGHT)return false;
  return b.bottom<=screen.top+screen.height()*BAND||b.top>=screen.bottom-screen.height()*BAND;
 }
 /** Cuts the toolbars off the page view, which may reach under them. */
 static void between(Rect screen,Rect view,List<Rect> small,Rect out){
  int top=Math.max(screen.top,view.top),bottom=Math.min(screen.bottom,view.bottom),low=top,high=bottom;
  for(Rect b:small){
   if(!row(screen,b,small))continue; // a lone floating button is not a toolbar
   if(b.bottom<=screen.top+screen.height()*BAND)low=Math.max(low,b.bottom);else high=Math.min(high,b.top);
  }
  if(high-low<(bottom-top)*KEEP){low=top;high=bottom;}
  out.set(Math.max(screen.left,view.left),low,Math.min(screen.right,view.right),high);
 }
 private static boolean row(Rect screen,Rect b,List<Rect> small){
  if(b.width()>=screen.width()*WIDE)return true;
  int beside=0;for(Rect o:small)if(Math.abs(o.centerY()-b.centerY())*2<=b.height())beside++;
  return beside>=3;
 }
}
