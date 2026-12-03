import java.net.*;
import java.io.*;
import java.util.*;

public class GameServer {
    // 儲存所有連線玩家的清單。
    public static List<ClientHandler> allClients = Collections.synchronizedList(new ArrayList<>());
    
    // 用來記錄正在排隊的人。若沒有人排隊則 null。
    private static ClientHandler matchmakingPlayer = null;

    /**
     * 啟動伺服器並無限循環等待連線。
     */
    public static void main(String[] args) {
        try (ServerSocket server = new ServerSocket(5487)) {
            System.out.println("伺服器啟動：來玩黑白棋(^u^)/...");
            
            while (true) {
                Socket s = server.accept();
                
                // 1. 幫玩家找一個可用的 ID
                int assignedId = getNextAvailableId();
                
                // 2. 安排一ClientHandler
                ClientHandler handler = new ClientHandler(s, assignedId);
                
                // 3. 將handler加入名單
                allClients.add(handler);
                
                // 4. 開啟一個新Thread執行 run()
                new Thread(handler).start();
            }
        } catch (Exception e) { 
            e.printStackTrace(); 
        }
    }

    /**
     * 配對
     */
    public static synchronized void handleMatchmaking(ClientHandler player) {
        // 如果沒有人在等
        if (matchmakingPlayer == null) {
            matchmakingPlayer = player; // 自己坐進等候區
            player.send("WAITING_FOR_OPPONENT"); // 傳訊息叫玩家等一下
        } 
        // 已經有人在等了
        else if (matchmakingPlayer != player) {
            ClientHandler p1 = matchmakingPlayer; // 舊的排隊者
            ClientHandler p2 = player;            // 新的進入者
            matchmakingPlayer = null;             
            
            // 開局動作
            GameModel newGame = new GameModel();  // 產生一場新遊戲的model
            p1.setModel(newGame); p2.setModel(newGame); // 讓兩個人看同一個棋盤
            p1.setOpponent(p2); p2.setOpponent(p1);     // 互相標記對方為對手
            
            p1.send("SET_PLAYER 1"); p2.send("SET_PLAYER 2"); 
            p1.send("START_GAME"); p2.send("START_GAME");     
            
            String init = "UPDATE " + newGame.getUpdatePayload();
            p1.send(init); p2.send(init);
        }
    }

    /**
     * 斷線清理
     */
    public static synchronized void onClientDisconnect(ClientHandler client) {
        allClients.remove(client); 
 
        if (matchmakingPlayer == client) matchmakingPlayer = null;
        
        // 如果這個人正在遊戲中，要通知他的對手
        if (client.getOpponent() != null) {
            client.getOpponent().send("GAMEOVER_OPPONENT_LEFT");
            client.getOpponent().setOpponent(null); 
            client.getOpponent().setModel(null);   
        }
        
        broadcast("USER_LEAVE " + client.getUserNo());
    }

    /**
     * 根據 ID 看是誰
     */
    public static ClientHandler findClient(int id) {
        synchronized(allClients) {
            for (ClientHandler h : allClients) 
                if (h.getUserNo() == id) return h;
        }
        return null;
    }

    /**
     * 自動分配 ID
     */
    private static int getNextAvailableId() {
        int id = 1;
        while (true) {
            boolean taken = false;
            synchronized (allClients) {
                for (ClientHandler h : allClients) 
                    if (h.getUserNo() == id) { taken = true; break; }
            }
            if (!taken) return id; 
            id++;
        }
    }

    /**
     * 廣播
     */
    public static void broadcast(String msg) {
        synchronized(allClients) { 
            for (ClientHandler h : allClients) h.send(msg); 
        }
    }

    /**
     * 私訊或邀棋。
     */
    public static void sendTo(int targetId, String msg) {
        ClientHandler h = findClient(targetId);
        if (h != null) h.send(msg);
    }
}