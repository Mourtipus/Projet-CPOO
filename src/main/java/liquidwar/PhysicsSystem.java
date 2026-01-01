package liquidwar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PhysicsSystem {

    // Constructeur vide (Plus besoin de stocker width/height)
    public PhysicsSystem() {}

    public void update(GameModel model) {
        calculerIntentions(model);
        resoudreTout(model);
    }

    private void calculerIntentions(GameModel model) {
        final int[] dx = {0, 0, -1, 1, -1, 1, -1, 1};
        final int[] dy = {-1, 1, 0, 0, -1, -1, 1, 1};
        
        // On récupère les dimensions depuis la source unique
        int width = model.getWidth();
        int height = model.getHeight();
        
        boolean[] obstacles = model.getMap().getRawData();
        int[][] distances = model.getDistances();
        int[] ownerMap = model.getOwnerMap();

        for (int id = 0; id < model.getAllPlayers().length; id++) {
            int[] gradient = distances[id];
            Player joueur = model.getPlayer(id);
            
            for (Particle p : joueur.getParticles()) {
                p.setProchainePosition(-1); 
                int x = p.getX();
                int y = p.getY();
                int idx = y * width + x;
                
                int distActuelle = gradient[idx];
                if (distActuelle == 0 || distActuelle == Integer.MAX_VALUE) continue;

                int minGrad = Integer.MAX_VALUE;
                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k];
                    int ny = y + dy[k];
                    if (nx >= 0 && nx < width && ny >= 0 && ny < height && !obstacles[ny * width + nx]) {
                        minGrad = Math.min(minGrad, gradient[ny * width + nx]);
                    }
                }
                if (minGrad == Integer.MAX_VALUE) continue;

                int cand1 = -1, cand2 = -1, cand3 = -1, cand4 = -1, cand5 = -1, cand6 = -1;
                int distCand2 = Integer.MAX_VALUE;

                for (int k = 0; k < 8; k++) {
                    int nx = x + dx[k];
                    int ny = y + dy[k];
                    if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue;
                    int nIdx = ny * width + nx;
                    if (obstacles[nIdx]) continue;
                    
                    int g = gradient[nIdx];
                    int occ = ownerMap[nIdx];
                    boolean estVide = (occ == -1);
                    boolean estEnnemi = (occ != -1 && occ != id);
                    boolean estAmi = (occ == id);
                    boolean isPrincipal = (g == minGrad);
                    boolean isBon = (g < distActuelle);
                    boolean isAcceptable = (g == distActuelle);
                    
                    if (isPrincipal && estVide && cand1 == -1) cand1 = nIdx;
                    if (isBon && estVide && g < distCand2) { distCand2 = g; cand2 = nIdx; }
                    if (isAcceptable && estVide && cand3 == -1) cand3 = nIdx;
                    if (isPrincipal && estEnnemi && cand4 == -1) cand4 = nIdx;
                    if (isBon && estEnnemi && cand5 == -1) cand5 = nIdx;
                    if (isPrincipal && estAmi && cand6 == -1) cand6 = nIdx;
                }
                
                int best = -1;
                if (cand1 != -1) best = cand1;
                else if (cand2 != -1) best = cand2;
                else if (cand3 != -1) best = cand3;
                else if (cand4 != -1) best = cand4;
                else if (cand5 != -1) best = cand5;
                else if (cand6 != -1) best = cand6; 
                
                if (best != -1) p.setProchainePosition(best);
            }
        }
    }

    private void resoudreTout(GameModel model) {
        int width = model.getWidth(); // Récupéré ici
        
        List<Particle> toutes = new ArrayList<>();
        for (Player p : model.getAllPlayers()) toutes.addAll(p.getParticles());
        Collections.shuffle(toutes);

        int[] ownerMap = model.getOwnerMap();
        Particle[] particleAt = model.getParticleAt();

        for (Particle p : toutes) {
            int cible = p.getProchainePosition();
            if (cible == -1) continue;

            int occupantId = ownerMap[cible];
            int myId = p.getPlayerId();

            if (occupantId == -1) {
                int oldIdx = p.getY() * width + p.getX();
                ownerMap[oldIdx] = -1;
                particleAt[oldIdx] = null;

                ownerMap[cible] = myId;
                particleAt[cible] = p;

                p.setX(cible % width);
                p.setY(cible / width);
            }
            else if (occupantId != myId) {
                Particle ennemi = particleAt[cible];
                if (ennemi != null) {
                    int vol = Math.min(GameModel.VOL, ennemi.getLife());
                    ennemi.takeDamage(vol);
                    p.heal(vol);
                }
            }
            else {
                Particle ami = particleAt[cible];
                if (ami != null && p.getLife() > GameModel.ENERGIE_MIN && ami.getLife() < GameModel.ENERGIE_MAX) {
                    int dispo = p.getLife() - GameModel.ENERGIE_MIN;
                    int besoin = GameModel.ENERGIE_MAX - ami.getLife();
                    int transfert = Math.min(GameModel.DON, Math.min(dispo, besoin));
                    if (transfert > 0) {
                        p.takeDamage(transfert);
                        ami.heal(transfert);
                    }
                }
            }
        }
    }
}