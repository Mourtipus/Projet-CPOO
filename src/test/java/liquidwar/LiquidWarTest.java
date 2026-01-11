package liquidwar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Nested;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;


public class LiquidWarTest {

    @Nested
    @DisplayName("Tests des Particules")
    class ParticleTests {
        
        @Test
        @DisplayName("La particule doit gérer sa vie et ses dégâts")
        void testParticleLife() {
        
            Particle p = new Particle(10, 20, 0);
            assertEquals(GameModel.ENERGIE_MAX, p.getLife());
            
            // Test dégâts
            p.takeDamage(40);
            assertEquals(GameModel.ENERGIE_MAX - 40, p.getLife());
            
            // Test mort
            p.takeDamage(100);
            assertTrue(p.isDead());
            assertEquals(0, p.getLife());
        }

        @Test
        @DisplayName("La conversion doit changer l'équipe et reset l'énergie à 50%")
        void testParticleConversion() {
            Particle p = new Particle(10, 10, 0);
            p.convertTo(1);
            
            assertEquals(1, p.getPlayerId());
            assertEquals(GameModel.ENERGIE_MAX / 2, p.getLife());
        }
    }

    @Nested
    @DisplayName("tests du calcul de gradient")
    class GradientTests {
        
        @Test
        @DisplayName("Le gradient doit calculer les distances correctement sur une petite grille")
        void testSimpleGradient() {
            int w = 3, h = 3;
            boolean[] obs = new boolean[w * h]; // Pas d'obstacles
            
            // Cible au centre (1, 1)
            int[] dists = CalculGradient.calculer(w, h, obs, 1, 1);
            
            assertEquals(0, dists[1 * w + 1], "la cible doit être à 0");
            assertEquals(10, dists[1 * w + 0], "Le voisindoit être à 10");
            assertEquals(14, dists[0 * w + 0], "La diagonale doit être à 14");
        }

        @Test
        @DisplayName("Les obstacles doivent être infranchissables")
        void testGradientWithObstacles() {
            int w = 3, h = 3;
            boolean[] obs = new boolean[w * h];
            obs[1 * w + 1] = true; // Mur au milieu
            
            // Cible en (0, 0)
            int[] dists = CalculGradient.calculer(w, h, obs, 0, 0);
            
            assertEquals(0, dists[0], "Cible à 0");
            assertEquals(Integer.MAX_VALUE, dists[1 * w + 1], "Le mur doit être inaccessible");
        }
    }

    @Nested
    @DisplayName("Tests du Modèle de Jeu (GameModel)")
    class ModelTests {
        private GameModel model;
        private final int W = 100;
        private final int H = 100;

        @BeforeEach
        void setUp() {
            // Initialisation avec (W, H, numPlayers)
            model = new GameModel(W, H, 2);
        }

        @Test
        @DisplayName("Les curseurs doivent être clampés dans les limites")
        void testCursorClamping() {
            // Tentative de sortie hors limites
            model.setCursor(0, -50, 200);
            
            Player p0 = model.getPlayer(0);
            
            assertTrue(p0.getCursorX() >= 0, "X doit être >= 0");
            assertTrue(p0.getCursorX() < W, "X doit être < W");
            assertTrue(p0.getCursorY() >= 0, "Y doit être >= 0");
            assertTrue(p0.getCursorY() < H, "Y doit être < H");
        }

        @Test
        @DisplayName("L'état de victoire doit être cohérent")
        void testVictoryLogic() {
            // Au démarrage, la partie ne doit pas être finie
            assertFalse(model.isGameOver());
            assertEquals(-1, model.getWinnerId());
        }

        @Test
        @DisplayName("Le nombre de particules doit être cohérent au démarrage")
        void testInitialParticleCount() {
            int totalParts = model.compterParticules();
            assertTrue(totalParts > 0, "Il doit y avoir des particules générées");
            assertEquals(2, model.getAllPlayers().length, "Il doit y avoir 2 joueurs");
        }
    }

    @Nested
    @DisplayName("Tests de Cohérence Couleur")
    class ColorTests {
        @Test
        @DisplayName("La couleur entière doit être initialisée")
        void testColorInitialization() {
            GameModel testModel = new GameModel(10, 10, 2);
            Player p = testModel.getPlayer(0);
            
            // On vérifie que la couleur n'est pas "vide" (0)
            assertNotEquals(0, p.getColorInt(), "La couleur entière ne doit pas être nulle");
            // Le bit Alpha (transparence) doit être à FF (opaque)
            assertEquals(0xFF, (p.getColorInt() >> 24) & 0xFF, "La couleur doit être opaque");
        }
    }
}