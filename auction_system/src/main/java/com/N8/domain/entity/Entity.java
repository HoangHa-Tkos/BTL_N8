package com.N8.domain.entity;

import java.time.LocalDateTime;
import java.util.UUID;

public class Entity {
    private final String id;
    private final LocalDateTime createtime;
    private LocalDateTime lastUpdateTime;

    protected Entity(){
        this.id = genId();
        this.createtime = LocalDateTime.now();
        this.lastUpdateTime = createtime;
    }

    private String genId(){
        return UUID.randomUUID().toString();
    }

    public String getId(){
        return id;
    }

    public LocalDateTime getCreatetime(){
        return createtime;
    }

    public LocalDateTime getLastUpdateTime(){
        return lastUpdateTime;
    }

    public void changeLastUpdateTime(){
        this.lastUpdateTime = LocalDateTime.now();
    }

}
