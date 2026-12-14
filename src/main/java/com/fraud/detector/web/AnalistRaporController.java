package com.fraud.detector.web;

import com.fraud.detector.service.RaporService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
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
    public String sehirKategori(@RequestParam(required = false) String bas,
                                 @RequestParam(required = false) String bit,
                                 Model model) {
        LocalDate basTarih = (bas == null || bas.isBlank()) ? LocalDate.now().minusDays(90) : LocalDate.parse(bas);
        LocalDate bitTarih = (bit == null || bit.isBlank()) ? LocalDate.now() : LocalDate.parse(bit);

        model.addAttribute("satirlar", raporService.sehirKategoriRaporu(basTarih, bitTarih));
        model.addAttribute("bas", basTarih);
        model.addAttribute("bit", bitTarih);
        return "analist/raporlar";
    }
}
