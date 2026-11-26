package com.nexavory.automation;
import com.nexavory.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.*;
@Service
public class NotificationService {
    private final JdbcTemplate jdbc;
    public NotificationService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public record Notice(UUID id,String kind,String message,Instant createdAt,Instant readAt){}
    public void add(UUID user,String kind,String message){jdbc.update("INSERT INTO notifications(id,user_id,kind,message) VALUES (?,?,?,?)",UUID.randomUUID(),user,kind,message);}
    public List<Notice> list(UUID user){return jdbc.query("SELECT id,kind,message,created_at,read_at FROM notifications WHERE user_id=? ORDER BY created_at DESC LIMIT 100",(r,i)->new Notice(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getTimestamp(4).toInstant(),r.getTimestamp(5)==null?null:r.getTimestamp(5).toInstant()),user);}
    public void read(UUID user,UUID id){if(jdbc.update("UPDATE notifications SET read_at=coalesce(read_at,now()) WHERE id=? AND user_id=?",id,user)==0)throw new ApiException(HttpStatus.NOT_FOUND,"Notification not found");}
}
