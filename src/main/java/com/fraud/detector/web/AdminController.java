package com.fraud.detector.web;

import com.fraud.detector.security.AppUserPrincipal;
import com.fraud.detector.service.RaporService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminController {

    private final RaporService raporService;

    public AdminController(RaporService raporService) {
        this.raporService = raporService;
    }

    /** Ana sayfa: sistemdeki kayit sayilari ve sehirlere gore islemler. */
    @GetMapping("/admin")
    public String anaSayfa(Model model, @AuthenticationPrincipal AppUserPrincipal kullanici) {
        model.addAttribute("adSoyad", kullanici.getAdSoyad());
        model.addAttribute("sayilar", raporService.sistemSayilari());
        model.addAttribute("sehirler", raporService.sehirDagilimi());
        return "admin/home";
    }
}
