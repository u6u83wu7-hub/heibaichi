import java.net.*;
import java.io.*;
import java.util.*;

public class GameClient {
    public static void main(String[] args) throws Exception {
        // 1. 嘗試連線到伺服器
        Socket socket = new Socket("localhost", 5000);

        // 2. 建立「接收訊息」的管道
        BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream()));

        // 3. 建立「發送訊息」的管道 (傳給伺服器)
        PrintWriter out = new PrintWriter(socket.getOutputStream(), true);

        // 4. 建立讀取鍵盤輸入的掃描器
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.print("Enter move r c: ");
            
            String userInput = sc.nextLine();

            out.println(userInput);

            String line;
            
            while ((line = in.readLine()) != null && !line.isEmpty()) {
                // 將伺服器傳來的內容印在螢幕上
                System.out.println(line);
                
                // 檢查勝負判定
                // 如果伺服器傳來的訊息包含 "GAME OVER"，則中斷程式，退出遊戲
                if (line.contains("GAME OVER")) {
                    System.out.println("程式結束。");
                    return;
                }
            }
        }
    }
}