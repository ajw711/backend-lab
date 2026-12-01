package com.lab.backend.querydsl;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Getter
public class QueryTeam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    protected QueryTeam() {
    }

    public QueryTeam(String name) {
        this.name = name;
    }

    public void changeName(String name) {
        this.name = name;
    }
}