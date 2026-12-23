package app.bean.focus;
import java.net.URI;
final class UpdateRules {
 static final String DEFAULT_APK_URL="https://github.com/smartkevin0405-PRIME/focusbean/releases/latest/download/BeanFocus-latest.apk";
 static String address(String saved){return saved==null||saved.trim().isEmpty()?DEFAULT_APK_URL:saved.trim();}
 static final long LIMIT=25*1024*1024;
 static final String CERT="25044f3c07c1d2a6212e12f2c405034fc4720079c5f2a115dbd761b4a7234000";
 static boolean https(String raw){try{URI u=new URI(raw);return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&u.getFragment()==null;}catch(Exception e){return false;}}
 static boolean compatible(String pkg,String sha,long version,long current){return DeviceConstants.OWN.equals(pkg)&&CERT.equalsIgnoreCase(sha)&&version>current;}
}
