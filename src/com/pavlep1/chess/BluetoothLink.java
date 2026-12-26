package com.pavlep1.chess;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.Vector;
import javax.bluetooth.DiscoveryAgent;
import javax.bluetooth.DiscoveryListener;
import javax.bluetooth.DeviceClass;
import javax.bluetooth.LocalDevice;
import javax.bluetooth.RemoteDevice;
import javax.bluetooth.ServiceRecord;
import javax.bluetooth.UUID;
import javax.microedition.io.Connector;
import javax.microedition.io.StreamConnection;
import javax.microedition.io.StreamConnectionNotifier;

/**
 * Optional JSR-82 Bluetooth Classic transport.
 *
 * Wire format (DataInputStream/DataOutputStream modified UTF):
 *   M|from|to|promotion  - chess move
 *   T|winner             - authoritative host clock expired; 1=White, -1=Black
 *   F|0|0|0              - legacy flag packet
 *
 * The Nokia host is authoritative for the shared chess clock.
 */
final class BluetoothLink implements DiscoveryListener {
    static final String SERVICE_UUID = "6a2f4c7d8e9b4a1c9d0e112233445566";
    private StreamConnection connection;
    private StreamConnectionNotifier notifier;
    private DataInputStream input;
    private DataOutputStream output;
    private final Vector foundDevices = new Vector();
    private volatile boolean inquiryFinished;
    private volatile boolean searchFinished;
    private volatile String discoveredUrl;
    private volatile boolean closed;

    String host() throws Exception {
        LocalDevice local = LocalDevice.getLocalDevice();
        local.setDiscoverable(DiscoveryAgent.GIAC);
        String url = "btspp://localhost:" + SERVICE_UUID
                + ";name=J2MEChess;authenticate=true;encrypt=false";
        notifier = (StreamConnectionNotifier) Connector.open(url);
        connection = notifier.acceptAndOpen();
        openStreams();
        return local.getBluetoothAddress();
    }

    void join(String serviceUrl) throws Exception {
        connection = (StreamConnection) Connector.open(serviceUrl);
        openStreams();
    }

    void discoverAndJoin() throws Exception {
        LocalDevice local = LocalDevice.getLocalDevice();
        DiscoveryAgent agent = local.getDiscoveryAgent();
        foundDevices.removeAllElements();
        inquiryFinished = false;
        if (!agent.startInquiry(DiscoveryAgent.GIAC, this))
            throw new Exception("Bluetooth inquiry could not start");

        int waits = 0;
        while (!inquiryFinished && !closed && waits < 100) {
            Thread.sleep(200);
            waits++;
        }
        if (closed) throw new Exception("Bluetooth discovery cancelled");
        if (!inquiryFinished) throw new Exception("Bluetooth discovery timed out");

        int i;
        for (i = 0; i < foundDevices.size(); i++) {
            RemoteDevice device = (RemoteDevice) foundDevices.elementAt(i);
            searchFinished = false;
            discoveredUrl = null;
            agent.searchServices(null, new UUID[] { new UUID(SERVICE_UUID, false) },
                    device, this);
            waits = 0;
            while (!searchFinished && !closed && waits < 50) {
                Thread.sleep(200);
                waits++;
            }
            if (closed) throw new Exception("Bluetooth discovery cancelled");
            if (!searchFinished) continue;
            if (discoveredUrl != null) {
                join(discoveredUrl);
                return;
            }
        }
        throw new Exception("No J2ME Chess Bluetooth service found");
    }

    public void deviceDiscovered(RemoteDevice device, DeviceClass deviceClass) {
        if (!foundDevices.contains(device)) foundDevices.addElement(device);
    }

    public void inquiryCompleted(int discoveryType) {
        inquiryFinished = true;
    }

    public void servicesDiscovered(int transactionId, ServiceRecord[] records) {
        int i;
        for (i = 0; i < records.length; i++) {
            String url = records[i].getConnectionURL(
                    ServiceRecord.AUTHENTICATE_NOENCRYPT, false);
            if (url != null) {
                discoveredUrl = url;
                break;
            }
        }
    }

    public void serviceSearchCompleted(int transactionId, int responseCode) {
        searchFinished = true;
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

    synchronized void sendTimeout(int winner) throws Exception {
        if (output == null) throw new IllegalStateException("Bluetooth is not connected");
        output.writeUTF("T|" + winner);
        output.flush();
    }

    synchronized void sendFlag() throws Exception {
        if (output == null) throw new IllegalStateException("Bluetooth is not connected");
        output.writeUTF("F|0|0|0");
        output.flush();
    }

    /**
     * Blocks until a complete packet arrives.
     * Returns {from,to,promotion} for moves, {-2,winner,0} for host timeout,
     * or {-1,0,0} for a legacy flag packet.
     */
    int[] receiveMove() throws Exception {
        if (input == null) throw new IllegalStateException("Bluetooth is not connected");
        String packet = input.readUTF();
        String[] fields = split(packet);

        if (fields.length == 2 && "T".equals(fields[0])) {
            int winner = Integer.parseInt(fields[1]);
            if (winner != 1 && winner != -1) throw new Exception("Invalid timeout packet");
            return new int[] { -2, winner, 0 };
        }
        if (fields.length == 4 && "F".equals(fields[0]))
            return new int[] { -1, 0, 0 };
        if (fields.length != 4 || !"M".equals(fields[0]))
            throw new Exception("Invalid chess packet");

        int[] move = new int[3];
        move[0] = Integer.parseInt(fields[1]);
        move[1] = Integer.parseInt(fields[2]);
        move[2] = Integer.parseInt(fields[3]);
        if (move[0] < 0 || move[0] > 63 || move[1] < 0 || move[1] > 63)
            throw new Exception("Move is outside the board");
        if (move[2] < 0 || move[2] > 5)
            throw new Exception("Invalid promotion piece");
        return move;
    }

    private String[] split(String value) {
        int a = value.indexOf('|');
        int b = a < 0 ? -1 : value.indexOf('|', a + 1);
        int c = b < 0 ? -1 : value.indexOf('|', b + 1);
        if (a < 0) return new String[0];
        if (b < 0) {
            String[] two = new String[2];
            two[0] = value.substring(0, a);
            two[1] = value.substring(a + 1);
            return two;
        }
        if (c < 0) return new String[0];
        String[] four = new String[4];
        four[0] = value.substring(0, a);
        four[1] = value.substring(a + 1, b);
        four[2] = value.substring(b + 1, c);
        four[3] = value.substring(c + 1);
        return four;
    }

    void close() {
        closed = true;
        try { if (input != null) input.close(); } catch (Exception ignored) { }
        try { if (output != null) output.close(); } catch (Exception ignored) { }
        try { if (connection != null) connection.close(); } catch (Exception ignored) { }
        try { if (notifier != null) notifier.close(); } catch (Exception ignored) { }
        input = null;
        output = null;
        connection = null;
        notifier = null;
    }
}
