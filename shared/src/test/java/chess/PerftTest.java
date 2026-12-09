package chess;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Perft ("performance test") walks the full tree of legal moves to a fixed depth and
 * counts the leaf positions. The expected counts are the standard published values
 * (https://www.chessprogramming.org/Perft_Results), so any mistake in move generation,
 * check detection, castling, en passant or promotion shows up as a wrong number.
 */
class PerftTest {

    @ParameterizedTest(name = "{0} depth {2} = {3}")
    @DisplayName("Perft move counts match published values")
    @CsvSource(delimiter = ';', value = {
            "start position;rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w;1;20",
            "start position;rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w;2;400",
            "start position;rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w;3;8902",
            "start position;rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w;4;197281",
            // Kiwipete: castling both ways, pins, en passant and promotions
            "kiwipete;r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w;1;48",
            "kiwipete;r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w;2;2039",
            "kiwipete;r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w;3;97862",
            // Endgame full of discovered checks and an en passant that exposes the king
            "position 3;8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w;4;43238",
            // Promotions with capture, castling rights lost, checks
            "position 4;r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w;3;9467",
            "position 5;rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w;3;62379",
    })
    void perft(String name, String fen, int depth, long expected) {
        assertEquals(expected, perft(fromFen(fen), depth), name);
    }

    static long perft(ChessGame game, int depth) {
        long nodes = 0;
        ChessGame.TeamColor side = game.getTeamTurn();
        for (int row = 1; row <= 8; row++) {
            for (int col = 1; col <= 8; col++) {
                ChessPosition pos = new ChessPosition(row, col);
                ChessPiece piece = game.getBoard().getPiece(pos);
                if (piece == null || piece.getTeamColor() != side) continue;
                for (ChessMove move : game.validMoves(pos)) {
                    if (depth == 1) {
                        nodes++;
                        continue;
                    }
                    ChessGame next = new ChessGame(game);
                    try {
                        next.makeMove(move);
                    } catch (InvalidMoveException e) {
                        throw new AssertionError("validMoves returned a move makeMove rejected: " + move, e);
                    }
                    nodes += perft(next, depth - 1);
                }
            }
        }
        return nodes;
    }

    /** Loads the piece placement and side-to-move fields of a FEN string. */
    static ChessGame fromFen(String fen) {
        String[] parts = fen.split(" ");
        ChessBoard board = new ChessBoard();
        String[] ranks = parts[0].split("/");
        for (int i = 0; i < 8; i++) {
            int row = 8 - i, col = 1;
            for (char c : ranks[i].toCharArray()) {
                if (Character.isDigit(c)) {
                    col += c - '0';
                    continue;
                }
                var color = Character.isUpperCase(c) ? ChessGame.TeamColor.WHITE : ChessGame.TeamColor.BLACK;
                var type = switch (Character.toLowerCase(c)) {
                    case 'k' -> ChessPiece.PieceType.KING;
                    case 'q' -> ChessPiece.PieceType.QUEEN;
                    case 'r' -> ChessPiece.PieceType.ROOK;
                    case 'b' -> ChessPiece.PieceType.BISHOP;
                    case 'n' -> ChessPiece.PieceType.KNIGHT;
                    default -> ChessPiece.PieceType.PAWN;
                };
                board.addPiece(new ChessPosition(row, col++), new ChessPiece(color, type));
            }
        }
        ChessGame game = new ChessGame();
        game.setBoard(board); // castling allowed wherever king and rook are on home squares
        game.setTeamTurn(parts[1].equals("w") ? ChessGame.TeamColor.WHITE : ChessGame.TeamColor.BLACK);
        return game;
    }
}
