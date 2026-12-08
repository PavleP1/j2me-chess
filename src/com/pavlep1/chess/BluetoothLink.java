package com.pavlep1.chess;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import javax.bluetooth.DiscoveryAgent;
import javax.bluetooth.LocalDevice;
import javax.bluetooth.UUID;
import javax.microedition.io.Connector;
import javax.microedition.io.StreamConnection;
import javax.microedition.io.StreamConnectionNotifier;

/**
 * Optional JSR-82 Bluetooth Classic transport.
 * The phone must provide JSR-82 and RFCOMM (btspp) support.
 */
final class BluetoothLink {
    static final String SERVICE_UUID = "6a2f4c7d8e9b4a1c9d0e112233445566";
    private StreamConnection connection;
    private StreamConnectionNotifier notifier;
    private DataInputStream input;
    private DataOutputStream output;

    String host() throws Exception {
        LocalDevice local = LocalDevice.getLocalDevice();
        local.setDiscoverable(DiscoveryAgent.GIAC);
        String url = "btspp://localhost:" + SERVICE_UUID + ";name=J2MEChess;authenticate=false;encrypt=false";
        notifier = (StreamConnectionNotifier) Connector.open(url);
        connection = notifier.acceptAndOpen();
        openStreams();
        return local.getBluetoothAddress();
    }

    void join(String serviceUrl) throws Exception {
        connection = (StreamConnection) Connector.open(serviceUrl);
        openStreams();
    }

    private void openStreams() throws Exception {
        input = connection.openDataInputStream();
        output = connection.openDataOutputStream();
    }

    synchronized void sendMove(int from, int to, int promotion) throws Exception {
        if (output == null) throw new IllegalStateException("Bluetooth is not connected");
        output.writeUTF("M|" + from + "|" + to + "|" + promotion);
        output.flush();
    }

    synchronized int[] receiveMove() throws Exception {
        if (input == null) throw new IllegalStateException("Bluetooth is not connected");
        String packet = input.readUTF();
        String[] fields = split(packet);
        if (fields.length != 4 || !"M".equals(fields[0]))
            throw new Exception("Invalid chess packet");
        int[] move = new int[3];
        move[0] = Integer.parseInt(fields[1]);
        move[1] = Integer.parseInt(fields[2]);
        move[2] = Integer.parseInt(fields[3]);
        if (move[0] < 0 || move[0] > 63 || move[1] < 0 || move[1] > 63)
            throw new Exception("Move is outside the board");
        return move;
    }

    private String[] split(String value) {
        int a = value.indexOf('|');
        int b = a < 0 ? -1 : value.indexOf('|', a + 1);
        int c = b < 0 ? -1 : value.indexOf('|', b + 1);
        if (a < 0 || b < 0 || c < 0) return new String[0];
        String[] out = new String[4];
        out[0] = value.substring(0, a);
        out[1] = value.substring(a + 1, b);
        out[2] = value.substring(b + 1, c);
        out[3] = value.substring(c + 1);
        return out;
    }

    void close() {
        try { if (input != null) input.close(); } catch (Exception ignored) { }
        try { if (output != null) output.close(); } catch (Exception ignored) { }
        try { if (connection != null) connection.close(); } catch (Exception ignored) { }
        try { if (notifier != null) notifier.close(); } catch (Exception ignored) { }
        input = null; output = null; connection = null; notifier = null;
    }
}
