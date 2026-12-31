package android.graphics;
import java.awt.*; import java.awt.geom.*; import java.util.*;
public class Canvas { Graphics2D g; final ArrayDeque<Graphics2D> st=new ArrayDeque<>(); final int w,h;
 public Canvas(Graphics2D g,int w,int h){this.g=g;this.w=w;this.h=h;} public void save(){st.push(g);g=(Graphics2D)g.create();} public void restore(){g.dispose();g=st.pop();}
 public void translate(float x,float y){g.translate(x,y);} public void rotate(float a){g.rotate(Math.toRadians(a));}
 public boolean clipRect(float a,float b,float c,float d){g.clip(new Rectangle2D.Float(a,b,c-a,d-b));return true;} public boolean clipPath(Path p){g.clip(p.p);return true;}
 public void drawColor(int c){g.setColor(new Color(c,true));g.fillRect(0,0,w,h);}
 void sh(Shape s,Paint p){g.setColor(new Color(p.color,true)); if(p.style==Paint.Style.STROKE){g.setStroke(new BasicStroke(p.stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(s);} else g.fill(s);}
 public void drawPath(Path q,Paint p){sh(q.p,p);} public void drawOval(RectF r,Paint p){sh(new Ellipse2D.Float(r.left,r.top,r.width(),r.height()),p);} public void drawCircle(float x,float y,float r,Paint p){sh(new Ellipse2D.Float(x-r,y-r,2*r,2*r),p);}
 public void drawLine(float a,float b,float c,float d,Paint p){sh(new Line2D.Float(a,b,c,d),p2(p));} Paint p2(Paint p){return p;}
 public void drawRoundRect(RectF r,float a,float b,Paint p){sh(new RoundRectangle2D.Float(r.left,r.top,r.width(),r.height(),2*a,2*b),p);}
 public void drawArc(RectF r,float s,float e,boolean c,Paint p){sh(new Arc2D.Float(r.left,r.top,r.width(),r.height(),-s,-e,c?Arc2D.PIE:Arc2D.OPEN),p);}
 public void drawText(String s,float x,float y,Paint p){if(s.isEmpty())return; float m=p.measureText(s); if(p.align==Paint.Align.CENTER)x-=m/2; if(p.align==Paint.Align.RIGHT)x-=m; g.setColor(new Color(p.color,true)); p.layout(s).draw(g,x,y);} }
