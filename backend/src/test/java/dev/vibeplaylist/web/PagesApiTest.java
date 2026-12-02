package dev.vibeplaylist.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import dev.vibeplaylist.TestcontainersConfiguration;

/** Opening or refreshing any page of the app must give the app, not a 404. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PagesApiTest {

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"/make", "/rooms", "/room/ABC234", "/me", "/me?spotify=connected", "/p/abc/artists"})
    void appPagesServeTheApp(String url) throws Exception {
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void unknownApiAddressesStay404() throws Exception {
        mvc.perform(get("/api/nope")).andExpect(status().isNotFound());
    }
}
