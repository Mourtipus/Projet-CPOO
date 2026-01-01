package liquidwar;

public interface BotStrategy {
    // Le bot reçoit le contexte (le modèle) et son propre joueur pour décider quoi faire
    void execute(Player player, GameModel model);
}