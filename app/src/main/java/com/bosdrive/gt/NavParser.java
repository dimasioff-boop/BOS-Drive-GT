package com.bosdrive.gt;
import java.util.Locale;
import java.util.regex.*;
/** Decode only explicit maneuver/camera text, not route length or ETA. */
final class NavParser {
 static final Pattern DIST=Pattern.compile("(?iu)(?<![\\d.,])(\\d+(?:[.,]\\d+)?)\\s*(км|km|м|m)(?![\\p{L}\\d/])");
 static final Pattern CAMERA=Pattern.compile("(?iu)камер[аыуеой]|фоторадар|speed camera|speed trap");
 static final class Event {final String direction,distance,cameraDistance;final boolean camera;Event(String d,String x,boolean c,String cd){direction=d;distance=x;camera=c;cameraDistance=cd;}}
 private static String distance(String s){Matcher m=DIST.matcher(s);return m.find()?m.group(1).replace('.',',')+" "+(m.group(2).length()==2?"км":"м"):"";}
 private static String direction(String s){
  if(s.contains("разворот")||s.contains("разверн")||s.contains("u-turn"))return "uturn";
  if(s.contains("кругов")||s.contains("roundabout"))return "circle";
  if(s.contains("налево")||s.contains("влево")||s.contains("левый поворот")||s.contains("turn left")||s.contains("↰")||s.contains("←"))return "left";
  if(s.contains("направо")||s.contains("вправо")||s.contains("правый поворот")||s.contains("turn right")||s.contains("↱")||s.contains("→"))return "right";
  if(s.contains("прямо")||s.contains("straight"))return "straight";
  if(s.contains("съезд")||s.contains("exit"))return "exit";
  return "";
 }
 static Event parse(String text){String[] lines=text.toLowerCase(Locale.ROOT).split("[\\n;]");String dir="",dist="",cd="";boolean camera=false;
  for(int i=0;i<lines.length;i++){String s=lines[i].trim();if(s.isEmpty())continue;boolean cam=CAMERA.matcher(s).find();String d=direction(s);
   if(cam){camera=true;String x=distance(s);if(!x.isEmpty())cd=x;}
   if(!d.isEmpty()&&!cam&&dir.isEmpty()){dir=d;dist=distance(s);
    if(dist.isEmpty()&&i>0&&DIST.matcher(lines[i-1].trim()).matches())dist=distance(lines[i-1]);
    if(dist.isEmpty()&&i+1<lines.length&&DIST.matcher(lines[i+1].trim()).matches())dist=distance(lines[i+1]);}
  }
  return new Event(dir,dir.isEmpty()&&camera?cd:dist,camera,cd);
 }
}
