package com.bosdrive.gt;
import android.bluetooth.*;
import android.os.SystemClock;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
final class Obd implements AutoCloseable {
 interface Listener { void update(double rpm,double temp,double load,double volts,double fuel,String state); }
 private volatile boolean closed; private volatile BluetoothSocket socket;
 private final Listener listener; private Thread worker;
 Obd(Listener listener){this.listener=listener;}
 void start(BluetoothDevice d){worker=new Thread(()->run(d),"obd-io");worker.start();}
 private void run(BluetoothDevice d){
  int retry=0;
  while(!closed){
  try {
   listener.update(Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,"Подключение");
   BluetoothSocket s=d.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));
   socket=s; if(closed){s.close();return;} s.connect();
   InputStream in=s.getInputStream(); OutputStream out=s.getOutputStream();
   for(String cmd:new String[]{"ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0"}) ask(in,out,cmd,6000);
   double temp=Double.NaN,load=Double.NaN,volts=Double.NaN,fuel=Double.NaN; long nextTemp=0,nextExtra=0;int probe=0,index=0;boolean hasLoad=false,hasVolts=false,hasFuel=false;
   while(!closed){
    double rpm=Pids.read(ask(in,out,"010C",6000),"0C");
    if(SystemClock.elapsedRealtime()>=nextTemp){temp=Pids.read(ask(in,out,"0105",6000),"05");nextTemp=SystemClock.elapsedRealtime()+2000;}
    if(Double.isFinite(rpm)||Double.isFinite(temp))retry=0;
    if((Double.isFinite(rpm)||Double.isFinite(temp))&&SystemClock.elapsedRealtime()>=nextExtra){
     if(probe==0){hasLoad=Pids.supported(ask(in,out,"0100",6000),0,4);probe++;}
     else if(probe==1){String supported=ask(in,out,"0140",6000);hasVolts=Pids.supported(supported,64,0x42);hasFuel=Pids.supported(supported,64,0x5E);probe++;}
     else for(int i=0;i<3;i++){int n=index++%3;if(n==0&&hasLoad){load=Pids.read(ask(in,out,"0104",6000),"04");break;}if(n==1&&hasVolts){volts=Pids.read(ask(in,out,"0142",6000),"42");break;}if(n==2&&hasFuel){fuel=Pids.read(ask(in,out,"015E",6000),"5E");break;}}
     nextExtra=SystemClock.elapsedRealtime()+800;
    }
    if(!Double.isFinite(rpm)&&!Double.isFinite(temp))load=volts=fuel=Double.NaN;
    listener.update(rpm,temp,load,volts,fuel,Double.isNaN(rpm)&&Double.isNaN(temp)?"Нет данных ЭБУ":"OBD подключён");
    Thread.sleep(350);
   }
  }catch(Exception e){if(!closed)listener.update(Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,"OBD: повтор связи");}
  finally{try{if(socket!=null)socket.close();}catch(Exception ignored){} socket=null;}
  if(closed)return;
  try{Thread.sleep(Math.min(30000L,3000L*(1L<<Math.min(retry++,4))));}catch(InterruptedException e){return;}
  }
 }
 private String ask(InputStream in,OutputStream out,String cmd,long timeout)throws Exception{
  out.write((cmd+"\r").getBytes(StandardCharsets.US_ASCII));out.flush();
  long end=SystemClock.elapsedRealtime()+timeout; StringBuilder b=new StringBuilder();
  while(!closed&&SystemClock.elapsedRealtime()<end){
   if(in.available()==0){Thread.sleep(20);continue;}
   int c=in.read();if(c<0)throw new EOFException();if(c=='>')return b.toString();b.append((char)c);
  }
  throw new IOException("ELM timeout");
 }
 public void close(){closed=true;if(worker!=null)worker.interrupt();BluetoothSocket s=socket;if(s!=null)try{s.close();}catch(IOException ignored){}}
}
