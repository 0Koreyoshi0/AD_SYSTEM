package com.adput.news.auth;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 读者账号（ad_news.reader），首次登录后绑定平台全局 UID。 */
@TableName("reader")
public class Reader {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String passwordHash;
    private String nickname;
    private String platformUid;
    /** 绑定的电商全局 UID；NULL 表示未绑定，投放走自己注册时签发的 UID。 */
    private String boundUid;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getPlatformUid() { return platformUid; }
    public void setPlatformUid(String platformUid) { this.platformUid = platformUid; }
    public String getBoundUid() { return boundUid; }
    public void setBoundUid(String boundUid) { this.boundUid = boundUid; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
