package com.fraud.detector.web;

import com.fraud.detector.security.RoleBasedSuccessHandler;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {

    @GetMapping("/login")
    public String girisSayfasi() {
        return "login";
    }

    /** Giris yapmis kullanici kok adrese gelirse rolunun ana sayfasina gider (girissizse Security /login'e yollar). */
    @GetMapping("/")
    public String kok(Authentication authentication) {
        return "redirect:" + RoleBasedSuccessHandler.hedefSayfa(authentication);
    }
}
