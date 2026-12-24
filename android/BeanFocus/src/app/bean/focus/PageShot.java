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
 /** Asked again too soon; says nothing about the page. */
 static final int TOO_SOON=AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT;
 private PageShot(){}
 static void take(AccessibilityService service,Executor worker,Rect page,Answer answer){
  service.takeScreenshot(Display.DEFAULT_DISPLAY,worker,reply(new Rect(page),answer));
 }
 /** Android 14: the browser window alone, without the cover on top of it. */
 static void beneath(AccessibilityService service,Executor worker,int windowId,Rect window,Rect page,Answer answer){
  Rect area=new Rect(page);area.offset(-window.left,-window.top);
  service.takeScreenshotOfWindow(windowId,worker,reply(area,answer));
 }
 private static AccessibilityService.TakeScreenshotCallback reply(Rect area,Answer answer){
  return new AccessibilityService.TakeScreenshotCallback(){
   @Override public void onSuccess(AccessibilityService.ScreenshotResult shot){
    PageLook look=null;
    try(HardwareBuffer buffer=shot.getHardwareBuffer()){look=read(Bitmap.wrapHardwareBuffer(buffer,shot.getColorSpace()),area);}
    catch(RuntimeException|OutOfMemoryError e){look=null;}
    answer.look(look,look==null?-1:0);
   }
   @Override public void onFailure(int error){answer.look(null,error);}
  };
 }
 private static PageLook read(Bitmap shot,Rect area){
  if(shot==null)return null;Bitmap copy=shot.copy(Bitmap.Config.ARGB_8888,false);shot.recycle();if(copy==null)return null;
  try{if(!area.intersect(0,0,copy.getWidth(),copy.getHeight()))return null;return PageLook.of(copy::getPixel,area.left,area.top,area.right,area.bottom);}
  finally{copy.recycle();}
 }
}
