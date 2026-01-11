package liquidwar;
public class PerlinNoise {
    
    //une de nos 1ère fonctions pour créer du bruit afin de générer des maps
    public static double noise(double x, double y, int seed) {

        double n = 0;
        n += Math.sin(x + seed * 0.1) * Math.cos(y + seed * 0.1);
      
        n += 0.5 * Math.sin(x * 2 + seed) * Math.cos(y * 2 + seed);
        
        n += 0.25 * Math.sin(x * 4 + seed * 0.5) * Math.cos(y * 4 + seed * 0.5);
      
        return n / 1.75;
    }
}