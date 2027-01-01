package com.bosdrive.gt;
import java.util.regex.*;
final class Pids {
 static double read(String response, String pid) {
  String s=response.toUpperCase(java.util.Locale.ROOT);
  int count=(pid.equals("0C")||pid.equals("42")||pid.equals("5E"))?2:1;
  Pattern p=Pattern.compile("41\\s*"+pid+"\\s*([0-9A-F]{2})"+(count==2?"\\s*([0-9A-F]{2})":""));
  Matcher m=p.matcher(s);
  if(!m.find()) return Double.NaN;
  int a=Integer.parseInt(m.group(1),16);
  if(pid.equals("0C")) return (a*256+Integer.parseInt(m.group(2),16))/4.0;
  if(pid.equals("05")) return a-40;
  if(pid.equals("04")) return a*100.0/255;
  if(pid.equals("42")) return (a*256+Integer.parseInt(m.group(2),16))/1000.0;
  if(pid.equals("5E")) return (a*256+Integer.parseInt(m.group(2),16))*0.05;
  return Double.NaN;
 }
 static boolean supported(String response,int base,int pid){
  if(pid<=base||pid>base+32)return false;
  Matcher m=Pattern.compile("41\\s*"+String.format(java.util.Locale.ROOT,"%02X",base)+"\\s*([0-9A-F]{2})\\s*([0-9A-F]{2})\\s*([0-9A-F]{2})\\s*([0-9A-F]{2})").matcher(response.toUpperCase(java.util.Locale.ROOT));
  if(!m.find())return false;
  long mask=0;for(int i=1;i<=4;i++)mask=(mask<<8)|Integer.parseInt(m.group(i),16);
  return (mask&(1L<<(32-(pid-base))))!=0;
 }
}
