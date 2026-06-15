package com.tunisianrami.web;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Serves the Angular SPA's {@code index.html} for the app root and for
 * client-side routes (e.g. {@code /room/ABC123}) so deep links and refreshes
 * work when the app is served by Spring Boot. Static assets ({@code /cards},
 * {@code /assets}, JS/CSS), {@code /api/**}, and {@code /ws} are handled
 * elsewhere and are unaffected.
 */
@Controller
public class SpaController {

    private final Resource index = new ClassPathResource("static/index.html");

    @GetMapping(value = {"/", "/room/**"}, produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public Resource spa() {
        return index;
    }
}
