package com.fraud.detector.service;

import com.fraud.detector.model.Transfer;
import com.fraud.detector.repository.TransferRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TransferService {

    private final TransferRepository transferRepository;

    public TransferService(TransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    /** IBAN "TR00 0000 ..." diye bosluklu yazilabilir; veritabaninda bosluksuz durur. */
    public void gonder(int gonderenKullaniciId, String aliciIban, BigDecimal tutar, String aciklama) {
        transferRepository.gonder(gonderenKullaniciId, aliciIban.replaceAll("\\s", ""), tutar, aciklama);
    }

    public List<Transfer> transferlerim(int kullaniciId) {
        return transferRepository.listele(kullaniciId);
    }
}
