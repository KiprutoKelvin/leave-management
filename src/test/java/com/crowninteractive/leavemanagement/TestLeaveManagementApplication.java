package com.crowninteractive.leavemanagement;

import org.springframework.boot.SpringApplication;

public class TestLeaveManagementApplication {

	public static void main(String[] args) {
		SpringApplication.from(LeaveManagementApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
