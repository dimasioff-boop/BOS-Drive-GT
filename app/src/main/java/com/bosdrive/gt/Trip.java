package com.bosdrive.gt;
/** Trip average includes valid stationary samples; gaps are not extrapolated. */
final class Trip {
 double maxSpeed, fuelLitres, fuelKm; long fuelLast=-1; double km, seconds, lastSpeed=Double.NaN, result=Double.NaN, best=Double.NaN;
 long last=-1; double start=Double.NaN; boolean armed, enabled;
 void reset(){km=seconds=maxSpeed=fuelLitres=fuelKm=0;fuelLast=-1;last=-1;lastSpeed=Double.NaN;start=Double.NaN;result=Double.NaN;armed=false;}
 void mode(boolean on){enabled=on;armed=false;start=Double.NaN;result=Double.NaN;}
 void gap(){fuelLast=-1;last=-1;lastSpeed=Double.NaN;armed=false;start=Double.NaN;}
 void sample(long ms,double speed){
  if(!Double.isFinite(speed)||speed<0){gap();return;}
  if(last>=0 && (ms<=last || ms-last>3500))gap();
  if(last>=0){double dt=(ms-last)/1000.0;seconds+=dt;km+=(lastSpeed+speed)*0.5*dt/3600.0;}
  if(enabled && !Double.isFinite(result)){
   if(speed<=1){armed=true;start=Double.NaN;}
   else if(armed && last>=0 && !Double.isFinite(start)&&lastSpeed<=1)start=last+(ms-last)*(1-lastSpeed)/(speed-lastSpeed);
   if(Double.isFinite(start)&&speed>=100&&last>=0&&lastSpeed<100){double end=last+(ms-last)*(100-lastSpeed)/(speed-lastSpeed);result=(end-start)/1000; if(!Double.isFinite(best)||result<best)best=result;armed=false;start=Double.NaN;}
  }
  maxSpeed=Math.max(maxSpeed,speed);last=ms;lastSpeed=speed;
 }
 void fuelSample(long ms,double litresHour,double speed){
  if(!Double.isFinite(litresHour)||!Double.isFinite(speed)||litresHour<0||speed<0){fuelLast=-1;return;}
  if(fuelLast>=0&&ms>fuelLast&&ms-fuelLast<=3500){double h=(ms-fuelLast)/3600000.0;fuelLitres+=litresHour*h;fuelKm+=speed*h;}
  fuelLast=ms;
 }
 double averageFuel(){return fuelKm>.05?fuelLitres/fuelKm*100:Double.NaN;}
 double average(){return seconds>0?km*3600/seconds:Double.NaN;}
 double elapsed(){return Double.isFinite(start)&&last>=0?Math.max(0,(last-start)/1000):0;}
}
