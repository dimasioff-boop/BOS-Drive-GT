package com.bosdrive.gt;
import android.app.Notification;
import android.media.session.MediaSession;
import android.os.Bundle;
import android.service.notification.*;
import java.util.*;

/** Only reads supported Yandex app notifications. Nothing is stored or transmitted. */
public class NavListener extends NotificationListenerService {
 static final String MUSIC="ru.yandex.music";
 static final Set<String> NAV=new HashSet<>(Arrays.asList("ru.yandex.yandexnavi","ru.yandex.yandexmaps"));
 static final class State {
  final String direction,distance,cameraDistance,cameraKey,detail;
  State(String d,String x,String cd,String ck,String info){direction=d;distance=x;cameraDistance=cd;cameraKey=ck;detail=info;}
 }
 static final class Music {
  final MediaSession.Token token; final String title,artist; final Notification.Action[] actions;
  Music(MediaSession.Token t,String n,String a,Notification.Action[] x){token=t;title=n;artist=a;actions=x;}
 }
 static volatile State state=new State("","","","","Нет уведомлений навигации");
 static volatile Music music;
 static volatile boolean connected=false;
 @Override public void onListenerConnected(){connected=true;refresh();}
 @Override public void onListenerDisconnected(){connected=false;state=new State("","","","","Служба отключена");music=null;}
 private boolean relevant(StatusBarNotification n){return n!=null&&(NAV.contains(n.getPackageName())||MUSIC.equals(n.getPackageName()));}
 @Override public void onNotificationPosted(StatusBarNotification n){if(relevant(n))refresh();}
 @Override public void onNotificationRemoved(StatusBarNotification n){if(relevant(n))refresh();}
 private String get(Bundle e,String key){Object v=e.get(key);return v instanceof CharSequence?v.toString():"";}
 private void refresh(){try{
  StatusBarNotification[] all=getActiveNotifications();String dir="",dist="",cd="",ck="",detail="Нет уведомлений навигации";long navTime=-1,camTime=-1,musicTime=-1;Music latest=null;
  if(all!=null)for(StatusBarNotification n:all){
   if(!relevant(n))continue;Notification notification=n.getNotification();Bundle e=notification.extras;if(e==null)continue;
   if(MUSIC.equals(n.getPackageName())){
    if(n.getPostTime()>=musicTime){Object token=e.get(Notification.EXTRA_MEDIA_SESSION);String title=get(e,Notification.EXTRA_TITLE);
     if(token instanceof MediaSession.Token || !title.isEmpty()){latest=new Music(token instanceof MediaSession.Token?(MediaSession.Token)token:null,title,get(e,Notification.EXTRA_TEXT),notification.actions);musicTime=n.getPostTime();}}
    continue;
   }
   StringBuilder b=new StringBuilder();for(String key:new String[]{Notification.EXTRA_TITLE,Notification.EXTRA_TITLE_BIG,Notification.EXTRA_TEXT,Notification.EXTRA_BIG_TEXT,Notification.EXTRA_SUB_TEXT,Notification.EXTRA_INFO_TEXT,Notification.EXTRA_SUMMARY_TEXT}){String t=get(e,key);if(!t.isEmpty())b.append(t).append('\n');}
   CharSequence[] lines=e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);if(lines!=null)for(CharSequence l:lines)if(l!=null)b.append(l).append('\n');
   String raw=b.toString().trim();detail=raw.isEmpty()?"Уведомление есть, текст недоступен":raw.substring(0,Math.min(240,raw.length()));
   NavParser.Event ev=NavParser.parse(raw);
   if(ev.camera&&n.getPostTime()>=camTime){camTime=n.getPostTime();cd=ev.cameraDistance;ck=n.getKey();}
   if(!ev.direction.isEmpty()&&n.getPostTime()>=navTime){navTime=n.getPostTime();dir=ev.direction;dist=ev.distance;}
  }
  state=new State(dir,dist,cd,ck,detail);music=latest;
 }catch(Exception ignored){state=new State("","","","","Не удалось прочитать уведомления");music=null;}}
}
