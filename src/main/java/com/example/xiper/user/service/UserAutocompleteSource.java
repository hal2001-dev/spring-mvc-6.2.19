package com.example.xiper.user.service;

import com.example.xiper.common.autocomplete.AutocompleteItem;
import com.example.xiper.common.autocomplete.AutocompleteSource;
import com.example.xiper.user.mapper.UserMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/** 사용자 검색 자동완성: {@code data-source="users"}. */
@Component
public class UserAutocompleteSource implements AutocompleteSource {

    private final UserMapper userMapper;

    public UserAutocompleteSource(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public String id() {
        return "users";
    }

    @Override
    public List<String> fields() {
        return List.of("userName", "userId", "deptName", "positionName", "email");
    }

    @Override
    public List<AutocompleteItem> search(String keyword, int limit) {
        return userMapper.search(keyword, limit).stream()
                .map(u -> AutocompleteItem.of(u.userId(), u.userName())
                        .with("userName", u.userName()).with("userId", u.userId()).with("deptName", u.deptName())
                        .with("positionName", u.positionName()).with("email", u.email()))
                .toList();
    }
}
