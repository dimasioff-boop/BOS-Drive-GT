package com.bosdrive.gt;
public class ThermalTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){ThermalAlert a=new ThermalAlert();ok(!a.update(Double.NaN,105));ok(!a.update(104,105));ok(a.update(105,105)&&a.hot);ok(!a.update(106,105));ok(!a.update(103,105)&&a.hot);ok(!a.update(102,105)&&!a.hot);ok(a.update(110,105));ok(!a.update(Double.NaN,105)&&!a.hot);System.out.println("Thermal alert tests passed");}
}
