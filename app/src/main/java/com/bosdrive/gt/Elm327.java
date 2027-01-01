package com.bosdrive.gt;

import java.io.EOFException;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

/** Serial protocol used on the USB worker. Only reads vehicle data. */
final class Elm327 {
    static final int[] BAUDS = {38400, 115200, 9600, 57600, 19200};
    private static final Pattern ID = Pattern.compile(
            "(?:ELM\\s*32[07]|STN[0-9]{3,}|OBDLINK|V-LINK|VLINK|OBDII|OBD2|OBD-II)");
    interface Wire {
        void configure(int baud) throws IOException;
        void send(byte[] data) throws IOException;
        int receive(byte[] into, int timeoutMs) throws IOException;
        long millis();
    }
    static final class NoAdapter extends IOException {}
    static final class NoEcu extends IOException {}
    private final Wire wire;
    private final byte[] scratch = new byte[512];
    private int misses;
    private boolean first = true;
    private double coolant = Double.NaN;
    private long nextTemp;
    private double load=Double.NaN,volts=Double.NaN,fuel=Double.NaN;
    private int probe=0,extraIndex=0;
    private boolean hasLoad,hasVolts,hasFuel;
    private long nextExtra;
    Elm327(Wire wire) { this.wire = wire; }

    private static void check() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
    }
    private void drain() throws IOException {
        for (int i=0; i<8; i++) {
            check();
            if (wire.receive(scratch, 40) <= 0) break;
        }
    }
    private String ask(String cmd, int timeout) throws IOException {
        check();
        wire.send((cmd+"\r").getBytes(StandardCharsets.US_ASCII));
        long until = wire.millis()+timeout;
        StringBuilder text = new StringBuilder();
        while (true) {
            check();
            long left = until-wire.millis();
            if (left<=0) throw new SocketTimeoutException(cmd);
            int count=wire.receive(scratch, (int)Math.min(left, 160));
            if (count<0) throw new EOFException();
            for (int i=0; i<count; i++) {
                int c=scratch[i]&255;
                if (c=='>') return text.toString().trim().toUpperCase(Locale.ROOT);
                if (text.length()>=4096) throw new IOException("ELM frame too long");
                if (c!=0) text.append((char)c);
            }
        }
    }
    // Probe only the user-selected USB port. Never change the adapter's stored baud.
    int identify(int requested) throws IOException {
        for (int rate : BAUDS) {
            if (requested!=0 && requested!=rate) continue;
            check();
            wire.configure(rate);
            drain();
            // The first probe can contain remnants of an earlier baud or boot banner.
            for (int i=0;i<2;i++) {
                try {
                    String id=ask("ATI",i==0 ? 650 : 850);
                    if (ID.matcher(id).find()) return rate;
                } catch (SocketTimeoutException ignored) { /* try once more */ }
            }
        }
        throw new NoAdapter();
    }
    void initialize() throws IOException {
        ask("ATZ", 4500);
        for (String cmd : new String[]{"ATE0","ATL0","ATS0","ATH0","ATSP0"}) {
            String result=ask(cmd, 1800);
            if (!result.contains("OK") && !cmd.equals("ATS0"))
                throw new IOException("ELM rejected "+cmd);
        }
        misses=0;
        first=true;
        nextTemp=0;
        coolant=Double.NaN;load=volts=fuel=Double.NaN;probe=extraIndex=0;nextExtra=0;hasLoad=hasVolts=hasFuel=false;
    }
    static final class Sample {
        final double rpm, temp, load, volts, fuel;
        Sample(double r, double t,double l,double v,double f) { rpm=r; temp=t;load=l;volts=v;fuel=f; }
        boolean any() { return Double.isFinite(rpm) || Double.isFinite(temp); }
    }
    Sample poll() throws IOException {
        // First request gives ATSP0 enough time to search for the vehicle protocol.
        double rpm=Pids.read(ask("010C",first ? 20000 : 4500),"0C");
        first=false;
        if (!Double.isFinite(rpm) || wire.millis()>=nextTemp) {
            coolant=Pids.read(ask("0105",4500),"05");
            nextTemp=wire.millis()+2000;
        }
        if (Double.isFinite(rpm)||Double.isFinite(coolant)) {
            if(wire.millis()>=nextExtra){
                if(probe==0){hasLoad=Pids.supported(ask("0100",4500),0,4);probe++;}
                else if(probe==1){String supported=ask("0140",4500);hasVolts=Pids.supported(supported,64,0x42);hasFuel=Pids.supported(supported,64,0x5E);probe++;}
                else {for(int i=0;i<3;i++){int index=extraIndex++%3;
                    if(index==0&&hasLoad){load=Pids.read(ask("0104",4500),"04");break;}
                    if(index==1&&hasVolts){volts=Pids.read(ask("0142",4500),"42");break;}
                    if(index==2&&hasFuel){fuel=Pids.read(ask("015E",4500),"5E");break;}
                }}
                nextExtra=wire.millis()+800;
            }
        }else load=volts=fuel=Double.NaN;
        Sample sample=new Sample(rpm,coolant,load,volts,fuel);
        if (sample.any()) misses=0;
        else if (++misses>=3) throw new NoEcu();
        return sample;
    }
}
