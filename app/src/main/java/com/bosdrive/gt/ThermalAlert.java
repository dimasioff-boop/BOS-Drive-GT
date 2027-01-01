package com.bosdrive.gt;
/** Configurable coolant advisory, not a substitute for factory warning lights. */
final class ThermalAlert {
 boolean hot;
 boolean update(double c,int threshold){
  if(!Double.isFinite(c)){hot=false;return false;}
  if(hot){if(c<=threshold-3)hot=false;return false;}
  if(c>=threshold){hot=true;return true;}return false;
 }
}
