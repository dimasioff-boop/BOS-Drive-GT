package com.bosdrive.gt;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import com.hoho.android.usbserial.driver.*;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Main-thread state machine. Only user-selected ports can be opened. */
final class UsbObd {
    private static final String USB="usb", MODE="obd_transport";
    private final Activity host;
    private final SharedPreferences prefs;
    private final UsbManager manager;
    private final Obd.Listener listener;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService serial=Executors.newSingleThreadExecutor(
        action -> new Thread(action,"ELM327-USB"));
    private final String grantAction="com.bosdrive.gt.USB."+UUID.randomUUID();
    private Future<?> task;
    private int generation, failures;
    private long nextCheck;
    private boolean registered, resumed, destroyed;
    private String selectedPath="", askedPath="", activePath="";
    private String details="Выбери адаптер";
    private PendingIntent pending;
    private String adapterLabel="";
    private final BroadcastReceiver receiver=new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (destroyed || !selected()) return;
            if (grantAction.equals(i.getAction())) {
                // An immutable PendingIntent need not contain the grant extras.
                // Always query UsbManager for the current attachment.
                pending=null;
            } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(i.getAction())) {
                UsbDevice device=i.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                if (device==null) return;
                String path=device.getDeviceName();
                if (!path.equals(activePath) && !path.equals(askedPath)
                    && !path.equals(selectedPath)) return;
                stop();
                say("USB · ожидание","Кабель отключён. Ожидаю выбранный адаптер");
            }
            nextCheck=0;
            if (resumed) check(false);
        }
    };
    UsbObd(Activity host, SharedPreferences prefs, Obd.Listener listener) {
        this.host=host;
        this.prefs=prefs;
        this.listener=listener;
        manager=(UsbManager)host.getSystemService(Context.USB_SERVICE);
        IntentFilter filter=new IntentFilter(grantAction);
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        try {
            if (Build.VERSION.SDK_INT>=33)
                host.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
            else host.registerReceiver(receiver,filter);
            registered=true;
        } catch (RuntimeException ignored) {
            // Foreground polling also covers head units with restricted broadcasts.
        }
    }
    boolean selected() { return USB.equals(prefs.getString(MODE,"")); }
    String details() { return details; }
    void resume() { resumed=true; nextCheck=0; }
    void pause() { resumed=false; }
    private void cancelWorker() {
        generation++;
        if (task!=null) task.cancel(true);
        task=null;
        activePath="";
    }
    private void resetRequest() {
        if (pending!=null) pending.cancel();
        pending=null;
        askedPath="";
    }
    void stop() {
        cancelWorker();
        resetRequest();
        selectedPath="";
        failures=0;
        nextCheck=0;
    }
    void background() {
        if (task!=null) {
            cancelWorker();
            say("USB · пауза","Подключение возобновится при открытии лаунчера");
        }
    }
    void destroy() {
        destroyed=true;
        stop();
        if (registered) host.unregisterReceiver(receiver);
        serial.shutdownNow();
    }
    private void say(String state, String why) {
        details=why;
        listener.update(Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,state);
    }
    private static String serialOf(UsbDevice d) {
        try {
            String serial=d.getSerialNumber();
            return serial==null ? "" : serial;
        } catch (RuntimeException e) { return ""; }
    }
    private static final class Option {
        final UsbSerialPort port;
        final UsbChoice.Key key;
        final String label;
        Option(UsbSerialDriver driver,int index) {
            UsbDevice d=driver.getDevice();
            port=driver.getPorts().get(index);
            key=new UsbChoice.Key(d.getDeviceName(),d.getVendorId(),d.getProductId(),index);
            String chip=driver instanceof FtdiSerialDriver ? "FTDI" :
                        driver instanceof Ch34xSerialDriver ? "CH34x" :
                        driver instanceof Cp21xxSerialDriver ? "CP210x" :
                        driver instanceof ProlificSerialDriver ? "PL2303" : "CDC";
            label=String.format(Locale.ROOT,"%s %04X:%04X · №%d · порт %d",
                chip,key.vid,key.pid,d.getDeviceId(),index+1);
        }
    }
    private ArrayList<Option> scan() {
        ArrayList<Option> result=new ArrayList<>();
        if (manager==null) return result;
        UsbSerialProber prober=UsbSerialProber.getDefaultProber();
        for (UsbDevice device:manager.getDeviceList().values()) {
            UsbSerialDriver d=prober.probeDevice(device);
            if (!(d instanceof FtdiSerialDriver || d instanceof Ch34xSerialDriver ||
                  d instanceof Cp21xxSerialDriver || d instanceof ProlificSerialDriver ||
                  d instanceof CdcAcmSerialDriver)) continue;
            for (int i=0;i<d.getPorts().size();i++) result.add(new Option(d,i));
        }
        return result;
    }
    private Spinner dropdown(LinearLayout view, String title, String[] values) {
        TextView t=new TextView(host);
        t.setText(title);
        view.addView(t);
        Spinner s=new Spinner(host);
        s.setAdapter(new ArrayAdapter<>(host,android.R.layout.simple_spinner_dropdown_item,values));
        view.addView(s);
        return s;
    }
    void choose(Runnable onSelected) {
        ArrayList<Option> devices;
        try { devices=scan(); }
        catch (RuntimeException e) {
            Toast.makeText(host,"Список USB недоступен",Toast.LENGTH_LONG).show();
            return;
        }
        if (devices.isEmpty()) {
            new AlertDialog.Builder(host).setTitle("ELM327 по USB")
                .setMessage(manager==null ? "На магнитоле недоступна служба USB." :
                    "Нет поддерживаемого USB-порта. Подключи ELM327 к машине и к USB-разъёму магнитолы с передачей данных. Включи зажигание.")
                .setPositiveButton("Повторить",(d,w)->choose(onSelected))
                .setNegativeButton("Закрыть",null).show();
            return;
        }
        LinearLayout form=new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(16*host.getResources().getDisplayMetrics().density);
        form.setPadding(p,p/2,p,p/2);
        String[] devicesText=new String[devices.size()];
        for (int i=0;i<devices.size();i++) devicesText[i]=devices.get(i).label;
        Spinner device=dropdown(form,"Выбери только порт адаптера ELM327",devicesText);
        String[] rates=new String[Elm327.BAUDS.length+1];
        rates[0]="Авто · сначала 38400";
        int saved=prefs.getInt("usb_rate",0), index=0;
        for (int i=0;i<Elm327.BAUDS.length;i++) {
            rates[i+1]=Integer.toString(Elm327.BAUDS[i]);
            if (saved==Elm327.BAUDS[i]) index=i+1;
        }
        Spinner speed=dropdown(form,"Скорость порта, бод",rates);
        speed.setSelection(index);
        android.widget.ScrollView scroll=new android.widget.ScrollView(host);
        scroll.addView(form);
        new AlertDialog.Builder(host).setTitle("ELM327 по USB").setView(scroll)
            .setPositiveButton("Подключить",(d,w)->{
                Option o=devices.get(device.getSelectedItemPosition());
                int pos=speed.getSelectedItemPosition();
                onSelected.run();
                stop();
                prefs.edit().putString(MODE,USB).putInt("usb_vid",o.key.vid)
                     .putInt("usb_pid",o.key.pid).putInt("usb_port",o.key.port)
                     .putInt("usb_rate",pos==0 ? 0 : Elm327.BAUDS[pos-1])
                     .remove("usb_serial").apply();
                selectedPath=o.key.path;
                check(true);
            }).setNegativeButton("Отмена",null).show();
    }
    void check(boolean mayPrompt) {
        if (!resumed || destroyed || !selected()) return;
        long now=SystemClock.elapsedRealtime();
        if (now<nextCheck) return;
        nextCheck=now+2000;
        try { inspect(mayPrompt); }
        catch (RuntimeException e) {
            cancelWorker();
            say("USB · ошибка","Служба USB недоступна. Проверь подключение");
        }
    }
    private void inspect(boolean mayPrompt) {
        if (manager==null) {
            say("USB · ошибка","Служба USB недоступна");
            return;
        }
        if (task!=null) {
            UsbDevice attached=manager.getDeviceList().get(activePath);
            if (attached!=null && attached.getVendorId()==prefs.getInt("usb_vid",-1)
                    && attached.getProductId()==prefs.getInt("usb_pid",-1)
                    && manager.hasPermission(attached)) return;
            stop();
        }
        ArrayList<Option> options=scan();
        ArrayList<UsbChoice.Key> keys=new ArrayList<>();
        for (Option o:options) keys.add(o.key);
        int index=UsbChoice.resolve(keys,prefs.getInt("usb_vid",-1),
            prefs.getInt("usb_pid",-1),prefs.getInt("usb_port",-1),selectedPath);
        if (index<0) {
            resetRequest();
            selectedPath="";
            failures=0;
            if (index==UsbChoice.AMBIGUOUS)
                say("USB · выбор","Несколько одинаковых портов. Выбери ELM327 вручную");
            else say("USB · ожидание","Выбранный адаптер не подключён");
            return;
        }
        Option o=options.get(index);
        UsbDevice device=o.port.getDevice();
        if (!manager.hasPermission(device)) {
            if (!askedPath.equals(o.key.path) && mayPrompt) {
                resetRequest();
                askedPath=o.key.path;
                Intent i=new Intent(grantAction).setPackage(host.getPackageName());
                pending=PendingIntent.getBroadcast(host,1,i,
                    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT);
                manager.requestPermission(device,pending);
                say("USB · доступ","Разреши Android доступ к ELM327");
            } else {
                say("USB · доступ","Нет доступа. На стоянке снова выбери OBD-II → USB");
            }
            return;
        }
        resetRequest();
        String serialNumber=serialOf(device);
        if (!UsbChoice.sameSerial(prefs.getString("usb_serial",""),serialNumber)) {
            say("USB · выбор","Серийный номер изменился. Выбери адаптер вручную");
            return;
        }
        if (!serialNumber.isEmpty()) prefs.edit().putString("usb_serial",serialNumber).apply();
        selectedPath=activePath=o.key.path;
        adapterLabel=o.label;
        int id=++generation;
        say("USB · поиск",adapterLabel+" · проверка ELM327");
        task=serial.submit(new UsbElmWorker(manager,o.port,prefs.getInt("usb_rate",0),
            new UsbElmWorker.Sink() {
                public void data(double rpm,double temperature,double load,double volts,double fuel,String status,String info) {
                    ui.post(()->{
                        if (id!=generation || destroyed) return;
                        details=adapterLabel+"\n"+info;
                        listener.update(rpm,temperature,load,volts,fuel,status);
                    });
                }
                public void ended(String status,String info,boolean ok) {
                    ui.post(()->{
                        if (id!=generation || destroyed) return;
                        task=null;
                        if (ok) failures=0;
                        long wait=UsbChoice.backoff(failures++);
                        nextCheck=SystemClock.elapsedRealtime()+wait;
                        say(status,info+". Повтор через "+wait/1000+" с");
                    });
                }
            }));
    }
}
