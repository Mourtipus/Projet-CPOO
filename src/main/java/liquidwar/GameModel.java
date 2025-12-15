package liquidwar;

import java.util.Arrays;
import java.util.Random;
import javafx.scene.paint.Color;

public class GameModel {
    private final int width;
    private final int height;
    private final boolean[] obstacles;
    private final int[] distances; 
    private final int seed;
    private final Player player;

    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.distances = new int[width * height];
        this.seed = new Random().nextInt();
        this.player = new Player(1, Color.RED, width/2, height/2);

        generateMap();
        boolean[] occGlobal = new boolean[width * height]; //tableau d'occupation des cases du jeu pour que les particules spawn pas la ou il y en a déja
        spawnBaseBfs(player, 4000, occGlobal);

    }

    private void generateMap() {
        Arrays.fill(obstacles, false);
        double scale = 0.02;
        double threshold = 0.1;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double noiseValue = PerlinNoise.noise(x * scale, y * scale, seed);
                if (noiseValue > threshold) {
                    setObstacle(x, y, true);
                }
            }
        }
        addBorders();
        clearAreaAroundCursor();
    }
    
    private void addBorders() {
        for (int x = 0; x < width; x++) {
            setObstacle(x, 0, true);
            setObstacle(x, height - 1, true);
        }
        for (int y = 0; y < height; y++) {
            setObstacle(0, y, true);
            setObstacle(width - 1, y, true);
        }
    }

    private void clearAreaAroundCursor() { //pour le spawn du curseur, qu'on ait pas de mur à l'endroit où on spawn (à cause du random)
        int r = 60; //j'ai augmenté la taille ici pour etre sur que les particules de depart ait l'espace de bien spawn
        int cx = player.getCursorX();
        int cy = player.getCursorY();
        
        for(int y = cy - r; y <= cy + r; y++) {
            for(int x = cx - r; x <= cx + r; x++) {
                setObstacle(x, y, false);
            }
        }
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    
    public int getCursorX() { return player.getCursorX(); }
    public int getCursorY() { return player.getCursorY(); }
    
    public void setCursor(int x, int y) { 
        int safeX = Math.max(0, Math.min(x, width - 1));
        int safeY = Math.max(0, Math.min(y, height - 1));
        player.setCursor(safeX, safeY); 
    }

    public Player getPlayer() { return player; }

    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return true;
        return obstacles[y * width + x];
    }
    
    public int getDistance(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return Integer.MAX_VALUE;
        return distances[y * width + x];
    }

    public void setObstacle(int x, int y, boolean val) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            obstacles[y * width + x] = val;
        }
    }

    private void gradientCalcul(){
        Arrays.fill(distances, Integer.MAX_VALUE); 
        int cursorIdx = player.getCursorY() * width + player.getCursorX();  
        if (obstacles[cursorIdx]) return;
        distances[cursorIdx] = 0; 
        int[] queue = new int[width * height];
        int tail = 0;
        int tete = 0;
        queue[tail++] = cursorIdx;
        
        //haut,bas,gauche,droite
        int[] dx = {0, 0, -1, 1};
        int[] dy = {-1, 1, 0, 0};

        while(tete != tail){
            int current = queue[tete++];
            int cDistances = distances[current];

            int cx = current % width;
            int cy = current / width;

            for (int i = 0; i < 4; i++) { 
                int nx = cx + dx[i];
                int ny = cy + dy[i];

                if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                    int neighborIdx = ny * width + nx;

                    //on a trouvé un chemin qui n'est pas un mur et qui est plus court, on se déplace donc on met à jour 
                    if (!obstacles[neighborIdx] && distances[neighborIdx] > cDistances + 1) {
                        distances[neighborIdx] = cDistances + 1;
                        queue[tail++] = neighborIdx;
                    }
                }
            }
        }
    }
    private void spawnBaseBfs(Player p, int count, boolean[] occGlobal) { //on remplit les cases libres les plus proches du curseur du joueur en faisant un BFS (parcours en largeur).
    int w = width;
    int h = height;

    int startX = p.getCursorX();
    int startY = p.getCursorY();
    int startIdx = startY * w + startX;

    if (obstacles[startIdx]) {
        throw new IllegalStateException("Curseur sur obstacle: impossible de spawner la base.");
    }

    boolean[] visited = new boolean[w * h]; //on cree un tableau de boolean pour chaque case, si true alors la case a déja visité, sinon elle est libre.
    int[] queue = new int[w * h]; //la file pour notre bfs ou on empile chaque case a vérifié  
    int head = 0, tail = 0; //head = l'indice ou on dépile le prochain element, tail = l'indice ou on empile

    visited[startIdx] = true; // on marque la premiere case a true c'est celle de depart
    queue[tail++] = startIdx; // on l'empile et on incrémente tail

    int placed = 0; //compte le nb de particule qui ont été placés

    // 4-voisins
    final int[] dx = {0, 0, -1, 1}; //les déplacements possibles
    final int[] dy = {-1, 1, 0, 0}; 

    while (head < tail && placed < count) { //si head < tail alors il reste des cases a explorés et si placed < count alors on pas placé toute les particules du spawn
        int idx = queue[head++]; // on depile la case et on avance dans la file
        if (!obstacles[idx] && !occGlobal[idx]) { //si la case n'est pas un obstacle ET que la case a pas déja une particule
            int x = idx % w;
            int y = idx / w;
            p.getParticles().add(new Particle(x, y)); //on place la particule sur la case;
            occGlobal[idx] = true; //et cette case devient donc occupé
            placed++; //on a placé une particule en plus
        }

        int cx = idx % w; //coord de la case courante
        int cy = idx / w;

        for (int k = 0; k < 4; k++) { // on explore les 4 voisins
            int nx = cx + dx[k];
            int ny = cy + dy[k];
            if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;

            int nIdx = ny * w + nx;
            if (visited[nIdx]) continue; //si deja visité on fait rien on l'ajoute pas 
            if (obstacles[nIdx]) continue; // si c'est un mur on l'ajoute pas a la file

            visited[nIdx] = true; //on marque le voisin comme vu    
            queue[tail++] = nIdx; //on ajoute le voisin dans la file
        }
    }

    if (placed < count) {
        throw new IllegalStateException("Pas assez de cases libres connectées à la base pour spawner "
                + count + " particules. Placées: " + placed);
    }
}


    
    private void moveParticles() {
        int[] dx = {0, 0, -1, 1};
        int[] dy = {-1, 1, 0, 0};
        for (Particle p : player.getParticles()) {
            int x = p.getX();
            int y = p.getY();
            int currentDist = getDistance(x, y);
            if (currentDist == 0 || currentDist == Integer.MAX_VALUE) continue; //on est au curseur ou elles sont bloqués
            int bestX = x;
            int bestY = y;
            int bestDist = currentDist;
            for (int i = 0; i < 4; i++) { //parcours des 4 directions
                int nx = x + dx[i];
                int ny = y + dy[i];
                int dist = getDistance(nx, ny);   
                if (dist < bestDist) {//une meilleure distance a été trouvée
                    bestDist = dist;
                    bestX = nx;
                    bestY = ny;
                }
            }
            if (bestDist < currentDist) {//une meilleure distance a été trouvée on déplace la particule
                p.setX(bestX);
                p.setY(bestY);
            }
        }
    }
    
    public void update() {
        gradientCalcul();
        moveParticles();
    }
}