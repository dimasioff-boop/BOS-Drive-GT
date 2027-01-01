package com.bosdrive.gt;
import java.util.regex.*;
final class Pids {
 static double read(String response, String pid) {
  String s=response.toUpperCase(java.util.Locale.ROOT);
  int count=pid.equals("0C")?2:1;
  Pattern p=Pattern.compile("41\\s*"+pid+"\\s*([0-9A-F]{2})"+(count==2?"\\s*([0-9A-F]{2})":""));
  Matcher m=p.matcher(s);
  if(!m.find()) return Double.NaN;
  int a=Integer.parseInt(m.group(1),16);
  if(pid.equals("0C")) return (a*256+Integer.parseInt(m.group(2),16))/4.0;
  if(pid.equals("05")) return a-40;
  return Double.NaN;
 }
}
