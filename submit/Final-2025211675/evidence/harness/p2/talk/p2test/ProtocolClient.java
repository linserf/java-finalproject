package talk.p2test;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import talk.common.Common;

/**
 * 协议级测试客户端：与服务端完全按 talk.common.Common 定义的行协议通信。
 * 只用于测试，不参与 Project2 工程构建。
 */
public final class ProtocolClient implements Closeable {

    private final Socket socket;
    private final BufferedReader in;
    private final BufferedWriter out;
    private final String label;
    private final List<String> received = new ArrayList<>();
    private final List<String> parked = new ArrayList<>();

    public ProtocolClient(String label, String host, int port) throws IOException {
        this.label = label;
        this.socket = new Socket(host, port);
        this.socket.setSoTimeout(3000);
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
    }

    public String label() {
        return label;
    }

    public void send(String type, String... fields) throws IOException {
        out.write(Common.encode(type, fields) + Common.ENDLINE);
        out.flush();
    }

    public List<String> received() {
        return received;
    }

    /** 等待指定类型的第一条报文（跳过并暂存其他类型），超时返回 null。 */
    public String[] awaitType(String type, long timeoutMs) throws IOException {
        for (Iterator<String> it = parked.iterator(); it.hasNext(); ) {
            String[] f = Common.decode(it.next());
            if (f.length > 0 && f[0].equals(type)) {
                it.remove();
                return f;
            }
        }
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            long left = Math.max(1L, deadline - System.currentTimeMillis());
            String line;
            try {
                socket.setSoTimeout((int) left);
                line = in.readLine();
            } catch (java.net.SocketTimeoutException timeout) {
                return null;
            }
            if (line == null) {
                return null;
            }
            received.add(line);
            String[] f = Common.decode(line);
            if (f.length > 0 && f[0].equals(type)) {
                return f;
            }
            parked.add(line);
        }
        return null;
    }

    /** 在给定时间窗内不应收到指定类型报文；收到则返回该报文，否则返回 null。 */
    public String[] expectSilent(String type, long windowMs) throws IOException {
        return awaitType(type, windowMs);
    }

    /** 收满一次历史查询的结果：若干 historyresult 之后由 historyend 结束。 */
    public List<String[]> collectHistory(long timeoutMs) throws IOException {
        List<String[]> rows = new ArrayList<>();
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            long left = Math.max(1L, deadline - System.currentTimeMillis());
            String line;
            try {
                socket.setSoTimeout((int) left);
                line = in.readLine();
            } catch (java.net.SocketTimeoutException timeout) {
                return rows;
            }
            if (line == null) {
                return rows;
            }
            received.add(line);
            String[] f = Common.decode(line);
            String type = f.length > 0 ? f[0] : "";
            if (Common.HISTORYRESULT.equals(type)) {
                rows.add(f);
                continue;
            }
            if (Common.HISTORYEND.equals(type)) {
                return rows;
            }
            parked.add(line);
        }
        return rows;
    }

    public void goodbye() {
        try {
            send(Common.BYE);
        } catch (IOException ignored) {
        }
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
