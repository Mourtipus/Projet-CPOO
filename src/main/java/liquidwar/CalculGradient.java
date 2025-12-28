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

    /**
     * Calcule le champ de distances (gradient) pour une cible donnée.
     * @param largeur Largeur de la carte
     * @param hauteur Hauteur de la carte
     * @param obstacles Tableau boolean (true = mur)
     * @param cibleX Position X de la cible
     * @param cibleY Position Y de la cible
     * @return Un tableau int[] contenant les distances. Integer.MAX_VALUE si inatteignable.
     */
    public static int[] calculer(int largeur, int hauteur, boolean[] obstacles, int cibleX, int cibleY) {
        int taille = largeur * hauteur;
        int[] distances = new int[taille];
        
        // 1. Initialisation : tout est "infini" au début
        Arrays.fill(distances, Integer.MAX_VALUE);

        // Vérif sécurité : si la cible est hors map ou dans un mur
        if (cibleX < 0 || cibleX >= largeur || cibleY < 0 || cibleY >= hauteur) {
            return distances; 
        }
        
        int indexDepart = cibleY * largeur + cibleX;
        if (obstacles[indexDepart]) {
            return distances; 
        }

        // 2. Initialisation de la file d'attente pour le Parcours en Largeur (BFS)
        int[] fileAttente = new int[taille]; 
        int tete = 0;
        int fin = 0;

        // On place la cible (distance 0)
        distances[indexDepart] = 0;
        fileAttente[fin++] = indexDepart;

        // 3. Boucle principale
        while (tete != fin) {
            // On défile l'élément courant
            int indexCourant = fileAttente[tete++];
            int distanceCourante = distances[indexCourant];
            
            int cx = indexCourant % largeur;
            int cy = indexCourant / largeur;

            // Explorer les 8 voisins
            for (int dir = 0; dir < 8; dir++) {
                int nx = cx + DX[dir];
                int ny = cy + DY[dir];

                // Vérification si on est toujours dans la carte
                if (nx >= 0 && nx < largeur && ny >= 0 && ny < hauteur) {
                    int indexVoisin = ny * largeur + nx;
                    
                    // Si ce n'est pas un mur
                    if (!obstacles[indexVoisin]) {
                        int nouvelleDist = distanceCourante + COUTS[dir];
                        
                        // Si on a trouvé un chemin plus court vers ce voisin
                        if (nouvelleDist < distances[indexVoisin]) {
                            distances[indexVoisin] = nouvelleDist;
                            // On l'ajoute à la file pour traiter ses voisins plus tard
                            fileAttente[fin++] = indexVoisin;
                        }
                    }
                }
            }
        }

        return distances;
    }
}