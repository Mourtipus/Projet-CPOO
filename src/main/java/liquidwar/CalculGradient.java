package liquidwar;

import java.util.Arrays;

public class CalculGradient {

    // Coûts de déplacement
    private static final int COUT_DROIT = 10;
    private static final int COUT_DIAGONAL = 14;
    
    // Directions : N, S, O, E, NO, NE, SO, SE
    private static final int[] DX = {0, 0, -1, 1, -1, 1, -1, 1};
    private static final int[] DY = {-1, 1, 0, 0, -1, -1, 1, 1};
    private static final int[] COUTS = {
        COUT_DROIT, COUT_DROIT, COUT_DROIT, COUT_DROIT,
        COUT_DIAGONAL, COUT_DIAGONAL, COUT_DIAGONAL, COUT_DIAGONAL
    };

   
    public static int[] calculer(int largeur, int hauteur, boolean[] obstacles, int cibleX, int cibleY) {
        int taille = largeur * hauteur;
        int[] distances = new int[taille];
        
        
        Arrays.fill(distances, Integer.MAX_VALUE);

        //si la cible est hors map ou dans un mur
        if (cibleX < 0 || cibleX >= largeur || cibleY < 0 || cibleY >= hauteur) {
            return distances; 
        }
        
        int indexDepart = cibleY * largeur + cibleX;
        if (obstacles[indexDepart]) {
            return distances; 
        }

        // on va faire un parcours bfs
        int[] fileAttente = new int[taille]; 
        int tete = 0;
        int fin = 0;

    
        distances[indexDepart] = 0;
        fileAttente[fin++] = indexDepart;

        while (tete != fin) {
            // on défile l'élément courant
            int indexCourant = fileAttente[tete++];
            int distanceCourante = distances[indexCourant];
            
            int cx = indexCourant % largeur;
            int cy = indexCourant / largeur;

            // on explore ses 8 voisins
            for (int dir = 0; dir < 8; dir++) {
                int nx = cx + DX[dir];
                int ny = cy + DY[dir];

                
                if (nx >= 0 && nx < largeur && ny >= 0 && ny < hauteur) {
                    int indexVoisin = ny * largeur + nx;
                    
                    // si ce n'est pas un mur
                    if (!obstacles[indexVoisin]) {
                        int nouvelleDist = distanceCourante + COUTS[dir];
                        
                    
                        if (nouvelleDist < distances[indexVoisin]) { //on a trouvé un chemin plus court vers ce voisin
                            distances[indexVoisin] = nouvelleDist;
                            // on l'ajoute a la file
                            fileAttente[fin++] = indexVoisin;
                        }
                    }
                }
            }
        }

        return distances;
    }
}