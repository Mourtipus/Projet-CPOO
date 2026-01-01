package liquidwar;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.stream.Collectors;
import javafx.scene.paint.Color;

/**
 * Ticket 18 : Calcul des intentions en parallèle.
 * Utilise AtomicIntegerArray pour éviter les race conditions sur l'énergie.
 */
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

        final int w = current.width();
        final int h = current.height();
        int[][] gradients = current.players().parallelStream()
            .map(p -> CalculGradient.calculer(w, h, current.obstacles(), p.cursorX(), p.cursorY()))
            .toArray(int[][]::new);
        int[] ownerMap = new int[w * h];
        Arrays.fill(ownerMap, -1);
        for (Player p : current.players()) {
            for (Particle part : p.particles()) {
                ownerMap[part.y() * w + part.x()] = p.id();
            }
        }

        final AtomicIntegerArray energyDeltaMap = new AtomicIntegerArray(w * h);

        final int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        final int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};

        List<Player> nextPlayersStage1 = current.players().stream().map(p -> {
            int idJ = p.id();
            int[] grad = gradients[idJ];

            List<Particle> nextParts = p.particles().parallelStream().map(part -> {
                int x = part.x(), y = part.y();
                int idx = y * w + x;
                int currentG = grad[idx];

                if (currentG == 0 || currentG == Integer.MAX_VALUE) return part;

                int minG = Integer.MAX_VALUE;
                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k], ny = y + dy[k];
                    if (nx >= 0 && nx < w && ny >= 0 && ny < h && !obstacles[ny*w+nx]) {
                        minG = Math.min(minG, grad[ny*w+nx]);
                    }
                }

                int bestMove = -1, targetIdx = -1, actionType = 0;
                int cand1=-1, cand2=-1, cand3=-1, cand4=-1, cand5=-1, cand6=-1;
                int distCand2 = Integer.MAX_VALUE;

                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k], ny = y + dy[k];
                    if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
                    int nIdx = ny * w + nx;
                    if (obstacles[nIdx]) continue;

                    int g = grad[nIdx];
                    int occ = ownerMap[nIdx];
                    if (occ == -1) {
                        if (g == minG && cand1 == -1) cand1 = nIdx;
                        if (g < currentG && g < distCand2) { cand2 = nIdx; distCand2 = g; }
                        if (g == currentG && cand3 == -1) cand3 = nIdx;
                    } else if (occ != idJ) {
                        if (g == minG && cand4 == -1) cand4 = nIdx;
                        if (g < currentG && cand5 == -1) cand5 = nIdx;
                    } else if (g == minG && cand6 == -1) cand6 = nIdx;
                }

                if (cand1 != -1) bestMove = cand1;
                else if (cand2 != -1) bestMove = cand2;
                else if (cand3 != -1) bestMove = cand3;
                else if (cand4 != -1) { targetIdx = cand4; actionType = 1; }
                else if (cand5 != -1) { targetIdx = cand5; actionType = 1; }
                else if (cand6 != -1) { targetIdx = cand6; actionType = 2; }

                if (bestMove != -1) return part.withPos(bestMove % w, bestMove / w);
                
                if (actionType == 1) { // Attaque
                    energyDeltaMap.addAndGet(idx, VOL);
                    energyDeltaMap.addAndGet(targetIdx, -VOL);
                } else if (actionType == 2 && part.life() > ENERGIE_MIN) { // Transfert
                    energyDeltaMap.addAndGet(idx, -DON);
                    energyDeltaMap.addAndGet(targetIdx, DON);
                }
                return part;
            }).collect(Collectors.toList());

            return p.withParticles(nextParts);
        }).collect(Collectors.toList());

     
        List<Particle> allConversions = Collections.synchronizedList(new ArrayList<>());
        List<Player> finalPlayers = nextPlayersStage1.parallelStream().map(p -> {
            List<Particle> resolved = p.particles().parallelStream().map(part -> {
                int delta = energyDeltaMap.get(part.y() * w + part.x());
                return part.withLife(part.life() + delta + 1);
            }).filter(part -> {
                if (part.isDead()) {
                    allConversions.add(part.converted(p.id() == 0 ? 1 : 0));
                    return false;
                }
                return true;
            }).collect(Collectors.toList());
            return p.withParticles(resolved);
        }).collect(Collectors.toCollection(ArrayList::new));

        for (Particle conv : allConversions) {
            int tid = conv.playerId();
            Player target = finalPlayers.get(tid);
            List<Particle> newList = new ArrayList<>(target.particles());
            newList.add(conv);
            finalPlayers.set(tid, target.withParticles(newList));
        }

        finalPlayers.set(1, computeBotMove(finalPlayers.get(1), finalPlayers.get(0)));
        boolean over = finalPlayers.get(0).particles().isEmpty() || finalPlayers.get(1).particles().isEmpty();
        int winId = over ? (finalPlayers.get(0).particles().isEmpty() ? 1 : 0) : -1;

        return new GameState(w, h, current.obstacles(), finalPlayers, over, winId);
    }

    private Player computeBotMove(Player bot, Player human) {
        if (human.particles().isEmpty()) return bot;
        long tx = 0, ty = 0;
        List<Particle> hp = human.particles();
        for (Particle p : hp) { tx += p.x(); ty += p.y(); }
        int targetX = (int) (tx / hp.size()), targetY = (int) (ty / hp.size());
        int dx = targetX - bot.cursorX(), dy = targetY - bot.cursorY();
        int nx = bot.cursorX() + (int)(Math.signum(dx) * Math.min(5, Math.abs(dx)));
        int ny = bot.cursorY() + (int)(Math.signum(dy) * Math.min(5, Math.abs(dy)));
        if (obstacles[ny * width + nx]) return bot;
        return bot.withCursor(nx, ny);
    }

    private void generateInitialMap() {
        Arrays.fill(obstacles, false);
        double scale = 0.02, threshold = 0.1; 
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
            int sx = Math.max(0, Math.min(x, width - 1)), sy = Math.max(0, Math.min(y, height - 1));
            if (!obstacles[sy * width + sx]) list.set(id, list.get(id).withCursor(sx, sy));
            return new GameState(width, height, obstacles, list, curr.gameOver(), curr.winnerId());
        });
    }

    public GameState getCurrentState() { return stateRef.get(); }
}