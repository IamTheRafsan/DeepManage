package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Entity.PaymentCollection;
import com.digitalrangersbd.DeepManage.Repository.PaymentCollectionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PaymentCollectionService {

    @Autowired
    private PaymentCollectionRepository paymentCollectionRepository;

    public List<PaymentCollection> getAllPaymentCollections() {
        return paymentCollectionRepository.findAll();
    }

    public PaymentCollection createPaymentCollection(PaymentCollection paymentCollection) {
        return paymentCollectionRepository.save(paymentCollection);
    }
}
