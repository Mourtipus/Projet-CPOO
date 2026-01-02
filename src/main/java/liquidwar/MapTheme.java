package liquidwar;

public record MapTheme(
    String backgroundImage, // Chemin de l'image (ou null)
    int wallColor,          // Couleur des murs (#)
    int fallbackColor       // Couleur de fond si l'image ne charge pas
) {
    // Thème Standard (Pas d'image, juste Gris/Noir)
    public static final MapTheme STANDARD = new MapTheme(null, 0xFF808080, 0xFF000000);
    
    // Thème Algérie (On pourrait mettre une image de drapeau ici, mais gardons les couleurs pour l'exemple)
    // Pour l'instant, on n'a pas d'image, donc on gère le cas spécial dans la Vue ou on met null
    public static final MapTheme ALGERIA = new MapTheme(null, 0xFFD21034, 0xFF006633); 

    // Thème Tour Eiffel (Avec image !)
    public static final MapTheme PARIS = new MapTheme("/image/paris.jpg", 0xFFC0C0C0, 0xFF000022); 
    
    // Thème Espace (Avec image !)
    public static final MapTheme SPACE = new MapTheme("/image/space.jpg", 0xFF00FF00, 0xFF000000);
}