package liquidwar;

public class PlayerBuilder {
    // valeurs par défaut
    private int id = 0; //id du joueur
    private int color = 0xFFFFFFFF; // par défaut on dit que c'est blanc
    private int x = 0;
    private int y = 0;
    private BotStrategy strategy = null; // par defaut c'est Null car c'est un humain, modulable si c'est une ia

    // les methodes pour construire le joueur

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

    // Si c'est une ia
    public PlayerBuilder withStrategy(BotStrategy strategy) {
        this.strategy = strategy;
        return this;
    }

    // La méthode finale pour tout build ensemble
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