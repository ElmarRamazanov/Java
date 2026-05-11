import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;


public class ServerApp extends JFrame {
    private final JTextField ipField;
    private final JTextField portField;
    private final JLabel statusLabel;
    private final JButton startButton;
    private final JButton stopButton;
    private final JButton clearLogButton;
    private final JTextArea logArea;

    private volatile boolean running; // Flag to control server loop.
    private ServerSocket serverSocket; // Server socket for accepting clients.
    private final Set<Socket> activeClients = Collections.synchronizedSet(new HashSet<>());
    private final Path dataDir = AppConfig.resolveDataDir();

// --------------------------------------------- SERVER GUI -----------------------------------------------
    // Constructor to set up the GUI and initialize components.
    public ServerApp() {
        super("Inventory Server");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(760, 520);
        setLocationRelativeTo(null);

        ipField = new JTextField(getLocalIpAddress());
        ipField.setEditable(false);

        portField = new JTextField(String.valueOf(AppConfig.getDefaultPort()));

        statusLabel = new JLabel("STOPPED");
        statusLabel.setOpaque(true);
        statusLabel.setBackground(new Color(200, 60, 60));
        statusLabel.setForeground(Color.WHITE);

        startButton = new JButton("Start");
        stopButton = new JButton("Stop");
        stopButton.setEnabled(false);

        clearLogButton = new JButton("Clear Log");
        logArea = new JTextArea();
        logArea.setEditable(false);

        layoutComponents();
        attachListeners();
    }

    private void layoutComponents() {
        JPanel infoPanel = new JPanel(new GridLayout(2, 1, 8, 8));

        JPanel ipPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        ipPanel.add(new JLabel("Server IP:"));
        ipPanel.add(ipField);
        ipPanel.add(new JLabel("Port:"));
        portField.setColumns(8);
        ipPanel.add(portField);
        ipPanel.add(statusLabel);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttonPanel.add(startButton);
        buttonPanel.add(stopButton);
        buttonPanel.add(clearLogButton);

        infoPanel.add(ipPanel);
        infoPanel.add(buttonPanel);

        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("Activity Log"));

        add(infoPanel, BorderLayout.NORTH);
        add(logScroll, BorderLayout.CENTER);
    }

    // --------------------------------------------- SERVER GUI END -----------------------------------------------
    // Attach action listeners to buttons.
    private void attachListeners() {
        startButton.addActionListener(event -> startServer()); // Start the server when the start button is clicked.
        stopButton.addActionListener(event -> stopServer()); // Stop the server when the stop button is clicked.
        clearLogButton.addActionListener(event -> logArea.setText("")); // Clear the log area when the clear log button is clicked.
    }

    // Method to start the server and begin accepting clients.
    private void startServer() {
    int port;

    try {
        port = Integer.parseInt(portField.getText().trim());
    } catch (NumberFormatException ex) {
        JOptionPane.showMessageDialog(this, "Invalid port number.");
        return;
    }
    try {
        InventoryGenerator.ensureInventoryFiles(dataDir);

        serverSocket = new ServerSocket(port);
        running = true;

        startButton.setEnabled(false);
        stopButton.setEnabled(true);
        setStatus(true);

        log("Server started by Student " + AppConfig.STUDENT_NAME +
                " (ID: " + AppConfig.STUDENT_ID + ")");
        log("Server started on port " + port);

        new Thread(() -> acceptLoop(port), "server-accept").start();

    } catch (IOException ex) {
        JOptionPane.showMessageDialog(this, "Failed to start server: " + ex.getMessage());
        stopServer();
    }
}

    // main loop to accept incoming client connections, each client is handled in a separate thread.
private void acceptLoop(int port) {
    while (running) {
        try {
            handleClient(serverSocket.accept(), port);
        } catch (SocketException ex) {
            if (running) log("Socket error: " + ex.getMessage());
        } catch (IOException ex) {
            log("I/O error: " + ex.getMessage());
        }
    }
}
    // handle an individual client connection in a new thread.
    private void handleClient(Socket client, int port) {
        activeClients.add(client);
        log("Client connected from " + client.getInetAddress().getHostAddress());

        new Thread(new ClientHandler(client, port), "client-handler").start();
    }

    // method to stop the server and close all client connections.
    private void stopServer() {
        running = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ex) {
                log("Error closing server socket: " + ex.getMessage());
            }
        }
        closeAllClients(); // close all active client 
        startButton.setEnabled(true);
        stopButton.setEnabled(false);
        setStatus(false);
        log("Server stopped");
    }

    // helper method to close all active client 
    private void closeAllClients() {
        List<Socket> clients;
        synchronized (activeClients) {
            clients = new ArrayList<>(activeClients);
            activeClients.clear();
        }
        for (Socket client : clients) {
            try {
                client.close();
            } catch (IOException ex) {
                log("Error closing client socket: " + ex.getMessage());
            }
        }
    }

    // server status update method 
    private void setStatus(boolean running) {
        if (running) {
            statusLabel.setText("RUNNING");
            statusLabel.setBackground(new Color(46, 139, 87));
        } else {
            statusLabel.setText("STOPPED");
            statusLabel.setBackground(new Color(200, 60, 60));
        }
    }

    // helper method to log messages to the log area in a thread-safe way.
    private void log(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    // helper method to get the local IP address of the server for display in the GUI.
    private String getLocalIpAddress() {
    try {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();

        while (interfaces.hasMoreElements()) {
            NetworkInterface iface = interfaces.nextElement();

            for (InetAddress addr : Collections.list(iface.getInetAddresses())) {
                if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                    return addr.getHostAddress();
                }
            }
        }

        return InetAddress.getLocalHost().getHostAddress();

    } catch (Exception ex) {
        return "127.0.0.1"; //localhost
    }
}

    private class ClientHandler implements Runnable {
    private final Socket socket;
    private final int activePort;

    //client handler with the client's socket and the active server port for verification purposes.
    private ClientHandler(Socket socket, int activePort) {
        this.socket = socket;
        this.activePort = activePort;
    }

    // main run method for handling client communication, processes commands and sends responses according to the defined protocol.
    @Override
    public void run() {
        try (DataInputStream in = new DataInputStream(socket.getInputStream());
             DataOutputStream out = new DataOutputStream(socket.getOutputStream())) {

            sendFileList(out);
            log("Sending file list");

            while (true) {
                String command = in.readUTF();

                if (command.equals(Protocol.CMD_QUIT)) break;

                if (command.startsWith(Protocol.CMD_GET_FILE)) {
                    handleFileRequest(command, out);
                } else if (command.startsWith(Protocol.CMD_OVERVIEW)) {
                    handleOverviewRequest(command, out);
                } else if (command.equals(Protocol.CMD_VERIFY)) {
                    handleVerifyRequest(out, activePort);
                } else {
                    sendError(out, "Invalid command");
                }
            }

        } catch (EOFException ignored) {
        } catch (IOException ex) {
            log("Client error: " + ex.getMessage());
        } finally {
            log("Client disconnected");
            activeClients.remove(socket);
            closeQuietly(socket);
        }
    }

    // handle the get file command by reading the requested file and sending its contents back to the client in a structured response.
    private void sendFileList(DataOutputStream out) throws IOException {
        String payload = InventoryMerger.listInventoryFiles(dataDir)
                .stream()
                .map(p -> p.getFileName().toString())
                .collect(Collectors.joining(","));

        out.writeUTF(Protocol.RESP_FILES + "|" + payload);
    }

    // handle the get file command by reading the requested file and sending its contents back to the client in a structured response.
    private void handleFileRequest(String command, DataOutputStream out) throws IOException {
        String[] p = command.split("\\|", 2);

        if (p.length < 2) {
            sendError(out, "Missing file name");
            return;
        }

        Path file = dataDir.resolve(p[1]);

        if (!Files.exists(file)) {
            sendError(out, "File not found: " + p[1]);
            return;
        }

        List<String> lines = Files.readAllLines(file); // read all lines of the requested file

        out.writeUTF(Protocol.RESP_FILEDATA + "|" + p[1] + "|" + lines.size());

        for (String line : lines) {
            out.writeUTF(line);
        }

        out.writeUTF(Protocol.RESP_END);
    }

    // handle the overview command by computing the inventory statistics and sending them back to the client in a structured response.
    private void handleOverviewRequest(String command, DataOutputStream out) throws IOException {
        String[] p = command.split("\\|", 2);

        if (p.length < 2 || p[1].isBlank()) {
            sendError(out, "Missing file name.");
            return;
        }

        Path file = dataDir.resolve(p[1]);

        if (!Files.exists(file)) {
            sendError(out, "File not found: " + p[1]);
            return;
        }

        InventoryStats stats = InventoryMerger.computeStatsFromFile(file);

        String response = Protocol.RESP_OVERVIEW
                + "|" + stats.averagePrice
                + "|" + stats.maxProduct.name
                + "|" + stats.maxProduct.price
                + "|" + stats.minProduct.name
                + "|" + stats.minProduct.price;

        out.writeUTF(response);
    }

    // handle the verify command by computing the expected hash and sending it back to the client for verification.
    private void handleVerifyRequest(DataOutputStream out, int port) throws IOException {
        int hash = AppConfig.computeVerifyHash(AppConfig.STUDENT_ID, port);
        out.writeUTF(Protocol.RESP_VERIFYHASH + "|" + hash);
    }

    // helper method to send error responses to the client in a consistent format.
    private void sendError(DataOutputStream out, String message) throws IOException {
        out.writeUTF(Protocol.RESP_ERROR + "|" + message);
    }

    //close client socket quietly without throwing exceptions to avoid crashing the server if a client disconnects unexpectedly.
    private void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException ex) {
            log("Error closing client socket: " + ex.getMessage());
        }
    }
}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ServerApp().setVisible(true));
    }
}
