package liquidwar;

public record MapTheme(
    int wallColor,       // Couleur des murs
    int backgroundLeft,  // Couleur du fond (Partie Gauche)
    int backgroundRight  // Couleur du fond (Partie Droite)
) {
    // Thème Standard : Murs Gris, Fond Noir
    public static final MapTheme STANDARD = new MapTheme(0xFF808080, 0xFF000000, 0xFF000000);
    
    // Thème Algérie : Murs Rouges, Fond Vert/Blanc
    public static final MapTheme ALGERIA  = new MapTheme(0xFFD21034, 0xFF006633, 0xFFFFFFFF);
    
    // Thème Espace : Murs Vert Fluo, Fond Bleu Nuit (Exemple pour Invader)
    public static final MapTheme SPACE    = new MapTheme(0xFF00FF00, 0xFF000022, 0xFF000022);
    
    // Thème Paris : Murs Argentés, Fond Bleu Ciel (Exemple pour Eiffel)
    public static final MapTheme PARIS    = new MapTheme(0xFFC0C0C0, 0xFF87CEEB, 0xFF87CEEB);
}