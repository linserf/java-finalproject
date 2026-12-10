package talk.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.sql.ResultSet;
import java.sql.PreparedStatement;

import talk.common.Common.Message;
import talk.common.Common;

public class Db {
    //初始化数据库
    public void init() {
        // 连接数据库
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            Statement stmt = conn.createStatement();
        ) {
            // 创建数据库表
            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS message (" +
                    "sender TEXT," +
                    "receiver TEXT," +
                    "content TEXT," +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "time INTEGER," +
                    "delivered INTEGER NOT NULL DEFAULT 0)");
            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS user (" +
                    "username TEXT PRIMARY KEY," +
                    "password TEXT," +
                    "nickname TEXT," +
                    "lastlogintime INTEGER DEFAULT 0)");
            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS chatgroup (" +
                    "groupid INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "groupname TEXT," +
                    "admin TEXT)");
            stmt.executeUpdate("CREATE TABLE IF NOT EXISTS groupmember (" +
                    "groupid INTEGER," +
                    "member TEXT,"+
                    "PRIMARY KEY (groupid, member))");
            } catch (SQLException e) {
            e.printStackTrace();
        }
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            Statement stmt = conn.createStatement();
        ) {
            stmt.executeUpdate("INSERT OR IGNORE INTO user (username, password, nickname, lastlogintime) VALUES ('Alice','password1','Apple','0')");
            stmt.executeUpdate("INSERT OR IGNORE INTO user (username, password, nickname, lastlogintime) VALUES ('Bob','password2','Bread','0')");
            stmt.executeUpdate("INSERT OR IGNORE INTO user (username, password, nickname, lastlogintime) VALUES ('Charlie','password3','Chocolate','0')");
        } catch (SQLException e) {
            e.printStackTrace();
        }
        
    }

    public void insert(String sender, String receiver, String content, long time, int delivered) {
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("INSERT INTO message (sender, receiver, content, time, delivered) VALUES (?, ?, ?, ?, ?)");
        ) {
    
            pstmt.setString(1, sender);
            pstmt.setString(2, receiver);
            pstmt.setString(3, content);
            pstmt.setLong(4, time);
            pstmt.setInt(5, delivered);
            pstmt.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Insert failed"+e.getMessage());
        }
    }
    public void insert(String sender, String receiver, String content, long time) {
        insert(sender, receiver, content, time, 1);
    }

    public List<Message> search(String sender, String receiver) {
        List<Message> list = new ArrayList<>();
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT sender, receiver, content, time, delivered FROM message " +
                                                            "WHERE sender = ? OR receiver = ? " +
                                                            "OR receiver IN (SELECT ? || groupid FROM groupmember WHERE member = ?) " +
                                                            "ORDER BY time, id ASC");   
        ) {
             pstmt.setString(1, sender);
             pstmt.setString(2, receiver);
             pstmt.setString(3, Common.GROUP_PREFIX);
             pstmt.setString(4, sender);
             try(ResultSet rs = pstmt.executeQuery()){
                while(rs.next()) {
                    list.add(new Message(rs.getString("sender"), rs.getString("receiver"), rs.getString("content"), rs.getLong("time"), rs.getInt("delivered")));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Search failed"+e.getMessage());
        }
        return list;
    }
    public List<Message> fetchUndelivered(String receiver) {
        List<Message> list = new ArrayList<>();
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT sender, receiver, content, time ,delivered FROM message WHERE receiver = ? AND delivered = 0 ORDER BY time, id ASC");
        ) {
             pstmt.setString(1, receiver);
             try(ResultSet rs = pstmt.executeQuery()){
                while(rs.next()) {
                    list.add(new Message(rs.getString("sender"), rs.getString("receiver"), rs.getString("content"), rs.getLong("time"), rs.getInt("delivered")));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Fetch failed"+e.getMessage());
        }
        return list;
    }
    public void markDelivered(String receiver) {
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("UPDATE message SET delivered = 1 WHERE receiver = ? AND delivered = 0");
        ) {
             pstmt.setString(1, receiver);
             pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Mark failed"+e.getMessage());
        }
    }
    public long getLastLoginTime(String username) {
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT lastlogintime FROM user WHERE username = ?");
        ) {
             pstmt.setString(1, username);
             try(ResultSet rs = pstmt.executeQuery()){
                if(rs.next()) {
                    return rs.getLong("lastlogintime");
                }
             }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Fetch failed"+e.getMessage());
        }
        return 0;
    }
    public void updateLastLoginTime(String username, long time) {
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("UPDATE user SET lastlogintime = ? WHERE username = ?");
        ) {
             pstmt.setLong(1, time);
             pstmt.setString(2, username);
             pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Update failed"+e.getMessage());
        }
    }
    public List<Message> getMessagesAfter(String username, long time) {
        List<Message> list = new ArrayList<>();
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT sender, receiver, content, time, delivered "+
                                                            "FROM message "+
                                                            "WHERE receiver IN (SELECT ? || groupid FROM groupmember WHERE member = ?) "+
                                                                "AND sender != ? "+
                                                                "AND time > ? "+
                                                            "ORDER BY time, id ASC");
        ) {
             pstmt.setString(1, Common.GROUP_PREFIX);
             pstmt.setString(2, username);
             pstmt.setString(3, username);
             pstmt.setLong(4, time);
             try(ResultSet rs = pstmt.executeQuery()){
                while(rs.next()) {
                    list.add(new Message(rs.getString("sender"), rs.getString("receiver"), rs.getString("content"), rs.getLong("time"), rs.getInt("delivered")));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Fetch failed"+e.getMessage());
        }
        return list;
    }
    
    public Boolean verifyLogin(String username, String password) {
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT password FROM user WHERE username = ?");
        ) {
             pstmt.setString(1, username);
             try(ResultSet rs = pstmt.executeQuery()){
                if(rs.next()) {
                    return rs.getString("password").equals(password);
                }
             }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Verify failed"+e.getMessage());
        }
        return false;
    }

    public String getNickname(String username) {
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT nickname FROM user WHERE username = ?");
        ) {
             pstmt.setString(1, username);
             try(ResultSet rs = pstmt.executeQuery()){
                if(rs.next()) {
                    if(rs.getString("nickname") == null) {
                        return "";
                    } else {
                        return rs.getString("nickname");
                    }
                }
             }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Fetch failed"+e.getMessage());
        }
        return "";
    }

    public Boolean updateNickname(String username, String nickname) {
        if(nickname.contains(Common.FIELD_DELIMITER)||nickname.contains(Common.ITEM_DELIMITER)||nickname.contains(Common.DELIMITER)){
            return false;
        }
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("UPDATE user SET nickname = ? WHERE username = ?");
        ) {
             pstmt.setString(1, nickname);
             pstmt.setString(2, username);
             pstmt.executeUpdate();
             return true;
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Update failed"+e.getMessage());
        }
        return false;
    }

    public Boolean exists(String username) {
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT username FROM user WHERE username = ?");
        ) {
             pstmt.setString(1, username);
             try(ResultSet rs = pstmt.executeQuery()){
                if(rs.next()) {
                    return true;
                }
             }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Fetch failed"+e.getMessage());
        }
        return false;
    }

    public int createGroup(String groupname, String admin, ArrayList<String> members) {
        int groupid = 0;
        try{
            Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            conn.setAutoCommit(false);
            if(groupname.contains(Common.DELIMITER)){
                conn.close();
                return -1;
            }
            try(PreparedStatement pstmt = conn.prepareStatement("INSERT INTO chatgroup (groupname, admin) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS);) {
                pstmt.setString(1, groupname);
                pstmt.setString(2, admin);
                pstmt.executeUpdate();
                try(ResultSet rs = pstmt.getGeneratedKeys()){
                    if(rs.next()) {
                        groupid = rs.getInt(1);
                    }
                }
            } catch (SQLException e) {
                conn.rollback();
                conn.close();
                e.printStackTrace();
                System.out.println("Create failed"+e.getMessage());
            }
            try(PreparedStatement pstmt = conn.prepareStatement("INSERT OR IGNORE INTO groupmember (groupid, member) VALUES (?, ?)");) {
                if(!members.contains(admin)){
                    members.add(admin);
                }
                for(String member : members) {
                    pstmt.setInt(1, groupid);
                    pstmt.setString(2, member);
                    pstmt.executeUpdate();
                }
                conn.commit();
                return groupid;
            } catch (SQLException e) {
                conn.rollback();
                conn.close();
                e.printStackTrace();
                System.out.println("Create failed"+e.getMessage());
            }
            conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Create failed"+e.getMessage());
        }
        return -1;
    }

    public List<String> groupsOf(String username) {
        List<String> groupids = new ArrayList<>();
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT groupid FROM groupmember WHERE member = ?");
        ) {
             pstmt.setString(1, username);
             try(ResultSet rs = pstmt.executeQuery()){
                while(rs.next()){
                    groupids.add(rs.getString("groupid"));
                }
             }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Fetch failed"+e.getMessage());
        }
        return groupids;
    }

    public List<String> membersOf(String groupid) {
        List<String> members = new ArrayList<>();
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT member FROM groupmember WHERE groupid = ?");
        ) {
             pstmt.setInt(1, Integer.parseInt(groupid));
             try(ResultSet rs = pstmt.executeQuery()){
                while(rs.next()){
                    members.add(rs.getString("member"));
                }
             }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Fetch failed"+e.getMessage());
        }
        return members;
    }

    public String groupName(String groupid) {
        String groupname = "";
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT groupname FROM chatgroup WHERE groupid = ?");
        ) {
             pstmt.setInt(1, Integer.parseInt(groupid));
             try(ResultSet rs = pstmt.executeQuery()){
                if(rs.next()) {
                    groupname = rs.getString("groupname");
                }
             }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Fetch failed"+e.getMessage());
        }
        return groupname;
    }

    public boolean groupExists(String groupname) {
        try(Connection conn = DriverManager.getConnection("jdbc:sqlite:./database/talk.db");
            PreparedStatement pstmt = conn.prepareStatement("SELECT groupid FROM chatgroup WHERE groupname = ?");
        ) {
             pstmt.setString(1, groupname);
             try(ResultSet rs = pstmt.executeQuery()){
                if(rs.next()) {
                    return true;
                }
             }
        } catch (SQLException e) {
            e.printStackTrace();
            System.out.println("Fetch failed"+e.getMessage());
        }
        return false;
    }
}
   
