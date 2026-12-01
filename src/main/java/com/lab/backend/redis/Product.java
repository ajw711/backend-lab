package com.lab.backend.redis;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "product")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private int stock;

    /**
     * 상품 생성
     */
    public Product(String name, int stock) {
        this.name = name;
        this.stock = stock;
    }

    /**
     * 상품명 변경
     */
    public void changeName(String name) {
        this.name = name;
    }

    /**
     * 재고 감소
     */
    public void decreaseStock(int quantity) {
        this.stock -= quantity;
    }
}
