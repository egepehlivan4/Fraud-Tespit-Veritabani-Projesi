package com.fraud.detector.web;

import com.fraud.detector.security.AppUserPrincipal;
import com.fraud.detector.service.MusteriIslemService;
import com.fraud.detector.service.MusteriOnayService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class MusteriController {

    private final MusteriIslemService musteriIslemService;
    private final MusteriOnayService musteriOnayService;

    public MusteriController(MusteriIslemService musteriIslemService, MusteriOnayService musteriOnayService) {
        this.musteriIslemService = musteriIslemService;
        this.musteriOnayService = musteriOnayService;
    }

    /** Ana sayfa: hesap bakiyesi, kartlar ve onay bekleyen alarmlar. */
    @GetMapping("/musteri")
    public String anaSayfa(Model model, @AuthenticationPrincipal AppUserPrincipal kullanici) {
        model.addAttribute("adSoyad", kullanici.getAdSoyad());
        model.addAttribute("hesaplar", musteriIslemService.hesaplarim(kullanici.getId()));
        model.addAttribute("kartlar", musteriIslemService.kartlarim(kullanici.getId()));
        model.addAttribute("bekleyenler", musteriOnayService.bekleyenler(kullanici.getId()));
        return "musteri/home";
    }
}
