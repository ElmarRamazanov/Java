import javax.swing.*;
import javax.swing.table.*;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.io.*;
import java.net.*;
import java.util.*;

public class ClientApp extends JFrame {
    private final JTextField ipField;
    private final JTextField portField;
    private final JButton connectButton;
    private final JButton disconnectButton;
    private final JButton verifyButton;
    private final JLabel statusLabel;

    private final JPanel fileButtonPanel;
    private final JButton overviewButton;

    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JTextArea overviewArea;

    // Tracks last opened file so "Selected Overview" knows the target.
    private String currentFileName;
    private Socket socket;
    private DataInputStream in;
    private DataOutputStream out;
    // Prevent two threads from using the same socket at the same time.
    private final Object ioLock = new Object();
//------------------------------------ CLIENT GUI ----------------------------------------------- 
    public ClientApp() {
        super("Inventory Client");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(840, 540);
        setLocationRelativeTo(null);

        ipField = new JTextField("127.0.0.1", 12);
        portField = new JTextField(String.valueOf(AppConfig.getDefaultPort()), 8);

        connectButton = new JButton("Connect");
        disconnectButton = new JButton("Disconnect");
        verifyButton = new JButton("Verify");
        disconnectButton.setEnabled(false);
        verifyButton.setEnabled(false);

        statusLabel = new JLabel("DISCONNECTED");
        statusLabel.setOpaque(true);
        statusLabel.setBackground(new Color(200, 60, 60));
        statusLabel.setForeground(Color.WHITE);

        fileButtonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        overviewButton = new JButton("Get Selected Overview");
        overviewButton.setEnabled(false);

        tableModel = new DefaultTableModel(new Object[]{"Product ID", "Name", "Price"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table = new JTable(tableModel);

        overviewArea = new JTextArea();
        overviewArea.setEditable(false);
        overviewArea.setLineWrap(true);

        layoutComponents();
        attachListeners();
    }

    private void layoutComponents() {
        JPanel connectionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        connectionPanel.add(new JLabel("Server IP:"));
        connectionPanel.add(ipField);
        connectionPanel.add(new JLabel("Port:"));
        connectionPanel.add(portField);
        connectionPanel.add(connectButton);
        connectionPanel.add(disconnectButton);
        connectionPanel.add(verifyButton);
        connectionPanel.add(statusLabel);

        JScrollPane fileScroll = new JScrollPane(fileButtonPanel);
        fileScroll.setBorder(BorderFactory.createTitledBorder("Inventory Files"));

        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Products"));

        JScrollPane overviewScroll = new JScrollPane(overviewArea);
        overviewScroll.setBorder(BorderFactory.createTitledBorder("Overview"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, overviewScroll);
        splitPane.setResizeWeight(0.7);

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.add(fileScroll, BorderLayout.NORTH);
        centerPanel.add(splitPane, BorderLayout.CENTER);

        add(connectionPanel, BorderLayout.NORTH);
        add(centerPanel, BorderLayout.CENTER);
    }
//------------------------------------ CLIENT GUI END ----------------------------------------------- 
    private void attachListeners() {
        connectButton.addActionListener(event -> connect()); // Connect on click.
        disconnectButton.addActionListener(event -> disconnect()); // Disconnect on click.
        verifyButton.addActionListener(event -> verifyServer()); // Verify on click.
        overviewButton.addActionListener(event -> requestOverviewSelected()); // Overview on click.
    }

    // Run network work on a background thread so the UI stays responsive.
    private void runInBackground(Runnable task)
    {
    new Thread(task).start();
    }

    // Run a task on the UI thread to safely update components.
    private void runOnUi(Runnable task) 
    {
        SwingUtilities.invokeLater(task);
    }

    private boolean isConnectionIssue(Exception ex) {
        if (ex instanceof EOFException || ex instanceof SocketException) {
            return true;
        }
        if (ex instanceof IOException) {
            String msg = ex.getMessage();
            if (msg == null) {
                return false;
            }
            String lower = msg.toLowerCase(Locale.US);
            return lower.contains("connection reset")
                || lower.contains("broken pipe")
                || lower.contains("socket closed")
                || lower.contains("connection refused")
                || lower.contains("connect");
        }
        return false;
    }

    private String buildNetworkErrorMessage(String prefix, Exception ex) {
        String base = prefix.endsWith(":") ? prefix : (prefix + ":");
        if (isConnectionIssue(ex)) {
            return base + " Server is not running or the connection was closed.";
        }
        String msg = ex.getMessage();
        if (msg == null || msg.isBlank()) {
            return base + " Unexpected error.";
        }
        String errorPrefix = Protocol.RESP_ERROR + "|";
        if (msg.startsWith(errorPrefix)) {
            msg = msg.substring(errorPrefix.length());
        }
        return base + " " + msg;
    }

    // ------------------------------------ NETWORKING -----------------------------------------------
    // Connect to the server and fetch the file list.
    private void connect() {
    connectButton.setEnabled(false);
    // Do the connection work in the background to avoid freezing the UI.
    runInBackground(() -> {
        try {
            // Create socket and data streams.
            socket = new Socket(
                    ipField.getText().trim(),
                    Integer.parseInt(portField.getText().trim())
            );

            in = new DataInputStream(socket.getInputStream()); // For reading UTF strings.
            out = new DataOutputStream(socket.getOutputStream());// For writing UTF strings.

            String response = in.readUTF();

            // Check if the server responded with an error or the expected file list.
            if (response.startsWith(Protocol.RESP_ERROR)) {
                throw new IOException(response);
            }
            // Expected format: "FILES|file1.txt,file2.txt,..."
            String prefix = Protocol.RESP_FILES + "|";
            if (!response.startsWith(prefix)) {
                throw new IOException("Unexpected response: " + response);
            }

            // Parse the file list from the response.
            List<String> files = new ArrayList<>();
            String payload = response.substring(prefix.length());

            // If the payload is not empty, split by comma and trim each file name.
            if (!payload.isEmpty()) {
                for (String f : payload.split(",")) {
                    files.add(f.trim());
                }
            }

            // Update the UI with the connection state and file buttons.
            runOnUi(() -> {
                updateConnectionState(true);
                buildFileButtons(files);
            });

        }
        // Error handling
        catch (Exception ex) {
            runOnUi(() -> {
                showError(buildNetworkErrorMessage("Failed to connect", ex));
                closeSocket();
                updateConnectionState(false);
            });
        }
    });
}

    // Gracefully disconnect by telling the server and closing the socket.
    private void disconnect() 
    {
    try {
        synchronized (ioLock) {
            if (out != null) {
                out.writeUTF(Protocol.CMD_QUIT);
                out.flush();
            }
        }
    } catch (IOException ignored) 
    {
        // Ignore errors during disconnect.
    }

    closeSocket(); // Ensure resources are freed and state is reset.
    updateConnectionState(false); // Update UI to reflect disconnection.
    }

    // Update the UI components based on whether we are connected or not.
    private void updateConnectionState(boolean connected) 
    {
    connectButton.setEnabled(!connected);
    disconnectButton.setEnabled(connected);
    verifyButton.setEnabled(connected);
    overviewButton.setEnabled(connected && currentFileName != null);

    statusLabel.setText(connected ? "CONNECTED" : "DISCONNECTED"); //connection status text.
    statusLabel.setBackground(connected
            ? new Color(46, 139, 87) //green color.
            : new Color(200, 60, 60)); //red color.

    if (connected) return;

    fileButtonPanel.removeAll();
    fileButtonPanel.revalidate();
    fileButtonPanel.repaint();

    clearTable();
    overviewArea.setText("");
    currentFileName = null;
    }

    // Build buttons for each file received from the server and add them to the panel.
    private void buildFileButtons(List<String> files) 
    {
        fileButtonPanel.removeAll();

        for (String fileName : files) 
        {
        JButton button = new JButton(fileName);
        button.addActionListener(e -> requestFile(fileName));
        fileButtonPanel.add(button);
        }

        fileButtonPanel.add(overviewButton); // Ensure the overview button is always present.
        fileButtonPanel.revalidate(); // Refresh the panel to show new buttons.
        fileButtonPanel.repaint(); // Repaint to ensure the UI updates immediately.
    }

// Request the server to send the contents of the selected file and display it in the table.
   private void requestFile(String fileName) 
   {
        runInBackground(() -> {
            try {
                List<Product> products = fetchFile(fileName);
                runOnUi(() -> {
                showProducts(products);
                currentFileName = fileName;
                overviewButton.setEnabled(true);
                });

                }catch (Exception ex) {
                runOnUi(() -> {
                showError(buildNetworkErrorMessage("File request failed", ex));
                disconnectOnFailure();
                });
            }
        });
    }

    // Send a request to the server to get the product overview for the selected file and display it.
    private List<Product> fetchFile(String fileName) throws IOException {
    synchronized (ioLock) {

        out.writeUTF(Protocol.CMD_GET_FILE + "|" + fileName);
        out.flush();

        String header = in.readUTF();

        if (header.startsWith(Protocol.RESP_ERROR)) {
            throw new IOException(header);
        }

        
        String[] p = header.split("\\|");
        if (p.length < 3 || !Protocol.RESP_FILEDATA.equals(p[0])) { 
            throw new IOException("Unexpected response: " + header);
        }

        int count = Integer.parseInt(p[2]);

        List<Product> products = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            products.add(Product.parse(in.readUTF()));
        }

        if (!Protocol.RESP_END.equals(in.readUTF())) {
            throw new IOException("Missing END marker");
        }

        return products;
    }
}

    // Request the server to compute and return the overview for the currently selected file, then display it in the text area.
    private void requestOverviewSelected() {
        requestOverview(currentFileName);
    }

    // Request the server to compute and return the overview for the specified file, then display it in the text area.
    private void requestOverview(String fileNameOverride) 
    {
    runInBackground(() -> {
        try {
            String text = fetchOverview(fileNameOverride);
            runOnUi(() -> overviewArea.setText(text));

            } 
        catch (Exception ex) 
            {
            runOnUi(() -> {
                showError(buildNetworkErrorMessage("Overview request failed", ex));
                disconnectOnFailure();
                });
            }
        });
    }

    // Send a request to the server to compute and return the overview for the specified file, then return the formatted overview string.
    private String fetchOverview(String fileNameOverride) throws IOException 
{
    if (fileNameOverride == null || fileNameOverride.isBlank()) 
    {
        throw new IOException("Select a file first."); // Ensure a file is selected before requesting an overview.
    }

    // Send the overview request to the server with the specified file name.
    synchronized (ioLock) 
    {
        out.writeUTF(Protocol.CMD_OVERVIEW + "|" + fileNameOverride);
        out.flush();

        String response = in.readUTF();

        if (response.startsWith(Protocol.RESP_ERROR)) {
            throw new IOException(response); // If the server responds with an error, throw an exception to be handled by the caller.
        }

        String prefix = Protocol.RESP_OVERVIEW + "|";
        if (!response.startsWith(prefix)) {
            throw new IOException("Unexpected response: " + response);
        }

        String[] p = response.split("\\|");
        if (p.length < 6) {
            throw new IOException("Incomplete overview data");
        }

        return "Overview for " + fileNameOverride + "\n"
                + "Average Price: " + p[1] + "\n"
                + "Highest Price: " + p[3] + " (" + p[2] + ")\n"
                + "Lowest Price: " + p[5] + " (" + p[4] + ")\n";
    }
}

    // Send a request to the server to compute and return the verify hash, then display it in a dialog.
    private void verifyServer() {
    runInBackground(() -> {
        try {
            String response;

            synchronized (ioLock) {
                out.writeUTF(Protocol.CMD_VERIFY);
                out.flush();
                response = in.readUTF();
            }

            if (response.startsWith(Protocol.RESP_ERROR)) {
                throw new IOException(response);
            }

            String prefix = Protocol.RESP_VERIFYHASH + "|";
            if (!response.startsWith(prefix)) {
                throw new IOException("Unexpected response: " + response);
            }

            String hash = response.split("\\|")[1];

            runOnUi(() ->
                    JOptionPane.showMessageDialog(ClientApp.this, "Verify Hash: " + hash)
            );

        } catch (Exception ex) {
            runOnUi(() -> {
                showError(buildNetworkErrorMessage("Verify failed", ex));
                disconnectOnFailure();
            });
        }
    });
}

    private void showProducts(List<Product> products) {
    clearTable();

    for (Product product : products) {
        tableModel.addRow(new Object[]{
                product.id,
                product.name,
                product.price
        });
    }
}   
    // clear the product table to prepare for new data or reset on disconnect.
    private void clearTable() {
        tableModel.setRowCount(0);
    }

    // handle disconnection and UI reset
    private void disconnectOnFailure() {
        closeSocket();
        updateConnectionState(false);
    }

    //close the socket and associated streams
    private void closeSocket() {
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ex) {
            // Ignore.
        }
        socket = null;
        in = null;
        out = null;
    }

    // Show an error message in a dialog box.
    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message);
    }

    // Main method to launch the client application.
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ClientApp().setVisible(true)); // Start the client GUI  
    }
}
