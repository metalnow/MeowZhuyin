package android.graphics;
import java.awt.geom.Path2D;
public class Path { public Path2D.Float p = new Path2D.Float(Path2D.WIND_NON_ZERO); public void reset(){p.reset();} public void moveTo(float x,float y){p.moveTo(x,y);} public void lineTo(float x,float y){p.lineTo(x,y);}
 public void quadTo(float a,float b,float c,float d){p.quadTo(a,b,c,d);} public void cubicTo(float a,float b,float c,float d,float e,float f){p.curveTo(a,b,c,d,e,f);} public void close(){p.closePath();} }
