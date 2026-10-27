package com.krunity.HostelManagment.util;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class BCryptHashTest {

    @Test
    void generatePasswordHash() {
        System.out.println(
            new BCryptPasswordEncoder().encode("Admin@123")
        );
    }
}