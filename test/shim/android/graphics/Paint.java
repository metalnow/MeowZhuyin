package android.graphics;
import java.awt.*; import java.awt.font.*;
public class Paint { public static final int ANTI_ALIAS_FLAG=1; public enum Style{FILL,STROKE} public enum Cap{ROUND,BUTT} public enum Join{ROUND} public enum Align{LEFT,CENTER,RIGHT}
 int color=0xFF000000; float size=12, stroke=1; Style style=Style.FILL; Align align=Align.LEFT; boolean bold; static final FontRenderContext F=new FontRenderContext(null,true,true);
 public Paint(int f){} public void setColor(int c){color=c;} public void setStyle(Style s){style=s;} public void setStrokeCap(Cap c){} public void setStrokeJoin(Join j){} public void setStrokeWidth(float w){stroke=w;}
 public void setTypeface(Typeface t){} public void setTextSize(float s){size=s;} public void setTextAlign(Align a){align=a;} public void setFakeBoldText(boolean b){bold=b;}
 static final Font CJK=new Font("Noto Sans CJK TC",0,10), D=new Font("Dialog",0,10);
 TextLayout layout(String s){ java.text.AttributedString a=new java.text.AttributedString(s); int st=bold?Font.BOLD:0; a.addAttribute(TextAttribute.FONT,CJK.deriveFont(st,size)); for(int i=0;i<s.length();i++) if(!CJK.canDisplay(s.codePointAt(i))) a.addAttribute(TextAttribute.FONT,D.deriveFont(st,size),i,i+1); return new TextLayout(a.getIterator(),F);}
 public float measureText(String s){return s.isEmpty()?0:layout(s).getAdvance();} public float ascent(){return -0.93f*size;} public float descent(){return 0.24f*size;} public boolean hasGlyph(String s){return CJK.canDisplayUpTo(s)<0;} }
