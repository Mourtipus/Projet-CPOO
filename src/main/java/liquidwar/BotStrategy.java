package liquidwar;

public interface BotStrategy {
    // il n'y a qu'une strategie de bot mais utiliser le pattern strategy nous laisse la possibilité de modifier la strategie en pleine partie si l'envie nous prenait
    void execute(Player player, GameModel model);
}