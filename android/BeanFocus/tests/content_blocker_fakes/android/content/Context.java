package android.content;
import android.content.pm.PackageManager;
import java.io.File;
public abstract class Context {
 public abstract File getFilesDir();
 public String getPackageName(){return "app.bean.focus";}
 public PackageManager getPackageManager(){return new PackageManager();}
 public void sendBroadcast(Intent intent){}
 public void startActivity(Intent intent){}
 public String getString(int id){return "development mode cannot be confirmed";}
}
