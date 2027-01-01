package com.bosdrive.gt;
import android.content.*;
import android.app.*;
import android.hardware.usb.*;
import android.os.*;
import com.hoho.android.usbserial.driver.UsbSerialPort;

public class UsbLifecycle {
 static String label="";
 static double rpm,temp;
 static int passed;
 static void ok(boolean b,String why){if(!b)throw new AssertionError(why+", state="+label);passed++;}
 static void step(UsbObd u,boolean prompt){
  SystemClock.now+=2500;u.check(prompt);Handler.drain();
 }
 static void waitForData() throws Exception {
  for(int n=0;n<200;n++) {Handler.drain(); if(rpm==750&&temp==84)return; Thread.sleep(5);}
  throw new AssertionError("no response "+label);
 }
 public static void main(String[] args) throws Exception {
  Activity a=new Activity();
  SharedPreferences p=new SharedPreferences();
  UsbObd u=new UsbObd(a,p,(r,t,l,v,f,s)->{rpm=r;temp=t;label=s;});
  try {
   UsbManager m=a.m;
   UsbDevice x=new UsbDevice("1","ft-a"), y=new UsbDevice("2","ft-b");
   m.devices.put("1",x);u.resume();step(u,true);
   ok(!u.selected()&&m.requests==0,"no implicit selection");
   u.choose(()->{});AlertDialog.positive.accept(null,0);
   ok(u.selected()&&m.requests==1&&m.opens==0,"first permission prompt");
   step(u,true);step(u,true);
   ok(m.requests==1&&m.opens==0,"no repeated requests after refusal");
   u.choose(()->{});AlertDialog.positive.accept(null,0);
   ok(m.requests==2,"manual retry");
   x.allowed=true;step(u,false);waitForData();
   ok(m.opens==1&&p.getString("usb_serial","").equals("ft-a"),"first connection");
   m.devices.put("2",y);
   Intent other=new Intent("detach");other.dev=y;m.devices.remove("2");a.receiver.onReceive(a,other);
   ok(rpm==750,"unrelated disconnect");
   Intent unplug=new Intent("detach");unplug.dev=x;m.devices.remove("1");a.receiver.onReceive(a,unplug);
   ok(Double.isNaN(rpm)&&Double.isNaN(temp),"clear immediately");
   m.devices.put("2",y);step(u,false);
   ok(m.requests==2,"no prompt without approval to prompt");
   y.allowed=true;step(u,true);
   ok(m.opens==1&&u.details().contains("Серийный"),"reject wrong serial");
   m.devices.put("1",x);step(u,true);
   ok(m.opens==1&&u.details().contains("Несколько"),"reject ambiguous matching devices");
   m.devices.clear();step(u,true);
   UsbDevice z=new UsbDevice("3","ft-a");z.allowed=true;m.devices.put("3",z);
   step(u,true);waitForData();ok(m.opens==2,"restore after new USB path");
   u.pause();u.background();step(u,true);
   ok(Double.isNaN(rpm)&&m.opens==2,"stop in background");
   u.resume();step(u,true);waitForData();ok(m.opens==3,"resume connection");
   u.stop();p.edit().putString("obd_transport","bt").apply();step(u,true);
   ok(!u.selected()&&m.opens==3,"leave Bluetooth mode alone");
  } finally {u.destroy();}
  for(int n=0;n<100&&UsbSerialPort.closed!=UsbSerialPort.opened;n++)Thread.sleep(5);
  ok(UsbSerialPort.opened==UsbSerialPort.closed&&a.receiver==null,"cleanup");
  System.out.println("Simulated Android USB lifecycle: "+passed+" checks passed");
 }
}
