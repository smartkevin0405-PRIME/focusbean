package app.bean.focus;
import android.accessibilityservice.AccessibilityService;
import android.graphics.*;
import android.hardware.HardwareBuffer;
import android.view.Display;
import java.util.concurrent.Executor;

/**
 * One picture of the screen, reduced at once to "ordinary page" or "tall video" and dropped:
 * it is never stored or sent. Kept apart so that phones before Android 11 never load these classes.
 */
final class PageShot {
 interface Answer {void look(PageLook look,int error);}
 /** Where to look: the page, our own test bar lying on it, and the row of the address bar, or -1 when it is not on screen. */
 static final class Spot {
  final Rect page,ours;final int barRow;
  /** Dark mode of the browser: read from its address bar in the picture, else what was known before. */
  volatile boolean dark;
  Spot(Rect page,Rect ours,int barRow,boolean dark){this.page=new Rect(page);this.ours=new Rect(ours);this.barRow=barRow;this.dark=dark;}
 }
 /** Asked again too soon; says nothing about the page. */
 static final int TOO_SOON=AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT;
 private PageShot(){}
 static void take(AccessibilityService service,Executor worker,Spot spot,Answer answer){
  service.takeScreenshot(Display.DEFAULT_DISPLAY,worker,reply(spot,answer));
 }
 /** Android 14: the browser window alone, without the cover on top of it. */
 static void beneath(AccessibilityService service,Executor worker,int windowId,Rect window,Rect page,boolean dark,Answer answer){
  Rect area=new Rect(page);area.offset(-window.left,-window.top);
  service.takeScreenshotOfWindow(windowId,worker,reply(new Spot(area,new Rect(),-1,dark),answer));
 }
 private static AccessibilityService.TakeScreenshotCallback reply(Spot spot,Answer answer){
  return new AccessibilityService.TakeScreenshotCallback(){
   @Override public void onSuccess(AccessibilityService.ScreenshotResult shot){
    PageLook look=null;
    try(HardwareBuffer buffer=shot.getHardwareBuffer()){look=read(Bitmap.wrapHardwareBuffer(buffer,shot.getColorSpace()),spot);}
    catch(RuntimeException|OutOfMemoryError e){look=null;}
    answer.look(look,look==null?-1:0);
   }
   @Override public void onFailure(int error){answer.look(null,error);}
  };
 }
 private static PageLook read(Bitmap shot,Spot spot){
  if(shot==null)return null;Bitmap copy=shot.copy(Bitmap.Config.ARGB_8888,false);shot.recycle();if(copy==null)return null;
  try{
   Rect area=new Rect(spot.page);if(!area.intersect(0,0,copy.getWidth(),copy.getHeight()))return null;
   if(spot.barRow>=0&&spot.barRow<copy.getHeight())spot.dark=PageLook.dark(copy::getPixel,area.left,area.right,spot.barRow);
   return PageLook.of((x,y)->spot.ours.contains(x,y)?0:0xff000000|copy.getPixel(x,y),area.left,area.top,area.right,area.bottom,spot.dark);
  }finally{copy.recycle();}
 }
}
