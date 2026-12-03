import javax.imageio.ImageIO;
import java.awt.*;
import java.io.IOException;

public class Assets {
    public static final Image IMG_PAWN_WHITE;
    public static final Image IMG_PAWN_BLACK;
    public static final Image IMG_ROOK_WHITE;
    public static final Image IMG_ROOK_BLACK;
    public static final Image IMG_KNIGHT_WHITE;
    public static final Image IMG_KNIGHT_BLACK;
    public static final Image IMG_BISHOP_WHITE;
    public static final Image IMG_BISHOP_BLACK;
    public static final Image IMG_QUEEN_WHITE;
    public static final Image IMG_QUEEN_BLACK;
    public static final Image IMG_KING_WHITE;
    public static final Image IMG_KING_BLACK;

    private static Image load(String name) throws IOException {
        var url = Assets.class.getResource("/assets/" + name);
        if (url == null) throw new IOException("Missing resource: /assets/" + name);
        return ImageIO.read(url);
    }

    static {
        try {
            IMG_PAWN_WHITE = load("w_Pawn.png");
            IMG_PAWN_BLACK = load("b_Pawn.png");
            IMG_ROOK_WHITE = load("w_Rook.png");
            IMG_ROOK_BLACK = load("b_Rook.png");
            IMG_KNIGHT_WHITE = load("w_Knight.png");
            IMG_KNIGHT_BLACK = load("b_Knight.png");
            IMG_BISHOP_WHITE = load("w_Bishop.png");
            IMG_BISHOP_BLACK = load("b_Bishop.png");
            IMG_QUEEN_WHITE = load("w_Queen.png");
            IMG_QUEEN_BLACK = load("b_Queen.png");
            IMG_KING_WHITE = load("w_King.png");
            IMG_KING_BLACK = load("b_King.png");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
