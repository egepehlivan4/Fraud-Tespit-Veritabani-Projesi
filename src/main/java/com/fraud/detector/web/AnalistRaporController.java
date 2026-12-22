package com.fraud.detector.web;

import com.fraud.detector.service.RaporService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

@Controller
@RequestMapping("/analist/raporlar")
public class AnalistRaporController {

    private final RaporService raporService;

    public AnalistRaporController(RaporService raporService) {
        this.raporService = raporService;
    }

    @GetMapping
    public String sehirKategori(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bas,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bit,
                                 Model model) {
        // @DateTimeFormat: bozuk tarih (?bas=abc) 500 yerine 400 (error/4xx.html) dondurur
        LocalDate basTarih = bas == null ? LocalDate.now().minusDays(90) : bas;
        LocalDate bitTarih = bit == null ? LocalDate.now() : bit;

        model.addAttribute("satirlar", raporService.sehirKategoriRaporu(basTarih, bitTarih));
        model.addAttribute("bas", basTarih);
        model.addAttribute("bit", bitTarih);
        return "analist/raporlar";
    }
}
