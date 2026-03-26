import java.io.*;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class app {

    private static StringBuilder scan_results = new StringBuilder();
    private static ExecutorService executor;
    private static final int THREAD_POOL_SIZE = 20;

    public static void main(String[] args) {

        show_motion(1);
        String subnet = "";
        boolean port_scan = false;
        boolean ip_scan = false;

        int windows_token = 0;
        int linux_token = 0;
        int macos_token = 0;
        int airplay_token = 0;

        ArrayList<Integer> win = new ArrayList<>();
        ArrayList<Integer> linux_server = new ArrayList<>();
        ArrayList<Integer> macos = new ArrayList<>();

        int SMB = 445;
        int Netbios = 139;
        int RDP = 3389;
        int ssh = 22;
        int ipp = 631;
        int AFP = 548;
        int Vnc = 5900;
        int HTTP = 80;
        int HTTPS = 443;
        int smt = 25;
        int nfs = 2049;
        int Airplay = 7000;
        int Airplay_2 = 5000;
        int airplay_mirroring = 7001;
        
        win.add(SMB);
        win.add(Netbios);
        win.add(RDP);
        linux_server.add(ssh);
        linux_server.add(smt);
        linux_server.add(nfs);
        linux_server.add(HTTPS);
        linux_server.add(HTTP);
        linux_server.add(Vnc);
        macos.add(ipp);
        macos.add(AFP);
        macos.add(Airplay);
        macos.add(Airplay_2);
        macos.add(airplay_mirroring);

        // Parse command line arguments
        if (args.length > 0) {
            if (args[0].equals("-p")) {
                port_scan = true;
                if (args.length > 1) {
                    subnet = args[1];
                    System.out.println("Port scan initialized on IP: " + subnet);
                } else {
                    System.out.println("Error: -p requires an IP address");
                    return;
                }
            } else {
                subnet = args[0];
                ip_scan = true;
                System.out.println("Set subnet: " + subnet);
            }
        } else {
            System.out.println("Usage:");
            System.out.println("  IP Scan:   java app 192.168.2.");
            System.out.println("  Port Scan: java app -p 192.168.2.10");
            return;
        }

        executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
        scan_results.append("=== Network Scan Results ===\n");
        scan_results.append("Timestamp: ").append(LocalDateTime.now()).append("\n");
        scan_results.append("Target: ").append(subnet).append("\n\n");

        if (ip_scan) {
            System.out.println("IP scan activated");
            scan_ip(subnet, win, linux_server, macos);
        }
        
        if (port_scan) {
            show_motion(2);
            scan_ports(subnet, win, linux_server, macos);
        }

        executor.shutdown();
        try {
            executor.awaitTermination(5, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            System.out.println("Thread pool interrupted");
        }

        System.out.println("\nScan finished. Save results? (y/n)");
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        try {
            String response = reader.readLine();
            if (response.equalsIgnoreCase("y")) {
                String filename = "scan_results_" + System.currentTimeMillis() + ".txt";
                writeToFile(filename, scan_results.toString());
                System.out.println("Results saved to: " + filename);
            }
        } catch (IOException e) {
            System.out.println("Error reading input: " + e.getMessage());
        }
    }

    private static void scan_ports(String host, List<Integer> win, List<Integer> linux_server, List<Integer> macos) {
        int windows_token = 0;
        int linux_token = 0;
        int macos_token = 0;
        int airplay_token = 0;

        for (int port : win) {
            if (isPortOpen(host, port, 100)) {
                System.out.println("Port " + port + " is open");
                scan_results.append("Port ").append(port).append(" (SMB/NetBIOS/RDP) is open\n");

                String banner = grabBanner(host, port);
                if (banner != null) {
                    System.out.println("Banner: " + banner);
                    scan_results.append("  Banner: ").append(banner).append("\n");
                }
                windows_token++;
            }
        }

        for (int port : linux_server) {
            if (isPortOpen(host, port, 100)) {
                System.out.println("Port " + port + " is open");
                scan_results.append("Port ").append(port).append(" (Linux/Server) is open\n");

                String banner = grabBanner(host, port);
                if (banner != null) {
                    System.out.println("Banner: " + banner);
                    scan_results.append("  Banner: ").append(banner).append("\n");
                }

                if (port == 80 || port == 443) {
                    String server = grabHTTPServer(host, port);
                    if (server != null) {
                        System.out.println(server);
                        scan_results.append("  ").append(server).append("\n");
                    }
                }
                linux_token++;
            }
        }

        for (int port : macos) {
            if (isPortOpen(host, port, 100)) {
                System.out.println("Port " + port + " is open");
                scan_results.append("Port ").append(port).append(" (macOS) is open\n");

                String banner = grabBanner(host, port);
                if (banner != null) {
                    System.out.println("Banner: " + banner);
                    scan_results.append("  Banner: ").append(banner).append("\n");
                }
                macos_token++;

                if (port == 7000 || port == 5000 || port == 7001) {
                    airplay_token++;
                }
            }
        }

        int overall_token = windows_token + linux_token + macos_token;
        scan_results.append("\n=== OS Guessing Results ===\n");

        if (overall_token > 0) {
            System.out.println("\nRandom OS guessing:");
            System.out.println("Windows probability: " + (windows_token * 100) / overall_token + "%");
            System.out.println("Linux probability: " + (linux_token * 100) / overall_token + "%");
            System.out.println("macOS probability: " + (macos_token * 100) / overall_token + "%");

            scan_results.append("Windows probability: ").append((windows_token * 100) / overall_token).append("%\n");
            scan_results.append("Linux probability: ").append((linux_token * 100) / overall_token).append("%\n");
            scan_results.append("macOS probability: ").append((macos_token * 100) / overall_token).append("%\n");
        }

        if (macos_token > 0 && airplay_token > 0) {
            System.out.println("Device uses AirPlay ports --> could be an Apple device");
            scan_results.append("Device uses AirPlay ports --> could be an Apple device\n");
        }
    }

    public static boolean isPortOpen(String host, int port, int timeout) {
        try {
            Socket socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), timeout);
            socket.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String grabBanner(String host, int port) {
        try {
            Socket socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), 2000);
            socket.setSoTimeout(2000);

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));

            String banner = reader.readLine();
            socket.close();

            return banner;

        } catch (Exception e) {
            return null;
        }
    }

    public static String grabHTTPServer(String host, int port) {
        try {
            Socket socket = new Socket(host, port);

            PrintWriter out = new PrintWriter(socket.getOutputStream());

            out.print("GET / HTTP/1.1\r\n");
            out.print("Host: " + host + "\r\n");
            out.print("Connection: close\r\n");
            out.print("\r\n");
            out.flush();

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));

            String line;

            while ((line = reader.readLine()) != null) {
                if (line.toLowerCase().startsWith("server:")) {
                    socket.close();
                    return line;
                }
                if (line.isEmpty()) break;
            }

            socket.close();

        } catch (Exception e) {
            return null;
        }

        return null;
    }

    public static int getTTL(String host) {
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"ping", "-c", "1", host});

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()));

            String line;

            while ((line = reader.readLine()) != null) {
                if (line.contains("ttl=")) {
                    String ttl = line.split("ttl=")[1].split(" ")[0];
                    return Integer.parseInt(ttl);
                }
            }

        } catch (Exception e) {
            return -1;
        }

        return -1;
    }

    public static String getMacVendor(String host) {
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"arp", host});

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()));

            String line;

            while ((line = reader.readLine()) != null) {
                if (line.contains(":")) {
                    String[] parts = line.split(" ");
                    for (String part : parts) {
                        if (part.contains(":")) {
                            return part;
                        }
                    }
                }
            }

        } catch (Exception e) {
            return null;
        }

        return null;
    }

    public static void scan_ip(String subnet, List<Integer> win, List<Integer> linux_server, List<Integer> macos) {
        String yellow = "\u001B[33m";
        String reset = "\u001B[0m";
        String red = "\u001B[31m";

        List<Future<?>> futures = new ArrayList<>();

        for (int i = 1; i < 255; i++) {
            final int index = i;
            futures.add(executor.submit(() -> {
                String host = subnet + index;

                if (index % 10 == 0) {
                    System.out.print("\rProgress: " + index + "/254");
                }

                try {
                    InetAddress address = InetAddress.getByName(host);

                    if (address.isReachable(1000)) {
                        System.out.println("\n" + yellow + "IP: " + address.getHostAddress() + " is up" + reset);
                        scan_results.append("IP: ").append(address.getHostAddress()).append(" is up\n");

                        int ttl = getTTL(host);
                        System.out.println("TTL: " + ttl);
                        scan_results.append("  TTL: ").append(ttl).append("\n");

                        if (ttl > 120) {
                            System.out.println("Maybe Windows or embedded device");
                            scan_results.append("  OS guess: Windows or embedded device\n");
                        }

                        if (ttl <= 70 && ttl > 0) {
                            System.out.println(red + "OS guess: maybe Linux/macOS" + reset);
                            scan_results.append("  OS guess: Linux/macOS\n");
                        }

                        String mac = getMacVendor(host);
                        if (mac != null) {
                            System.out.println("MAC: " + mac);
                            scan_results.append("  MAC: ").append(mac).append("\n");
                        }
                        scan_results.append("\n");
                    }
                } catch (UnknownHostException e) {
                    // Host not reachable, skip silently
                } catch (IOException e) {
                    // Error, skip silently
                }
            }));
        }

        for (Future<?> future : futures) {
            try {
                future.get();
            } catch (InterruptedException | ExecutionException e) {
                System.err.println("Error during IP scan: " + e.getMessage());
            }
        }

        System.out.println(yellow + "\n\nIP Scan Complete.\nFor more advanced OS guessing, run a port scan with: java app -p <IP>" + reset);
        scan_results.append("\n=== Scan Complete ===\n");
    }

    public static void writeToFile(String filename, String text) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filename, true))) {
            writer.write(text);
            writer.newLine();
        } catch (IOException e) {
            System.out.println("Error writing to file: " + e.getMessage());
        }
    }

    public static void show_motion(int step) {
        String cyan = "\u001B[36m";
        String reset = "\u001B[0m";

        if (step == 1) {
            System.out.println(cyan + """
 _   _      _                      _
| \\ | | ___| |___      _____  _ __| | __
|  \\| |/ _ \\ __\\ \\ /\\ / / _ \\| '__| |/ /
| |\\  |  __/ |_ \\ V  V / (_) | |  |   <
|_| \\_|\\___|\\__| \\_/\\_/ \\___/|_|  |_|\\_\\
""" + reset);
        }

        if (step == 2) {
            System.out.println(cyan + "Port scan activated\n" +
                    "The following listed ports will be scanned and based on the open ports the OS will be guessed" + reset);
        }
    }
}
