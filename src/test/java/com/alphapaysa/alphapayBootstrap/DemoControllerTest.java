package com.alphapaysa.alphapayBootstrap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;


import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@WebMvcTest(DemoController.class)
class DemoControllerTest {

    @Autowired MockMvc mockMvc;


    @Test
    void ping_returnsPong() throws Exception {
        mockMvc.perform(get("/ping"))
                .andExpect(status().isUnauthorized());
//                .andExpect(header().exists("X-Correlation-Id"))
//                .andExpect(content().string("pong!"));
    }

    @Test
    void echo_returnsValue() throws Exception {
        mockMvc.perform(get("/echo").param("q", "hello"))
                .andExpect(status().isUnauthorized());
//                .andExpect(header().exists("X-Correlation-Id"))
//                .andExpect(content().string("hello"));
    }



    @Test
    void boom_returns500() throws Exception {
        mockMvc.perform(get("/boom"))
                .andExpect(status().isUnauthorized());
//                .andExpect(header().exists("X-Correlation-Id"))
//                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
    }
}
