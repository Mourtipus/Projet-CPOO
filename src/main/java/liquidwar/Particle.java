package liquidwar;

public class Particle {
    private int x;
    private int y;
    
    
    private int life;
    
    private int prochainePosition = -1; //Stocke l'index de la case visée (-1 si on ne bouge pas)
    
    // ID du joueur propriétaire (pour vérifier les changements de camp)
    private int playerId; 

    public Particle(int x, int y, int playerId) {
        this.x = x;
        this.y = y;
        this.playerId = playerId;
        this.life = GameModel.ENERGIE_MAX;// Pleine vie au début
    }

   public void takeDamage(int amount) {
        this.life -= amount;
        if (this.life < 0) {
            this.life = 0; // Pas d'énergie négative
        }
    }
    
   public void heal(int amount) {
        this.life += amount;
        // On ne dépasse jamais le MAX officiel
        if (this.life > GameModel.ENERGIE_MAX) {
            this.life = GameModel.ENERGIE_MAX;
        }
    }
    
    public boolean isDead() {
        return this.life <= 0;
    }
    
    public void convertTo(int newPlayerId) {
        this.playerId = newPlayerId;
        // Règle classique Liquid War : quand on change de camp, on revient à 50%
        this.life = GameModel.ENERGIE_MAX / 2;
    }

    // --- Getters / Setters ---
    public int getX() { return x; }   
    public int getY() { return y; }
    public void setX(int x) { this.x = x; }
    public void setY(int y) { this.y = y; }
    
    public int getPlayerId() { return playerId; }
    public int getLife() { return life; }
    
    public void setProchainePosition(int index) {
        this.prochainePosition = index;
    }

    public int getProchainePosition() {
        return this.prochainePosition;
    }
}