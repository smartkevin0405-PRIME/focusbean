package android.content;
import android.net.Uri;
public class Intent {
 public static final int FLAG_ACTIVITY_NEW_TASK=0x10000000;
 public final String action;public Uri data;public String pkg;
 public Intent(String action){this.action=action;}
 public Intent setData(Uri value){data=value;return this;}
 public Intent setPackage(String value){pkg=value;return this;}
 public Intent addFlags(int flags){return this;}
}
