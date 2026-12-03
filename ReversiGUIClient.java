import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Ellipse2D;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

class PlayerData {
    Point pos;
    String nickname;
    int charIdx;
    PlayerData(Point p, String n, int c) { this.pos = p; this.nickname = n; this.charIdx = c; }
}
public class ReversiGUIClient extends JFrame {
    private CardLayout cardLayout = new CardLayout();
    private JPanel mainPanel = new JPanel(cardLayout);

    // 座標定義
    private int chessRoomX = 350, chessRoomY = 450, chessRoomW = 120, chessRoomH = 120;
    private int cafeX = 10, cafeY = 450, cafeW = 150, cafeH = 120;
    private int treeHollowX = 100, treeHollowY = 200, treeHollowW = 75, treeHollowH = 110;
    private int gachaX = 340, gachaY = 290, gachaW = 130, gachaH = 120;
    private int knobX = 215, knobY = 300, knobW = 70, knobH = 70;

    private int charPosX, charPosY;
    private JButton[][] buttons = new JButton[8][8];
    private JLabel scoreLabel = new JLabel("Black: 2 | White: 2", JLabel.CENTER);
    private JLabel statusLabel = new JLabel("Connecting...", JLabel.CENTER);
    private JTextArea chatDisplay = new JTextArea(); 
    
    private PrintWriter out;
    private Socket socket;
    private char myColor;
    private int myId = -1;

    private Map<Integer, PlayerData> otherPlayers = new ConcurrentHashMap<>();
    private Image boardImage, lobbyImage, cafeImage, setupBgImage, gachaBgImage;
    private Image[] charOptionImages = new Image[3];
    private int currentCharIdx = 0, currentStyleIdx = 0;
    private String myNickname = ""; 

    private String[] styleNames = {"預設", "白黑組", "聖誕"};
    private Icon[][] allPieceIcons = new Icon[3][2]; 
    private List<Integer> ownedStyles = new ArrayList<>(Arrays.asList(0));
    private Random random = new Random();

    public ReversiGUIClient() {
        try {
            // 載入各種圖片
            lobbyImage = new ImageIcon("lobby_bg.jpg").getImage();
            cafeImage = new ImageIcon("cafe_bg.png").getImage();
            setupBgImage = new ImageIcon("setup_bg.png").getImage();
            gachaBgImage = new ImageIcon("gacha_bg.png").getImage();
            for(int i=0; i<3; i++) charOptionImages[i] = new ImageIcon("character" + (i==0?"":i) + ".png").getImage();
            boardImage = new ImageIcon("board.png").getImage(); 
            allPieceIcons[1][0] = loadPieceIcon("black.png"); allPieceIcons[1][1] = loadPieceIcon("white.png");
            allPieceIcons[2][0] = loadPieceIcon("black2.png"); allPieceIcons[2][1] = loadPieceIcon("white2.png");
        } catch (Exception e) { }

        // 設定視窗標題與大小
        setTitle("Reversi Online"); setSize(500, 620); setDefaultCloseOperation(EXIT_ON_CLOSE);
        // 將所有面板加入CardLayout
        mainPanel.add(createLobbyPanel(), "LOBBY"); 
        mainPanel.add(createGamePanel(), "GAME");
        mainPanel.add(createChatPanel(), "CHAT"); 
        mainPanel.add(createSetupPanel(), "SETUP"); 
        mainPanel.add(createGachaPanel(), "GACHA"); 
        add(mainPanel);
        // 預設顯示大廳
        cardLayout.show(mainPanel, "LOBBY"); 
        setVisible(true);
    }

    private ImageIcon loadPieceIcon(String path) {
        Image img = new ImageIcon(path).getImage();
        return new ImageIcon(img.getScaledInstance(65, 45, Image.SCALE_SMOOTH));
    }

    /**
     * 解析伺服器傳來的指令字串
     */
    private void processCommand(String cmd) {
        // 1. 使用正規表達式切開字串：\\s+ 代表不管中間有幾個空格都切開
        // p[0] 是指令頭 (如 UPDATE), p[1], p[2]... 是後續參數
        String[] p = cmd.trim().split("\\s+");

        // 身分分配與初始化
        if (p[0].equals("YOUR_ID")) {
            myId = Integer.parseInt(p[1]); 
        } 
        else if (p[0].equals("SET_PLAYER")) {
            // 告訴你是哪一隊 (1=黑, 2=白)
            int no = Integer.parseInt(p[1]); 
            myColor = (no == 1) ? 'B' : 'W';
            setTitle("Reversi - ID:" + myId + " (" + (myColor=='B'?"Black":"White") + ")");
        } 

        // 邀請與對戰
        else if (p[0].equals("INVITE_REQ")) {
            int fromId = Integer.parseInt(p[1]); // 邀請者的 ID
            String fromName = p[2];              // 邀請者的暱稱
            int choice = JOptionPane.showConfirmDialog(this, fromName + " 邀請你對戰，接受嗎？", "邀約", JOptionPane.YES_NO_OPTION);
            out.println("INVITE_RES " + fromId + " " + (choice == JOptionPane.YES_OPTION ? "ACCEPT" : "DECLINE"));
        }
        else if (p[0].equals("WAITING_FOR_OPPONENT")) {
            statusLabel.setText("等待對手中..."); 
            cardLayout.show(mainPanel, "GAME");
        }
        else if (p[0].equals("START_GAME")) { 
            cardLayout.show(mainPanel, "GAME"); 
        }
        else if (p[0].equals("GAMEOVER_OPPONENT_LEFT")) { 

            JOptionPane.showMessageDialog(this, "對手已離開。"); 
            cleanupAndReturn();
        }

        // 咖啡廳
        else if (p[0].equals("USER_APPEAR")) {
            // 咖啡廳多了一個玩家
            otherPlayers.put(Integer.parseInt(p[1]), new PlayerData(
                new Point(Integer.parseInt(p[2]), Integer.parseInt(p[3])), p[4], Integer.parseInt(p[5])));
            repaint(); 
        } 
        else if (p[0].equals("USER_LEAVE")) { 
            // 某個 ID 的玩家離開了
            otherPlayers.remove(Integer.parseInt(p[1])); 
            repaint(); // 刷新地圖，讓該角色消失
        } 
        else if (p[0].equals("CHAT_MSG")) { 
            // 聊天訊息
            chatDisplay.append(cmd.substring(9) + "\n"); 
            chatDisplay.setCaretPosition(chatDisplay.getDocument().getLength());
        } 

        // 棋盤
        else if (p[0].equals("UPDATE") || p[0].equals("PASS") || p[0].equals("GAMEOVER")) {
            renderBoard(p[1], p[2], p[3], p[4].charAt(0));
            
            // 如果是遊戲結束，額外彈出結算視窗
            if (p[0].equals("GAMEOVER")) { 
                JOptionPane.showMessageDialog(this, "遊戲結束 分數 " + p[2] + ":" + p[3]); 
                cleanupAndReturn(); 
            }
        }
    }

    private void showInteractionMenu(Component invoker, int x, int y, int targetId) {
        JPopupMenu menu = new JPopupMenu();
        // 邀棋按鈕
        JMenuItem inviteItem = new JMenuItem("邀請挑戰對局");
        inviteItem.addActionListener(e -> { out.println("INVITE " + targetId);
        chatDisplay.append("系統：已發送邀約...\n"); });
        
        // 私訊按鈕 
        JMenuItem whisperItem = new JMenuItem("發送私訊");
        whisperItem.addActionListener(e -> {
            String msg = JOptionPane.showInputDialog(this, "輸入對 ID " + targetId + " 的私訊：");
            if (msg != null && !msg.isEmpty()) out.println("WHISPER " + targetId + " " + msg);
        });

        menu.add(inviteItem);
        menu.add(whisperItem);
        menu.show(invoker, x, y);
    }

    // StoneIcon 
    /*
    ox, oy	偏移量。確保棋子能畫在按鈕的正中心。
    ds	hint大小。設為棋子大小的 1/3。 
    */
    class StoneIcon implements Icon {
        private char type;
        private boolean isMyTurn;
        public StoneIcon(char type, boolean isMyTurn) { this.type = type; this.isMyTurn = isMyTurn; }
        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // 算棋子大小與中心位置
            int size = Math.min(c.getWidth(), c.getHeight()) - 8;
            int ox = (c.getWidth() - size) / 2, oy = (c.getHeight() - size) / 2;
            if (this.type == 'B') {
                // 畫黑棋
                g2.setColor(Color.BLACK);
                g2.fill(new Ellipse2D.Double(ox, oy, size, size)); 
            }
            else if (this.type == 'W') {
                // 畫白棋
                g2.setColor(Color.WHITE);
                g2.fill(new Ellipse2D.Double(ox, oy, size, size)); 
                g2.setColor(new Color(200, 200, 200)); 
                g2.draw(new Ellipse2D.Double(ox, oy, size, size)); 
            }
            else if (this.type == 'H' && this.isMyTurn) {
                // 畫提示點 (Hint)
                g2.setColor(new Color(128, 128, 128, 180)); 
                int ds = size / 3; 
                g2.fill(new Ellipse2D.Double((c.getWidth() - ds) / 2.0, (c.getHeight() - ds) / 2.0, ds, ds)); 
            }

            // 釋放資源
            g2.dispose();
        }
        
        @Override public int getIconWidth() { return 50; } 
        @Override public int getIconHeight() { return 50; }
    }
    /**
     * data 64字元字串
     * b 黑棋分數
     * w 白棋分數
     * t 現在輪到誰 ('B' 或 'W')
     */
    private void renderBoard(String data, String b, String w, char t) {
        // 1. 更新分數
        scoreLabel.setText("Black: " + b + " | White: " + w);
        
        // 2. 判斷目前是否輪到我
        boolean isMyTurn = (t == myColor);
        
        // 3. 更新狀態標籤
        statusLabel.setText(isMyTurn ? "YOUR TURN" : "Waiting...");
        statusLabel.setForeground(isMyTurn ? Color.RED : Color.BLACK); // 輪到我時顯示紅色提醒

        for (int i = 0; i < 64; i++) {
            int r = i / 8; 
            int c = i % 8; 
            char v = data.charAt(i); // 抓取字串中對應位置的狀態 ('.', 'B', 'W', 'H')
            
            buttons[r][c].setIcon(null); 

            // 5. 根據當前選擇的棋子棋面進行顯示
            if (currentStyleIdx == 0) { 
                // 如果是預設風格
                if (v != '.') 
                    buttons[r][c].setIcon(new StoneIcon(v, isMyTurn)); 
            }
            else {
                // 如果是風格 1 或 2
                if (v == 'B') 
                    buttons[r][c].setIcon(allPieceIcons[currentStyleIdx][0]); // 顯示黑色圖片
                else if (v == 'W') 
                    buttons[r][c].setIcon(allPieceIcons[currentStyleIdx][1]); // 顯示白色圖片
                else if (v == 'H' && isMyTurn) 
                    buttons[r][c].setIcon(new StoneIcon('H', true)); 
            }
        }
    }

    // 其餘介面
    private JPanel createLobbyPanel() {
    JPanel l = new JPanel(null) {
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (lobbyImage != null) g.drawImage(lobbyImage, 0, 0, getWidth(), getHeight(), this);
        }
    };
    JButton[] bs = {new JButton(), new JButton(), new JButton(), new JButton()};
    int[][] pos = {{treeHollowX, treeHollowY, treeHollowW, treeHollowH}, {chessRoomX, chessRoomY, chessRoomW, chessRoomH}, {cafeX, cafeY, cafeW, cafeH}, {gachaX, gachaY, gachaW, gachaH}};
    Runnable[] acts = {() -> cardLayout.show(mainPanel, "SETUP"), () -> startConnection("CHESS"), () -> startConnection("CAFE"), () -> cardLayout.show(mainPanel, "GACHA")};
    for(int i=0; i<4; i++){
        bs[i].setBounds(pos[i][0], pos[i][1], pos[i][2], pos[i][3]);
        setupTransparentButton(bs[i]);
        int fi = i;
        bs[i].addActionListener(e -> acts[fi].run());
        l.add(bs[i]);
    }
    return l;
}

private JPanel createChatPanel() {
    JPanel cp = new JPanel(null) {
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (cafeImage != null) g.drawImage(cafeImage, 0, 0, getWidth(), getHeight(), this);
            for (Map.Entry<Integer, PlayerData> entry : otherPlayers.entrySet()) {
                PlayerData d = entry.getValue();
                g.drawImage(charOptionImages[d.charIdx], d.pos.x, d.pos.y, 60, 80, this);
                g.setColor(entry.getKey()==myId?Color.YELLOW:Color.WHITE);
                g.drawString(d.nickname, d.pos.x, d.pos.y-5);
            }
        }
    };
    chatDisplay.setEditable(false);
    JScrollPane sc = new JScrollPane(chatDisplay);
    sc.setBounds(10, 380, 200, 150);
    cp.add(sc);
    cp.addMouseListener(new MouseAdapter() {
        @Override public void mouseClicked(MouseEvent e) {
            for(Map.Entry<Integer, PlayerData> en : otherPlayers.entrySet()) {
                if(en.getKey()==myId) continue;
                Point p = en.getValue().pos;
                if(e.getX()>=p.x && e.getX()<=p.x+60 && e.getY()>=p.y && e.getY()<=p.y+80) {
                    showInteractionMenu(e.getComponent(), e.getX(), e.getY(), en.getKey());
                    return;
                }
            }
        }
    });
    JButton leave = new JButton("離開");
    leave.setBounds(370, 20, 100, 30);
    leave.addActionListener(e -> cardLayout.show(mainPanel, "LOBBY"));
    cp.add(leave);
    return cp;
}

private JPanel createGamePanel() {
    JPanel gp = new JPanel(new BorderLayout());
    JPanel bp = new JPanel(new GridLayout(8, 8)) {
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (boardImage != null) g.drawImage(boardImage, 0, 0, getWidth(), getHeight(), this);
        }
    };
    for (int i = 0; i < 64; i++) {
        final int r = i/8;
        final int c = i%8;
        buttons[r][c] = new JButton();
        buttons[r][c].setContentAreaFilled(false);
        buttons[r][c].setOpaque(false);
        buttons[r][c].setBorder(BorderFactory.createLineBorder(new Color(0, 0, 0, 50)));
        buttons[r][c].addActionListener(e -> {
            if (out != null) out.println(r + " " + c);
        });
        bp.add(buttons[r][c]);
    }
    gp.add(bp, BorderLayout.CENTER);
    JPanel sp = new JPanel(new GridLayout(2, 1));
    sp.add(scoreLabel);
    sp.add(statusLabel);
    gp.add(sp, BorderLayout.SOUTH);
    return gp;
}

private JPanel createGachaPanel() {
    JPanel g = new JPanel(null) {
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (gachaBgImage != null) g.drawImage(gachaBgImage, 0, 0, getWidth(), getHeight(), this);
        }
    };
    JButton knob = new JButton();
    knob.setBounds(knobX, knobY, knobW, knobH);
    setupTransparentButton(knob);
    knob.addActionListener(e -> {
        int r = random.nextInt(3);
        int d = (r==2)?2:1;
        if(!ownedStyles.contains(d)) {
            ownedStyles.add(d);
            JOptionPane.showMessageDialog(this, "解鎖："+styleNames[d]);
        } else JOptionPane.showMessageDialog(this, "抽到重複："+styleNames[d]);
    });
    JButton back = new JButton("回大廳");
    back.setBounds(185, 520, 130, 40);
    back.addActionListener(e -> cardLayout.show(mainPanel, "LOBBY"));
    g.add(knob);
    g.add(back);
    return g;
}

private JPanel createSetupPanel() {
    JPanel s = new JPanel(null) {
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (setupBgImage != null) g.drawImage(setupBgImage, 0, 0, getWidth(), getHeight(), this);
            if (charOptionImages[currentCharIdx] != null) g.drawImage(charOptionImages[currentCharIdx], 250, 250, 210, 280, this);
            g.setColor(Color.WHITE);
            g.drawString("用戶名稱:", 300, 50);
            g.drawString("棋子樣式:", 40, 50);
        }
    };
    JButton styleBtn = new JButton(styleNames[currentStyleIdx]);
    styleBtn.setBounds(40, 70, 160, 30);
    styleBtn.addActionListener(e -> {
        currentStyleIdx = ownedStyles.get((ownedStyles.indexOf(currentStyleIdx)+1)%ownedStyles.size());
        styleBtn.setText(styleNames[currentStyleIdx]);
    });
    JTextField nameF = new JTextField(myNickname);
    nameF.setBounds(300, 70, 150, 30);
    JButton charB = new JButton();
    charB.setBounds(320, 350, 120, 160);
    setupTransparentButton(charB);
    charB.addActionListener(e -> {
        currentCharIdx = (currentCharIdx+1)%3;
        repaint();
    });
    JButton back = new JButton("確認");
    back.setBounds(185, 540, 130, 40);
    back.addActionListener(e -> {
        myNickname = nameF.getText();
        cardLayout.show(mainPanel, "LOBBY");
    });
    s.add(styleBtn);
    s.add(nameF);
    s.add(charB);
    s.add(back);
    return s;
}

private void startConnection(String target) {
    if (socket != null && !socket.isClosed()) {
        if (target.equals("CHESS")) out.println("MATCHMAKING");
        else if (target.equals("CAFE")) enterCafe();
        return;
    }
    new Thread(() -> {
        try {
            socket = new Socket("localhost", 5487);
            out = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            new Thread(() -> {
                try {
                    String l;
                    while ((l = in.readLine()) != null) processCommand(l);
                } catch (Exception e) {
                    cleanupAndReturn();
                }
            }).start();
            SwingUtilities.invokeLater(() -> {
                if (target.equals("CHESS")) out.println("MATCHMAKING");
                else enterCafe();
            });
        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "伺服器未開啟"));
        }
    }).start();
}

private void enterCafe() {
    charPosX = random.nextInt(100) + 150;
    charPosY = random.nextInt(getHeight() - 250) + 100;
    String name = (myNickname.isEmpty()) ? "Player" + myId : myNickname;
    out.println("ENTER_CAFE " + charPosX + " " + charPosY + " " + name + " " + currentCharIdx);
    cardLayout.show(mainPanel, "CHAT");
}

private void setupTransparentButton(JButton b) {
    b.setOpaque(false);
    b.setContentAreaFilled(false);
    b.setBorderPainted(false);
    b.setFocusPainted(false);
    b.setCursor(new Cursor(Cursor.HAND_CURSOR));
}

private void cleanupAndReturn() {
    otherPlayers.clear();
    socket = null;
    cardLayout.show(mainPanel, "LOBBY");
}


    public static void main(String[] args) { new ReversiGUIClient(); }
}