package com.lab.backend.querydsl;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@Getter
//@DynamicUpdate
public class QueryMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Integer age;

    private String name;

    protected QueryMember(){}

    public QueryMember(String name, Integer age) {
        this.name = name;
        this.age = age;
    }


    public void changeAge(Integer age) {
        this.age = age;
    }

}
