package liquidwar;

import java.io.*;
import java.net.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gère la communication réseau.
 * On utilise le pattern singleton pour etre sur de n'avoir qu'une instance
 */
public class NetworkManager {
    
    //instance unique stockée ici
    private static NetworkManager instance;

    // getter pour l'instance
    public static synchronized NetworkManager getInstance() {
        if (instance == null) {
            instance = new NetworkManager();
        }
        return instance;
    }

    private static final int PORT = 12345;
    private Socket socket;
    private DataOutputStream out;
    private DataInputStream in;
    private final ExecutorService executor;

    // Position distante mise à jour en temps réel
    public volatile int remoteX, remoteY;

    // 3. Constructeur PRIVÉ (Personne ne peut faire "new" à part cette classe)
    private NetworkManager() {
        this.executor = Executors.newSingleThreadExecutor();
    }

    /**
     * Attend une connexion sans bloquer l'UI.
     */
    public void host() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("Serveur : Attente d'un joueur...");
            this.socket = serverSocket.accept();
            System.out.println("Serveur : Joueur connecté !");
        }
        setupStreams();
    }

    /**
     * Se connecte à l'hôte.
     */
    public void connect(String ip) throws IOException {
        this.socket = new Socket(ip, PORT);
        setupStreams();
    }

    private void setupStreams() throws IOException {
        this.out = new DataOutputStream(socket.getOutputStream());
        this.in = new DataInputStream(socket.getInputStream());
    }

    // --- Phase d'initialisation ---
    public void sendInitialSeed(int seed) throws IOException {
        out.writeInt(seed);
        out.flush();
    }

    public int receiveInitialSeed() throws IOException {
        return in.readInt();
    }

    // --- Boucle de jeu ---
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

    /**
     * Arrête tout et détruit le Singleton pour permettre une nouvelle partie propre.
     */
    public void stop() {
        try {
            if (socket != null) socket.close();
            executor.shutdownNow();
        } catch (IOException ignored) {}
        
        // 4. IMPORTANT : On remet l'instance à null.
        // Comme ça, la prochaine fois qu'on appelle getInstance(), on aura un objet neuf.
        instance = null;
    }
}