from pathlib import Path
import sys
src=Path(sys.argv[1])
def java(pkg,name,body):
 path=src/pkg.replace('.','/')/(name+'.java')
 path.parent.mkdir(exist_ok=True,parents=True)
 path.write_text('package '+pkg+';\n'+body+'\n')
def make(pkg,name,body='',base=''):
 java(pkg,name,'public class '+name+(' extends '+base if base else '')+' { '+body+' }')
c='android.content'
a='android.app'
o='android.os'
u='android.hardware.usb'
w='android.widget'
d='com.hoho.android.usbserial.driver'
t='com.bosdrive.gt'
make(o,'SystemClock','public static long now; public static long elapsedRealtime(){return now;}')
make(o,'Build','public static class VERSION{public static int SDK_INT=34;}')
make(o,'Looper','public static Looper getMainLooper(){return new Looper();}')
make(o,'Handler','''public Handler(Looper l){}
 public static java.util.Queue<Runnable> msgs=new java.util.concurrent.ConcurrentLinkedQueue<>();
 public boolean post(Runnable r){msgs.add(r);return true;}
 public static void drain(){Runnable r;while((r=msgs.poll())!=null)r.run();}''')
make(c,'Context','''public static final String USB_SERVICE="usb"; public static final int RECEIVER_NOT_EXPORTED=4;
 public android.hardware.usb.UsbManager m=new android.hardware.usb.UsbManager();
 public BroadcastReceiver receiver;
 public Object getSystemService(String service){return m;}
 public void registerReceiver(BroadcastReceiver r,IntentFilter f,int flags){receiver=r;}
 public void registerReceiver(BroadcastReceiver r,IntentFilter f){receiver=r;}
 public void unregisterReceiver(BroadcastReceiver r){receiver=null;}
 public String getPackageName(){return "com.bosdrive.gt";}
 public android.content.res.Resources getResources(){return new android.content.res.Resources();}''')
make(c+'.res','Resources','public android.util.DisplayMetrics getDisplayMetrics(){return new android.util.DisplayMetrics();}')
make('android.util','DisplayMetrics','public float density=1;')
make(c,'IntentFilter','public IntentFilter(String s){} public void addAction(String s){}')
make(c,'Intent','''public String action; public android.hardware.usb.UsbDevice dev;
 public Intent(String action){this.action=action;} public Intent setPackage(String p){return this;}
 public String getAction(){return action;}public android.hardware.usb.UsbDevice getParcelableExtra(String name){return dev;}''')
java(c,'BroadcastReceiver','public abstract class BroadcastReceiver { public abstract void onReceive(Context c,Intent i); }')
make(c,'SharedPreferences','''java.util.Map<String,Object> data=new java.util.HashMap<>();
 public String getString(String k,String def){return (String)data.getOrDefault(k,def);}
 public int getInt(String k,int def){return (Integer)data.getOrDefault(k,def);}
 public SharedPreferences edit(){return this;}
 public SharedPreferences putString(String k,String v){data.put(k,v);return this;}
 public SharedPreferences putInt(String k,int v){data.put(k,v);return this;}
 public SharedPreferences remove(String k){data.remove(k);return this;}
 public void apply(){}''')
make(a,'Activity','','android.content.Context')
make(a,'PendingIntent','''public static int FLAG_IMMUTABLE=1,FLAG_ONE_SHOT=2;
 public static PendingIntent getBroadcast(android.content.Context c,int r,android.content.Intent i,int f){return new PendingIntent();}
 public void cancel(){}''')
make(a,'AlertDialog','''public interface Click { void accept(AlertDialog d,int w); }
 public static Click positive;
 public static class Builder {
 public Builder(android.content.Context c){} public Builder setTitle(String s){return this;}
 public Builder setMessage(String s){return this;} public Builder setView(Object v){return this;}
 public Builder setPositiveButton(String s,Click c){positive=c;return this;}
 public Builder setNegativeButton(String s,Click c){return this;} public void show(){} }''')
make('android','R','public static class layout { public static int simple_spinner_dropdown_item=1;}')
for n in ('LinearLayout','ScrollView','Spinner','TextView'):
 make(w,n,'public '+n+'(android.content.Context c){}'+'''public static final int VERTICAL=1;
 public void addView(Object v){} public void setText(String s){} public void setOrientation(int o){}
 public void setPadding(int a,int b,int c,int d){}public void setAdapter(Object a){}
 int selected; public void setSelection(int i){selected=i;}public int getSelectedItemPosition(){return selected;}''')
java(w,'ArrayAdapter','public class ArrayAdapter<T> { public ArrayAdapter(android.content.Context c,int r,T[] t){} }')
make(w,'Toast','public static int LENGTH_LONG=1; public static Toast makeText(android.content.Context c,String s,int n){return new Toast();} public void show(){}')
make(u,'UsbDevice','''public String path,serial;public boolean allowed;
 public UsbDevice(String name,String serial){path=name;this.serial=serial;}
 public int getVendorId(){return 0x403;} public int getProductId(){return 0x6001;}
 public int getDeviceId(){return path.hashCode();} public String getDeviceName(){return path;}
 public String getSerialNumber(){if(!allowed)throw new SecurityException();return serial;}''')
make(u,'UsbDeviceConnection','public void close(){}')
make(u,'UsbManager','''public static final String ACTION_USB_DEVICE_DETACHED="detach", EXTRA_DEVICE="dev";
 public java.util.HashMap<String,UsbDevice> devices=new java.util.LinkedHashMap<>();public int requests,opens;
 public java.util.HashMap<String,UsbDevice> getDeviceList(){return devices;}
 public void requestPermission(UsbDevice d,android.app.PendingIntent p){requests++;}
 public boolean hasPermission(UsbDevice d){return d.allowed;}
 public UsbDeviceConnection openDevice(UsbDevice d){if(!d.allowed)throw new SecurityException();opens++;return new UsbDeviceConnection();}''')
make(d,'UsbSerialPort','''public static int STOPBITS_1=1,PARITY_NONE=0;
 public static volatile int opened,closed;
 public android.hardware.usb.UsbDevice device; public android.hardware.usb.UsbDevice getDevice(){return device;}
 public void open(android.hardware.usb.UsbDeviceConnection c){opened++;}public void close() throws java.io.IOException{closed++;}
 public void setParameters(int baud,int bits,int stop,int parity){}public void purgeHwBuffers(boolean a,boolean b){}
 String reply="";
 public void write(byte[] raw,int n){
 String cmd=new String(raw).trim();
 switch(cmd){case "ATI":case "ATZ":reply="ELM327 v1.5>";break;
 case "010C": reply="410C0BB8>";break;case "0105":reply="41057C>";break;default:reply="OK>";}}
 public int read(byte[] b,int n){int len=reply.length(); System.arraycopy(reply.getBytes(),0,b,0,len);reply="";return len;}''')
make(d,'UsbSerialDriver','''public UsbSerialPort port=new UsbSerialPort();public java.util.List<UsbSerialPort> getPorts(){return java.util.Collections.singletonList(port);}
 public android.hardware.usb.UsbDevice getDevice(){return port.device;}''')
for drv in ('Ftdi','Ch34x','Cp21xx','Prolific','CdcAcm'):
 make(d,drv+'SerialDriver','','UsbSerialDriver')
make(d,'UsbSerialProber','''public static UsbSerialProber getDefaultProber(){return new UsbSerialProber();}
 public UsbSerialDriver probeDevice(android.hardware.usb.UsbDevice device){FtdiSerialDriver d=new FtdiSerialDriver();d.port.device=device;return d;}''')
make(t,'Obd','interface Listener { void update(double rpm,double temp,double load,double volts,double fuel,String state); }')
