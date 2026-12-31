package android.view;
import android.os.SystemClock; import java.util.*;
public class View { final android.content.Context c; int w,h; public final List<Object[]> q=new ArrayList<>(); public boolean dirty=true; public int hw;
 public View(android.content.Context c){this.c=c;} public android.content.res.Resources getResources(){return c.r;} public android.content.Context getContext(){return c;} public int getWidth(){return w;} public int getHeight(){return h;}
 public void invalidate(){dirty=true;} public void postInvalidateOnAnimation(){dirty=true;} public void requestLayout(){} public boolean performHapticFeedback(int a,int b){return true;}
 public boolean postDelayed(Runnable r,long d){q.add(new Object[]{r,SystemClock.t+d});return true;} public boolean removeCallbacks(Runnable r){q.removeIf(o->o[0]==r);return true;}
 public void pump(){for(Object[] o:new ArrayList<>(q)) if(q.contains(o)&&(long)o[1]<=SystemClock.t){q.remove(o);((Runnable)o[0]).run();}}
 public static class MeasureSpec{public static int getSize(int s){return s;}} protected void setMeasuredDimension(int a,int b){w=a;h=b;} protected void onMeasure(int a,int b){} protected void onSizeChanged(int a,int b,int e,int f){} protected void onDraw(android.graphics.Canvas c){} public boolean onTouchEvent(MotionEvent e){return true;}
 public void layout(int width){onMeasure(width,0);onSizeChanged(w,h,0,0);} public void draw(android.graphics.Canvas c){dirty=false;onDraw(c);} }
