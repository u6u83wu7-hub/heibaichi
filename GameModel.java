
public class GameModel {
    // 建立一個棋盤實體，所有的棋子資料都存在這裡
    private Board board = new Board();

    /**
     * 將目前的棋盤轉成一串文字，給玩家看。
     */
    public synchronized String getUpdatePayload() {
        char cur = board.getCurrent(); 
        
        return board.getDataStringWithHints(cur) + " " + 
               board.count('B') + " " + 
               board.count('W') + " " + cur;
    }

    /**
     *處理玩家移動
     * r 列座標
     * c 行座標
     * userNo 誰下的 (1或2)
     */
    public synchronized String processMove(int r, int c, int userNo) {
        // 1. 將ID 轉為所代表棋子顏色
        char p = (userNo == 1) ? 'B' : 'W';
        
        // 2. 如果是白棋下，但現在輪到黑棋，則拒絕
        if (board.getCurrent() != p) return "MSG NOT_YOUR_TURN";
        
        // 3.呼叫 board.place 進行檢查與翻轉
        if (!board.place(r, c, p)) return "MSG INVALID_MOVE";

        // 4. 判定下一步
        char next = (p == 'B') ? 'W' : 'B'; // 算出對手是誰
        
        //對方能下嗎
        if (board.hasMove(next)) {
            board.setCurrent(next);
            return "UPDATE " + getUpdatePayload();
        } 

        else if (board.hasMove(p)) {
            return "PASS " + getUpdatePayload(); 
        } 
        else {
            return "GAMEOVER " + getUpdatePayload();
        }
    }
}