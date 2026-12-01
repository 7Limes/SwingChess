import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

public class Board extends JPanel {
    private static final Color BOARD_COLOR_1 = new Color(225, 225, 225);
    private static final Color BOARD_COLOR_2 = new Color(200, 200, 200);
    private static final Color CAN_MOVE_COLOR = new Color(150, 225, 255, 128);

    private static final Color PROMOTE_BG_COLOR = new Color(70, 70, 70, 200);
    private static final Color PROMOTE_BORDER_COLOR = new Color(170, 170, 170, 200);
    private static final int PROMOTE_MENU_PADDING = 10;
    private static final int PROMOTE_MENU_BORDER_WIDTH = 2;

    private static final double PIECE_ANIM_DURATION = 0.25;

    private static final Image[] PROMOTE_IMAGES_WHITE = new Image[]{Assets.IMG_ROOK_WHITE, Assets.IMG_BISHOP_WHITE, Assets.IMG_KNIGHT_WHITE, Assets.IMG_QUEEN_WHITE};
    private static final Image[] PROMOTE_IMAGES_BLACK = new Image[]{Assets.IMG_ROOK_BLACK, Assets.IMG_BISHOP_BLACK, Assets.IMG_KNIGHT_BLACK, Assets.IMG_QUEEN_BLACK};

    // Events that external sources can hook into
    private Runnable onMoveEvent;
    private Consumer<Piece.Faction> onWinEvent;

    private int size, cellSize;
    private final CapturedPiecesBar whitePieceBar, blackPieceBar;

    private final Piece[][] cells = new Piece[8][8];

    private Piece selectedPiece = null;
    private Position selectedPiecePos = null;

    private Piece.Faction turn = Piece.Faction.WHITE;
    private boolean isGameOver = false;
    private boolean isPromotingPawn = false;
    private Pawn promotingPawn = null;
    private Position promotingPawnPos = null;

    // Square a pawn skipped over with a double step on the previous move, or null.
    // An enemy pawn may capture onto this square en passant on the very next move only.
    private Position enPassantTarget = null;
    private int promoteMenuX, promoteMenuY, promoteMenuWidth, promoteMenuHeight;  // Used for mouse collision
    private int promotePieceIndex = -1;  // The index of the piece to promote to (0=rook, 1=bishop, 2=knight, 3=queen)

    private final Timer animTimer = new Timer(16, new PieceMoveAnimator());
    private boolean isAnimating = false;
    private long animStartTime = 0;
    private Position animStartPos, animEndPos;
    private Piece animPiece;  // The piece being animated
    private Piece animCapturedPiece;  // Piece being captured, shown until the moving piece arrives
    private Position animCapturedPos;  // Where the captured piece stood (differs from animEndPos for en passant)

    public Board(int size, CapturedPiecesBar whitePieceBar, CapturedPiecesBar blackPieceBar) {
        resize(size);

        this.whitePieceBar = whitePieceBar;
        this.blackPieceBar = blackPieceBar;

        this.addMouseListener(new MouseEvents());
        this.addMouseMotionListener(new MouseMoveEvents());

        reset();
    }

    /** Resets the board to its starting state. */
    public void reset() {
        stopAnimation();

        // Clear everything first so reset() also works mid-game
        for (Piece[] row : cells) {
            Arrays.fill(row, null);
        }

        // Black on top (rows 0-1), white on the bottom (rows 6-7)
        placeBackRank(0, Piece.Faction.BLACK);
        placeBackRank(7, Piece.Faction.WHITE);
        for (int col = 0; col < 8; col++) {
            cells[1][col] = new Pawn(Piece.Faction.BLACK);
            cells[6][col] = new Pawn(Piece.Faction.WHITE);
        }

        turn = Piece.Faction.WHITE;
        isGameOver = false;
        isPromotingPawn = false;
        enPassantTarget = null;
        selectedPiece = null;
        selectedPiecePos = null;

        repaint();
    }

    public boolean isOutOfBounds(int x, int y) {
        return (x < 0 || x >= 8 || y < 0 || y >= 8);
    }

    /** Gets the piece at a specified position. */
    public Piece getCell(int x, int y) {
        if (isOutOfBounds(x, y)) return null;
        return cells[y][x];
    }

    public Piece getCell(Position pos) {
        return getCell(pos.x, pos.y);
    }

    /** Returns the square that can currently be captured onto en passant, or null if none. */
    public Position getEnPassantTarget() {
        return enPassantTarget;
    }

    /** Returns true if moving `piece` from `from` to `to` is an en passant capture. */
    private boolean isEnPassantMove(Piece piece, Position from, Position to) {
        return piece instanceof Pawn && to.equals(enPassantTarget) && from.x != to.x;
    }

    /** Returns the faction whose turn it is */
    public Piece.Faction getTurn() {
        return turn;
    }

    public void resize(int newSize) {
        // Snap to a multiple of 8 so the cells exactly fill the panel
        newSize -= newSize % 8;
        Dimension newDim = new Dimension(newSize, newSize);
        this.setPreferredSize(newDim);
        this.setMaximumSize(newDim);
        this.size = newSize;
        this.cellSize = size / 8;
        // Changing preferred/max size doesn't trigger a layout pass on its own
        revalidate();
        repaint();
    }

    public void setOnMoveEvent(Runnable func) {
        this.onMoveEvent = func;
    }

    public void setOnWinEvent(Consumer<Piece.Faction> func) {
        this.onWinEvent = func;
    }

    /** Places rook, knight, bishop, queen, king, bishop, knight, rook across a row. */
    private void placeBackRank(int row, Piece.Faction faction) {
        cells[row][0] = new Rook(faction);
        cells[row][1] = new Knight(faction);
        cells[row][2] = new Bishop(faction);
        cells[row][3] = new Queen(faction);
        cells[row][4] = new King(faction);
        cells[row][5] = new Bishop(faction);
        cells[row][6] = new Knight(faction);
        cells[row][7] = new Rook(faction);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g;
        drawCheckerboard(g2);

        if (selectedPiece != null) {
            drawPossibleMoves(g2);
        }

        drawPieces(g2);

        if (isPromotingPawn && !isAnimating) {
            drawPromotionMenu(g2);
        }

        // Flush the graphics pipeline to prevent stuttering
        Toolkit.getDefaultToolkit().sync();
    }

    private void drawCheckerboard(Graphics2D g2) {
        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                if ((i+j) % 2 == 0) {
                    g2.setColor(BOARD_COLOR_1);
                }
                else {
                    g2.setColor(BOARD_COLOR_2);
                }

                g2.fillRect(
                        j*cellSize,
                        i*cellSize,
                        cellSize, cellSize
                );
            }
        }
    }

    private void drawPieces(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                Piece p = cells[i][j];
                if (p == null || (isAnimating && p == animPiece)) continue;
                p.draw(g2, j * cellSize, i * cellSize, cellSize, this);
            }
        }

        // Draw the moving piece last so it slides over the other pieces
        if (isAnimating) {
            // Keep the captured piece on its square until the moving piece arrives
            if (animCapturedPiece != null) {
                animCapturedPiece.draw(g2, animCapturedPos.x * cellSize, animCapturedPos.y * cellSize, cellSize, this);
            }
            drawAnimatedPiece(g2);
        }
    }

    /** Draws the animating piece at its current interpolated position, based on elapsed time. */
    private void drawAnimatedPiece(Graphics2D g2) {
        double elapsed = (System.nanoTime() - animStartTime) / 1e9;
        double t = Math.min(1.0, elapsed / PIECE_ANIM_DURATION);
        double easedT = easeInOutCubic(t);

        double px = lerp(animStartPos.x * cellSize, animEndPos.x * cellSize, easedT);
        double py = lerp(animStartPos.y * cellSize, animEndPos.y * cellSize, easedT);

        animPiece.draw(g2, (int) Math.round(px), (int) Math.round(py), cellSize, this);
    }

    private static double lerp(double a, double b, double t) {
        return a + t * (b - a);
    }

    private static double easeInOutCubic(double x) {
        return x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2;
    }

    private void stopAnimation() {
        animTimer.stop();
        isAnimating = false;
        animPiece = null;
        animCapturedPiece = null;
    }

    private void drawPromotionMenu(Graphics2D g2) {
        int halfCellSize = cellSize / 2;
        int menuY;
        Image[] pieceImages;

        if (promotingPawn.faction == Piece.Faction.WHITE) {
            menuY = promotingPawnPos.y*cellSize + cellSize + 5;
            pieceImages = PROMOTE_IMAGES_WHITE;
        }
        else {
            menuY = promotingPawnPos.y*cellSize - halfCellSize - 5;
            pieceImages = PROMOTE_IMAGES_BLACK;
        }

        int menuWidth = halfCellSize*4+PROMOTE_MENU_PADDING;
        int menuHeight = halfCellSize+PROMOTE_MENU_PADDING;
        int menuX = promotingPawnPos.x*cellSize - menuWidth/4;

        g2.setColor(PROMOTE_BORDER_COLOR);
        g2.fillRect(menuX-PROMOTE_MENU_BORDER_WIDTH, menuY-PROMOTE_MENU_BORDER_WIDTH, menuWidth+PROMOTE_MENU_BORDER_WIDTH*2, menuHeight+PROMOTE_MENU_BORDER_WIDTH*2);
        g2.setColor(PROMOTE_BG_COLOR);
        g2.fillRect(menuX, menuY, menuWidth, menuHeight);

        int imageX = menuX+PROMOTE_MENU_PADDING/2;
        int imageY = menuY+PROMOTE_MENU_PADDING/2;
        promoteMenuX = imageX;
        promoteMenuY = imageY;
        promoteMenuWidth = 4 * halfCellSize;
        promoteMenuHeight = halfCellSize;

        for (int i = 0; i < pieceImages.length; i++) {
            if (i == promotePieceIndex) {
                g2.setColor(CAN_MOVE_COLOR);
                g2.fillRoundRect(imageX, imageY, halfCellSize, halfCellSize, 5, 5);
            }
            g2.drawImage(pieceImages[i], imageX, imageY, halfCellSize, halfCellSize, this);
            imageX += halfCellSize;
        }

    }

    /** Returns true if any piece of `byFaction` attacks the given position. */
    public boolean isSquareAttacked(Position pos, Piece.Faction byFaction) {
        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                Piece piece = cells[i][j];
                if (piece != null && piece.faction == byFaction
                        && piece.getAttackedPositions(this, j, i).contains(pos)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Returns the position of the given faction's king, or null if it isn't on the board. */
    private Position findKing(Piece.Faction faction) {
        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                Piece piece = cells[i][j];
                if (piece instanceof King && piece.faction == faction) {
                    return new Position(j, i);
                }
            }
        }
        return null;
    }

    /** Returns true if the given faction's king is currently attacked. */
    public boolean isInCheck(Piece.Faction faction) {
        Position kingPos = findKing(faction);
        if (kingPos == null) return false;
        Piece.Faction enemy = faction == Piece.Faction.WHITE ? Piece.Faction.BLACK : Piece.Faction.WHITE;
        return isSquareAttacked(kingPos, enemy);
    }

    /**
     * Returns the moves for the piece at (x, y) that don't leave its own king in check.
     * Each candidate move is played on the board, tested, then undone.
     */
    public Set<Position> getLegalMoves(int x, int y) {
        Piece piece = getCell(x, y);
        if (piece == null) return Set.of();

        Position from = new Position(x, y);
        Set<Position> legalMoves = new HashSet<>();
        for (Position move : piece.getPossibleMoves(this, x, y)) {
            Piece captured = cells[move.y][move.x];
            cells[move.y][move.x] = piece;
            cells[y][x] = null;

            // En passant removes a pawn from a different square than the destination,
            // which can expose the king along the rank, so take it off the board too.
            boolean enPassant = isEnPassantMove(piece, from, move);
            Piece enPassantCaptured = null;
            if (enPassant) {
                enPassantCaptured = cells[y][move.x];
                cells[y][move.x] = null;
            }

            if (!isInCheck(piece.faction)) {
                legalMoves.add(move);
            }

            // Undo
            if (enPassant) {
                cells[y][move.x] = enPassantCaptured;
            }
            cells[y][x] = piece;
            cells[move.y][move.x] = captured;
        }
        return legalMoves;
    }

    /** Returns true if the given faction has at least one legal move. */
    public boolean factionHasAnyLegalMoves(Piece.Faction faction) {
        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                Piece piece = cells[i][j];
                if (piece != null && piece.faction == faction && !getLegalMoves(j, i).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Checks whether the faction to move has been checkmated or stalemated.
     * Calls onWinEvent with the winning faction, or null for a stalemate.
     */
    private void tryEndGame() {
        if (factionHasAnyLegalMoves(turn)) return;

        isGameOver = true;
        Piece.Faction winner = null;
        if (isInCheck(turn)) {
            winner = turn == Piece.Faction.WHITE ? Piece.Faction.BLACK : Piece.Faction.WHITE;
        }

        if (onWinEvent != null) onWinEvent.accept(winner);
    }

    private void drawPossibleMoves(Graphics2D g2) {
        Set<Position> movePositions = getLegalMoves(selectedPiecePos.x, selectedPiecePos.y);
        g2.setColor(CAN_MOVE_COLOR);

        for (Position pos : movePositions) {
            g2.fillRect(pos.x*cellSize, pos.y*cellSize, cellSize, cellSize);
        }
    }

    /** Returns true if the currently selected piece can be moved to the given position. */
    private boolean isPossibleMove(int x, int y) {
        if (selectedPiece == null) {
            return false;
        }

        return getLegalMoves(selectedPiecePos.x, selectedPiecePos.y).contains(new Position(x, y));
    }

    /** Tries to select a piece at the given position. */
    private void trySelectPiece(int x, int y) {
        if (isGameOver || isPromotingPawn) {
            return;
        }

        Piece newSelectedPiece = getCell(x, y);
        if (newSelectedPiece != null && newSelectedPiece.faction == turn) {
            selectedPiece = newSelectedPiece;
            selectedPiecePos = new Position(x, y);
            repaint();
        }
    }

    /** Tries to move the currently selected piece to the given position.
     *  Returns false if the move is not possible.
     *  */
    private void tryMakeMove(int x, int y) {
        if (isGameOver || isPromotingPawn) {
            return;
        }

        if (!isPossibleMove(x, y)) {
            return;
        }

        cells[selectedPiecePos.y][selectedPiecePos.x] = null;

        Position movePos = new Position(x, y);
        Piece capturedPiece = getCell(x, y);
        Position capturedPos = movePos;

        // En passant: the captured pawn sits beside the moving pawn, not on the destination square
        if (isEnPassantMove(selectedPiece, selectedPiecePos, movePos)) {
            capturedPos = new Position(x, selectedPiecePos.y);
            capturedPiece = getCell(capturedPos);
            cells[capturedPos.y][capturedPos.x] = null;
        }

        // A pawn double step makes the skipped square capturable en passant for one move
        if (selectedPiece instanceof Pawn && Math.abs(y - selectedPiecePos.y) == 2) {
            enPassantTarget = new Position(x, (y + selectedPiecePos.y) / 2);
        }
        else {
            enPassantTarget = null;
        }

        selectedPiece.onMove();
        cells[y][x] = selectedPiece;

        // Castling: move the rook to the square the king passed over.
        // Only the king is animated; the rook jumps straight to its new square.
        if (selectedPiece instanceof King && King.isCastleMove(selectedPiecePos.x, x)) {
            int dir = x > selectedPiecePos.x ? 1 : -1;
            int rookFromX = dir > 0 ? 7 : 0;
            Piece rook = cells[y][rookFromX];
            cells[y][rookFromX] = null;
            cells[y][x - dir] = rook;
            rook.onMove();
        }

        if (selectedPiece instanceof Pawn && ((Pawn) selectedPiece).shouldPromote(y)) {
            isPromotingPawn = true;
            promotingPawn = (Pawn) selectedPiece;
            promotingPawnPos = new Position(x, y);
        }

        whitePieceBar.tryAddCapturedPiece(capturedPiece);
        blackPieceBar.tryAddCapturedPiece(capturedPiece);

        // Setup animation
        animPiece = selectedPiece;
        animCapturedPiece = capturedPiece;
        animCapturedPos = capturedPos;
        animStartPos = selectedPiecePos;
        animEndPos = movePos;
        animStartTime = System.nanoTime();
        isAnimating = true;
        animTimer.start();

        selectedPiece = null;
        selectedPiecePos = null;
        repaint();

        // Swap turns
        turn = turn == Piece.Faction.WHITE ? Piece.Faction.BLACK : Piece.Faction.WHITE;

        // Run external event
        if (onMoveEvent != null) onMoveEvent.run();

        tryEndGame();
    }

    class MouseEvents implements MouseListener {

        @Override
        public void mouseClicked(MouseEvent mouseEvent) {
            if (!isPromotingPawn || promotePieceIndex == -1) {
                return;
            }

            Piece.Faction faction = promotingPawn.faction;
            Piece newPiece = switch (promotePieceIndex) {
                case 0 -> new Rook(faction);
                case 1 -> new Bishop(faction);
                case 2 -> new Knight(faction);
                case 3 -> new Queen(faction);
                default -> null;
            };

            cells[promotingPawnPos.y][promotingPawnPos.x] = newPiece;
            isPromotingPawn = false;
            promotePieceIndex = -1;
            repaint();
        }

        @Override
        public void mousePressed(MouseEvent mouseEvent) {
            if (!isAnimating) {
                int cellX = mouseEvent.getX() / cellSize;
                int cellY = mouseEvent.getY() / cellSize;
                trySelectPiece(cellX, cellY);
            }
        }

        @Override
        public void mouseReleased(MouseEvent mouseEvent) {
            if (!isAnimating) {
                int cellX = mouseEvent.getX() / cellSize;
                int cellY = mouseEvent.getY() / cellSize;
                tryMakeMove(cellX, cellY);
            }
        }

        @Override
        public void mouseEntered(MouseEvent mouseEvent) {

        }

        @Override
        public void mouseExited(MouseEvent mouseEvent) {

        }
    }

    class PieceMoveAnimator implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            double elapsed = (System.nanoTime() - animStartTime) / 1e9;
            if (elapsed >= PIECE_ANIM_DURATION) {
                stopAnimation();
            }

            repaint();
        }
    }

    class MouseMoveEvents implements MouseMotionListener {
        @Override
        public void mouseDragged(MouseEvent e) {

        }

        @Override
        public void mouseMoved(MouseEvent e) {
            if (!isPromotingPawn) return;

            int x = e.getX();
            int y = e.getY();
            if (x > promoteMenuX && x < promoteMenuX+promoteMenuWidth && y > promoteMenuY && y < promoteMenuY+promoteMenuHeight) {
                promotePieceIndex = (x - promoteMenuX) / promoteMenuHeight;
            }
            else {
                promotePieceIndex = -1;
            }

            repaint();
        }
    }
}
