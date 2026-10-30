package com.N8.domain.entity;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

public abstract class Entity implements Serializable {
    private final String id;
    private final LocalDateTime createtime;

    protected Entity(){
        this.id = genId();
        this.createtime = LocalDateTime.now();
    }

    private String genId(){
        return getClass().getSimpleName() + "_" + UUID.randomUUID().toString();
    }

    public String getId(){
        return id;
    }

    public LocalDateTime getCreatetime(){
        return createtime;
    }

}
