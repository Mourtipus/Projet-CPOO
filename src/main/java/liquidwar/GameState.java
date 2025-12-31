package liquidwar;

import java.util.List;

public record GameState(
    int width,
    int height,
    boolean[] obstacles,
    List<Player> players,
    boolean gameOver,
    int winnerId
) {}