package com.fraud.detector.web;

import com.fraud.detector.security.AppUserPrincipal;
import com.fraud.detector.service.AnalistAlarmService;
import com.fraud.detector.service.RaporService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AnalistController {

    private final RaporService raporService;
    private final AnalistAlarmService analistAlarmService;

    public AnalistController(RaporService raporService, AnalistAlarmService analistAlarmService) {
        this.raporService = raporService;
        this.analistAlarmService = analistAlarmService;
    }

    /** Ana sayfa: sayilar, son 30 gun, kural dagilimi, en riskli bekleyen alarmlar. */
    @GetMapping("/analist")
    public String anaSayfa(Model model, @AuthenticationPrincipal AppUserPrincipal kullanici) {
        model.addAttribute("adSoyad", kullanici.getAdSoyad());
        model.addAttribute("sayilar", raporService.alarmSayilari());
        model.addAttribute("gunler", raporService.sonOtuzGun());
        model.addAttribute("kuralDagilimi", raporService.kuralDagilimi());
        model.addAttribute("enRiskliler", analistAlarmService.enRiskliBekleyenler());
        return "analist/home";
    }
}
