package talk.server;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.net.Socket;
import java.io.IOException;

public class Connect {
    public Socket socket;
    public BufferedReader reader;
    public BufferedWriter writer;
    public String username;
    public String nickname;

    Connect(Socket socket,String username,String nickname,BufferedWriter writer,BufferedReader reader) throws IOException {
        this.socket = socket;
        this.username = username;
        this.nickname = nickname;
        this.writer = writer;
        this.reader = reader;
    }
    
    public synchronized void send(String type, String... fields) throws IOException {
        String message = talk.common.Common.encode(type, fields) + talk.common.Common.ENDLINE;
        writer.write(message);
        writer.flush();
    }
}