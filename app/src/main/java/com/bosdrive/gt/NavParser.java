package com.bosdrive.gt;
import java.util.Locale;
import java.util.regex.*;
/** Conservative text-only decoder: unsupported notification formats remain unknown. */
final class NavParser {
 static final Pattern DIST=Pattern.compile("(?iu)(?<![\\d.,])(\\d+(?:[.,]\\d+)?)\\s*(км|km|м|m)(?![\\p{L}\\d/])");
 static final class Event {final String direction,distance;final boolean camera;Event(String d,String x,boolean c){direction=d;distance=x;camera=c;}}
 static Event parse(String text){String s=text.toLowerCase(Locale.ROOT);boolean camera=s.matches("(?s).*(камер[аыуеой]|фоторадар|speed camera|speed trap).*" );String dir="";
  if(!camera){if(s.contains("разворот")||s.contains("u-turn"))dir="uturn";else if(s.contains("кругов")||s.contains("roundabout"))dir="circle";else if(s.contains("налево")||s.contains("влево")||s.contains("turn left")||s.contains("↰")||s.contains("←"))dir="left";else if(s.contains("направо")||s.contains("вправо")||s.contains("turn right")||s.contains("↱")||s.contains("→"))dir="right";else if(s.contains("прямо")||s.contains("straight"))dir="straight";else if(s.contains("съезд")||s.contains("exit"))dir="exit";}
  Matcher m=DIST.matcher(s);String dist="";if(m.find())dist=m.group(1).replace('.',',')+" "+(m.group(2).length()==2?"км":"м");
  return new Event(dir,dist,camera);
 }
}
