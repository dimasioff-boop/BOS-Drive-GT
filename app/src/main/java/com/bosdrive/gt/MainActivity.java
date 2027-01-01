package com.bosdrive.gt;
import android.Manifest;import android.app.*;import android.os.*;import android.content.*;import android.content.pm.*;import android.graphics.*;import android.location.*;import android.bluetooth.*;import android.speech.tts.TextToSpeech;import android.view.*;import android.widget.*;import java.util.*;import java.io.*;
public class MainActivity extends Activity implements LocationListener {
 private android.content.SharedPreferences prefs; private LocationManager gps; private TextToSpeech tts; private boolean voiceReady,active,above; private long lastGps, lastObd,lastWarning,lastRestore; private double speed=Double.NaN,rpm=Double.NaN,temp=Double.NaN,load=Double.NaN,volts=Double.NaN,fuel=Double.NaN; private int limit; private String obdState="OBD отключён"; private Obd obd; private UsbObd usb; private TextView obdDetail; private int session; private Dash dash; private FrameLayout root; private LinearLayout alert; private ImageView portrait; private Bitmap photo; private boolean voice; private final Trip trip=new Trip(); private int theme,scaleMax,brightness; private boolean smooth,night; private final ThermalAlert thermal=new ThermalAlert(); private int heatLimit; private boolean cameraSound,cameraEnabled,accel; private String lastCamera=""; private android.media.session.MediaController media; private LinearLayout music; private TextView trackTitle,trackArtist,integrationStatus; private final MediaButton[] mediaButtons=new MediaButton[3]; private int page; private boolean notificationAllowed;  private android.media.ToneGenerator tone;  private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable tick=new Runnable(){public void run(){if(!active)return;long now=SystemClock.elapsedRealtime();if(now-lastGps>3500){speed=Double.NaN;above=false;trip.gap();hideAlert();} if(now-lastObd>6500){rpm=temp=load=volts=fuel=Double.NaN;}
  if(usb.selected()) usb.check(Double.isFinite(speed)&&speed<=5);
  else if(obd==null&&now-lastRestore>5000){lastRestore=now;restoreObd();} if(thermal.update(temp,heatLimit)){try{if(tone==null)tone=new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC,45);tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP2,250);}catch(Exception ignored){}} updateMedia();NavListener.State nav=NavListener.state;String key=cameraEnabled?nav.cameraKey:"";if(!key.isEmpty()&&!key.equals(lastCamera)&&cameraSound){try{if(tone==null)tone=new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC,45);tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP,140);}catch(Exception ignored){}}lastCamera=key;dash.invalidate();h.postDelayed(this,250);}};
 private boolean hasNotificationAccess(){
  ComponentName target=new ComponentName(this,NavListener.class);
  if(Build.VERSION.SDK_INT>=27){try{return getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(target);}catch(Exception ignored){}}
  String enabled=android.provider.Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
  if(enabled!=null)for(String s:enabled.split(":"))if(target.equals(ComponentName.unflattenFromString(s)))return true;return false;
 }
 private boolean installed(String pkg){try{getPackageManager().getPackageInfo(pkg,0);return true;}catch(Exception e){return false;}}
 private String metadata(android.media.MediaMetadata m,String...keys){if(m!=null)for(String k:keys){CharSequence v=m.getText(k);if(v!=null&&v.length()>0)return v.toString();}return "";}
 private boolean playing(android.media.session.MediaController c){if(c==null)return false;android.media.session.PlaybackState s=c.getPlaybackState();return s!=null&&(s.getState()==android.media.session.PlaybackState.STATE_PLAYING||s.getState()==android.media.session.PlaybackState.STATE_BUFFERING);}
 private void setLabel(TextView view,String value){if(!value.contentEquals(view.getText()))view.setText(value);}
 private void updateMedia(){
  boolean access=hasNotificationAccess();notificationAllowed=access;android.media.session.MediaController chosen=null;
  NavListener.Music notification=access&&NavListener.connected?NavListener.music:null;
  if(access)try{
   android.media.session.MediaSessionManager manager=getSystemService(android.media.session.MediaSessionManager.class);
   for(android.media.session.MediaController candidate:manager.getActiveSessions(new ComponentName(this,NavListener.class))){
    if(!NavListener.MUSIC.equals(candidate.getPackageName()))continue;
    if(chosen==null||playing(candidate)&&!playing(chosen))chosen=candidate;
   }
   if(chosen==null&&notification!=null&&notification.token!=null){android.media.session.MediaController c=new android.media.session.MediaController(this,notification.token);if(NavListener.MUSIC.equals(c.getPackageName()))chosen=c;}
  }catch(Exception ignored){}
  media=chosen;boolean isPlaying=false;String title="",artist="";
  if(chosen!=null)try{
   android.media.MediaMetadata m=chosen.getMetadata();title=metadata(m,android.media.MediaMetadata.METADATA_KEY_TITLE,android.media.MediaMetadata.METADATA_KEY_DISPLAY_TITLE);artist=metadata(m,android.media.MediaMetadata.METADATA_KEY_ARTIST,android.media.MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);isPlaying=playing(chosen);
  }catch(Exception ignored){}
  if(title.isEmpty()&&notification!=null){title=notification.title;artist=notification.artist;}
  if(chosen==null&&notification!=null&&findMusicAction(notification,1,"pause")!=null)isPlaying=true;
  boolean ready=chosen!=null||notification!=null;
  String status=!access?"Разрешить доступ к уведомлениям":ready?(artist.isEmpty()?"Яндекс Музыка":artist):"Открой Яндекс Музыку и включи трек";
  setLabel(trackTitle,title.isEmpty()?"Яндекс Музыка":title);setLabel(trackArtist,status);
  for(int i=0;i<3;i++){boolean actionable=chosen!=null||(notification!=null&&findMusicAction(notification,i,isPlaying?"pause":"play")!=null);mediaButtons[i].setEnabled(actionable);mediaButtons[i].setAlpha(actionable?1f:.38f);}
  mediaButtons[1].setPlaying(isPlaying);
  if(integrationStatus!=null)setLabel(integrationStatus,integrationInfo());
 }
 private Notification.Action findMusicAction(NavListener.Music n,int action,String toggle){
  if(n==null||n.actions==null)return null;
  for(Notification.Action a:n.actions){if(a==null||a.actionIntent==null||a.title==null)continue;String s=a.title.toString().toLowerCase(Locale.ROOT);
   boolean match= action==0?(s.contains("предыдущ")||s.contains("previous")):action==2?(s.contains("следующ")||s.contains("next")):toggle.equals("pause")?(s.contains("пауз")||s.contains("pause")):(s.contains("воспроиз")||s.contains("play")||s.contains("продолж"));
   if(match)return a;
  }return null;
 }
 private void mediaAction(int action){try{
  if(!hasNotificationAccess())return;
  if(media!=null){android.media.session.MediaController.TransportControls c=media.getTransportControls();if(action==0)c.skipToPrevious();else if(action==1){if(playing(media))c.pause();else c.play();}else c.skipToNext();return;}
  Notification.Action a=findMusicAction(NavListener.music,action,mediaButtons[1].isPlaying?"pause":"play");if(a!=null)a.actionIntent.send();
 }catch(Exception ignored){}}
 private void openMusic(){try{Intent i=getPackageManager().getLaunchIntentForPackage(NavListener.MUSIC);if(i!=null){startActivity(i);return;}}catch(Exception ignored){}Toast.makeText(this,"Установи Яндекс Музыку",0).show();}
 private String integrationInfo(){
  boolean allowed=hasNotificationAccess();NavListener.State nav=NavListener.state;
  return "Доступ: "+(allowed?(NavListener.connected?"разрешён, служба работает":"разрешён, ожидаем службу"):"не разрешён")+"\nЯндекс Музыка: "+(!installed(NavListener.MUSIC)?"не установлена":media!=null?"медиасессия подключена":allowed&&NavListener.music!=null?"уведомление получено":"нет медиасессии")+"\nЯндекс Навигатор / Карты: "+(!installed("ru.yandex.yandexnavi")&&!installed("ru.yandex.yandexmaps")?"не установлены":!allowed?"выдай доступ":!NavListener.connected?"ожидание службы":!nav.direction.isEmpty()?"манёвр получен":!nav.cameraKey.isEmpty()?"камера получена":"нет распознанного манёвра")+"\n"+(allowed&&NavListener.connected?nav.detail:"");
 }
 private class MediaButton extends View {
  final int action;boolean isPlaying;final Paint brush=new Paint(3);
  MediaButton(int a){super(MainActivity.this);action=a;setFocusable(true);setClickable(true);setContentDescription(a==0?"Предыдущий трек":a==2?"Следующий трек":"Воспроизвести");setOnClickListener(v->mediaAction(action));}
  void setPlaying(boolean v){if(v!=isPlaying){isPlaying=v;setContentDescription(v?"Пауза":"Воспроизвести");invalidate();}}
  @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float d=Math.min(getWidth(),getHeight());canvas.save();canvas.translate(getWidth()/2f,getHeight()/2f);canvas.scale(d/48,d/48);
   brush.setStyle(Paint.Style.FILL);brush.setColor(action==1?0xff5e7ee8:0xff202b3b);canvas.drawRoundRect(-21,-21,21,21,13,13,brush);brush.setColor(0xfff4f7ff);
   if(action==1&&isPlaying){canvas.drawRoundRect(-8,-10,-3,10,1,1,brush);canvas.drawRoundRect(3,-10,8,10,1,1,brush);}
   else{if(action==0)canvas.scale(-1,1);Path triangle=new Path();triangle.moveTo(-7,-10);triangle.lineTo(9,0);triangle.lineTo(-7,10);triangle.close();canvas.drawPath(triangle,brush);if(action!=1)canvas.drawRoundRect(11,-10,14,10,1,1,brush);}
   canvas.restore();}
 }
 private void buildMusic(LinearLayout body){
  music=new LinearLayout(this);music.setOrientation(0);music.setGravity(Gravity.CENTER_VERTICAL);music.setPadding(dp(16),dp(3),dp(16),dp(3));music.setBackgroundColor(0xff111a28);
  LinearLayout words=new LinearLayout(this);words.setOrientation(1);words.setGravity(Gravity.CENTER_VERTICAL);trackTitle=new TextView(this);trackTitle.setTextColor(0xfff0f3fa);trackTitle.setTextSize(15);trackTitle.setTypeface(null,Typeface.BOLD);trackTitle.setSingleLine();trackTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);trackArtist=new TextView(this);trackArtist.setTextColor(0xffa4b2c7);trackArtist.setTextSize(11);trackArtist.setSingleLine();trackArtist.setEllipsize(android.text.TextUtils.TruncateAt.END);
  words.addView(trackTitle);words.addView(trackArtist);music.addView(words,new LinearLayout.LayoutParams(0,-1,1));words.setOnClickListener(v->{if(!hasNotificationAccess())notificationAccess();else openMusic();});
  for(int i=0;i<3;i++){mediaButtons[i]=new MediaButton(i);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(54),dp(48));lp.leftMargin=dp(4);music.addView(mediaButtons[i],lp);}
  body.addView(music,new LinearLayout.LayoutParams(-1,dp(54)));
 }
 private void navigation(){try{Intent i=getPackageManager().getLaunchIntentForPackage("ru.yandex.yandexnavi");if(i==null)i=getPackageManager().getLaunchIntentForPackage("ru.yandex.yandexmaps");if(i!=null)startActivity(i);else Toast.makeText(this,"Установи Яндекс Навигатор",0).show();}catch(Exception ignored){}}
 private void notificationAccess(){try{startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}catch(Exception e){Toast.makeText(this,"Настройки доступа недоступны",0).show();}}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);getWindow().getDecorView().setSystemUiVisibility(5894);prefs=getSharedPreferences("drive",0);
  usb=new UsbObd(this,prefs,this::onObdReading);
  limit=prefs.getInt("limit",90);voice=prefs.getBoolean("voice",true);theme=Math.max(0,Math.min(4,prefs.getInt("theme",2)));scaleMax=prefs.getInt("scaleMax",240);if(scaleMax!=200&&scaleMax!=240&&scaleMax!=260&&scaleMax!=300)scaleMax=240;brightness=Math.max(20,Math.min(100,prefs.getInt("brightness",100)));smooth=prefs.getBoolean("smooth",true);night=prefs.getBoolean("night",false);heatLimit=Math.max(90,Math.min(120,prefs.getInt("heatLimit",105)));applyBrightness();cameraSound=prefs.getBoolean("cameraSound",true);cameraEnabled=prefs.getBoolean("cameraEnabled",true);page=Math.max(0,Math.min(3,prefs.getInt("panelPage",0)));accel=true;trip.mode(true);trip.best=Double.longBitsToDouble(prefs.getLong("best",Double.doubleToLongBits(Double.NaN)));photo=BitmapFactory.decodeFile(new File(getFilesDir(),"friend.jpg").getPath());gps=(LocationManager)getSystemService(LOCATION_SERVICE);tts=new TextToSpeech(this,status->{if(status==TextToSpeech.SUCCESS){int result=tts.setLanguage(new Locale("ru","RU"));voiceReady=result>=TextToSpeech.LANG_AVAILABLE;}});
  root=new FrameLayout(this);root.setBackgroundColor(Color.rgb(8,11,16));LinearLayout body=new LinearLayout(this);body.setOrientation(1);dash=new Dash(this);body.addView(dash,new LinearLayout.LayoutParams(-1,0,1));buildMusic(body);LinearLayout bar=new LinearLayout(this);for(String label:new String[]{"Навигация","Музыка","Приложения","OBD-II","Настройки"}){Button button=new Button(this);button.setText(label);button.setAllCaps(false);button.setTextSize(13);button.setTextColor(0xffccd7e8);android.graphics.drawable.GradientDrawable tile=new android.graphics.drawable.GradientDrawable();tile.setColor(0xff1a2433);tile.setCornerRadius(dp(9));button.setBackground(tile);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(43),1);bp.setMargins(dp(3),dp(3),dp(3),dp(3));bar.addView(button,bp);button.setOnClickListener(v->{if(label.equals("OBD-II"))chooseObd();else if(label.equals("Настройки"))settings();else if(label.equals("Навигация"))navigation();else if(label.equals("Музыка"))openMusic();else apps();});}body.addView(bar);root.addView(body,new FrameLayout.LayoutParams(-1,-1));
  alert=new LinearLayout(this);alert.setOrientation(1);alert.setGravity(Gravity.CENTER);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(0xF0221016);bg.setCornerRadius(18);bg.setStroke(3,0xffff5656);alert.setBackground(bg);alert.setPadding(dp(12),dp(8),dp(12),dp(8));portrait=new ImageView(this);portrait.setScaleType(ImageView.ScaleType.CENTER_CROP);alert.addView(portrait,new LinearLayout.LayoutParams(dp(96),dp(78)));TextView warning=new TextView(this);warning.setText("НЕ ГОНИ!");warning.setTextColor(0xffff6666);warning.setTextSize(24);warning.setTypeface(null,1);alert.addView(warning);FrameLayout.LayoutParams ap=new FrameLayout.LayoutParams(dp(190),-2,Gravity.TOP|Gravity.LEFT);ap.topMargin=dp(8);ap.leftMargin=dp(16);root.addView(alert,ap);alert.setVisibility(View.GONE);setContentView(root);
 }
 private void applyBrightness(){WindowManager.LayoutParams a=getWindow().getAttributes();a.screenBrightness=night?Math.min(brightness,35)/100f:brightness/100f;getWindow().setAttributes(a);}
 private void section(LinearLayout l,String title){TextView t=new TextView(this);t.setText(title);t.setTextSize(15);t.setTextColor(0xff85c9f8);t.setPadding(0,dp(14),0,dp(5));l.addView(t);}
 private CheckBox option(LinearLayout l,String label,boolean checked){CheckBox b=new CheckBox(this);b.setText(label);b.setChecked(checked);l.addView(b);return b;}
 private Spinner choices(LinearLayout l,String label,String[] values,int index){TextView t=new TextView(this);t.setText(label);l.addView(t);Spinner b=new Spinner(this);b.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,values));b.setSelection(index);l.addView(b);return b;}
 private View scroll(View v){ScrollView sc=new ScrollView(this);sc.addView(v);return sc;}
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 @Override protected void onResume(){super.onResume();active=true;usb.resume();if(hasNotificationAccess()&&!NavListener.connected)android.service.notification.NotificationListenerService.requestRebind(new ComponentName(this,NavListener.class));startGps();restoreObd();h.removeCallbacks(tick);h.post(tick);}
 @Override protected void onPause(){super.onPause();active=false;usb.pause();h.removeCallbacks(tick);gps.removeUpdates(this);speed=Double.NaN;above=false;trip.gap();hideAlert();if(tts!=null)tts.stop();}
 @Override protected void onStop(){usb.background();super.onStop();}
 @Override protected void onDestroy(){usb.destroy();disconnect();if(tone!=null)tone.release();if(tts!=null)tts.shutdown();super.onDestroy();}
 private void startGps(){if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){if(!prefs.getBoolean("gpsAsked",false)){prefs.edit().putBoolean("gpsAsked",true).apply();requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},10);}return;}try{gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,500,0,this);}catch(Exception e){}}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==10&&checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)startGps();if(r==11&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)chooseBluetooth();}
 @Override public void onLocationChanged(Location l){if(!active||!l.hasSpeed()||l.isFromMockProvider()|| (l.hasAccuracy()&&l.getAccuracy()>60))return;long age=SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos();if(age>3500000000L)return;lastGps=SystemClock.elapsedRealtime();speed=Math.max(0,l.getSpeed()*3.6);double oldBest=trip.best;trip.sample(l.getElapsedRealtimeNanos()/1000000,speed);trip.fuelSample(l.getElapsedRealtimeNanos()/1000000,fuel,speed);if(Double.compare(oldBest,trip.best)!=0)prefs.edit().putLong("best",Double.doubleToLongBits(trip.best)).apply();if(speed>limit){if(!above && (lastWarning==0||lastGps-lastWarning>10000)){lastWarning=lastGps;showAlert(true);}above=true;}else if(speed<=limit-3){above=false;}dash.invalidate();}
 @Override public void onProviderDisabled(String p){speed=Double.NaN;above=false;hideAlert();} @Override public void onProviderEnabled(String p){} @Override public void onStatusChanged(String p,int s,Bundle b){}
 private void showAlert(boolean speak){portrait.setImageBitmap(photo);portrait.setVisibility(photo==null?View.GONE:View.VISIBLE);alert.animate().cancel();alert.setAlpha(0f);alert.setTranslationY(-dp(20));alert.setVisibility(View.VISIBLE);alert.animate().alpha(1).translationY(0).setDuration(250).start();h.removeCallbacks(hide);h.postDelayed(hide,2500);if(speak&&voice&&voiceReady)tts.speak("Не гони!",TextToSpeech.QUEUE_FLUSH,null,"slow");}
 private final Runnable hide=()->hideAlert(); private void hideAlert(){h.removeCallbacks(hide);if(alert!=null){alert.animate().cancel();alert.setVisibility(View.GONE);}}
 private void settings(){if(active&&Double.isFinite(speed)&&speed>5){Toast.makeText(this,"Настройки только на стоянке",0).show();return;}LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(dp(20),dp(8),dp(20),dp(8));section(l,"СКОРОСТЬ И ПРЕДУПРЕЖДЕНИЯ");EditText n=new EditText(this);n.setInputType(2);n.setText(""+limit);n.setHint("Лимит км/ч (20–200)");l.addView(n);CheckBox v=new CheckBox(this);v.setText("Голос «Не гони»");v.setChecked(voice);l.addView(v);section(l,"ДИЗАЙН И ЭКРАН");Spinner styles=choices(l,"Тема",new String[]{"Retro","90's","Sport GT","Modern Premium","Digital Future"},theme);int[] maxima={200,240,260,300};Spinner maxChoice=choices(l,"Шкала спидометра",new String[]{"200 км/ч","240 км/ч","260 км/ч","300 км/ч"},scaleMax==200?0:scaleMax==260?2:scaleMax==300?3:1);CheckBox animation=option(l,"Плавные стрелки",smooth);CheckBox dark=option(l,"Ночной режим (приглушённая яркость)",night);TextView light=new TextView(this);light.setText("Яркость: "+brightness+"%");l.addView(light);SeekBar brightnessBar=new SeekBar(this);brightnessBar.setMax(80);brightnessBar.setProgress(brightness-20);l.addView(brightnessBar);brightnessBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean user){light.setText("Яркость: "+(v+20)+"%");}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});section(l,"ДВИГАТЕЛЬ И OBD-II");TextView status=new TextView(this);status.setText(usb.selected()?usb.details():obdState);l.addView(status);int[] heatValues={95,100,105,110,115,120};int heatIndex=2;for(int i=0;i<heatValues.length;i++)if(heatValues[i]==heatLimit)heatIndex=i;Spinner heat=choices(l,"Порог предупреждения ОЖ (уточни норму своего двигателя)",new String[]{"95 °C","100 °C","105 °C","110 °C","115 °C","120 °C"},heatIndex);section(l,"ИНТЕГРАЦИЯ С ПРИЛОЖЕНИЯМИ");TextView info=new TextView(this);info.setText(integrationInfo());l.addView(info);integrationStatus=info;Button openNav=new Button(this);openNav.setText("Открыть Яндекс Навигатор");l.addView(openNav);openNav.setOnClickListener(w->navigation());Button openAudio=new Button(this);openAudio.setText("Открыть Яндекс Музыку");l.addView(openAudio);openAudio.setOnClickListener(w->openMusic());section(l,"НАВИГАЦИЯ И КАМЕРЫ");CheckBox ce=new CheckBox(this);ce.setText("Предупреждения о камерах");ce.setChecked(cameraEnabled);l.addView(ce);CheckBox cs=new CheckBox(this);cs.setText("Звуковой сигнал камеры");cs.setChecked(cameraSound);l.addView(cs);Button access=new Button(this);access.setText("Доступ к уведомлениям (Яндекс / музыка)");l.addView(access);access.setOnClickListener(w->notificationAccess());section(l,"ПОЕЗДКА");TextView summary=new TextView(this);summary.setText(String.format(Locale.US,"Дистанция: %.2f км · Время GPS: %.0f мин\nЛучший 0–100: %s",trip.km,trip.seconds/60,Double.isFinite(trip.best)?String.format(Locale.US,"%.2f сек",trip.best):"—"));l.addView(summary);Button reset=new Button(this);reset.setText("Сброс средней скорости и замера");l.addView(reset);reset.setOnClickListener(w->{trip.reset();trip.mode(accel);summary.setText("Текущая поездка сброшена. Лучший результат сохранён.");dash.invalidate();});section(l,"ПЕРСОНАЛИЗАЦИЯ");Button pic=new Button(this);pic.setText("Выбрать фото друга");l.addView(pic);pic.setOnClickListener(w->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,20);}catch(Exception e){Toast.makeText(this,"Нет выбора файлов",0).show();}});Button test=new Button(this);test.setText("Проверить предупреждение");l.addView(test);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("BOS Drive GT 2.0 · Alpha 3 USB").setView(scroll(l)).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).create();test.setOnClickListener(w->{dialog.dismiss();showAlert(true);});dialog.setOnShowListener(w->dialog.getButton(-1).setOnClickListener(z->{try{int x=Integer.parseInt(n.getText().toString());if(x<20||x>200)throw new Exception();limit=x;voice=v.isChecked();theme=styles.getSelectedItemPosition();scaleMax=maxima[maxChoice.getSelectedItemPosition()];smooth=animation.isChecked();night=dark.isChecked();brightness=brightnessBar.getProgress()+20;heatLimit=heatValues[heat.getSelectedItemPosition()];applyBrightness();cameraEnabled=ce.isChecked();cameraSound=cs.isChecked();above=false;prefs.edit().putInt("limit",limit).putBoolean("voice",voice).putInt("theme",theme).putInt("scaleMax",scaleMax).putBoolean("smooth",smooth).putBoolean("night",night).putInt("brightness",brightness).putInt("heatLimit",heatLimit).putBoolean("cameraEnabled",cameraEnabled).putBoolean("cameraSound",cameraSound).apply();dash.invalidate();dialog.dismiss();}catch(Exception e){n.setError("От 20 до 200");}}));dialog.setOnDismissListener(w->{if(integrationStatus==info)integrationStatus=null;});dialog.show();}
 @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r!=20||c!=RESULT_OK||d==null||d.getData()==null)return;try{BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(d.getData())){BitmapFactory.decodeStream(in,null,opt);}opt.inSampleSize=1;while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>1024)opt.inSampleSize*=2;opt.inJustDecodeBounds=false;try(InputStream in=getContentResolver().openInputStream(d.getData())){photo=BitmapFactory.decodeStream(in,null,opt);}if(photo==null)throw new IOException();try(FileOutputStream o=openFileOutput("friend.jpg",MODE_PRIVATE)){photo.compress(Bitmap.CompressFormat.JPEG,90,o);}}catch(Exception e){Toast.makeText(this,"Не удалось открыть фото",0).show();}}
 private void disconnect(){session++;if(obd!=null)obd.close();obd=null;rpm=temp=load=volts=fuel=Double.NaN;obdState="OBD отключён";}
 private void onObdReading(double r,double t,double l,double v,double f,String s) {
  rpm=r;
  temp=t;load=l;volts=v;fuel=f;
  obdState=s;
  if(obdDetail!=null) obdDetail.setText(usb.selected()?usb.details():s);
  lastObd=SystemClock.elapsedRealtime();
  dash.invalidate();
 }
 private void connectObd(BluetoothDevice device) {
  usb.stop();
  disconnect();
  final int id=session;
  obd=new Obd((r,t,l,v,f,s)->runOnUiThread(()->{
   if(id==session) onObdReading(r,t,l,v,f,s);
  }));
  obd.start(device);
 }
 private void forgetObd() {
  usb.stop();
  disconnect();
  prefs.edit().remove("obd_address").remove("obd_transport").remove("usb_serial")
    .remove("usb_vid").remove("usb_pid").remove("usb_port").remove("usb_rate").apply();
  dash.invalidate();
 }
 private void chooseObd() {
  if(Double.isFinite(speed)&&speed>5) {
   Toast.makeText(this,"Подключение только на стоянке",Toast.LENGTH_SHORT).show();
   return;
  }
  LinearLayout form=new LinearLayout(this);
  form.setOrientation(LinearLayout.VERTICAL);
  form.setPadding(dp(16),dp(10),dp(16),dp(8));
  TextView info=new TextView(this);
  info.setText(usb.selected() ? usb.details() : obdState);
  info.setPadding(dp(6),0,dp(6),dp(10));
  form.addView(info);
  obdDetail=info;
  AlertDialog menu=new AlertDialog.Builder(this).setTitle("Адаптер OBD-II")
   .setView(scroll(form)).setNegativeButton("Закрыть",null).create();
  menu.setOnDismissListener(d->{ if(obdDetail==info) obdDetail=null; });
  String[] labels={"USB · ELM327","Bluetooth · ELM327","Отключить и забыть"};
  for(int n=0;n<labels.length;n++) {
   int choice=n;
   Button b=new Button(this);
   b.setText(labels[n]);
   b.setAllCaps(false);
   form.addView(b);
   b.setOnClickListener(v->{
    menu.dismiss();
    if(Double.isFinite(speed)&&speed>5)return;
    if(choice==0) usb.choose(this::disconnect);
    else if(choice==1) chooseBluetooth();
    else forgetObd();
   });
  }
  menu.show();
 }
 private void restoreObd(){
  if(usb.selected()) { usb.check(false); return; }
  if(obd!=null)return;String address=prefs.getString("obd_address",null);if(address==null)return;if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)return;try{BluetoothManager bm=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);BluetoothAdapter ba=bm==null?null:bm.getAdapter();if(ba==null)return;for(BluetoothDevice d:ba.getBondedDevices()){if(address.equals(d.getAddress())){connectObd(d);return;}}}catch(Exception ignored){}}
 private void chooseBluetooth(){if(Double.isFinite(speed)&&speed>5)return;if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},11);return;}try{BluetoothManager bm=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);BluetoothAdapter ba=bm==null?null:bm.getAdapter();if(ba==null||!ba.isEnabled()){new AlertDialog.Builder(this).setMessage("Включи Bluetooth и сопряги ELM327 в настройках Android.").setPositiveButton("Bluetooth",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))).setNegativeButton("Закрыть",null).show();return;}ArrayList<BluetoothDevice> devices=new ArrayList<>(ba.getBondedDevices());String[] names=new String[devices.size()];for(int i=0;i<names.length;i++)names[i]=devices.get(i).getName()+" · "+devices.get(i).getAddress();new AlertDialog.Builder(this).setTitle("Сопряжённые OBD-адаптеры").setItems(names,(d,w)->{BluetoothDevice device=devices.get(w);prefs.edit().putString("obd_transport","bt").putString("obd_address",device.getAddress()).apply();connectObd(device);}).setNeutralButton("Сопряжение",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))).setNegativeButton("Отмена",null).show();}catch(Exception e){Toast.makeText(this,"Bluetooth недоступен",0).show();}}
 private void apps(){if(Double.isFinite(speed)&&speed>5)return;Intent q=new Intent(Intent.ACTION_MAIN);q.addCategory(Intent.CATEGORY_LAUNCHER);List<ResolveInfo> a=getPackageManager().queryIntentActivities(q,0);a.removeIf(x->x.activityInfo.packageName.equals(getPackageName()));a.sort(Comparator.comparing(x->x.loadLabel(getPackageManager()).toString()));String[] labels=new String[a.size()];for(int i=0;i<a.size();i++)labels[i]=a.get(i).loadLabel(getPackageManager()).toString();new AlertDialog.Builder(this).setTitle("Приложения").setItems(labels,(d,w)->{ResolveInfo x=a.get(w);try{startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(x.activityInfo.packageName,x.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(Exception e){Toast.makeText(this,"Не удалось запустить",0).show();}}).show();}
 private class Dash extends View {
 Paint p=new Paint(3);float fit,ox,oy;float shownSpeed=0,shownRpm=0;boolean firstSpeed=true,firstRpm=true;long lastFrame=0;
 Dash(Context c){super(c);setContentDescription("Приборы. Центральное табло: динамика, расход, двигатель, поездка");}
 final int[] backgrounds={0xff241c14,0xff08120e,0xff080d15,0xff101923,0xff06101b}, faces={0xffe6d3a6,0xff14231c,0xff182336,0xff253a4a,0xff11283b}, inks={0xff392a1d,0xff92f5a1,0xffe6edf7,0xffedf4ff,0xff74eaff}, accents={0xffb64024,0xff95ed8b,0xff7298ff,0xff84e4cf,0xff3ce8ff};
 void text(Canvas c,String s,float x,float y,float size,int color){p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create(theme==0?"serif":theme==1||theme==4?"monospace":"sans-serif-condensed",Typeface.NORMAL));p.setTextSize(size);c.drawText(s,x,y,p);}
 void line(Canvas c,float x,float y,float a,float r1,float r2,int color,float width){double t=Math.toRadians(a);p.setColor(color);p.setStrokeWidth(width);c.drawLine(x+(float)Math.cos(t)*r1,y+(float)Math.sin(t)*r1,x+(float)Math.cos(t)*r2,y+(float)Math.sin(t)*r2,p);}
 void gauge(Canvas c,float x,float y,float r,double value,float needle,int max,int steps,String unit,boolean tach){
  int ink=inks[theme],accent=accents[theme];float sweep=270*Math.min(max,Math.max(0,needle))/max;
  p.setStyle(Paint.Style.FILL);p.setColor(0xff03060b);c.drawCircle(x,y,r+3,p);
  p.setShader(new LinearGradient(x-r,y-r,x+r,y+r,new int[]{theme==0?0xffb3a68a:0xff65788d,0xff121925,theme==0?0xff9f8a6c:0xff344354},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,r,p);p.setShader(null);
  p.setShader(new RadialGradient(x,y,r,new int[]{faces[theme],theme==0?0xffa69476:backgrounds[theme]},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,r-4,p);p.setShader(null);
  p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(1.3f);p.setColor(theme==0?0xff7c6748:0xff31435a);c.drawCircle(x,y,r-9,p);
  float ar=r-15;p.setStrokeWidth(theme==4?8:4);p.setColor(theme==0?0xff9e8d70:0xff26364a);c.drawArc(x-ar,y-ar,x+ar,y+ar,135,270,false,p);
  if(Double.isFinite(value)){p.setColor(accent);p.setStrokeWidth(theme==4?8:3.5f);c.drawArc(x-ar,y-ar,x+ar,y+ar,135,sweep,false,p);}
  if(tach){p.setColor(0xffe85757);p.setStrokeWidth(4);c.drawArc(x-ar,y-ar,x+ar,y+ar,135+270*0.8125f,270*0.1875f,false,p);}
  p.setStyle(Paint.Style.FILL);
  int minor=steps*(theme==4?2:5);
  for(int i=0;i<=minor;i++){float a=135+270f*i/minor;boolean major=i%(minor/steps)==0;int tick=tach&&i>=minor*0.8125?0xffef6464:ink;line(c,x,y,a,r*(major?.77f:.84f),r*.89f,major?tick:(theme==0?0xff7e6a51:0xff61748a),major?2.1f:1f);
   if(major){int mark=i*max/minor;double t=Math.toRadians(a);if(steps<=8||i%(minor/steps*2)==0||i==minor)text(c,tach?""+mark/1000:""+mark,x+(float)Math.cos(t)*r*.65f,y+(float)Math.sin(t)*r*.65f+r*.04f,r*.112f,tick);}
  }
  if(theme==4){text(c,Double.isFinite(value)?""+Math.round(value):"—",x,y+14,r*.39f,ink);text(c,unit,x,y+r*.49f,r*.10f,ink);}
  else{
   if(Double.isFinite(value)){
    c.save();c.rotate(135+sweep,x,y);Path point=new Path();point.moveTo(x+r*.75f,y);point.lineTo(x-r*.11f,y-r*.027f);point.lineTo(x-r*.17f,y);point.lineTo(x-r*.11f,y+r*.027f);point.close();p.setColor(0xff080c13);c.translate(1,2);c.drawPath(point,p);c.translate(-1,-2);p.setColor(accent);c.drawPath(point,p);c.restore();
   }
   p.setColor(0xff0a111c);c.drawCircle(x,y,r*.071f,p);p.setColor(accent);c.drawCircle(x,y,r*.038f,p);
   text(c,Double.isFinite(value)?""+Math.round(value):"—",x,y+r*.42f,r*.28f,ink);text(c,unit,x,y+r*.58f,r*.095f,ink);
  }
  p.setStrokeCap(Paint.Cap.BUTT);
 }
 String num(double n,String pattern){return Double.isFinite(n)?String.format(Locale.US,pattern,n):"—";}
 void panelText(Canvas c,String label,String value,float y,int ink){p.setStyle(Paint.Style.FILL);p.setColor(0xff9baac0);p.setTextAlign(Paint.Align.LEFT);p.setTextSize(10);p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));c.drawText(label,307,y,p);p.setStyle(Paint.Style.FILL);p.setColor(ink);p.setTextAlign(Paint.Align.RIGHT);p.setTextSize(13);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));c.drawText(value,454,y,p);}
 void panel(Canvas c,int ink){
  p.setStyle(Paint.Style.FILL);p.setColor(0xff152131);c.drawRoundRect(299,173,461,285,12,12,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(0xff3d5067);c.drawRoundRect(299,173,461,285,12,12,p);
  text(c,new String[]{"ДИНАМИКА","РАСХОД","ДВИГАТЕЛЬ","ПОЕЗДКА"}[page],380,189,12,0xffd5e0f2);
  if(page==0){panelText(c,"Средняя",num(trip.average(),"%.0f")+" км/ч",211,Color.WHITE);panelText(c,"0–100",num(Double.isFinite(trip.result)?trip.result:trip.elapsed(),"%.1f")+" с",235,Color.WHITE);text(c,Double.isFinite(trip.result)?"Результат":trip.armed?"Готов к замеру":"Стоп для старта",380,253,10,0xff9baac0);}
  else if(page==1){double instant=Double.isFinite(fuel)&&Double.isFinite(speed)&&speed>=5?fuel/speed*100:Double.NaN;panelText(c,"Мгнов.",Double.isFinite(instant)?num(instant,"%.1f")+" л/100":num(fuel,"%.1f")+" л/ч",211,Color.WHITE);panelText(c,"Средний",num(trip.averageFuel(),"%.1f")+" л/100",232,Color.WHITE);panelText(c,"Пробег",num(trip.km,"%.1f")+" км",253,Color.WHITE);}
  else if(page==2){panelText(c,"ОЖ",num(temp,"%.0f")+" °C",211,Color.WHITE);panelText(c,"ЭБУ",num(volts,"%.1f")+" В",232,Color.WHITE);panelText(c,"Нагрузка",num(load,"%.0f")+" %",253,Color.WHITE);}
  else{panelText(c,"Время",String.format(Locale.US,"%02d:%02d",(int)trip.seconds/3600,(int)trip.seconds/60%60),211,Color.WHITE);panelText(c,"Пробег",num(trip.km,"%.1f")+" км",232,Color.WHITE);panelText(c,"Макс.",trip.last>=0||trip.seconds>0?num(trip.maxSpeed,"%.0f")+" км/ч":"—",253,Color.WHITE);}
  for(int i=0;i<4;i++){p.setStyle(Paint.Style.FILL);p.setColor(i==page?accents[theme]:0xff47566d);c.drawRoundRect(352+i*15,269,363+i*15,274,3,3,p);}
 }
 void maneuver(Canvas c,String dir,int color){
  c.save();c.translate(380,74);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(7);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);Path stem=new Path();
  if(dir.equals("left")||dir.equals("right")){if(dir.equals("left"))c.scale(-1,1);stem.moveTo(-14,24);stem.lineTo(-14,-3);stem.quadTo(-14,-15,0,-15);stem.lineTo(22,-15);c.drawPath(stem,p);c.drawLine(13,-24,24,-15,p);c.drawLine(24,-15,13,-6,p);}
  else if(dir.equals("uturn")){stem.moveTo(-16,24);stem.lineTo(-16,-7);stem.cubicTo(-16,-31,16,-31,16,-7);stem.lineTo(16,19);c.drawPath(stem,p);c.drawLine(7,10,16,19,p);c.drawLine(24,10,16,19,p);}
  else if(dir.equals("circle")){c.drawArc(-19,-24,19,14,30,290,false,p);c.drawLine(15,-20,17,-4,p);c.drawLine(17,-4,2,-9,p);c.drawLine(0,14,0,24,p);}
  else{if(dir.equals("exit"))c.rotate(40);c.drawLine(0,24,0,-23,p);c.drawLine(-12,-11,0,-23,p);c.drawLine(12,-11,0,-23,p);}
  p.setStrokeCap(Paint.Cap.BUTT);p.setStyle(Paint.Style.FILL);c.restore();
 }
 @Override protected void onDraw(Canvas c){super.onDraw(c);long now=SystemClock.elapsedRealtime();float dt=!smooth||lastFrame==0?1:Math.min(1,(now-lastFrame)/180f);lastFrame=now;boolean anim=false;if(Double.isFinite(speed)){if(firstSpeed){shownSpeed=(float)speed;firstSpeed=false;}shownSpeed+=(speed-shownSpeed)*dt;anim|=Math.abs(speed-shownSpeed)>.2;}else firstSpeed=true;if(Double.isFinite(rpm)){if(firstRpm){shownRpm=(float)rpm;firstRpm=false;}shownRpm+=(rpm-shownRpm)*dt;anim|=Math.abs(rpm-shownRpm)>5;}else firstRpm=true;
 c.drawColor(backgrounds[theme]);fit=Math.min(getWidth()/760f,getHeight()/310f);ox=(getWidth()-760*fit)/2;oy=(getHeight()-310*fit)/2;c.save();c.translate(ox,oy);c.scale(fit,fit);int ink=theme==0?0xfff1debb:inks[theme];text(c,"BOS DRIVE GT 2.0 A3",100,22,17,ink);text(c,new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date()),380,22,16,ink);text(c,Double.isFinite(speed)?"GPS ●":"GPS —",555,22,14,Double.isFinite(speed)?0xff64e6ac:ink);text(c,obdState,675,22,13,ink);float radius=123;gauge(c,166,159,radius,speed,shownSpeed,scaleMax,scaleMax==200?5:scaleMax==240?6:scaleMax==260?13:6,"КМ/Ч · GPS",false);gauge(c,594,159,radius,rpm,shownRpm,8000,8,"ОБ/МИН · OBD",true);
 NavListener.State nav=notificationAllowed?NavListener.state:new NavListener.State("","","","","");
 if(!nav.direction.isEmpty()){maneuver(c,nav.direction,ink);text(c,nav.distance.isEmpty()?"Манёвр":nav.distance,380,116,24,ink);text(c,"ЯНДЕКС НАВИГАТОР",380,130,10,ink);}
 else{p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(0xffed5757);c.drawCircle(380,72,25,p);text(c,""+limit,380,81,24,ink);text(c,!notificationAllowed?"ДОСТУП В НАСТРОЙКАХ":"ЛИМИТ СКОРОСТИ",380,111,10,ink);}
 text(c,Double.isFinite(temp)?Math.round(temp)+" °C":"— °C",380,154,22,thermal.hot?0xffff6666:ink);text(c,thermal.hot?"ПЕРЕГРЕВ":"ТЕМПЕРАТУРА ОЖ",380,166,9,thermal.hot?0xffff6666:ink);panel(c,ink);
 if(cameraEnabled&&!nav.cameraKey.isEmpty()){p.setColor(0xff171c23);c.drawRoundRect(105,105,227,155,8,8,p);p.setColor(0xffffc25e);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawRoundRect(115,115,137,132,3,3,p);c.drawCircle(126,123.5f,5,p);text(c,nav.cameraDistance.isEmpty()?"КАМЕРА":nav.cameraDistance,181,130,17,0xffffc25e);text(c,"КАМЕРА ВПЕРЕДИ",166,146,10,0xffffc25e);}
 text(c,String.format(Locale.US,"TRIP %.1f км",trip.km),190,302,12,ink);text(c,Double.isFinite(trip.best)?String.format(Locale.US,"BEST 0–100 %.2f с",trip.best):"BEST 0–100 —",570,302,12,ink);c.restore();if(anim&&active)postInvalidateOnAnimation();}
 @Override public boolean onTouchEvent(android.view.MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN)return true;if(e.getAction()==MotionEvent.ACTION_UP&&fit>0){float x=(e.getX()-ox)/fit,y=(e.getY()-oy)/fit;if(x>=299&&x<=461&&y>=173&&y<=285){page=(page+1)%4;prefs.edit().putInt("panelPage",page).apply();performClick();invalidate();}return true;}return true;}
 @Override public boolean performClick(){super.performClick();return true;}
 }
}
