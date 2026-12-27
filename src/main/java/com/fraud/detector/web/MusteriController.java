package com.fraud.detector.web;

import com.fraud.detector.model.AylikHarcama;
import com.fraud.detector.security.AppUserPrincipal;
import com.fraud.detector.service.MusteriIslemService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
public class MusteriController {

    private final MusteriIslemService musteriIslemService;

    public MusteriController(MusteriIslemService musteriIslemService) {
        this.musteriIslemService = musteriIslemService;
    }

    /** Ana sayfa: bakiye, kartlar, harcama grafikleri, son islemler (bekleyen alarmlar MusteriAsistanAdvice'tan gelir). */
    @GetMapping("/musteri")
    public String anaSayfa(Model model, @AuthenticationPrincipal AppUserPrincipal kullanici) {
        model.addAttribute("adSoyad", kullanici.getAdSoyad());
        model.addAttribute("hesaplar", musteriIslemService.hesaplarim(kullanici.getId()));
        model.addAttribute("kartlar", musteriIslemService.kartlarim(kullanici.getId()));
        List<AylikHarcama> aylar = musteriIslemService.aylikHarcama(kullanici.getId());
        model.addAttribute("aylar", aylar);
        model.addAttribute("buAy", musteriIslemService.buAy(aylar));
        model.addAttribute("kategoriler", musteriIslemService.kategoriDagilimi(kullanici.getId()));
        model.addAttribute("sonIslemler", musteriIslemService.sonIslemler(kullanici.getId()));
        return "musteri/home";
    }
}
