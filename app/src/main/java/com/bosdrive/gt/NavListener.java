package com.bosdrive.gt;
import android.app.Notification;
import android.os.Bundle;
import android.service.notification.*;
import java.util.*;
/** Reads only Yandex navigation notifications; no logging or network. */
public class NavListener extends NotificationListenerService {
 static final class State {final String direction, distance, cameraDistance, cameraKey; State(String d,String x,String cd,String ck){direction=d;distance=x;cameraDistance=cd;cameraKey=ck;}}
 static volatile State state=new State("","","","");
 static volatile boolean connected=false;
 private static final Set<String> PACKAGES=new HashSet<>(Arrays.asList("ru.yandex.yandexnavi","ru.yandex.yandexmaps"));
 @Override public void onListenerConnected(){connected=true;refresh();}
 @Override public void onListenerDisconnected(){connected=false;state=new State("","","","");}
 @Override public void onNotificationPosted(StatusBarNotification n){if(PACKAGES.contains(n.getPackageName()))refresh();}
 @Override public void onNotificationRemoved(StatusBarNotification n){if(PACKAGES.contains(n.getPackageName()))refresh();}
 private void refresh(){try{StatusBarNotification[] all=getActiveNotifications();String dir="",dist="",cd="",ck="";long navTime=-1,camTime=-1;
  if(all!=null)for(StatusBarNotification n:all){if(!PACKAGES.contains(n.getPackageName()))continue;Bundle e=n.getNotification().extras;if(e==null)continue;StringBuilder b=new StringBuilder();for(String key:new String[]{Notification.EXTRA_TITLE,Notification.EXTRA_TEXT,Notification.EXTRA_BIG_TEXT,Notification.EXTRA_SUB_TEXT}){CharSequence t=e.getCharSequence(key);if(t!=null)b.append(t).append('\n');}CharSequence[] lines=e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);if(lines!=null)for(CharSequence l:lines)b.append(l).append('\n');
   NavParser.Event ev=NavParser.parse(b.toString());if(ev.camera&&n.getPostTime()>=camTime){camTime=n.getPostTime();cd=ev.distance;ck=n.getKey();}else if(!ev.direction.isEmpty()&&n.getPostTime()>=navTime){navTime=n.getPostTime();dir=ev.direction;dist=ev.distance;}}
  state=new State(dir,dist,cd,ck);
 }catch(Exception ignored){state=new State("","","","");}}
}
