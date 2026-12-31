package app.bean.focus;
class LockNotice {
 static boolean allowed;static int shown;
 static boolean started(android.content.Context c,int minutes,boolean shortcut){if(allowed)shown++;return allowed;}
}
