import java.awt.*;
import java.awt.image.ImageObserver;
import java.util.HashSet;
import java.util.Set;

public class Pawn extends Piece {
    public Pawn(Faction faction) {
        super(faction, Assets.IMG_PAWN_WHITE, Assets.IMG_PAWN_BLACK);
    }

    @Override
    public Set<Position> getPossibleMoves(Board board, int x, int y) {
        Set<Position> positions = new HashSet<>();

        int yDir = faction == Faction.WHITE ? -1 : 1;
        Position front = new Position(x, y+yDir);
        Piece frontPiece = board.getCell(front);

        if (!hasMoved) {
            // Can move 2 spaces on first move
            Position front2 = new Position(x, y+yDir*2);
            if (frontPiece == null && board.getCell(front2) == null) {
                positions.add(front2);
            }
        }

        // Capture opponent pieces
        Position frontLeft = new Position(x-1, y+yDir);
        Position frontRight = new Position(x+1, y+yDir);
        Piece frontLeftPiece = board.getCell(frontLeft);
        Piece frontRightPiece = board.getCell(frontRight);

        if (frontLeftPiece != null && frontLeftPiece.faction != faction)
            positions.add(frontLeft);
        if (frontRightPiece != null && frontRightPiece.faction != faction)
            positions.add(frontRight);

        // En passant: capture an enemy pawn that just double-stepped past us
        Position epTarget = board.getEnPassantTarget();
        if (epTarget != null && epTarget.y == y+yDir && Math.abs(epTarget.x - x) == 1) {
            Piece passed = board.getCell(epTarget.x, y);
            if (passed instanceof Pawn && passed.faction != faction) {
                positions.add(epTarget);
            }
        }

        // Move forward
        if (frontPiece == null) {
            positions.add(front);
        }

        return positions;
    }

    @Override
    public Set<Position> getAttackedPositions(Board board, int x, int y) {
        // Pawns attack diagonally forward, whether or not anything is there
        Set<Position> positions = new HashSet<>();
        int yDir = faction == Faction.WHITE ? -1 : 1;

        if (!board.isOutOfBounds(x-1, y+yDir)) positions.add(new Position(x-1, y+yDir));
        if (!board.isOutOfBounds(x+1, y+yDir)) positions.add(new Position(x+1, y+yDir));

        return positions;
    }

    public boolean shouldPromote(int y) {
        return (
                (faction == Faction.WHITE && y == 0) ||
                (faction == Faction.BLACK && y == 7)
        );
    }
}
