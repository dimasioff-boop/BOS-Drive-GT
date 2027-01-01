package com.bosdrive.gt;

import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.SystemClock;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import java.io.IOException;
import java.net.SocketTimeoutException;

/** All blocking USB calls, including release, stay off the UI thread. */
final class UsbElmWorker implements Runnable, Elm327.Wire {
    interface Sink {
        void data(double rpm, double temp,double load,double volts,double fuel, String status, String detail);
        void ended(String status, String detail, boolean hadData);
    }
    private final UsbManager manager;
    private final UsbSerialPort port;
    private final int requestedRate;
    private final Sink sink;

    UsbElmWorker(UsbManager manager, UsbSerialPort port, int requestedRate, Sink sink) {
        this.manager=manager;
        this.port=port;
        this.requestedRate=requestedRate;
        this.sink=sink;
    }
    @Override public long millis() { return SystemClock.elapsedRealtime(); }
    @Override public void configure(int baud) throws IOException {
        port.setParameters(baud,8,UsbSerialPort.STOPBITS_1,UsbSerialPort.PARITY_NONE);
        try { port.purgeHwBuffers(true,true); } catch (UnsupportedOperationException ignored) {}
    }
    @Override public void send(byte[] data) throws IOException { port.write(data,800); }
    @Override public int receive(byte[] into, int timeout) throws IOException {
        return port.read(into,timeout);
    }

    @Override public void run() {
        UsbDeviceConnection raw=null;
        boolean opened=false, hadData=false, talkingToEcu=false;
        String reason="USB · обрыв", detail="Связь с адаптером прервалась";
        try {
            raw=manager.openDevice(port.getDevice());
            if (raw==null) throw new IOException("USB open");
            port.open(raw);
            opened=true;
            Elm327 elm=new Elm327(this);
            int baud=elm.identify(requestedRate);
            String link="ELM327 · "+baud+" бод";
            sink.data(Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,"USB · ELM",link+" · настройка");
            elm.initialize();
            talkingToEcu=true;
            sink.data(Double.NaN,Double.NaN,Double.NaN,Double.NaN,Double.NaN,"USB · поиск ЭБУ",link+" · поиск протокола ЭБУ");
            while (!Thread.currentThread().isInterrupted()) {
                Elm327.Sample sample=elm.poll();
                hadData|=sample.any();
                String state=sample.any() ? "USB · ЭБУ" : "USB · нет ЭБУ";
                String info=sample.any() ? "данные ЭБУ" : "нет ответов ЭБУ";
                sink.data(sample.rpm,sample.temp,sample.load,sample.volts,sample.fuel,state,link+" · "+info);
                Thread.sleep(350);
            }
        } catch (Elm327.NoAdapter e) {
            reason="USB · нет ELM";
            detail="Порт открыт, но ELM327 не опознан. Проверь адаптер и скорость";
        } catch (Elm327.NoEcu e) {
            reason="USB · нет ЭБУ";
            detail="ELM327 ответил, ЭБУ не прислал обороты и температуру. Проверь зажигание";
        } catch (SocketTimeoutException e) {
            reason=talkingToEcu ? "USB · таймаут" : "USB · нет ELM";
            detail=talkingToEcu ? "Нет ответа на запрос к ЭБУ" : "Тайм-аут настройки ELM327";
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        } catch (SecurityException e) {
            reason="USB · доступ";
            detail="Android не разрешил открыть USB";
        } catch (IOException | RuntimeException e) {
            if (!opened) {
                reason="USB · порт";
                detail="Не удалось открыть порт. Закрой другие программы диагностики";
            } else if (!talkingToEcu) {
                reason="USB · ошибка";
                detail="Ошибка настройки порта или ELM327";
            }
        } finally {
            if (opened) {
                try { port.close(); } catch (IOException | RuntimeException ignored) {}
            } else if (raw!=null) {
                raw.close();
            }
            sink.ended(reason,detail,hadData);
        }
    }
}
