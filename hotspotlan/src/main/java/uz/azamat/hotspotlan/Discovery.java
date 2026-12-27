package uz.azamat.hotspotlan;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Sends and receives "a world is open here" messages over the hotspot. */
class Discovery extends Thread {

    static class Room {
        final InetAddress address;
        final int port;
        final String name;
        final long seen = System.currentTimeMillis();

        Room(InetAddress address, int port, String name) {
            this.address = address;
            this.port = port;
            this.name = name;
        }
    }

    final Map<String, Room> rooms = new ConcurrentHashMap<>();

    Discovery() {
        super("HotspotLAN-listener");
        setDaemon(true);
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket(null)) {
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(HotspotLan.DISCOVERY_PORT));
            byte[] buffer = new byte[1024];
            while (true) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                String text = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8);
                String[] parts = text.split(";", 3);
                if (parts.length != 3 || !parts[0].equals(HotspotLan.HEADER)) {
                    continue;
                }
                try {
                    int port = Integer.parseInt(parts[1]);
                    if (port > 0 && port <= 65535) {
                        InetAddress from = packet.getAddress();
                        rooms.put(from.getHostAddress() + ":" + port, new Room(from, port, parts[2]));
                    }
                } catch (NumberFormatException ignored) {
                    // not our message
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** Broadcasts on every network interface, so the hotspot interface is always included. */
    static void announce(final int port, final String name) {
        Thread sender = new Thread(() -> {
            byte[] data = (HotspotLan.HEADER + ";" + port + ";" + name).getBytes(StandardCharsets.UTF_8);
            try (DatagramSocket socket = new DatagramSocket()) {
                socket.setBroadcast(true);
                for (NetworkInterface net : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                    if (!net.isUp() || net.isLoopback()) {
                        continue;
                    }
                    for (InterfaceAddress address : net.getInterfaceAddresses()) {
                        InetAddress broadcast = address.getBroadcast();
                        if (broadcast != null) {
                            try {
                                socket.send(new DatagramPacket(data, data.length, broadcast, HotspotLan.DISCOVERY_PORT));
                            } catch (Exception ignored) {
                                // some interfaces (mobile data) refuse broadcasts
                            }
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, "HotspotLAN-sender");
        sender.setDaemon(true);
        sender.start();
    }
}
