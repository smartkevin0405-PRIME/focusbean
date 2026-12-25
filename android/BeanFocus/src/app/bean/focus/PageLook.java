package app.bean.focus;
import java.util.BitSet;

/**
 * Tells one tall video from an ordinary YouTube page by the two side edges of the page only. Pictures
 * reach both edges, while titles, comments and lists leave the plain page colour there. On m.youtube.com
 * an ordinary picture is 9/16 of the page width high; a Short fills the page from top to bottom.
 * This is a hint for reading the address, never a reason to block by itself. No Android types, so it
 * is unit-tested.
 */
final class PageLook {
 static final int UNKNOWN=0,PAGE=1,FULL=2;
 /** Height of the tallest picture that still looks ordinary, in percent of the page width. */
 static final int TALL_PERCENT=88;
 // A page background is one exact colour on a lossless capture; dark video edges only come close.
 private static final int ROWS=96,SAME=1,GREY=14,BLACK=8;
 // A title below a picture is several rows high. Shorter plain stretches are part of a picture.
 private static final int TEXT_ROWS=4;
 private static final float[] EDGE={.004f,.010f,.018f},MIDDLE={.2f,.35f,.5f,.65f,.8f};
 private static final float GUTTER=.012f;
 interface Pixels {int at(int x,int y);}
 /** tall: height of the tallest picture in percent of the page width. */
 final int kind,tall;private final BitSet plain;
 private PageLook(int kind,int tall,BitSet plain){this.kind=kind;this.tall=tall;this.plain=plain;}
 /** The outline of the page moved: scrolled or another page. A video playing in place does not count. */
 boolean differs(PageLook other){if(other==null)return true;BitSet d=(BitSet)plain.clone();d.xor(other.plain);return d.cardinality()>ROWS/10;}

 /** The page area must exclude the browser's own toolbars. */
 static PageLook of(Pixels image,int left,int top,int right,int bottom){
  int width=right-left,height=bottom-top;BitSet plain=new BitSet(ROWS);if(width<40||height<ROWS)return new PageLook(UNKNOWN,0,plain);
  int[] ys=new int[ROWS];boolean dark=true;
  for(int i=0;i<ROWS;i++){
   int y=ys[i]=top+(int)((i+.5f)*height/ROWS);
   int a=edge(image,left,width,1,y),b=edge(image,right-1,width,-1,y);
   if(a>=0&&b>=0&&near(a,b)&&page(a))plain.set(i);
   dark&=black(image.at(left+1,y))&&black(image.at(right-2,y));
   for(float x:MIDDLE)dark&=black(image.at(left+(int)(x*width),y));
  }
  // Nothing but black: a protected window or a frame that is not drawn yet.
  if(dark)return new PageLook(UNKNOWN,0,plain);
  int from=0,longest=0,start=0;
  for(int i=0;i<=ROWS;){
   int end=i<ROWS?plain.nextSetBit(i):-1;if(end<0)end=ROWS;
   int text=end<ROWS?plain.nextClearBit(end):ROWS;
   if(end==ROWS||text-end>=TEXT_ROWS){if(end-from>longest){longest=end-from;start=from;}from=text;}
   if(end==ROWS)break;i=text;
  }
  int tall=(int)((long)longest*height*100/ROWS/width);
  // On a wide screen a Short cannot be higher than the page, so most of the page is enough.
  boolean full=tall>=Math.min(TALL_PERCENT,height*60L/width)&&!grid(image,left,width,ys,start,longest);
  return new PageLook(full?FULL:PAGE,tall,plain);
 }
 /** Two columns of pictures, for example a channel's Shorts tab: a thin line of page colour between them. */
 private static boolean grid(Pixels image,int left,int width,int[] ys,int start,int rows){
  int half=Math.max(2,(int)(width*GUTTER));
  for(int x=left+width/2-half;x<=left+width/2+half;x++){
   int color=-1,same=0;
   for(int i=start;i<start+rows;i++){int c=image.at(x,ys[i])&0xffffff;if(same==0){color=c;same=1;}else same+=near(c,color)?1:-1;}
   if(!page(color))continue;
   int hits=0;for(int i=start;i<start+rows;i++)if(near(image.at(x,ys[i])&0xffffff,color))hits++;
   if(hits*10>=rows*8)return true; // YouTube's own bar covers the last rows
  }
  return false;
 }
 /** Colour shared by at least two of three samples, so a thin scroll bar does not hide the edge. */
 private static int edge(Pixels image,int from,int width,int step,int y){
  int[] c=new int[EDGE.length];for(int i=0;i<c.length;i++)c[i]=image.at(from+step*Math.max(1,(int)(EDGE[i]*width)),y)&0xffffff;
  return near(c[1],c[2])?c[2]:near(c[0],c[1])?c[1]:near(c[0],c[2])?c[2]:-1;
 }
 private static boolean near(int a,int b){return Math.abs((a>>16&255)-(b>>16&255))<=SAME&&Math.abs((a>>8&255)-(b>>8&255))<=SAME&&Math.abs((a&255)-(b&255))<=SAME;}
 private static boolean black(int c){return (c>>16&255)<BLACK&&(c>>8&255)<BLACK&&(c&255)<BLACK;}
 // YouTube pages are white or dark grey. Pure black is the bar around a video, not a page.
 private static boolean page(int c){int r=c>>16&255,g=c>>8&255,b=c&255;return Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<=GREY&&!black(c);}
}
