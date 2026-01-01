package liquidwar;

import java.util.List;
import java.util.Random;

public class StandardBotStrategy implements BotStrategy {

    private final Random random = new Random();

    // Position interne précise
    private double preciseX = -1;
    private double preciseY = -1;

   
    // Si l'IA est coincée, elle va viser ce point pendant quelques frames
    private double panicTargetX = 0;
    private double panicTargetY = 0;
    private int panicTimer = 0; // Combien de temps on reste en mode panique

    @Override
    public void execute(Player player, GameModel model) {
        
        // 1. Initialisation
        if (preciseX == -1) {
            preciseX = player.getCursorX();
            preciseY = player.getCursorY();
        }

        double targetX = 0;
        double targetY = 0;

        // 2. CHOIX DE LA CIBLE
        
        // SI on est en mode Panique (parce qu'on s'est cogné avant), on fuit vers le point de secours
        if (panicTimer > 0) {
            panicTimer--;
            targetX = panicTargetX;
            targetY = panicTargetY;
        } 
        // SINON (Mode Normal), on vise l'ennemi
        else {
            Player enemy = null;
            for (Player p : model.getAllPlayers()) {
                if (p.getId() != player.getId()) {
                    enemy = p;
                    break;
                }
            }

            if (enemy == null || enemy.getParticles().isEmpty()) return;

            long sumX = 0;
            long sumY = 0;
            int count = 0;

            List<Particle> parts = enemy.getParticles();
            for (Particle p : parts) {
                sumX += p.getX();
                sumY += p.getY();
                count++;
            }

            if (count > 0) {
                targetX = (double) sumX / count;
                targetY = (double) sumY / count;
            } else {
                targetX = player.getCursorX();
                targetY = player.getCursorY();
            }
        }

        // 3. MOUVEMENT PHYSIQUE (Élastique)
        
        double currentX = preciseX;
        double currentY = preciseY;

        double vectorX = targetX - currentX;
        double vectorY = targetY - currentY;

        double speedFactor = 0.03; 
        double maxSpeed = 4.0;

        double moveX = vectorX * speedFactor;
        double moveY = vectorY * speedFactor;

        // Clamp vitesse
        if (moveX > maxSpeed) moveX = maxSpeed;
        if (moveX < -maxSpeed) moveX = -maxSpeed;
        if (moveY > maxSpeed) moveY = maxSpeed;
        if (moveY < -maxSpeed) moveY = -maxSpeed;

        // 4. APPLICATION AVEC DÉTECTION DE COLLISION
        
        // On sauvegarde la position AVANT de bouger
        double oldX = preciseX;
        double oldY = preciseY;

        // Calcul nouvelle position théorique
        double nextX = currentX + moveX;
        double nextY = currentY + moveY;

        int checkX = (int) nextX;
        int checkY = (int) nextY;
        int curIntX = (int) currentX;
        int curIntY = (int) currentY;

        // Glissement sur les murs
        if (!model.isObstacle(checkX, checkY)) {
            preciseX = nextX;
            preciseY = nextY;
        } 
        else if (!model.isObstacle(checkX, curIntY)) {
            preciseX = nextX; // Glisse en X
        } 
        else if (!model.isObstacle(curIntX, checkY)) {
            preciseY = nextY; // Glisse en Y
        }

        
        // Si la position précise n'a pas changé (ou très peu) en essayant de bouger
        if (Math.abs(preciseX - oldX) < 0.01 && Math.abs(preciseY - oldY) < 0.01) {
            
            //  qu'on n'est pas déjà arrivé sur la cible (zone morte)
            if (Math.abs(vectorX) > 5 || Math.abs(vectorY) > 5) {
                
                // alors c un mur (l'ia doit se debloquer)
                if (panicTimer == 0) {
                    // On choisit un point au hasard sur la carte pour se dégager
                    findPanicTarget(model);
                    // On force l'IA à suivre ce point pendant 40 frames (env. 0.7 secondes)
                    // C'est suffisant pour contourner un coin.
                    panicTimer = 40; 
                }
            }
        }

        // 5. Mise à jour réelle
        model.setCursor(player.getId(), (int)preciseX, (int)preciseY);
    }

    private void findPanicTarget(GameModel model) {
        int attempts = 0;
        int tx, ty;
        do {
            tx = random.nextInt(model.getWidth());
            ty = random.nextInt(model.getHeight());
            attempts++;
        } while (model.isObstacle(tx, ty) && attempts < 10);
        
        this.panicTargetX = tx;
        this.panicTargetY = ty;
    }
}