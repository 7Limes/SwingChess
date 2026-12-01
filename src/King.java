import java.util.HashSet;
import java.util.Set;

public class King extends Piece {
    private static final int[][] OFFSETS = {
            {-1, -1}, {0, -1}, {1, -1},
            {-1,  0},          {1,  0},
            {-1,  1}, {0,  1}, {1,  1},
    };

    public King(Faction faction) {
        super(faction, Assets.IMG_KING_WHITE, Assets.IMG_KING_BLACK);
    }

    /** A king attacks its 8 neighbors, whether or not they're occupied. */
    @Override
    public Set<Position> getAttackedPositions(Board board, int x, int y) {
        Set<Position> positions = new HashSet<>();
        for (int[] o : OFFSETS) {
            if (!board.isOutOfBounds(x + o[0], y + o[1])) {
                positions.add(new Position(x + o[0], y + o[1]));
            }
        }
        return positions;
    }

    /** Squares the king can reach, ignoring check. Board.getLegalMoves filters out unsafe ones. */
    @Override
    public Set<Position> getPossibleMoves(Board board, int x, int y) {
        Set<Position> positions = new HashSet<>();
        for (int[] o : OFFSETS) {
            tryAddPos(board, positions, x + o[0], y + o[1]);
        }
        tryAddCastle(board, positions, x, y, 1);   // Kingside
        tryAddCastle(board, positions, x, y, -1);  // Queenside
        return positions;
    }

    /**
     * Adds the castling move in the given direction (1 = kingside, -1 = queenside) if allowed:
     * neither the king nor the rook has moved, the squares between them are empty, the king
     * isn't in check, and the king doesn't pass through an attacked square.
     * The destination square itself is checked by Board.getLegalMoves.
     */
    private void tryAddCastle(Board board, Set<Position> positions, int x, int y, int dir) {
        if (hasMoved) return;

        int rookX = dir > 0 ? 7 : 0;
        Piece rook = board.getCell(rookX, y);
        if (!(rook instanceof Rook) || rook.faction != faction || rook.hasMoved()) return;

        for (int i = x + dir; i != rookX; i += dir) {
            if (board.getCell(i, y) != null) return;
        }

        Faction enemy = faction == Faction.WHITE ? Faction.BLACK : Faction.WHITE;
        if (
            board.isSquareAttacked(new Position(x, y), enemy) ||
            board.isSquareAttacked(new Position(x + dir, y), enemy)
        ) return;

        positions.add(new Position(x + 2 * dir, y));
    }

    /** Returns true if moving from fromX to toX is a castling move. */
    public static boolean isCastleMove(int fromX, int toX) {
        return Math.abs(toX - fromX) == 2;
    }
}
