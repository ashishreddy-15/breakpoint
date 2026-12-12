package com.learnjava.auth;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class Accounts {
    private final JdbcClient jdbc;

    Accounts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Account> find(String username) {
        return jdbc.sql("SELECT username, password_hash FROM users WHERE username = :name")
                .param("name", username)
                .query((row, index) -> new Account(row.getString("username"),
                        row.getString("password_hash")))
                .optional();
    }

    public long id(String username) {
        return jdbc.sql("SELECT id FROM users WHERE username = :name")
                .param("name", username)
                .query(Long.class)
                .single();
    }

    boolean create(String username, String passwordHash) {
        return jdbc.sql("""
                INSERT INTO users (username, password_hash) VALUES (:name, :hash)
                ON CONFLICT (username) DO NOTHING
                """)
                .param("name", username)
                .param("hash", passwordHash)
                .update() == 1;
    }

    record Account(String username, String passwordHash) {}
}
