package android.content;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
/** The provider tests run on multiple threads, as Android SharedPreferences permits. */
public class SharedPreferences {
 private final Map<String,Object> values=new ConcurrentHashMap<>();
 public long getLong(String key,long fallback){Object value=values.get(key);return value==null?fallback:(Long)value;}
 public boolean getBoolean(String key,boolean fallback){Object value=values.get(key);return value==null?fallback:(Boolean)value;}
 public Editor edit(){return new Editor();}
 public class Editor {
  private final Map<String,Object> changes=new ConcurrentHashMap<>();
  public Editor putLong(String key,long value){changes.put(key,value);return this;}
  public Editor putBoolean(String key,boolean value){changes.put(key,value);return this;}
  public void apply(){values.putAll(changes);}
 }
}
