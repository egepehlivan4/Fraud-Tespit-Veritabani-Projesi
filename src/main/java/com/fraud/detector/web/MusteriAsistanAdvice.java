package com.fraud.detector.web;

import com.fraud.detector.model.BekleyenOnay;
import com.fraud.detector.security.AppUserPrincipal;
import com.fraud.detector.service.MusteriOnayService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

/**
 * Fraud Asistani penceresi her musteri sayfasinda cikabilsin diye bekleyen alarmlari
 * dort musteri controller'inin modeline tek yerden koyar (fragments/layout.html :: asistan).
 */
@ControllerAdvice(assignableTypes = {
        MusteriController.class, MusteriIslemController.class, MusteriOnayController.class,
        MusteriTransferController.class})
public class MusteriAsistanAdvice {

    private final MusteriOnayService musteriOnayService;

    public MusteriAsistanAdvice(MusteriOnayService musteriOnayService) {
        this.musteriOnayService = musteriOnayService;
    }

    @ModelAttribute("bekleyenler")
    public List<BekleyenOnay> bekleyenler(@AuthenticationPrincipal AppUserPrincipal kullanici) {
        return musteriOnayService.bekleyenler(kullanici.getId());
    }
}
