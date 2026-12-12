package com.learnjava;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class SpaController {
    @GetMapping({"/tracks/{trackId}", "/drill/{topicId}", "/review", "/skim"})
    String app() {
        return "forward:/index.html";
    }
}
