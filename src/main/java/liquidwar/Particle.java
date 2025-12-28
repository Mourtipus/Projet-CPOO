package liquidwar;

public class Particle {
    private int x;
    private int y;
    
    // NOUVEAU : Gestion de la vie et de l'équipe
    private int life;
    private final int maxLife = 100;
    private int prochainePosition = -1; //Stocke l'index de la case visée (-1 si on ne bouge pas)
    
    // ID du joueur propriétaire (pour vérifier les changements de camp)
    private int playerId; 

    public Particle(int x, int y, int playerId) {
        this.x = x;
        this.y = y;
        this.playerId = playerId;
        this.life = maxLife; // Pleine vie au début
    }

    public void takeDamage(int amount) {
        this.life -= amount;
    }
    
    public void heal(int amount) {
        this.life = Math.min(maxLife, this.life + amount);
    }
    
    public boolean isDead() {
        return this.life <= 0;
    }
    
    public void convertTo(int newPlayerId) {
        this.playerId = newPlayerId;
        this.life = maxLife / 2; // On respawn avec la moitié de la vie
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