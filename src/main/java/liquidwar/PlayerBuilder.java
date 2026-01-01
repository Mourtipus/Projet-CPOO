package liquidwar;

public class PlayerBuilder {
    // Valeurs par défaut
    private int id = 0;
    private int color = 0xFFFFFFFF; // Blanc par défaut
    private int x = 0;
    private int y = 0;
    private BotStrategy strategy = null; // Par défaut : Humain (pas de stratégie)

    // --- Méthodes de configuration (Chainage) ---

    public PlayerBuilder withId(int id) {
        this.id = id;
        return this;
    }

    public PlayerBuilder withColor(int colorHex) {
        this.color = colorHex;
        return this;
    }

    public PlayerBuilder atPosition(int x, int y) {
        this.x = x;
        this.y = y;
        return this;
    }

    // Une méthode explicite pour définir l'IA
    public PlayerBuilder withStrategy(BotStrategy strategy) {
        this.strategy = strategy;
        return this;
    }

    // --- La méthode finale de construction ---
    public Player build() {
        // 1. On crée le joueur avec les données de base
        Player p = new Player(id, color, x, y);
        
        // 2. Si une stratégie a été définie, on l'applique
        if (this.strategy != null) {
            p.setStrategy(this.strategy);
        }
        
        return p;
    }
}