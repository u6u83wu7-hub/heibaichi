import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

class MyJFrame extends JFrame {

    public static JButton[][] buttons = new JButton[8][8];
    public static int[][] board = new int[8][8];
    public static int currentPlayer = 1;

    public MyJFrame(String title) {
        super(title);
        this.setLocation(150, 150);
        this.setSize(600, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        Container contentPane = this.getContentPane();
        contentPane.setLayout(new GridLayout(8, 8));

        MyActionListener listener = new MyActionListener();

        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                JButton b = new JButton();
                b.setFont(new Font("Arial", Font.BOLD, 24));
                b.addActionListener(listener);
                buttons[i][j] = b;
                contentPane.add(b);
            }
        }

        initBoard();
        updateBoard();
        updateTitle();

        this.setVisible(true);
    }

    public static void initBoard() {
        for (int i = 0; i < 8; i++)
            for (int j = 0; j < 8; j++)
                board[i][j] = 0;
        board[3][3] = -1;
        board[3][4] = 1;
        board[4][3] = 1;
        board[4][4] = -1;
        currentPlayer = 1;
    }

    public static void updateBoard() {
        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                if (board[i][j] == 1) {
                    buttons[i][j].setText("●");
                    buttons[i][j].setForeground(Color.BLACK);
                } else if (board[i][j] == -1) {
                    buttons[i][j].setText("○");
                    buttons[i][j].setForeground(Color.BLACK);
                } else {
                    buttons[i][j].setText("");
                }
            }
        }
    }

    public static boolean inBoard(int r, int c) {
        return r >= 0 && r < 8 && c >= 0 && c < 8;
    }

    public static boolean canPlace(int r, int c, int player) {
        if (board[r][c] != 0) return false;
        int opp = -player;
        boolean ok = false;
        int[] dr = {-1,-1,-1,0,0,1,1,1};
        int[] dc = {-1,0,1,-1,1,-1,0,1};
        for (int k = 0; k < 8; k++) {
            int rr = r + dr[k];
            int cc = c + dc[k];
            boolean hasOpp = false;
            while (inBoard(rr, cc) && board[rr][cc] == opp) {
                hasOpp = true;
                rr += dr[k];
                cc += dc[k];
            }
            if (hasOpp && inBoard(rr, cc) && board[rr][cc] == player) {
                ok = true;
            }
        }
        return ok;
    }

    public static boolean placeAndFlip(int r, int c, int player) {
        if (!canPlace(r, c, player)) return false;
        int opp = -player;
        board[r][c] = player;
        int[] dr = {-1,-1,-1,0,0,1,1,1};
        int[] dc = {-1,0,1,-1,1,-1,0,1};
        for (int k = 0; k < 8; k++) {
            int rr = r + dr[k];
            int cc = c + dc[k];
            boolean hasOpp = false;
            while (inBoard(rr, cc) && board[rr][cc] == opp) {
                hasOpp = true;
                rr += dr[k];
                cc += dc[k];
            }
            if (hasOpp && inBoard(rr, cc) && board[rr][cc] == player) {
                int fr = r + dr[k];
                int fc = c + dc[k];
                while (fr != rr || fc != cc) {
                    board[fr][fc] = player;
                    fr += dr[k];
                    fc += dc[k];
                }
            }
        }
        return true;
    }

    public static boolean hasMove(int player) {
        for (int i = 0; i < 8; i++)
            for (int j = 0; j < 8; j++)
                if (canPlace(i, j, player))
                    return true;
        return false;
    }

    public static void updateTitle() {
        String p = currentPlayer == 1 ? "●" : "○";
        Frame[] frames = Frame.getFrames();
        for (Frame f : frames) {
            if (f instanceof MyJFrame) {
                f.setTitle("Reversi - Turn: " + p);
            }
        }
    }

    public static void checkEnd() {
        boolean m1 = hasMove(1);
        boolean m2 = hasMove(-1);
        if (!m1 && !m2) {
            int black = 0, white = 0;
            for (int i = 0; i < 8; i++)
                for (int j = 0; j < 8; j++) {
                    if (board[i][j] == 1) black++;
                    else if (board[i][j] == -1) white++;
                }
            String msg = "Black(●): " + black + "  White(○): " + white + "\n";
            if (black > white) msg += "Black wins!";
            else if (white > black) msg += "White wins!";
            else msg += "Draw!";
            JOptionPane.showMessageDialog(null, msg);
        }
    }

    public static void main(String[] args) {
        new MyJFrame("Reversi");
    }
}

class MyActionListener implements ActionListener {

    public void actionPerformed(ActionEvent event) {
        JButton b = (JButton) event.getSource();
        int r = -1, c = -1;
        for (int i = 0; i < 8; i++)
            for (int j = 0; j < 8; j++)
                if (MyJFrame.buttons[i][j] == b) {
                    r = i;
                    c = j;
                }
        if (r == -1) return;
        if (!MyJFrame.placeAndFlip(r, c, MyJFrame.currentPlayer)) return;
        MyJFrame.updateBoard();
        int next = -MyJFrame.currentPlayer;
        if (MyJFrame.hasMove(next)) {
            MyJFrame.currentPlayer = next;
        } else if (!MyJFrame.hasMove(MyJFrame.currentPlayer)) {
            MyJFrame.checkEnd();
        }
        MyJFrame.updateTitle();
        MyJFrame.checkEnd();
    }
}