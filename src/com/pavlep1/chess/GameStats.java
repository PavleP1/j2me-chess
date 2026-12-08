package com.pavlep1.chess;

import javax.microedition.rms.RecordStore;

/** Small per-profile match statistics stored in MIDP RMS. */
final class GameStats {
    static int[] read(int profile) {
        int[] values = {0, 0, 0, 0}; // games, white wins, black wins, draws
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(storeName(profile), false);
            if (rs.getNumRecords() > 0) {
                byte[] data = rs.getRecord(1);
                if (data.length >= 16) {
                    int i;
                    for (i = 0; i < 4; i++) {
                        int p = i * 4;
                        values[i] = ((data[p] & 255) << 24) |
                                ((data[p + 1] & 255) << 16) |
                                ((data[p + 2] & 255) << 8) |
                                (data[p + 3] & 255);
                    }
                }
            }
            rs.closeRecordStore();
        } catch (Exception e) {
            try { if (rs != null) rs.closeRecordStore(); } catch (Exception ignored) { }
        }
        return values;
    }

    static void record(int profile, int winner) {
        int[] values = read(profile);
        values[0]++;
        if (winner > 0) values[1]++;
        else if (winner < 0) values[2]++;
        else values[3]++;
        byte[] data = new byte[16];
        int i;
        for (i = 0; i < 4; i++) {
            int p = i * 4;
            data[p] = (byte) (values[i] >> 24);
            data[p + 1] = (byte) (values[i] >> 16);
            data[p + 2] = (byte) (values[i] >> 8);
            data[p + 3] = (byte) values[i];
        }
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(storeName(profile), true);
            if (rs.getNumRecords() == 0) rs.addRecord(data, 0, data.length);
            else rs.setRecord(1, data, 0, data.length);
            rs.closeRecordStore();
        } catch (Exception e) {
            try { if (rs != null) rs.closeRecordStore(); } catch (Exception ignored) { }
        }
    }

    private static String storeName(int profile) {
        return "J2MEStats" + profile;
    }
}
