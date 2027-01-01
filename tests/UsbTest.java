package com.bosdrive.gt;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.net.SocketTimeoutException;

public class UsbTest {
    private static int passed;
    static void check(boolean ok,String name) {
        if (!ok) throw new AssertionError(name);
        passed++;
    }

    /** Fake clock and serial bus. A reply is deliberately split into short chunks. */
    static final class Bus implements Elm327.Wire {
        int baud, correct=38400, packet=2;
        long ms=100, delay;
        String reply="", id="ELM327 v1.5", rpm="41 0C 0B B8", temp="41057C";
        boolean lost;
        final List<String> commands=new ArrayList<>();
        final List<Integer> tried=new ArrayList<>();
        public long millis() { return ms; }
        public void configure(int b) { baud=b; tried.add(b); }
        public void send(byte[] data) throws IOException {
            if (lost) throw new EOFException();
            String wire=new String(data,StandardCharsets.US_ASCII);
            if (!wire.endsWith("\r")) throw new AssertionError("ELM terminator");
            String cmd=wire.trim();
            commands.add(cmd);
            if (baud!=correct) {reply="";return;}
            switch(cmd) {
                case "ATI": reply="ATI\r\n"+id+"\r\n>"; break;
                case "ATZ": reply=id+"\r>"; break;
                case "ATE0": case "ATL0": case "ATS0": case "ATH0": case "ATSP0":
                    reply="OK\r>"; break;
                case "010C": reply="SEARCHING...\r"+rpm+"\r>";break;
                case "0105": reply=temp+"\r>";break;
                case "0100": case "0140": reply="NO DATA\r>";break;
                default: throw new AssertionError("Unexpected write: "+cmd);
            }
        }
        public int receive(byte[] into, int timeout) {
            if (delay>0) {long d=Math.min(delay,timeout);ms+=d;delay-=d;return 0;}
            if(reply.isEmpty()){ms+=timeout;return 0;}
            int n=Math.min(packet,reply.length());
            System.arraycopy(reply.substring(0,n).getBytes(StandardCharsets.US_ASCII),0,into,0,n);
            reply=reply.substring(n);
            return n;
        }
    }

    public static void main(String[] args) throws Exception {
        for(int b: Elm327.BAUDS) {
            Bus bus=new Bus(); bus.correct=b;
            check(new Elm327(bus).identify(0)==b,"auto "+b);
            check(bus.tried.get(0)==38400,"preferred rate");
        }
        Bus manual=new Bus(); manual.correct=115200;
        check(new Elm327(manual).identify(115200)==115200 && manual.tried.size()==1,"manual");
        Bus unknown=new Bus(); unknown.id="unrelated serial device";
        try { new Elm327(unknown).identify(38400); throw new AssertionError("false positive"); }
        catch(Elm327.NoAdapter ok) {check(new HashSet<>(unknown.commands).equals(Collections.singleton("ATI")),"guard");}
        Bus b=new Bus(); b.packet=1;
        Elm327 elm=new Elm327(b);
        elm.identify(0);elm.initialize();
        b.delay=12000;
        Elm327.Sample s=elm.poll();
        check(s.rpm==750 && s.temp==84,"fragments, long initial search");
        check(b.commands.equals(Arrays.asList("ATI","ATZ","ATE0","ATL0","ATS0","ATH0","ATSP0","010C","0105","0100")),"commands");
        b.rpm="410C0000";b.temp="NO DATA";
        check(elm.poll().rpm==0,"engine off, valid zero");
        b.ms+=2100;
        s=elm.poll();
        check(Double.isNaN(s.temp)&&s.rpm==0,"discard unavailable temperature");
        b.rpm="UNABLE TO CONNECT";b.temp="41 05 80";
        s=elm.poll();
        check(Double.isNaN(s.rpm)&&s.temp==88,"temperature alone");
        b.temp="NO DATA";
        check(!elm.poll().any() && !elm.poll().any(),"suppress stale values");
        try {elm.poll();throw new AssertionError("endless retries");}
        catch(Elm327.NoEcu expected) {passed++;}
        b.rpm="410C1F40";b.temp="41 05 5A";
        elm.initialize();
        s=elm.poll();
        check(s.rpm==2000&&s.temp==50,"re-initialization after silence");
        b.delay=5500;
        try {elm.poll();throw new AssertionError("missing timeout");}
        catch(SocketTimeoutException expected){passed++;}
        b.lost=true;
        try {elm.poll();throw new AssertionError("missing disconnect");}
        catch(EOFException expected){passed++;}
        Thread.currentThread().interrupt();
        try {elm.poll(); throw new AssertionError("continued after cancellation");}
        catch(InterruptedIOException expected){check(Thread.interrupted(),"interrupt preserved");}
        List<UsbChoice.Key> keys=Arrays.asList(new UsbChoice.Key("X",0x0403,0x6001,0),
            new UsbChoice.Key("Y",0x0403,0x6001,0),new UsbChoice.Key("Z",0x1a86,0x7523,0));
        check(UsbChoice.resolve(keys,0x0403,0x6001,0,"")==UsbChoice.AMBIGUOUS,"duplicate FTDI");
        check(UsbChoice.resolve(keys,0x0403,0x6001,0,"Y")==1,"explicit port");
        check(UsbChoice.resolve(keys,0x0403,0x6001,1,"")==UsbChoice.MISSING,"wrong port");
        check(UsbChoice.resolve(keys,0x1a86,0x7523,0,"old")==2,"replug, path changed");
        check(!UsbChoice.sameSerial("X","Y")&&!UsbChoice.sameSerial("X",""),"wrong serial");
        check(UsbChoice.sameSerial("X","X")&&UsbChoice.sameSerial("","Y"),"same serial or first grant");
        check(UsbChoice.backoff(0)==3000 && UsbChoice.backoff(1)==6000 && UsbChoice.backoff(9)==30000,"retry delay");
        System.out.println("USB + ELM327: "+passed+" checks passed (simulated serial port)");
    }
}
