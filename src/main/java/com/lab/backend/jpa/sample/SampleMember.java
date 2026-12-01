package com.lab.backend.jpa.sample;


import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class SampleMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    protected SampleMember() {
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
