import java.io.*;
import java.net.*;

/**
 * ClientHandler 實作 Runnable，可在獨立的執行緒中運行。
 */
public class ClientHandler implements Runnable {
    private Socket socket;
    private PrintWriter out;    
    private BufferedReader in;
    private GameModel model;    // 在哪一場
    private ClientHandler opponent; // 指向對手的 Handler
    private int userNo;         // 玩家的ID
    private int playerSide;     // 玩家在棋局中的顏色

    // 大廳角色資訊
    public int x = -1, y = -1;  // 角色座標
    public String nickname = "Player"; // 暱稱
    public int charIdx = 0;     // 造型

    /**
     * 建構子：初始化通訊流
     */
    public ClientHandler(Socket socket, int userNo) throws Exception {
        this.socket = socket; 
        this.userNo = userNo;
        this.out = new PrintWriter(socket.getOutputStream(), true);
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
    }


    public void setModel(GameModel model) { this.model = model; }
    public void setOpponent(ClientHandler op) { this.opponent = op; }
    public ClientHandler getOpponent() { return opponent; }
    public int getUserNo() { return userNo; } 

    /**
     * 發送訊息給玩家
     */
    public void send(String msg) {
        if (msg.startsWith("SET_PLAYER")) {
            this.playerSide = Integer.parseInt(msg.split(" ")[1]);
        }
        out.println(msg);
    }

    /**
     * 不斷聽玩家指令
     */
    @Override
    public void run() {
        try {
            // 剛連線時，告訴玩家他的 ID
            send("YOUR_ID " + userNo);
            
            String line;
            while ((line = in.readLine()) != null) {
                
                // 1. 隨機配對要求
                if (line.equals("MATCHMAKING")) {
                    GameServer.handleMatchmaking(this);
                } 
                
                // 2. 進入大廳 (咖啡廳)
                else if (line.startsWith("ENTER_CAFE")) {
                    String[] parts = line.split(" ");
                    this.x = Integer.parseInt(parts[1]); 
                    this.y = Integer.parseInt(parts[2]);
                    this.nickname = parts[3]; 
                    this.charIdx = Integer.parseInt(parts[4]);
                    
                    // 廣播給所有人：有個新角色
                    GameServer.broadcast("USER_APPEAR " + userNo + " " + x + " " + y + " " + nickname + " " + charIdx);
                    
                    // 把場內「已經存在」的其他人資訊，傳給目前這個新進來的玩家
                    for (ClientHandler other : GameServer.allClients) {
                        if (other != this && other.x != -1) {
                            send("USER_APPEAR " + other.userNo + " " + other.x + " " + other.y + " " + other.nickname + " " + other.charIdx);
                        }
                    }
                } 
                
                // 3. 發送對戰邀請 (對特定 ID)
                else if (line.startsWith("INVITE ")) {
                    int targetId = Integer.parseInt(line.split(" ")[1]);
                    GameServer.sendTo(targetId, "INVITE_REQ " + userNo + " " + nickname);
                } 
                
                // 4. 對戰邀請的回覆 (接受/拒絕)
                else if (line.startsWith("INVITE_RES ")) {
                    String[] p = line.split(" ");
                    int rid = Integer.parseInt(p[1]); // 邀請者的 ID
                    ClientHandler req = GameServer.findClient(rid);// 找到當初發起邀請的人
                    
                    if (p[2].equals("ACCEPT") && req != null) {
                        GameModel ng = new GameModel();
                        this.model = ng; req.setModel(ng);
                        this.opponent = req; req.setOpponent(this);
                        
                        req.send("SET_PLAYER 1");
                        this.send("SET_PLAYER 2");

                        String init = "UPDATE " + ng.getUpdatePayload();
                        req.send("START_GAME"); this.send("START_GAME");
                        req.send(init); this.send(init);
                    } else if (req != null) {
                        req.send("CHAT_MSG [系統]: 挑戰被拒絕。");
                    }
                } 
                
                // 5. 私訊功能 (WHISPER)
                else if (line.startsWith("WHISPER ")) {
                    String[] parts = line.split(" ", 3); 
                    int targetId = Integer.parseInt(parts[1]);
                    String msg = parts[2];
                    GameServer.sendTo(targetId, "CHAT_MSG [私訊來自 " + nickname + "]: " + msg);
                    send("CHAT_MSG [你對 ID " + targetId + " 說]: " + msg);
                } 
                
                // 6. 一般大廳廣播聊天
                else if (line.startsWith("CHAT_MSG ")) {
                    GameServer.broadcast(line);
                } 
                
                // 7. 遊戲下棋移動指令
                else if (line.split(" ").length == 2 && model != null) {
                    synchronized(model) {
                        String[] c = line.split(" ");
                        String res = model.processMove(Integer.parseInt(c[0]), Integer.parseInt(c[1]), playerSide);
                        
                        out.println(res); 
                        if (opponent != null) opponent.send(res);
                    }
                }
            }
        } catch (Exception e) { 
        } finally { 
            // 離開時，清理資源並通知伺服器
            GameServer.onClientDisconnect(this); 
        }
    }
}