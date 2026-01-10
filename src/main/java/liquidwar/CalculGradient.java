package liquidwar;

import java.util.Arrays;

public class CalculGradient {

    private static final int COUT_DROIT = 10;
    private static final int COUT_DIAGONAL = 14;
    
    private static final int[] DX = {0, 0, -1, 1, -1, 1, -1, 1};
    private static final int[] DY = {-1, 1, 0, 0, -1, -1, 1, 1};
    private static final int[] COUTS = {
        COUT_DROIT, COUT_DROIT, COUT_DROIT, COUT_DROIT,
        COUT_DIAGONAL, COUT_DIAGONAL, COUT_DIAGONAL, COUT_DIAGONAL
    };

    /**
     * Calcule le gradient même si la cible est dans un mur.
     * Les particules se dirigeront vers le point libre le plus proche de la cible.
     */
    public static int[] calculer(int largeur, int hauteur, boolean[] obstacles, int cibleX, int cibleY) {
        int taille = largeur * hauteur;
        int[] distances = new int[taille];
        
        Arrays.fill(distances, Integer.MAX_VALUE);

        if (cibleX < 0 || cibleX >= largeur || cibleY < 0 || cibleY >= hauteur) {
            return distances; 
        }
        
        int indexDepart = cibleY * largeur + cibleX;
        
        // MODIFICATION : On ne s'arrête plus si obstacles[indexDepart] est vrai.
        // On permet au BFS de démarrer du curseur, qu'il soit sur un mur ou non.

        int[] fileAttente = new int[taille]; 
        int tete = 0;
        int fin = 0;

        distances[indexDepart] = 0;
        fileAttente[fin++] = indexDepart;

        while (tete != fin) {
            int indexCourant = fileAttente[tete++];
            int distanceCourante = distances[indexCourant];
            
            int cx = indexCourant % largeur;
            int cy = indexCourant / largeur;

            for (int dir = 0; dir < 8; dir++) {
                int nx = cx + DX[dir];
                int ny = cy + DY[dir];

                if (nx >= 0 && nx < largeur && ny >= 0 && ny < hauteur) {
                    int indexVoisin = ny * largeur + nx;
                    
                    // On traverse les murs dans le calcul du gradient pour que 
                    // les particules sachent où aller même si la cible est "derrière" ou "dans" un mur.
                    int nouvelleDist = distanceCourante + COUTS[dir];
                    
                    if (nouvelleDist < distances[indexVoisin]) {
                        distances[indexVoisin] = nouvelleDist;
                        fileAttente[fin++] = indexVoisin;
                    }
                }
            }
        }

        return distances;
    }
}