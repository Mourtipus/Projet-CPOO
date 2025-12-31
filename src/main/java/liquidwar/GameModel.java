package liquidwar;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.paint.Color;

public class GameModel {
    public static final int ENERGIE_MIN = 20;  
    public static final int ENERGIE_MAX = 100; 
    public static final int VOL = 10;          
    public static final int DON = 5;

    private final int width;
    private final int height;
    private final boolean[] obstacles;
    private final int seed;
    private final AtomicReference<GameState> stateRef;

    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.seed = new Random().nextInt();
        
        generateInitialMap();

        Player p0 = createPlayer(0, Color.RED, width/4, height/2);
        Player p1 = createPlayer(1, Color.LIME, 3*width/4, height/2);

        boolean[] occ = new boolean[width * height];
        p0 = populateInitial(p0, 2000, occ);
        p1 = populateInitial(p1, 2000, occ);

        this.stateRef = new AtomicReference<>(new GameState(width, height, obstacles, List.of(p0, p1), false, -1));
    }

    public void update() {
        stateRef.updateAndGet(this::step);
    }

   
    private GameState step(GameState current) {
        if (current.gameOver()) return current;

        int w = current.width();
        int h = current.height();
        
        int[][] gradients = new int[2][];
        for (int i = 0; i < 2; i++) {
            Player p = current.players().get(i);
            gradients[i] = CalculGradient.calculer(w, h, current.obstacles(), p.cursorX(), p.cursorY());
        }

        int[] ownerMap = new int[w * h];
        Arrays.fill(ownerMap, -1);
        Particle[] particleMap = new Particle[w * h];
        for (Player p : current.players()) {
            for (Particle part : p.particles()) {
                int idx = part.y() * w + part.x();
                ownerMap[idx] = p.id();
                particleMap[idx] = part;
            }
        }

        int[] energyDeltaMap = new int[w * h];

        List<List<Particle>> nextArmies = new ArrayList<>();
        nextArmies.add(new ArrayList<>()); nextArmies.add(new ArrayList<>());

        final int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        final int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};

        for (Player p : current.players()) {
            int idJ = p.id();
            int[] grad = gradients[idJ];

            for (Particle part : p.particles()) {
                int idx = part.y() * w + part.x();
                int currentG = grad[idx];

                if (currentG == 0 || currentG == Integer.MAX_VALUE) {
                    nextArmies.get(idJ).add(part); 
                    continue;
                }

                int minG = Integer.MAX_VALUE;
                for (int k = 0; k < 8; k++) {
                    int nx = part.x() + dx[k], ny = part.y() + dy[k];
                    if (nx >= 0 && nx < w && ny >= 0 && ny < h && !obstacles[ny*w+nx]) {
                        minG = Math.min(minG, grad[ny*w+nx]);
                    }
                }

                int cand1=-1, cand2=-1, cand3=-1, cand4=-1, cand5=-1, cand6=-1;
                int distCand2 = Integer.MAX_VALUE;

                for (int k = 0; k < 8; k++) {
                    int nx = part.x() + dx[k], ny = part.y() + dy[k];
                    if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
                    int nIdx = ny * w + nx;
                    if (obstacles[nIdx]) continue;

                    int g = grad[nIdx];
                    int occ = ownerMap[nIdx];
                    boolean isPrincipal = (g == minG);
                    boolean isBon = (g < currentG);
                    boolean isAcceptable = (g == currentG);

                    if (occ == -1) {
                        if (isPrincipal && cand1 == -1) cand1 = nIdx;
                        if (isBon && g < distCand2) { cand2 = nIdx; distCand2 = g; }
                        if (isAcceptable && cand3 == -1) cand3 = nIdx;
                    } else if (occ != idJ) { 
                        if (isPrincipal && cand4 == -1) cand4 = nIdx;
                        if (isBon && cand5 == -1) cand5 = nIdx;
                    } else {
                        if (isPrincipal && cand6 == -1) cand6 = nIdx;
                    }
                }

                
                int bestMove = -1, targetIdx = -1, actionType = 0; // 1: Attaque, 2: Transfert
                if (cand1 != -1) bestMove = cand1;
                else if (cand2 != -1) bestMove = cand2;
                else if (cand3 != -1) bestMove = cand3;
                else if (cand4 != -1) { targetIdx = cand4; actionType = 1; }
                else if (cand5 != -1) { targetIdx = cand5; actionType = 1; }
                else if (cand6 != -1) { targetIdx = cand6; actionType = 2; }

                if (bestMove != -1) {
                    nextArmies.get(idJ).add(part.withPos(bestMove % w, bestMove / w));
                } else if (actionType == 1) {
                    energyDeltaMap[idx] += VOL;
                    energyDeltaMap[targetIdx] -= VOL;
                    nextArmies.get(idJ).add(part);
                } else if (actionType == 2) { 
                    if (part.life() > ENERGIE_MIN) {
                        energyDeltaMap[idx] -= DON;
                        energyDeltaMap[targetIdx] += DON;
                    }
                    nextArmies.get(idJ).add(part);
                } else {
                    nextArmies.get(idJ).add(part);
                }
            }
        }
        List<Particle> conversions = new ArrayList<>();
        List<Player> nextPlayers = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            List<Particle> alive = new ArrayList<>();
            for (Particle p : nextArmies.get(i)) {
                int delta = energyDeltaMap[p.y() * w + p.x()];
                Particle updated = p.withLife(p.life() + delta + 1);

                if (updated.isDead()) {
                    conversions.add(updated.converted(i == 0 ? 1 : 0));
                } else {
                    alive.add(updated);
                }
            }
            nextPlayers.add(current.players().get(i).withParticles(alive));
        }

        // Ajout des convertis
        for (Particle c : conversions) {
            int tid = c.playerId();
            List<Particle> list = new ArrayList<>(nextPlayers.get(tid).particles());
            list.add(c);
            nextPlayers.set(tid, nextPlayers.get(tid).withParticles(list));
        }

        nextPlayers.set(1, computeBotMove(nextPlayers.get(1), nextPlayers.get(0)));

        boolean over = nextPlayers.get(0).particles().isEmpty() || nextPlayers.get(1).particles().isEmpty();
        int winId = over ? (nextPlayers.get(0).particles().isEmpty() ? 1 : 0) : -1;

        return new GameState(w, h, current.obstacles(), nextPlayers, over, winId);
    }

    private Player computeBotMove(Player bot, Player human) {
        if (human.particles().isEmpty()) return bot;
        long tx = 0, ty = 0;
        for (Particle p : human.particles()) { tx += p.x(); ty += p.y(); }
        int targetX = (int) (tx / human.particles().size());
        int targetY = (int) (ty / human.particles().size());

        int dx = targetX - bot.cursorX(), dy = targetY - bot.cursorY();
        int speed = 5;
        int nx = bot.cursorX() + (int)(Math.signum(dx) * Math.min(speed, Math.abs(dx)));
        int ny = bot.cursorY() + (int)(Math.signum(dy) * Math.min(speed, Math.abs(dy)));

        if (obstacles[ny * width + nx]) return bot;
        return bot.withCursor(nx, ny);
    }

    private void generateInitialMap() {
        Arrays.fill(obstacles, false);
        double scale = 0.02; double threshold = 0.1; 
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (PerlinNoise.noise(x * scale, y * scale, seed) > threshold) obstacles[y * width + x] = true;
            }
        }
        for (int x = 0; x < width; x++) { obstacles[x] = obstacles[(height-1)*width+x] = true; }
        for (int y = 0; y < height; y++) { obstacles[y*width] = obstacles[y*width+width-1] = true; }
    }

    private Player populateInitial(Player p, int count, boolean[] occ) {
        List<Particle> list = new ArrayList<>();
        Random r = new Random();
        int s = 0;
        while (s < count) {
            int x = r.nextInt(width), y = r.nextInt(height), idx = y * width + x;
            if (!obstacles[idx] && !occ[idx]) {
                occ[idx] = true;
                list.add(new Particle(x, y, ENERGIE_MAX, p.id()));
                s++;
            }
        }
        return p.withParticles(list);
    }

    private Player createPlayer(int id, Color color, int x, int y) {
        int r = (int)(color.getRed()*255), g = (int)(color.getGreen()*255), b = (int)(color.getBlue()*255);
        int colorInt = (255 << 24) | (r << 16) | (g << 8) | b;
        return new Player(id, color, colorInt, x, y, new ArrayList<>());
    }

    public void setCursor(int id, int x, int y) {
        stateRef.updateAndGet(curr -> {
            List<Player> list = new ArrayList<>(curr.players());
            int sx = Math.max(0, Math.min(x, width - 1));
            int sy = Math.max(0, Math.min(y, height - 1));
            if (!obstacles[sy * width + sx]) list.set(id, list.get(id).withCursor(sx, sy));
            return new GameState(width, height, obstacles, list, curr.gameOver(), curr.winnerId());
        });
    }

    public void setCursor(int x, int y) { setCursor(0, x, y); }
    public GameState getCurrentState() { return stateRef.get(); }
}