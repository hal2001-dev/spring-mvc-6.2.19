package com.example.xiper.user.domain;

/** app_user 한 행. */
public record User(String userId, String userName, String deptName, String positionName, String email) {
}
