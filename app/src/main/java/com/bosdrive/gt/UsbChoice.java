package com.bosdrive.gt;

import java.util.List;

/** A device path changes on replug. Persist VID, PID, port and serial if available. */
final class UsbChoice {
    static final class Key {
        final String path;
        final int vid, pid, port;
        Key(String path, int vid, int pid, int port) {
            this.path=path;
            this.vid=vid;
            this.pid=pid;
            this.port=port;
        }
    }
    static final int MISSING=-1, AMBIGUOUS=-2;
    static int resolve(List<Key> keys, int vid, int pid, int port, String chosenPath) {
        int found=MISSING;
        for (int i=0;i<keys.size();i++) {
            Key k=keys.get(i);
            if (k.vid!=vid || k.pid!=pid || k.port!=port) continue;
            if (k.path.equals(chosenPath)) return i;
            found=found==MISSING ? i : AMBIGUOUS;
        }
        return found;
    }
    static boolean sameSerial(String saved, String serial) {
        return saved.isEmpty() || saved.equals(serial);
    }
    static long backoff(int index) {
        return Math.min(30000L,3000L << Math.min(4,Math.max(0,index)));
    }
}
