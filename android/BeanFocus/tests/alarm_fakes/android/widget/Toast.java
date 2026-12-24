package android.widget;
public class Toast {
 public static final int LENGTH_LONG=1;public static int shown;
 public static Toast makeText(android.content.Context c,CharSequence text,int length){return new Toast();}
 public void show(){shown++;}
}
