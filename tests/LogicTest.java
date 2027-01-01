package com.bosdrive.gt;
public class LogicTest {
 static void eq(double a,double b){if(Math.abs(a-b)>0.00001 || !Double.isFinite(a))throw new AssertionError(a+" != "+b);}
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Trip t=new Trip();t.sample(0,0);t.sample(1000,60);t.sample(2000,60);t.sample(3000,0);eq(t.average(),40);t.sample(9000,60);eq(t.average(),40);t.reset();ok(Double.isNaN(t.average()));
  t.mode(true);t.sample(0,0);t.sample(1000,20);t.sample(2000,40);t.sample(3000,60);t.sample(4000,80);t.sample(5000,100);eq(t.result,4.95);eq(t.best,4.95);
  t.reset();t.mode(true);t.sample(0,50);t.sample(1000,100);ok(Double.isNaN(t.result));t.sample(2000,0);t.sample(6000,100);ok(Double.isNaN(t.result));
  NavParser.Event e=NavParser.parse("Через 350 м поверните направо");ok(e.direction.equals("right")&&e.distance.equals("350 м")&&!e.camera);
  e=NavParser.parse("Камера впереди 1,2 км");ok(e.camera&&e.distance.equals("1,2 км"));e=NavParser.parse("Камера контроля скорости");ok(e.camera&&e.distance.isEmpty());e=NavParser.parse("Маршрут завершён");ok(e.direction.isEmpty()&&!e.camera);e=NavParser.parse("Через 100 м налево");ok(e.direction.equals("left"));
  e=NavParser.parse("Через 250 м направо\nКамера 800 м");ok(e.direction.equals("right")&&e.distance.equals("250 м")&&e.camera&&e.cameraDistance.equals("800 м"));
  e=NavParser.parse("200 м\nПоверните налево");ok(e.distance.equals("200 м"));
  t.reset();t.fuelSample(1000,6,60);t.fuelSample(2000,6,60);t.fuelSample(3000,6,60);t.fuelSample(4000,6,60);t.fuelSample(5000,6,60);eq(t.averageFuel(),10);
  System.out.println("Trip and navigation logic tests passed");
 }
}
