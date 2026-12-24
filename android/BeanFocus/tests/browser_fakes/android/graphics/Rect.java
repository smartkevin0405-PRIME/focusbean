package android.graphics;
public class Rect {
 public int left,top,right,bottom;
 public Rect(){}
 public Rect(int l,int t,int r,int b){set(l,t,r,b);}
 public Rect(Rect o){set(o);}
 public void set(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}
 public void set(Rect o){set(o.left,o.top,o.right,o.bottom);}
 public int width(){return right-left;}public int height(){return bottom-top;}
 public int centerX(){return (left+right)/2;}public int centerY(){return (top+bottom)/2;}
 public boolean isEmpty(){return width()<=0||height()<=0;}
}
