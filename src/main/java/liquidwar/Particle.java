package liquidwar;

public record Particle(int x, int y, int life, int playerId) {
    
    public boolean isDead() {
        return life <= 0;
    }

    public Particle withPos(int nextX, int nextY) {
        return new Particle(nextX, nextY, this.life, this.playerId);
    }

    public Particle withLife(int nextLife) {
        return new Particle(this.x, this.y, Math.min(GameModel.ENERGIE_MAX, Math.max(0, nextLife)), this.playerId);
    }

    public Particle converted(int newTeam) {
        return new Particle(this.x, this.y, GameModel.ENERGIE_MAX / 2, newTeam);
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getLife() { return life; }
    public int getPlayerId() { return playerId; }
}