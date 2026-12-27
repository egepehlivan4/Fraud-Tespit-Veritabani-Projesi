package com.fraud.detector.web;

import com.fraud.detector.common.VeriHatasiCozumleyici;
import com.fraud.detector.security.AppUserPrincipal;
import com.fraud.detector.service.TransferService;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
@RequestMapping("/musteri/para-gonder")
public class MusteriTransferController {

    private final TransferService transferService;

    public MusteriTransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping
    public String sayfa(Model model, @AuthenticationPrincipal AppUserPrincipal kullanici) {
        model.addAttribute("transferler", transferService.transferlerim(kullanici.getId()));
        return "musteri/para-gonder";
    }

    /** GUVENLIK: gonderen formdan degil oturumdan alinir; baskasinin hesabindan para gonderilemez. */
    @PostMapping
    public String gonder(@RequestParam String iban, @RequestParam(required = false) BigDecimal tutar,
                          @RequestParam(required = false) String aciklama,
                          @AuthenticationPrincipal AppUserPrincipal kullanici, RedirectAttributes ra) {
        try {
            transferService.gonder(kullanici.getId(), iban, tutar, aciklama);
            ra.addFlashAttribute("bilgi", "Para gönderildi.");
        } catch (DataAccessException e) {
            ra.addFlashAttribute("hata", VeriHatasiCozumleyici.anlasilirMesaj(e));
        }
        return "redirect:/musteri/para-gonder";
    }
}
