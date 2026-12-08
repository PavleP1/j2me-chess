package com.pavlep1.chess;

import javax.microedition.rms.RecordStore;

/** One-slot save game using the standard MIDP Record Management System. */
final class GameStore {
    private static final String STORE = "J2MEChessSave";

    static boolean save(ChessEngine engine) {
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(STORE, true);
            byte[] data = engine.encode();
            if (rs.getNumRecords() == 0) rs.addRecord(data, 0, data.length);
            else rs.setRecord(1, data, 0, data.length);
            rs.closeRecordStore();
            return true;
        } catch (Exception e) {
            try { if (rs != null) rs.closeRecordStore(); } catch (Exception ignored) { }
            return false;
        }
    }

    static boolean load(ChessEngine engine) {
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(STORE, false);
            if (rs.getNumRecords() == 0) {
                rs.closeRecordStore();
                return false;
            }
            byte[] data = rs.getRecord(1);
            rs.closeRecordStore();
            return engine.decode(data);
        } catch (Exception e) {
            try { if (rs != null) rs.closeRecordStore(); } catch (Exception ignored) { }
            return false;
        }
    }
}
