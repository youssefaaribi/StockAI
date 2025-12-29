package com.stockai.entity;

import jakarta.persistence.*;
import lombok.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "suppliers")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Supplier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String contactName;

    @Column(unique = true)
    private String email;

    private String phone;

    private String address;

    private String city;

    private String country;

    private Integer deliveryDays;

    private Double rating;

    private boolean active = true;

    @OneToMany(mappedBy = "supplier")
    @JsonIgnore
    @Builder.Default
    private List<Product> products = new ArrayList<>();
}
