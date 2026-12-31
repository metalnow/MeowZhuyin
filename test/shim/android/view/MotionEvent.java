package android.view;
public class MotionEvent { public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_MOVE=2,ACTION_CANCEL=3,ACTION_POINTER_DOWN=5,ACTION_POINTER_UP=6; int a,i; int[] ids; float[] x,y;
 public MotionEvent(int a,int i,int[] ids,float[] x,float[] y){this.a=a;this.i=i;this.ids=ids;this.x=x;this.y=y;} public int getActionMasked(){return a;} public int getActionIndex(){return i;} public int getPointerId(int k){return ids[k];}
 public int findPointerIndex(int id){for(int k=0;k<ids.length;k++)if(ids[k]==id)return k;return -1;} public float getX(int k){return x[k];} public float getY(int k){return y[k];} }
