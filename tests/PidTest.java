package com.bosdrive.gt;
public class PidTest {public static void main(String[] args){
 if(Pids.read("41 0C 0B B8\r", "0C")!=750) throw new AssertionError("rpm");
 if(Pids.read("41057C", "05")!=84) throw new AssertionError("temperature");
 if(!Double.isNaN(Pids.read("NO DATA", "05"))) throw new AssertionError("missing");
 if(Pids.read("SEARCHING...\r410C0000", "0C")!=0) throw new AssertionError("zero");
 System.out.println("4 PID tests passed");}}
