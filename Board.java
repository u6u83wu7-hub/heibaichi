    /*
    r, c	滑鼠點下去的那一個格座標。
    dr, dc	偏移量。控制掃描的方向。
    rr, cc	從 r, c 出發，沿著偏移量移動。
    p	發起動作的玩家顏色（'B' 或 'W'）。
    opp	對手的顏色（用來確認夾擊的中間部分）。
    seenOpp	確保夾擊中間「至少有一顆」對手的棋子。
    sb	StringBuilder	
    */
public class Board {
    public static final int SIZE = 8;
    
    // 二維陣列 grid：儲存棋盤狀態 ('.' 空、'B' 黑、'W' 白)
    private char[][] grid = new char[SIZE][SIZE];
    
    // 記錄目前輪到誰下棋 (預設 'B' 黑棋先開局)
    private char current = 'B'; 

    /**
     * 建構子：初始化棋盤
     */
    public Board() {
        for (int i = 0; i < SIZE; i++)
            for (int j = 0; j < SIZE; j++) grid[i][j] = '.';
            
        // 2. 擺放黑白棋經典開局的中心四顆棋子
        grid[3][3] = 'W'; grid[3][4] = 'B';
        grid[4][3] = 'B'; grid[4][4] = 'W';
    }

    public char getCurrent() { return current; }
    public void setCurrent(char p) { this.current = p; }

    /**
     * 判斷座標 (r, c) 是否還在 8x8 的棋盤範圍內
     */
    private boolean inBoard(int r, int c) { 
        return r >= 0 && r < SIZE && c >= 0 && c < SIZE; 
    }

    /**
     * 判斷玩家 p 是否可以下在 (r, c) 這個位置
     */
    public boolean canPlace(int r, int c, char p) {
        // 1. 如果位置出界，或者該格已經有棋子了，就不能下
        if (!inBoard(r, c) || grid[r][c] != '.') return false;
        
        // 2. 定義對手顏色 (如果你是黑 'B'，對手就是白 'W'，反之)
        char opp = (p == 'B') ? 'W' : 'B';

        int[] d = {-1, 0, 1};
        
        // 4. 掃描方向
        for (int dr : d) { 
            for (int dc : d) {
                // 如果 dr=0 且 dc=0，代表原地不動，跳
                if (dr == 0 && dc == 0) continue; 
                
                // (rr, cc) 從點擊點往該方向踏出第一步
                int rr = r + dr, cc = c + dc;
                boolean seenOpp = false; // 標記：掃描過程中是否有遇到「對手」

                while (inBoard(rr, cc) && grid[rr][cc] == opp) {
                    seenOpp = true; // 發現對手，繼續往後看
                    rr += dr;      
                    cc += dc; 
                }

                // 6. 掃描停止後進行檢查：
                // 如果中間有看過對手 (seenOpp)，且最後停下來的這格是「自己的棋子」
                // 代表形成夾擊
                if (seenOpp && inBoard(rr, cc) && grid[rr][cc] == p) return true;
            }
        }
        // 若 8 個方向都無法形成夾擊，則回傳 false
        return false;
    }

    /**
     * 把棋子放下去，並執行翻轉
     */
    public boolean place(int r, int c, char p) {
        // 先檢查，不合法就掰掰
        if (!canPlace(r, c, p)) return false;
        
        char opp = (p == 'B') ? 'W' : 'B';
        grid[r][c] = p; // 1. 在點擊位置放上自己的棋子

        int[] d = {-1, 0, 1};
        // 2. 看 8 個方向
        for (int dr : d) {
            for (int dc : d) {
                if (dr == 0 && dc == 0) continue;
                
                int rr = r + dr, cc = c + dc;
                boolean seenOpp = false;
                
                // 3. 是否符合夾擊
                while (inBoard(rr, cc) && grid[rr][cc] == opp) {
                    seenOpp = true;
                    rr += dr;
                    cc += dc;
                }

                // 4. 如果確認這個方向可以夾擊
                if (seenOpp && inBoard(rr, cc) && grid[rr][cc] == p) {
                    int tr = r + dr, tc = c + dc;
                    while (grid[tr][tc] == opp) {
                        grid[tr][tc] = p; // 執行翻轉
                        tr += dr;
                        tc += dc;
                    }
                }
            }
        }
        return true; // 成功下棋並翻轉完成
    }

    /**
     * 計算棋盤上某種顏色棋子的總數
     */
    public int count(char p) {
        int c = 0;
        for (char[] row : grid) 
            for (char x : row) if (x == p) c++;
        return c;
    }

    /**
     * 判斷玩家 p 是否還有任何位置可以下棋
     */
    public boolean hasMove(char p) {
        for (int i = 0; i < SIZE; i++)
            for (int j = 0; j < SIZE; j++) 
                if (canPlace(i, j, p)) return true;
        return false;
    }

    /**
     * 序列化功能：將 64 格棋盤內容轉為一串字串
     */
    public String getDataStringWithHints(char p) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) {
                // 如果是空位，且呼叫 canPlace 發現可下
                if (grid[i][j] == '.' && canPlace(i, j, p)) {
                    sb.append('H'); // 標記為提示點
                } else {
                    sb.append(grid[i][j]);
                }
            }
        }
        return sb.toString(); 
    }
}