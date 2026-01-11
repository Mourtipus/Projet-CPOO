package liquidwar;

import java.io.*;
import java.net.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


public class NetworkManager {
    private static final int PORT = 12345;
    private Socket socket;
    private DataOutputStream out;
    private DataInputStream in;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    
    public volatile int remoteX, remoteY;

   
    public void host() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("Serveur : Attente d'un joueur...");
            this.socket = serverSocket.accept();
            System.out.println("Serveur : Joueur connecté !");
        }
        setupStreams();
    }

  
    public void connect(String ip) throws IOException {
        this.socket = new Socket(ip, PORT);
        setupStreams();
    }

    private void setupStreams() throws IOException {
        this.out = new DataOutputStream(socket.getOutputStream());
        this.in = new DataInputStream(socket.getInputStream());
    }


    public void sendInitialSeed(int seed) throws IOException {
        out.writeInt(seed);
        out.flush();
    }

    public int receiveInitialSeed() throws IOException {
        return in.readInt();
    }


    public void startListening() {
        executor.submit(() -> {
            try {
                while (socket != null && !socket.isClosed()) {
                    remoteX = in.readInt();
                    remoteY = in.readInt();
                }
            } catch (IOException e) {
                System.err.println("Connexion perdue avec le partenaire.");
            }
        });
    }

    public void sendCursor(int x, int y) {
        try {
            if (out != null) {
                out.writeInt(x);
                out.writeInt(y);
                out.flush();
            }
        } catch (IOException ignored) {}
    }

    public void stop() {
        try {
            if (socket != null) socket.close();
            executor.shutdownNow();
        } catch (IOException ignored) {}
    }
}