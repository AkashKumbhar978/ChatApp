package com.rt.ChatApp;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;


@Controller
public class ChatController {

    @GetMapping("/")
    public String chat() {
        return "chat";   // Direct chat.html (No login required)
    }
}

