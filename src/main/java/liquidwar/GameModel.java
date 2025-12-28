package liquidwar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;


public class GameModel {
    private final int width;
    private final int height;
    
    private final boolean[] obstacles;
    
    // NOUVEAU : Tableau 2D pour les gradients [playerId][mapIndex]
    // Index 0 = Gradient du Joueur 1 (Rouge)
    // Index 1 = Gradient du Joueur 2 (Vert)
    private final int[][] distances; 
    
    private final int[] densityMap;
    
    // NOUVEAU : Carte pour détecter qui occupe quelle case (pour la bagarre)
    private final int[] ownerMap; 

    private final int seed;
   public static final int ENERGIE_MIN = 20;  // Seuil pour mourir/être converti
    public static final int ENERGIE_MAX = 100; // Plafond (on ne peut pas avoir plus)
    public static final int VOL = 10;          // Dégâts d'une attaque
    public static final int DON = 5;

    // NOUVEAU : Tableau de joueurs
    private final Player[] players;
    private final Particle[] particleAt;


    public GameModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.obstacles = new boolean[width * height];
        this.densityMap = new int[width * height];
        this.ownerMap = new int[width * height];
        this.particleAt = new Particle[width * height];

        
        // On initialise 2 joueurs
        this.players = new Player[2];
        // Joueur 1 (Rouge) à gauche
        this.players[0] = new Player(0, 0xFFFF0000, width/4, height/2);
        // Joueur 2 (Vert) à droite
        this.players[1] = new Player(1, 0xFF00FF00, (width/4)*3, height/2);
        
        // On prépare les tableaux de distances pour chaque joueur
        this.distances = new int[players.length][width * height];
        
        this.seed = new Random().nextInt();
        
        generateMap();
        
        // Spawn des armées (2000 chacun)
        boolean[] occGlobal = new boolean[width * height];
for (Player p : players) {
    p.spawnSafeParticles(2000, width, height, obstacles, occGlobal);
}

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
        // On nettoie autour des deux curseurs
        for (Player p : players) clearAreaAroundCursor(p);
    }

    public long calculerEnergieTotale() {
        long total = 0;
        for (Player p : players) {
            for (Particle part : p.getParticles()) {
                total += part.getLife();
            }
        }
        return total;
    }

    // --- 1. CALCUL DES GRADIENTS ---
   private void gradientCalcul() {
        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            
            
            this.distances[i] = CalculGradient.calculer(
                width, 
                height, 
                obstacles, 
                p.getCursorX(), 
                p.getCursorY()
            );
        }
    }


    private void mettreAJourParticules() {
        // Phase 1 : CALCUL (Lecture seule, sans modification de la carte)
        calculerIntentions();

        // Phase 2 : RÉSOLUTION (Écriture et déplacements effectifs)
        resoudreDeplacements();
    }
    
   private void calculerIntentions() {
        // Directions (N, S, O, E...)
        final int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        final int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};

        for (int idJoueur = 0; idJoueur < players.length; idJoueur++) {
            // Récupère le gradient de l'équipe
            int[] gradient = distances[idJoueur];
            Player joueur = players[idJoueur];

            for (Particle p : joueur.getParticles()) {
                // Par défaut, on reste sur place (-1)
                p.setProchainePosition(-1);

                int x = p.getX();
                int y = p.getY();
                int indexActuel = y * width + x;

                // Si on est déjà sur la cible (distance 0) ou zone invalide
                int distActuelle = gradient[indexActuel];
                if (distActuelle == 0 || distActuelle == Integer.MAX_VALUE) continue;

                // 1. Trouver la meilleure distance parmi les voisins (Direction Principale)
                int minVoisin = Integer.MAX_VALUE;
                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k]; 
                    int ny = y + dy[k];
                    if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                        int nIdx = ny * width + nx;
                        if (!obstacles[nIdx]) {
                            minVoisin = Math.min(minVoisin, gradient[nIdx]);
                        }
                    }
                }

                // Si bloqué, on arrête
                if (minVoisin == Integer.MAX_VALUE) continue;

                // 2. Chercher une case libre selon les règles de priorité (1..3 du sujet)
                int meilleurCandidat = -1;
                
                // On cherche dans l'ordre de priorité : Principal > Bon > Acceptable
                // Pour simplifier, on scanne les voisins et on garde le meilleur "type" trouvé
                
                // Type 1 : Principal Libre (Le Graal)
                // Type 2 : Bon Libre (On se rapproche)
                // Type 3 : Acceptable Libre (On ne s'éloigne pas)
                
                int typeMeilleur = 4; // 4 = rien trouvé
                int distMeilleurBon = Integer.MAX_VALUE;

                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k];
                    int ny = y + dy[k];
                    if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;
                    
                    int indexVoisin = ny * width + nx;
                    if (obstacles[indexVoisin]) continue;

                    int distVoisin = gradient[indexVoisin];
                    
                    // Vérifier si la case est occupée
                    // (Note: ownerMap est valide car personne n'a encore bougé à cette frame)
                    boolean occupe = (ownerMap[indexVoisin] != -1);

                    // TODO T-010 : Ici on pourra vérifier si c'est un ennemi pour attaquer

                    if (!occupe) {
                        // Cas 1 : Direction Principale
                        if (distVoisin == minVoisin) {
                            // On a trouvé un voisin principal libre -> Priorité absolue
                            meilleurCandidat = indexVoisin;
                            typeMeilleur = 1;
                            break; // On ne trouvera pas mieux, on sort de la boucle voisins
                        }

                        // Cas 2 : Bonne direction (plus petit que ma position actuelle)
                        if (typeMeilleur > 2 && distVoisin < distActuelle) {
                            // On prend celui qui a la plus petite distance
                            if (distVoisin < distMeilleurBon) {
                                meilleurCandidat = indexVoisin;
                                typeMeilleur = 2;
                                distMeilleurBon = distVoisin;
                            }
                        }

                        // Cas 3 : Direction Acceptable (égale à ma position)
                        if (typeMeilleur > 3 && distVoisin == distActuelle) {
                            meilleurCandidat = indexVoisin;
                            typeMeilleur = 3;
                        }
                    }
                }
                
                // On enregistre l'intention
                if (meilleurCandidat != -1) {
                    p.setProchainePosition(meilleurCandidat);
                }
            }
        }
    }

    private void resoudreDeplacements() {
        // On applique les mouvements.
        // Règle de résolution simple (Premier arrivé, premier servi)
        // Comme on parcourt séquentiellement, si A veut aller en X, il y va.
        // Si B voulait aussi aller en X, il verra que X est maintenant occupé par A.
        
        for (Player joueur : players) {
            for (Particle p : joueur.getParticles()) {
                int cible = p.getProchainePosition();
                
                // Si pas de mouvement prévu
                if (cible == -1) continue;
                
                // Vérification finale : est-ce que la place est TOUJOURS libre ?
                // (Car une autre particule a pu la prendre juste avant dans cette boucle)
                if (ownerMap[cible] == -1) {
                    // 1. On libère l'ancienne case
                    int anciennePos = p.getY() * width + p.getX();
                    ownerMap[anciennePos] = -1;
                    particleAt[anciennePos] = null;
                    
                    // 2. On occupe la nouvelle
                    ownerMap[cible] = joueur.getId();
                    particleAt[cible] = p;
                    
                    // 3. On met à jour la particule
                    p.setX(cible % width);
                    p.setY(cible / width);
                }
                // Sinon : Collision (quelqu'un a pris la place), on ne bouge pas.
            }
        }
    }



private void attack(int attackerTeam, Particle attacker, int targetIdx) {
    Particle target = particleAt[targetIdx];
    if (target == null) return;

    int targetTeam = ownerMap[targetIdx];
    if (targetTeam == -1 || targetTeam == attackerTeam) return;

    int taken = Math.min(VOL, target.getLife());
    target.takeDamage(taken);
    attacker.heal(taken); // vole = récupère

    if (target.getLife() <= ENERGIE_MIN) {
    int newTeam = attackerTeam;

    target.convertTo(newTeam);      // change playerId + reset life
    ownerMap[targetIdx] = newTeam;  // la case appartient au nouveau camp
    particleAt[targetIdx] = target; // l’objet reste le même
}

}
private void reconcileTeams() {
    // On reconstruit deux listes en une passe (O(N))
    List<Particle> team0 = new ArrayList<>(players[0].getParticles().size());
    List<Particle> team1 = new ArrayList<>(players[1].getParticles().size());

    for (Particle p : players[0].getParticles()) {
        if (p.getPlayerId() == 0) team0.add(p);
        else team1.add(p);
    }
    for (Particle p : players[1].getParticles()) {
        if (p.getPlayerId() == 1) team1.add(p);
        else team0.add(p);
    }

    players[0].getParticles().clear();
    players[0].getParticles().addAll(team0);

    players[1].getParticles().clear();
    players[1].getParticles().addAll(team1);
}


private void transferEnergy(Particle donor, int allyIdx) {
    Particle ally = particleAt[allyIdx];
    if (ally == null) return;

    if (donor.getLife() <= ENERGIE_MIN) return;
    if (ally.getLife() >= ENERGIE_MAX) return;

    int amount = Math.min(DON, donor.getLife() - ENERGIE_MIN);
    int canReceive = ENERGIE_MAX - ally.getLife();
    int actual = Math.min(amount, canReceive);

    if (actual <= 0) return;

    donor.takeDamage(actual);
    ally.heal(actual);
}


    private void rebuildOccupancyAndValidate() {
    Arrays.fill(ownerMap, -1);
    Arrays.fill(particleAt, null);

    for (int team = 0; team < players.length; team++) {
        for (Particle part : players[team].getParticles()) {
            int x = part.getX();
            int y = part.getY();

            if (x < 0 || x >= width || y < 0 || y >= height) {
                throw new IllegalStateException("Particule hors map: (" + x + "," + y + ")");
            }

            int idx = y * width + x;

            if (obstacles[idx]) {
                throw new IllegalStateException("Particule dans un mur: (" + x + "," + y + ")");
            }

            if (ownerMap[idx] != -1) {
                throw new IllegalStateException("Deux particules sur la même case: (" + x + "," + y + ")");
            }

            ownerMap[idx] = team;
            particleAt[idx] = part;
        }
    }
}


    
    // --- 3. TICKET 4 : LA BAGARRE (COMBAT) ---
    private void resolveCombat() {
        // Initialisation de la carte des propriétaires (-1 = personne)
        Arrays.fill(ownerMap, -1);
        
        // ÉTAPE A : On place les particules sur la carte pour détecter les collisions
        for (int i = 0; i < players.length; i++) {
            for (Particle p : players[i].getParticles()) {
                int idx = p.getY() * width + p.getX();
                // Si la case est libre, on met l'ID du joueur
                if (idx >= 0 && idx < ownerMap.length) {
                    // Si la case est vide, je la prends
                    if (ownerMap[idx] == -1) {
                        ownerMap[idx] = i;
                    } 
                    // Si elle est déjà occupée par un ENNEMI -> CONFLIT DIRECT !
                    else if (ownerMap[idx] != i) {
                        // Combat immédiat (simplifié : dommage mutuel)
                        p.takeDamage(10);
                    }
                }
            }
        }
        
        // ÉTAPE B : Gestion des conversions
        // On doit gérer les listes avec précaution pour ne pas planter la boucle
        List<Particle> convertedParticles = new ArrayList<>();
        
        for (int i = 0; i < players.length; i++) {
            Player p = players[i];
            // On utilise un itérateur pour pouvoir supprimer proprement
            var it = p.getParticles().iterator();
            while (it.hasNext()) {
                Particle part = it.next();
                
                // Si la particule est morte
                if (part.isDead()) {
                    it.remove(); // On l'enlève de l'équipe perdante
                    
                    // Elle rejoint l'équipe adverse (simple bascule 0 <-> 1 pour 2 joueurs)
                    int newTeamId = (i == 0) ? 1 : 0;
                    part.convertTo(newTeamId);
                    convertedParticles.add(part);
                }
                else {
                    // Régénération passive si pas de combat (Optionnel)
                    part.heal(1);
                }
            }
        }
        
        // ÉTAPE C : Réaffectation des convertis
        for (Particle p : convertedParticles) {
            players[p.getPlayerId()].addParticle(p);
        }
    }
    
    public void update() {
    rebuildOccupancyAndValidate();
    gradientCalcul();
    mettreAJourParticules();
    reconcileTeams();  // ✅ après attaques/conversions
    System.out.println("Énergie Totale du monde : " + calculerEnergieTotale());
    moveBot();
}


    
    private void moveBot() {
        // Le joueur Vert (Index 1) bouge un peu son curseur
        Player bot = players[1];
        Random r = new Random();
        if (r.nextInt(100) < 5) { // 5% de chance de bouger
             int dx = r.nextInt(21) - 10;
             int dy = r.nextInt(21) - 10;
             setCursor(1, bot.getCursorX() + dx, bot.getCursorY() + dy);
        }
    }
    
    // --- Helpers ---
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

    private void clearAreaAroundCursor(Player p) {
        int r = 10;
        int cx = p.getCursorX();
        int cy = p.getCursorY();
        for(int y = cy - r; y <= cy + r; y++) {
            for(int x = cx - r; x <= cx + r; x++) {
                setObstacle(x, y, false);
            }
        }
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    
    // Modifié pour supporter plusieurs joueurs (par défaut joueur 0 pour l'UI)
    public int getCursorX() { return players[0].getCursorX(); }
    public int getCursorY() { return players[0].getCursorY(); }
    
    // AJOUT : Méthode de compatibilité pour LiquidWarApp (contrôle joueur 0)
    public void setCursor(int x, int y) {
        setCursor(0, x, y);
    }
    
    // Surcharge pour contrôler un joueur spécifique
    public void setCursor(int playerId, int x, int y) { 
        if (playerId < 0 || playerId >= players.length) return;
        
        int safeX = Math.max(0, Math.min(x, width - 1));
        int safeY = Math.max(0, Math.min(y, height - 1));
        
        if (isObstacle(safeX, safeY)) return;

        players[playerId].setCursor(safeX, safeY); 
    }
    
    // Compatibilité pour GameView (renvoie le joueur principal rouge)
    public Player getPlayer() { return players[0]; }
    public Player[] getAllPlayers() { return players; }

    public boolean isObstacle(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return true;
        return obstacles[y * width + x];
    }
    
    public int getDistance(int playerId, int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return Integer.MAX_VALUE;
        return distances[playerId][y * width + x];
    }
    
    public void setObstacle(int x, int y, boolean val) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            obstacles[y * width + x] = val;
        }
    }
}