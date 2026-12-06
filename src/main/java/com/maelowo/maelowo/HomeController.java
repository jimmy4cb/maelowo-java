
package com.maelowo.maelowo;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.ui.Model;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("storeName", "MaeLowo Foods");
        model.addAttribute("tagline",
                "Quality Food | Sustainable Sourcing | Local Goodness");
        model.addAttribute("message",
                "Fresh, wholesome foods from our community to your table.");

        return "home";
    }
}
