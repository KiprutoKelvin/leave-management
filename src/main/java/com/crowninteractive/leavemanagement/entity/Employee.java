package com.crowninteractive.leavemanagement.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "employees")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "annual_leave_allowance", nullable = false)
    private Integer annualLeaveAllowance = 20;

    protected Employee() {
        // Required by JPA
    }

    public Employee(String firstName, String lastName,
                    String email, Integer annualLeaveAllowance) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.annualLeaveAllowance = annualLeaveAllowance;
    }

    public Long getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public Integer getAnnualLeaveAllowance() {
        return annualLeaveAllowance;
    }
}