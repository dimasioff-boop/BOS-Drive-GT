package com.bosdrive.gt;
public class PidTest {public static void main(String[] args){
 if(Pids.read("41 0C 0B B8\r", "0C")!=750) throw new AssertionError("rpm");
 if(Pids.read("41057C", "05")!=84) throw new AssertionError("temperature");
 if(!Double.isNaN(Pids.read("NO DATA", "05"))) throw new AssertionError("missing");
 if(Pids.read("SEARCHING...\r410C0000", "0C")!=0) throw new AssertionError("zero");
 if(Math.abs(Pids.read("410480","04")-12800.0/255)>0.00001)throw new AssertionError("load");
 if(Pids.read("414234BC","42")!=13.5)throw new AssertionError("voltage");
 if(Pids.read("415E0078","5E")!=6)throw new AssertionError("fuel");
 if(!Pids.supported("410010000000",0,4)||Pids.supported("410010000000",0,5)||!Pids.supported("414040000004",64,0x42)||!Pids.supported("414040000004",64,0x5E))throw new AssertionError("supported bits");
 System.out.println("8 PID tests passed");}}
