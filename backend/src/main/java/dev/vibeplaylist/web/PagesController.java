package dev.vibeplaylist.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The React app is one HTML file that draws every page in the browser. These addresses exist only
 * there, so when someone opens or refreshes one, the server answers with that file.
 */
@Controller
public class PagesController {

    @GetMapping({"/make", "/rooms", "/room/{code}", "/me", "/p/{slug}/artists", "/privacy", "/terms"})
    String app() {
        return "forward:/index.html";
    }

    @Configuration
    static class Shell {

        /** A plain page if the frontend hasn't been built (npm run build), as in backend-only tests. */
        @Bean
        PageShell pageShell() throws IOException {
            ClassPathResource built = new ClassPathResource("static/index.html");
            return new PageShell(built.exists()
                    ? built.getContentAsString(StandardCharsets.UTF_8)
                    : "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><!--head--><!--/head--></head>"
                            + "<body><!--content--></body></html>");
        }
    }
}
